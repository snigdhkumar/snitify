-- Snitify Production Hardening Migration (Postgres 17 / Supabase)
-- Run once in Supabase Dashboard -> SQL Editor on project `snitify`.
-- Fixes:
--   1. Revokes direct INSERT/UPDATE/DELETE from authenticated (all writes go via push_changes()).
--   2. Locks sync_rate_limits behind a private SECURITY DEFINER helper (users cannot reset counters).
--   3. Adds dedicated 5/min limits for display_name, bio, and avatar (no daily cap),
--      returning exact wait seconds on RATE_LIMITED.
--   4. Adds active + total (tombstone) row caps + auto-purge of tombstones older than 90 days.
--   5. Adds strict text sanitation & safe URL / JPEG-WebP Base64 validation.
--   6. Adds strict JSONB key whitelist for user_preferences.prefs.
--   7. Sets local statement_timeout = '5s' on push_changes() and pull_changes().
--   8. Ensures delete_my_account() exists and reloads PostgREST schema cache.

-- ── 1. Private schema & unbypassable rate-limit ledger ───────────────────────

create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

alter table public.sync_rate_limits
    add column if not exists display_name_window_start timestamptz not null default to_timestamp(0),
    add column if not exists display_name_window_count integer not null default 0,
    add column if not exists bio_window_start          timestamptz not null default to_timestamp(0),
    add column if not exists bio_window_count          integer not null default 0,
    add column if not exists avatar_window_start       timestamptz not null default to_timestamp(0),
    add column if not exists avatar_window_count       integer not null default 0;

create or replace function private.check_rate_limit(
    p_uid    uuid,
    p_bucket text,
    p_limit  integer,
    p_window interval
)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_now   timestamptz := now();
    v_start timestamptz;
    v_count integer;
    v_wait  integer;
begin
    if p_uid is null then
        raise exception 'Not authenticated';
    end if;

    insert into public.sync_rate_limits (user_id)
    values (p_uid)
    on conflict (user_id) do nothing;

    if p_bucket = 'push_min' then
        update public.sync_rate_limits set
            push_window_start = case when v_now - push_window_start > p_window then v_now else push_window_start end,
            push_window_count = case when v_now - push_window_start > p_window then 1 else push_window_count + 1 end
        where user_id = p_uid
        returning push_window_start, push_window_count into v_start, v_count;
    elsif p_bucket = 'push_hr' then
        update public.sync_rate_limits set
            push_hour_start = case when v_now - push_hour_start > p_window then v_now else push_hour_start end,
            push_hour_count = case when v_now - push_hour_start > p_window then 1 else push_hour_count + 1 end
        where user_id = p_uid
        returning push_hour_start, push_hour_count into v_start, v_count;
    elsif p_bucket = 'pull_min' then
        update public.sync_rate_limits set
            pull_window_start = case when v_now - pull_window_start > p_window then v_now else pull_window_start end,
            pull_window_count = case when v_now - pull_window_start > p_window then 1 else pull_window_count + 1 end
        where user_id = p_uid
        returning pull_window_start, pull_window_count into v_start, v_count;
    elsif p_bucket = 'display_name' then
        update public.sync_rate_limits set
            display_name_window_start = case when v_now - display_name_window_start > p_window then v_now else display_name_window_start end,
            display_name_window_count = case when v_now - display_name_window_start > p_window then 1 else display_name_window_count + 1 end
        where user_id = p_uid
        returning display_name_window_start, display_name_window_count into v_start, v_count;
    elsif p_bucket = 'bio' then
        update public.sync_rate_limits set
            bio_window_start = case when v_now - bio_window_start > p_window then v_now else bio_window_start end,
            bio_window_count = case when v_now - bio_window_start > p_window then 1 else bio_window_count + 1 end
        where user_id = p_uid
        returning bio_window_start, bio_window_count into v_start, v_count;
    elsif p_bucket = 'avatar' then
        update public.sync_rate_limits set
            avatar_window_start = case when v_now - avatar_window_start > p_window then v_now else avatar_window_start end,
            avatar_window_count = case when v_now - avatar_window_start > p_window then 1 else avatar_window_count + 1 end
        where user_id = p_uid
        returning avatar_window_start, avatar_window_count into v_start, v_count;
    else
        raise exception 'Invalid rate-limit bucket';
    end if;

    if v_count > p_limit then
        v_wait := greatest(1, ceil(extract(epoch from (v_start + p_window - v_now)))::integer);
        raise exception 'RATE_LIMITED:%: Please wait % seconds before trying again.', v_wait, v_wait;
    end if;
end;
$$;

revoke all on function private.check_rate_limit(uuid, text, integer, interval) from public, anon, authenticated;

-- ── 2. Lock down direct table writes (all mutations MUST use push_changes()) ─

revoke insert, update, delete on public.profiles, public.user_preferences,
    public.favorites, public.playlists, public.playlist_songs,
    public.followed_podcasts, public.recently_played from public, anon, authenticated;

revoke all on public.sync_rate_limits from public, anon, authenticated;
grant select on public.profiles, public.user_preferences, public.favorites,
    public.playlists, public.playlist_songs, public.followed_podcasts,
    public.recently_played to authenticated;

drop policy if exists "sync_rate_limits_select_own" on public.sync_rate_limits;
drop policy if exists "sync_rate_limits_insert_own" on public.sync_rate_limits;
drop policy if exists "sync_rate_limits_update_own" on public.sync_rate_limits;

-- ── 3. Sanitation & media URL validation helpers ─────────────────────────────

create or replace function public.sanitize_text(p_val text, p_max integer)
returns text
language sql
immutable
set search_path = ''
as $$
    select left(
        trim(
            regexp_replace(
                -- Strip ASCII control chars (incl. NULL), DEL, and Unicode bidi overrides
                regexp_replace(coalesce(p_val, ''), E'[\\x00-\\x1F\\x7F\\u202A-\\u202E\\u2066-\\u2069]', '', 'g'),
                '[[:space:]]+', ' ', 'g'
            )
        ),
        greatest(0, p_max)
    );
$$;

create or replace function public.is_safe_media_url(p_val text)
returns boolean
language sql
immutable
set search_path = ''
as $$
    select case
        when p_val is null or p_val = '' then true
        when p_val ~ '^https?://[^[:space:]]+$' and char_length(p_val) <= 600 then true
        when p_val ~ '^data:image/(jpeg|webp);base64,[A-Za-z0-9+/=]+$' and char_length(p_val) <= 75000 then true
        else false
    end;
$$;

create or replace function public.is_safe_http_url(p_val text)
returns boolean
language sql
immutable
set search_path = ''
as $$
    select (p_val is null or p_val = '')
        or (p_val ~ '^https?://[^[:space:]]+$' and char_length(p_val) <= 600);
$$;

revoke all on function public.sanitize_text(text, integer) from public, anon;
revoke all on function public.is_safe_media_url(text) from public, anon;
revoke all on function public.is_safe_http_url(text) from public, anon;
grant execute on function public.sanitize_text(text, integer) to authenticated;
grant execute on function public.is_safe_media_url(text) to authenticated;
grant execute on function public.is_safe_http_url(text) to authenticated;

-- ── 4. Strict CHECK constraints (media URLs & IDs) ───────────────────────────

alter table public.profiles drop constraint if exists profiles_avatar_url_check;
alter table public.profiles add constraint profiles_avatar_url_check
    check (public.is_safe_media_url(avatar_url));

alter table public.favorites drop constraint if exists favorites_cover_url_check;
alter table public.favorites add constraint favorites_cover_url_check
    check (public.is_safe_http_url(cover_url));

alter table public.favorites drop constraint if exists favorites_song_id_check;
alter table public.favorites add constraint favorites_song_id_check
    check (song_id ~ '^[A-Za-z0-9_:\-]{1,128}$');

alter table public.playlists drop constraint if exists playlists_cover_url_check;
alter table public.playlists add constraint playlists_cover_url_check
    check (public.is_safe_http_url(cover_url));

alter table public.playlist_songs drop constraint if exists playlist_songs_cover_url_check;
alter table public.playlist_songs add constraint playlist_songs_cover_url_check
    check (public.is_safe_http_url(cover_url));

alter table public.playlist_songs drop constraint if exists playlist_songs_song_id_check;
alter table public.playlist_songs add constraint playlist_songs_song_id_check
    check (song_id ~ '^[A-Za-z0-9_:\-]{1,128}$');

alter table public.followed_podcasts drop constraint if exists followed_podcasts_thumbnail_check;
alter table public.followed_podcasts add constraint followed_podcasts_thumbnail_check
    check (public.is_safe_http_url(thumbnail));

alter table public.followed_podcasts drop constraint if exists followed_podcasts_podcast_id_check;
alter table public.followed_podcasts add constraint followed_podcasts_podcast_id_check
    check (podcast_id ~ '^[A-Za-z0-9_:\-]{1,128}$');

alter table public.recently_played drop constraint if exists recently_played_cover_url_check;
alter table public.recently_played add constraint recently_played_cover_url_check
    check (public.is_safe_http_url(cover_url));

alter table public.recently_played drop constraint if exists recently_played_song_id_check;
alter table public.recently_played add constraint recently_played_song_id_check
    check (song_id ~ '^[A-Za-z0-9_:\-]{1,128}$');

-- ── 5. Active + Total (Tombstone) row-cap trigger ────────────────────────────

create or replace function public.enforce_user_row_cap()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_active integer;
    v_total  integer;
begin
    if tg_table_name = 'favorites' then
        select count(*) filter (where is_deleted = false), count(*)
          into v_active, v_total
          from public.favorites where user_id = new.user_id;
        if (new.is_deleted = false and v_active >= 5000) or v_total >= 6000 then
            raise exception 'LIMIT_EXCEEDED: max 5000 liked songs per account';
        end if;
    elsif tg_table_name = 'playlists' then
        select count(*) filter (where is_deleted = false), count(*)
          into v_active, v_total
          from public.playlists where user_id = new.user_id;
        if (new.is_deleted = false and v_active >= 250) or v_total >= 350 then
            raise exception 'LIMIT_EXCEEDED: max 250 playlists per account';
        end if;
    elsif tg_table_name = 'playlist_songs' then
        select count(*) filter (where is_deleted = false), count(*)
          into v_active, v_total
          from public.playlist_songs where playlist_id = new.playlist_id;
        if (new.is_deleted = false and v_active >= 2000) or v_total >= 2500 then
            raise exception 'LIMIT_EXCEEDED: max 2000 songs per playlist';
        end if;
        select count(*) filter (where is_deleted = false), count(*)
          into v_active, v_total
          from public.playlist_songs where user_id = new.user_id;
        if (new.is_deleted = false and v_active >= 20000) or v_total >= 25000 then
            raise exception 'LIMIT_EXCEEDED: max 20000 playlist songs per account';
        end if;
    elsif tg_table_name = 'followed_podcasts' then
        select count(*) filter (where is_deleted = false), count(*)
          into v_active, v_total
          from public.followed_podcasts where user_id = new.user_id;
        if (new.is_deleted = false and v_active >= 500) or v_total >= 700 then
            raise exception 'LIMIT_EXCEEDED: max 500 followed podcasts per account';
        end if;
    end if;
    return new;
end;
$$;

drop trigger if exists trg_cap_favorites on public.favorites;
create trigger trg_cap_favorites before insert on public.favorites
    for each row execute function public.enforce_user_row_cap();

drop trigger if exists trg_cap_playlists on public.playlists;
create trigger trg_cap_playlists before insert on public.playlists
    for each row execute function public.enforce_user_row_cap();

drop trigger if exists trg_cap_playlist_songs on public.playlist_songs;
create trigger trg_cap_playlist_songs before insert on public.playlist_songs
    for each row execute function public.enforce_user_row_cap();

drop trigger if exists trg_cap_followed_podcasts on public.followed_podcasts;
create trigger trg_cap_followed_podcasts before insert on public.followed_podcasts
    for each row execute function public.enforce_user_row_cap();

-- ── 6. Hardened pull_changes() RPC (SECURITY DEFINER, private rate limiter) ──

create or replace function public.pull_changes(p_since timestamptz default '1970-01-01T00:00:00Z')
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid uuid := auth.uid();
    v_now timestamptz := now();
begin
    set local statement_timeout = '5s';
    if v_uid is null then
        raise exception 'Not authenticated';
    end if;

    perform private.check_rate_limit(v_uid, 'pull_min', 20, interval '60 seconds');

    return jsonb_build_object(
        'server_time', v_now,
        'profile', (
            select to_jsonb(p) from public.profiles p
            where p.user_id = v_uid and p.updated_at > p_since
        ),
        'preferences', (
            select to_jsonb(up) from public.user_preferences up
            where up.user_id = v_uid and up.updated_at > p_since
        ),
        'favorites', coalesce((
            select jsonb_agg(to_jsonb(f)) from public.favorites f
            where f.user_id = v_uid and f.updated_at > p_since
        ), '[]'::jsonb),
        'playlists', coalesce((
            select jsonb_agg(to_jsonb(pl)) from public.playlists pl
            where pl.user_id = v_uid and pl.updated_at > p_since
        ), '[]'::jsonb),
        'playlist_songs', coalesce((
            select jsonb_agg(to_jsonb(ps)) from public.playlist_songs ps
            where ps.user_id = v_uid and ps.updated_at > p_since
        ), '[]'::jsonb),
        'followed_podcasts', coalesce((
            select jsonb_agg(to_jsonb(fp)) from public.followed_podcasts fp
            where fp.user_id = v_uid and fp.updated_at > p_since
        ), '[]'::jsonb),
        'recently_played', coalesce((
            select jsonb_agg(to_jsonb(rp)) from (
                select * from public.recently_played
                where user_id = v_uid and updated_at > p_since
                order by played_at desc limit 20
            ) rp
        ), '[]'::jsonb)
    );
end;
$$;

-- ── 7. Hardened push_changes() RPC (sanitation + 5/min profile limits + JSONB whitelist) ──

create or replace function public.push_changes(p_payload jsonb)
returns jsonb
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid          uuid := auth.uid();
    v_now          timestamptz := now();
    v_item         jsonb;
    v_old_name     text;
    v_old_bio      text;
    v_old_avatar   text;
    v_new_name     text;
    v_new_bio      text;
    v_new_avatar   text;
    v_prefs_in     jsonb;
    v_prefs_clean  jsonb;
    v_langs_clean  jsonb;
    v_art_clean    jsonb;
    v_song_id      text;
    v_pod_id       text;
    v_cover        text;
begin
    set local statement_timeout = '5s';
    if v_uid is null then
        raise exception 'Not authenticated';
    end if;

    if p_payload is null or pg_column_size(p_payload) > 262144 then
        raise exception 'PAYLOAD_TOO_LARGE: max 256 KB per push_changes call';
    end if;

    -- Global sync limits: 12 pushes/min and 120 pushes/hr
    perform private.check_rate_limit(v_uid, 'push_min', 12, interval '60 seconds');
    perform private.check_rate_limit(v_uid, 'push_hr', 120, interval '1 hour');

    -- 1. Profile (per-field 5/min rate limit, only counted when value actually changes)
    if p_payload ? 'profile' and jsonb_typeof(p_payload->'profile') = 'object' then
        select display_name, bio, avatar_url
          into v_old_name, v_old_bio, v_old_avatar
          from public.profiles where user_id = v_uid;

        v_new_name := coalesce(nullif(public.sanitize_text(p_payload->'profile'->>'display_name', 80), ''), 'User');
        v_new_bio  := public.sanitize_text(coalesce(p_payload->'profile'->>'bio', 'Listening on Snitify'), 200);
        v_new_avatar := nullif(trim(coalesce(p_payload->'profile'->>'avatar_url', '')), '');

        if not public.is_safe_media_url(v_new_avatar) then
            raise exception 'INVALID_AVATAR: avatar_url must be an http(s) URL or JPEG/WebP Base64 <= 75KB';
        end if;

        if v_old_name is distinct from v_new_name then
            perform private.check_rate_limit(v_uid, 'display_name', 5, interval '60 seconds');
        end if;
        if v_old_bio is distinct from v_new_bio then
            perform private.check_rate_limit(v_uid, 'bio', 5, interval '60 seconds');
        end if;
        if v_old_avatar is distinct from v_new_avatar and v_new_avatar is not null and v_new_avatar like 'data:image/%' then
            perform private.check_rate_limit(v_uid, 'avatar', 5, interval '60 seconds');
        end if;

        insert into public.profiles (user_id, display_name, bio, avatar_url, updated_at)
        values (v_uid, v_new_name, v_new_bio, v_new_avatar, v_now)
        on conflict (user_id) do update set
            display_name = excluded.display_name,
            bio          = excluded.bio,
            avatar_url   = excluded.avatar_url,
            updated_at   = v_now;
    end if;

    -- 2. Preferences (strict JSONB key whitelist — drops all unknown/arbitrary keys)
    if p_payload ? 'preferences' and jsonb_typeof(p_payload->'preferences') = 'object' then
        v_prefs_in := p_payload->'preferences';

        select coalesce(jsonb_agg(to_jsonb(public.sanitize_text(val, 40))), '[]'::jsonb)
          into v_langs_clean
          from (
              select jsonb_array_elements_text(
                  case when jsonb_typeof(v_prefs_in->'languages') = 'array' then v_prefs_in->'languages' else '[]'::jsonb end
              ) as val
              limit 30
          ) l;

        select coalesce(jsonb_agg(to_jsonb(public.sanitize_text(val, 80))), '[]'::jsonb)
          into v_art_clean
          from (
              select jsonb_array_elements_text(
                  case when jsonb_typeof(v_prefs_in->'artists') = 'array' then v_prefs_in->'artists' else '[]'::jsonb end
              ) as val
              limit 100
          ) a;

        v_prefs_clean := jsonb_build_object(
            'languages',      v_langs_clean,
            'artists',        v_art_clean,
            'theme',          public.sanitize_text(coalesce(v_prefs_in->>'theme', 'default'), 40),
            'theme_mode',     public.sanitize_text(coalesce(v_prefs_in->>'theme_mode', 'system'), 20),
            'audio_quality',  public.sanitize_text(coalesce(v_prefs_in->>'audio_quality', 'auto'), 20),
            'lyrics_enabled', coalesce((v_prefs_in->>'lyrics_enabled')::boolean, true)
        );

        insert into public.user_preferences (user_id, prefs, updated_at)
        values (v_uid, v_prefs_clean, v_now)
        on conflict (user_id) do update set
            prefs      = excluded.prefs,
            updated_at = v_now;
    end if;

    -- 3. Favorites (max 250 per call)
    if p_payload ? 'favorites' and jsonb_typeof(p_payload->'favorites') = 'array' then
        if jsonb_array_length(p_payload->'favorites') > 250 then
            raise exception 'BATCH_TOO_LARGE: max 250 favorites per push';
        end if;
        for v_item in select * from jsonb_array_elements(p_payload->'favorites') loop
            v_song_id := left(coalesce(v_item->>'song_id', ''), 128);
            if v_song_id !~ '^[A-Za-z0-9_:\-]{1,128}$' then continue; end if;
            v_cover := coalesce(v_item->>'cover_url', '');
            if not public.is_safe_http_url(v_cover) then v_cover := ''; end if;

            insert into public.favorites (user_id, song_id, title, artist, album, duration, cover_url, is_deleted, updated_at)
            values (
                v_uid,
                v_song_id,
                public.sanitize_text(v_item->>'title', 256),
                public.sanitize_text(v_item->>'artist', 256),
                public.sanitize_text(v_item->>'album', 256),
                greatest(0, least(86400, coalesce((v_item->>'duration')::integer, 0))),
                v_cover,
                coalesce((v_item->>'is_deleted')::boolean, false),
                v_now
            )
            on conflict (user_id, song_id) do update set
                title      = excluded.title,
                artist     = excluded.artist,
                album      = excluded.album,
                duration   = excluded.duration,
                cover_url  = excluded.cover_url,
                is_deleted = excluded.is_deleted,
                updated_at = v_now;
        end loop;
    end if;

    -- 4. Playlists (max 100 per call)
    if p_payload ? 'playlists' and jsonb_typeof(p_payload->'playlists') = 'array' then
        if jsonb_array_length(p_payload->'playlists') > 100 then
            raise exception 'BATCH_TOO_LARGE: max 100 playlists per push';
        end if;
        for v_item in select * from jsonb_array_elements(p_payload->'playlists') loop
            v_cover := nullif(coalesce(v_item->>'cover_url', ''), '');
            if v_cover is not null and not public.is_safe_http_url(v_cover) then v_cover := null; end if;

            insert into public.playlists (id, user_id, name, cover_url, is_deleted, updated_at)
            values (
                (v_item->>'id')::uuid,
                v_uid,
                coalesce(nullif(public.sanitize_text(v_item->>'name', 120), ''), 'Playlist'),
                v_cover,
                coalesce((v_item->>'is_deleted')::boolean, false),
                v_now
            )
            on conflict (id) do update set
                name       = excluded.name,
                cover_url  = excluded.cover_url,
                is_deleted = excluded.is_deleted,
                updated_at = v_now
            where public.playlists.user_id = v_uid;
        end loop;
    end if;

    -- 5. Playlist Songs (max 250 per call)
    if p_payload ? 'playlist_songs' and jsonb_typeof(p_payload->'playlist_songs') = 'array' then
        if jsonb_array_length(p_payload->'playlist_songs') > 250 then
            raise exception 'BATCH_TOO_LARGE: max 250 playlist_songs per push';
        end if;
        for v_item in select * from jsonb_array_elements(p_payload->'playlist_songs') loop
            v_song_id := left(coalesce(v_item->>'song_id', ''), 128);
            if v_song_id !~ '^[A-Za-z0-9_:\-]{1,128}$' then continue; end if;
            v_cover := coalesce(v_item->>'cover_url', '');
            if not public.is_safe_http_url(v_cover) then v_cover := ''; end if;

            if exists (
                select 1 from public.playlists pl
                where pl.id = (v_item->>'playlist_id')::uuid and pl.user_id = v_uid
            ) then
                insert into public.playlist_songs (user_id, playlist_id, song_id, title, artist, album, duration, cover_url, position, is_deleted, updated_at)
                values (
                    v_uid,
                    (v_item->>'playlist_id')::uuid,
                    v_song_id,
                    public.sanitize_text(v_item->>'title', 256),
                    public.sanitize_text(v_item->>'artist', 256),
                    public.sanitize_text(v_item->>'album', 256),
                    greatest(0, least(86400, coalesce((v_item->>'duration')::integer, 0))),
                    v_cover,
                    greatest(0, coalesce((v_item->>'position')::integer, 0)),
                    coalesce((v_item->>'is_deleted')::boolean, false),
                    v_now
                )
                on conflict (playlist_id, song_id) do update set
                    title      = excluded.title,
                    artist     = excluded.artist,
                    album      = excluded.album,
                    duration   = excluded.duration,
                    cover_url  = excluded.cover_url,
                    position   = excluded.position,
                    is_deleted = excluded.is_deleted,
                    updated_at = v_now
                where public.playlist_songs.user_id = v_uid;
            end if;
        end loop;
    end if;

    -- 6. Followed Podcasts (max 100 per call)
    if p_payload ? 'followed_podcasts' and jsonb_typeof(p_payload->'followed_podcasts') = 'array' then
        if jsonb_array_length(p_payload->'followed_podcasts') > 100 then
            raise exception 'BATCH_TOO_LARGE: max 100 followed_podcasts per push';
        end if;
        for v_item in select * from jsonb_array_elements(p_payload->'followed_podcasts') loop
            v_pod_id := left(coalesce(v_item->>'podcast_id', ''), 128);
            if v_pod_id !~ '^[A-Za-z0-9_:\-]{1,128}$' then continue; end if;
            v_cover := coalesce(v_item->>'thumbnail', '');
            if not public.is_safe_http_url(v_cover) then v_cover := ''; end if;

            insert into public.followed_podcasts (user_id, podcast_id, title, author, thumbnail, is_deleted, updated_at)
            values (
                v_uid,
                v_pod_id,
                public.sanitize_text(v_item->>'title', 256),
                public.sanitize_text(v_item->>'author', 256),
                v_cover,
                coalesce((v_item->>'is_deleted')::boolean, false),
                v_now
            )
            on conflict (user_id, podcast_id) do update set
                title      = excluded.title,
                author     = excluded.author,
                thumbnail  = excluded.thumbnail,
                is_deleted = excluded.is_deleted,
                updated_at = v_now;
        end loop;
    end if;

    -- 7. Recently Played (max 20 per call, auto-pruned to latest 20 rows per user)
    if p_payload ? 'recently_played' and jsonb_typeof(p_payload->'recently_played') = 'array' then
        if jsonb_array_length(p_payload->'recently_played') > 20 then
            raise exception 'BATCH_TOO_LARGE: max 20 recently_played per push';
        end if;
        for v_item in select * from jsonb_array_elements(p_payload->'recently_played') loop
            v_song_id := left(coalesce(v_item->>'song_id', ''), 128);
            if v_song_id !~ '^[A-Za-z0-9_:\-]{1,128}$' then continue; end if;
            v_cover := coalesce(v_item->>'cover_url', '');
            if not public.is_safe_http_url(v_cover) then v_cover := ''; end if;

            insert into public.recently_played (user_id, song_id, title, artist, album, duration, cover_url, played_at, updated_at)
            values (
                v_uid,
                v_song_id,
                public.sanitize_text(v_item->>'title', 256),
                public.sanitize_text(v_item->>'artist', 256),
                public.sanitize_text(v_item->>'album', 256),
                greatest(0, least(86400, coalesce((v_item->>'duration')::integer, 0))),
                v_cover,
                greatest(0, coalesce((v_item->>'played_at')::bigint, 0)),
                v_now
            )
            on conflict (user_id, song_id) do update set
                title      = excluded.title,
                artist     = excluded.artist,
                album      = excluded.album,
                duration   = excluded.duration,
                cover_url  = excluded.cover_url,
                played_at  = greatest(public.recently_played.played_at, excluded.played_at),
                updated_at = v_now;
        end loop;

        delete from public.recently_played
        where user_id = v_uid
          and song_id not in (
              select song_id from public.recently_played
              where user_id = v_uid
              order by played_at desc
              limit 20
          );
    end if;

    -- 8. Auto-purge soft-deleted tombstones older than 90 days for this user
    delete from public.favorites         where user_id = v_uid and is_deleted = true and updated_at < v_now - interval '90 days';
    delete from public.playlist_songs    where user_id = v_uid and is_deleted = true and updated_at < v_now - interval '90 days';
    delete from public.playlists         where user_id = v_uid and is_deleted = true and updated_at < v_now - interval '90 days';
    delete from public.followed_podcasts where user_id = v_uid and is_deleted = true and updated_at < v_now - interval '90 days';

    return jsonb_build_object('server_time', v_now, 'ok', true);
end;
$$;

-- ── 8. Self-service permanent account deletion RPC ───────────────────────────

create or replace function public.delete_my_account()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_uid uuid := auth.uid();
begin
    if v_uid is null then
        raise exception 'Not authenticated';
    end if;
    delete from auth.users where id = v_uid;
end;
$$;

revoke all on function public.pull_changes(timestamptz) from public, anon;
revoke all on function public.push_changes(jsonb) from public, anon;
revoke all on function public.delete_my_account() from public, anon;
revoke all on function public.enforce_user_row_cap() from public, anon, authenticated;
grant execute on function public.pull_changes(timestamptz) to authenticated;
grant execute on function public.push_changes(jsonb) to authenticated;
grant execute on function public.delete_my_account() to authenticated;

notify pgrst, 'reload schema';
