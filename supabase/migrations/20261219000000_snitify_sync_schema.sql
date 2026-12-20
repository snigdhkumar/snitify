-- Snitify Cloud Sync Schema (Postgres 17 / Supabase)
-- Security: Strict RLS (cached auth.uid(), TO authenticated, WITH CHECK), zero anon access.
-- Anti-flood: Field length CHECKs, payload size caps, per-user row cap triggers,
--             and sliding-window rate limits on push_changes & pull_changes RPCs.
-- All functions use SECURITY INVOKER + fixed search_path = ''.

-- ── 1. Synced Tables ─────────────────────────────────────────────────────────

create table if not exists public.profiles (
    user_id      uuid primary key references auth.users(id) on delete cascade,
    display_name text not null default 'User' check (char_length(display_name) <= 80),
    bio          text not null default 'Listening on Snitify' check (char_length(bio) <= 200),
    avatar_url   text check (avatar_url is null or char_length(avatar_url) <= 600),
    updated_at   timestamptz not null default now()
);

create table if not exists public.user_preferences (
    user_id    uuid primary key references auth.users(id) on delete cascade,
    prefs      jsonb not null default '{}'::jsonb check (pg_column_size(prefs) <= 32768),
    updated_at timestamptz not null default now()
);

create table if not exists public.favorites (
    user_id    uuid not null references auth.users(id) on delete cascade,
    song_id    text not null check (char_length(song_id) between 1 and 128),
    title      text not null check (char_length(title) <= 256),
    artist     text not null default '' check (char_length(artist) <= 256),
    album      text not null default '' check (char_length(album) <= 256),
    duration   integer not null default 0 check (duration >= 0 and duration <= 86400),
    cover_url  text not null default '' check (char_length(cover_url) <= 600),
    is_deleted boolean not null default false,
    updated_at timestamptz not null default now(),
    primary key (user_id, song_id)
);

create table if not exists public.playlists (
    id         uuid primary key,
    user_id    uuid not null references auth.users(id) on delete cascade,
    name       text not null check (char_length(name) between 1 and 120),
    cover_url  text check (cover_url is null or char_length(cover_url) <= 600),
    is_deleted boolean not null default false,
    updated_at timestamptz not null default now()
);

create table if not exists public.playlist_songs (
    user_id     uuid not null references auth.users(id) on delete cascade,
    playlist_id uuid not null references public.playlists(id) on delete cascade,
    song_id     text not null check (char_length(song_id) between 1 and 128),
    title       text not null check (char_length(title) <= 256),
    artist      text not null default '' check (char_length(artist) <= 256),
    album       text not null default '' check (char_length(album) <= 256),
    duration    integer not null default 0 check (duration >= 0 and duration <= 86400),
    cover_url   text not null default '' check (char_length(cover_url) <= 600),
    position    integer not null default 0 check (position >= 0),
    is_deleted  boolean not null default false,
    updated_at  timestamptz not null default now(),
    primary key (playlist_id, song_id)
);

create table if not exists public.followed_podcasts (
    user_id    uuid not null references auth.users(id) on delete cascade,
    podcast_id text not null check (char_length(podcast_id) between 1 and 128),
    title      text not null check (char_length(title) <= 256),
    author     text not null default '' check (char_length(author) <= 256),
    thumbnail  text not null default '' check (char_length(thumbnail) <= 600),
    is_deleted boolean not null default false,
    updated_at timestamptz not null default now(),
    primary key (user_id, podcast_id)
);

create table if not exists public.recently_played (
    user_id    uuid not null references auth.users(id) on delete cascade,
    song_id    text not null check (char_length(song_id) between 1 and 128),
    title      text not null check (char_length(title) <= 256),
    artist     text not null default '' check (char_length(artist) <= 256),
    album      text not null default '' check (char_length(album) <= 256),
    duration   integer not null default 0 check (duration >= 0 and duration <= 86400),
    cover_url  text not null default '' check (char_length(cover_url) <= 600),
    played_at  bigint not null default 0 check (played_at >= 0),
    updated_at timestamptz not null default now(),
    primary key (user_id, song_id)
);

-- Per-user rate-limit state (one tiny row per user, enforced inside RPCs)
create table if not exists public.sync_rate_limits (
    user_id           uuid primary key references auth.users(id) on delete cascade,
    push_window_start timestamptz not null default now(),
    push_window_count integer not null default 0,
    push_hour_start   timestamptz not null default now(),
    push_hour_count   integer not null default 0,
    pull_window_start timestamptz not null default now(),
    pull_window_count integer not null default 0
);

-- ── 2. Composite Indexes for Fast Delta Sync & RLS Lookups ───────────────────

create index if not exists idx_favorites_user_updated       on public.favorites (user_id, updated_at);
create index if not exists idx_playlists_user_updated       on public.playlists (user_id, updated_at);
create index if not exists idx_playlist_songs_user_updated  on public.playlist_songs (user_id, updated_at);
create index if not exists idx_followed_podcasts_user_upd   on public.followed_podcasts (user_id, updated_at);
create index if not exists idx_recently_played_user_updated on public.recently_played (user_id, updated_at);

-- ── 3. Explicit Grants (Data API exposure, authenticated only) ───────────────

revoke all on public.profiles, public.user_preferences, public.favorites,
    public.playlists, public.playlist_songs, public.followed_podcasts,
    public.recently_played, public.sync_rate_limits from public, anon;

grant select, insert, update, delete on public.profiles, public.user_preferences,
    public.favorites, public.playlists, public.playlist_songs,
    public.followed_podcasts, public.recently_played to authenticated;

grant select, insert, update on public.sync_rate_limits to authenticated;

-- ── 4. Row-Level Security (cached auth.uid(), TO authenticated, WITH CHECK) ──

alter table public.profiles          enable row level security;
alter table public.user_preferences  enable row level security;
alter table public.favorites         enable row level security;
alter table public.playlists         enable row level security;
alter table public.playlist_songs    enable row level security;
alter table public.followed_podcasts enable row level security;
alter table public.recently_played   enable row level security;
alter table public.sync_rate_limits  enable row level security;

-- profiles
create policy "profiles_select_own" on public.profiles for select to authenticated using ((select auth.uid()) = user_id);
create policy "profiles_insert_own" on public.profiles for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "profiles_update_own" on public.profiles for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "profiles_delete_own" on public.profiles for delete to authenticated using ((select auth.uid()) = user_id);

-- user_preferences
create policy "user_preferences_select_own" on public.user_preferences for select to authenticated using ((select auth.uid()) = user_id);
create policy "user_preferences_insert_own" on public.user_preferences for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "user_preferences_update_own" on public.user_preferences for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "user_preferences_delete_own" on public.user_preferences for delete to authenticated using ((select auth.uid()) = user_id);

-- favorites
create policy "favorites_select_own" on public.favorites for select to authenticated using ((select auth.uid()) = user_id);
create policy "favorites_insert_own" on public.favorites for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "favorites_update_own" on public.favorites for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "favorites_delete_own" on public.favorites for delete to authenticated using ((select auth.uid()) = user_id);

-- playlists
create policy "playlists_select_own" on public.playlists for select to authenticated using ((select auth.uid()) = user_id);
create policy "playlists_insert_own" on public.playlists for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "playlists_update_own" on public.playlists for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "playlists_delete_own" on public.playlists for delete to authenticated using ((select auth.uid()) = user_id);

-- playlist_songs (also verifies ownership of parent playlist_id)
create policy "playlist_songs_select_own" on public.playlist_songs for select to authenticated using ((select auth.uid()) = user_id);
create policy "playlist_songs_insert_own" on public.playlist_songs for insert to authenticated
    with check (
        (select auth.uid()) = user_id
        and exists (
            select 1 from public.playlists pl
            where pl.id = playlist_id and pl.user_id = (select auth.uid())
        )
    );
create policy "playlist_songs_update_own" on public.playlist_songs for update to authenticated
    using ((select auth.uid()) = user_id)
    with check (
        (select auth.uid()) = user_id
        and exists (
            select 1 from public.playlists pl
            where pl.id = playlist_id and pl.user_id = (select auth.uid())
        )
    );
create policy "playlist_songs_delete_own" on public.playlist_songs for delete to authenticated using ((select auth.uid()) = user_id);

-- followed_podcasts
create policy "followed_podcasts_select_own" on public.followed_podcasts for select to authenticated using ((select auth.uid()) = user_id);
create policy "followed_podcasts_insert_own" on public.followed_podcasts for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "followed_podcasts_update_own" on public.followed_podcasts for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "followed_podcasts_delete_own" on public.followed_podcasts for delete to authenticated using ((select auth.uid()) = user_id);

-- recently_played
create policy "recently_played_select_own" on public.recently_played for select to authenticated using ((select auth.uid()) = user_id);
create policy "recently_played_insert_own" on public.recently_played for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "recently_played_update_own" on public.recently_played for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);
create policy "recently_played_delete_own" on public.recently_played for delete to authenticated using ((select auth.uid()) = user_id);

-- sync_rate_limits
create policy "sync_rate_limits_select_own" on public.sync_rate_limits for select to authenticated using ((select auth.uid()) = user_id);
create policy "sync_rate_limits_insert_own" on public.sync_rate_limits for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "sync_rate_limits_update_own" on public.sync_rate_limits for update to authenticated using ((select auth.uid()) = user_id) with check ((select auth.uid()) = user_id);

-- ── 5. Anti-Flood Row-Cap Triggers (Enforced even on direct REST calls!) ─────

create or replace function public.enforce_user_row_cap()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
declare
    v_count integer;
begin
    if tg_table_name = 'favorites' then
        select count(*) into v_count from public.favorites
        where user_id = new.user_id and is_deleted = false;
        if v_count >= 5000 then
            raise exception 'LIMIT_EXCEEDED: max 5000 liked songs per account';
        end if;
    elsif tg_table_name = 'playlists' then
        select count(*) into v_count from public.playlists
        where user_id = new.user_id and is_deleted = false;
        if v_count >= 250 then
            raise exception 'LIMIT_EXCEEDED: max 250 playlists per account';
        end if;
    elsif tg_table_name = 'playlist_songs' then
        select count(*) into v_count from public.playlist_songs
        where playlist_id = new.playlist_id and is_deleted = false;
        if v_count >= 2000 then
            raise exception 'LIMIT_EXCEEDED: max 2000 songs per playlist';
        end if;
        select count(*) into v_count from public.playlist_songs
        where user_id = new.user_id and is_deleted = false;
        if v_count >= 20000 then
            raise exception 'LIMIT_EXCEEDED: max 20000 playlist songs per account';
        end if;
    elsif tg_table_name = 'followed_podcasts' then
        select count(*) into v_count from public.followed_podcasts
        where user_id = new.user_id and is_deleted = false;
        if v_count >= 500 then
            raise exception 'LIMIT_EXCEEDED: max 500 followed podcasts per account';
        end if;
    end if;
    return new;
end;
$$;

drop trigger if exists trg_cap_favorites on public.favorites;
create trigger trg_cap_favorites
    before insert on public.favorites
    for each row when (new.is_deleted = false)
    execute function public.enforce_user_row_cap();

drop trigger if exists trg_cap_playlists on public.playlists;
create trigger trg_cap_playlists
    before insert on public.playlists
    for each row when (new.is_deleted = false)
    execute function public.enforce_user_row_cap();

drop trigger if exists trg_cap_playlist_songs on public.playlist_songs;
create trigger trg_cap_playlist_songs
    before insert on public.playlist_songs
    for each row when (new.is_deleted = false)
    execute function public.enforce_user_row_cap();

drop trigger if exists trg_cap_followed_podcasts on public.followed_podcasts;
create trigger trg_cap_followed_podcasts
    before insert on public.followed_podcasts
    for each row when (new.is_deleted = false)
    execute function public.enforce_user_row_cap();

-- ── 6. Rate-Limited Single-Roundtrip Delta RPCs (SECURITY INVOKER) ───────────

create or replace function public.pull_changes(p_since timestamptz default '1970-01-01T00:00:00Z')
returns jsonb
language plpgsql
security invoker
set search_path = ''
as $$
declare
    v_uid uuid := (select auth.uid());
    v_now timestamptz := now();
    v_pull_count integer;
begin
    if v_uid is null then
        raise exception 'Not authenticated';
    end if;

    -- Rate limit: max 20 pulls per 60 seconds per user
    insert into public.sync_rate_limits (user_id, pull_window_start, pull_window_count)
    values (v_uid, v_now, 1)
    on conflict (user_id) do update set
        pull_window_start = case
            when v_now - public.sync_rate_limits.pull_window_start > interval '60 seconds'
                then v_now
            else public.sync_rate_limits.pull_window_start
        end,
        pull_window_count = case
            when v_now - public.sync_rate_limits.pull_window_start > interval '60 seconds'
                then 1
            else public.sync_rate_limits.pull_window_count + 1
        end
    returning pull_window_count into v_pull_count;

    if v_pull_count > 20 then
        raise exception 'RATE_LIMITED: too many pull requests, retry shortly';
    end if;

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

create or replace function public.push_changes(p_payload jsonb)
returns jsonb
language plpgsql
security invoker
set search_path = ''
as $$
declare
    v_uid uuid := (select auth.uid());
    v_now timestamptz := now();
    v_min_count integer;
    v_hr_count integer;
    v_item jsonb;
begin
    if v_uid is null then
        raise exception 'Not authenticated';
    end if;

    if p_payload is null or pg_column_size(p_payload) > 262144 then
        raise exception 'PAYLOAD_TOO_LARGE: max 256 KB per push_changes call';
    end if;

    -- Rate limit: max 12 pushes/min AND max 120 pushes/hour per user
    insert into public.sync_rate_limits (user_id, push_window_start, push_window_count, push_hour_start, push_hour_count)
    values (v_uid, v_now, 1, v_now, 1)
    on conflict (user_id) do update set
        push_window_start = case
            when v_now - public.sync_rate_limits.push_window_start > interval '60 seconds'
                then v_now
            else public.sync_rate_limits.push_window_start
        end,
        push_window_count = case
            when v_now - public.sync_rate_limits.push_window_start > interval '60 seconds'
                then 1
            else public.sync_rate_limits.push_window_count + 1
        end,
        push_hour_start = case
            when v_now - public.sync_rate_limits.push_hour_start > interval '1 hour'
                then v_now
            else public.sync_rate_limits.push_hour_start
        end,
        push_hour_count = case
            when v_now - public.sync_rate_limits.push_hour_start > interval '1 hour'
                then 1
            else public.sync_rate_limits.push_hour_count + 1
        end
    returning push_window_count, push_hour_count into v_min_count, v_hr_count;

    if v_min_count > 12 or v_hr_count > 120 then
        raise exception 'RATE_LIMITED: too many sync pushes, retry shortly';
    end if;

    -- 1. Profile
    if p_payload ? 'profile' and jsonb_typeof(p_payload->'profile') = 'object' then
        insert into public.profiles (user_id, display_name, bio, avatar_url, updated_at)
        values (
            v_uid,
            left(coalesce(nullif(trim(p_payload->'profile'->>'display_name'), ''), 'User'), 80),
            left(coalesce(p_payload->'profile'->>'bio', 'Listening on Snitify'), 200),
            nullif(left(coalesce(p_payload->'profile'->>'avatar_url', ''), 600), ''),
            v_now
        )
        on conflict (user_id) do update set
            display_name = excluded.display_name,
            bio          = excluded.bio,
            avatar_url   = excluded.avatar_url,
            updated_at   = v_now;
    end if;

    -- 2. Preferences (single JSONB row)
    if p_payload ? 'preferences' and jsonb_typeof(p_payload->'preferences') = 'object' then
        insert into public.user_preferences (user_id, prefs, updated_at)
        values (v_uid, p_payload->'preferences', v_now)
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
            insert into public.favorites (user_id, song_id, title, artist, album, duration, cover_url, is_deleted, updated_at)
            values (
                v_uid,
                left(v_item->>'song_id', 128),
                left(coalesce(v_item->>'title', ''), 256),
                left(coalesce(v_item->>'artist', ''), 256),
                left(coalesce(v_item->>'album', ''), 256),
                greatest(0, least(86400, coalesce((v_item->>'duration')::integer, 0))),
                left(coalesce(v_item->>'cover_url', ''), 600),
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
            insert into public.playlists (id, user_id, name, cover_url, is_deleted, updated_at)
            values (
                (v_item->>'id')::uuid,
                v_uid,
                left(coalesce(nullif(trim(v_item->>'name'), ''), 'Playlist'), 120),
                nullif(left(coalesce(v_item->>'cover_url', ''), 600), ''),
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

    -- 5. Playlist Songs (max 250 per call; RLS enforces parent playlist ownership)
    if p_payload ? 'playlist_songs' and jsonb_typeof(p_payload->'playlist_songs') = 'array' then
        if jsonb_array_length(p_payload->'playlist_songs') > 250 then
            raise exception 'BATCH_TOO_LARGE: max 250 playlist_songs per push';
        end if;
        for v_item in select * from jsonb_array_elements(p_payload->'playlist_songs') loop
            if exists (
                select 1 from public.playlists pl
                where pl.id = (v_item->>'playlist_id')::uuid and pl.user_id = v_uid
            ) then
                insert into public.playlist_songs (user_id, playlist_id, song_id, title, artist, album, duration, cover_url, position, is_deleted, updated_at)
                values (
                    v_uid,
                    (v_item->>'playlist_id')::uuid,
                    left(v_item->>'song_id', 128),
                    left(coalesce(v_item->>'title', ''), 256),
                    left(coalesce(v_item->>'artist', ''), 256),
                    left(coalesce(v_item->>'album', ''), 256),
                    greatest(0, least(86400, coalesce((v_item->>'duration')::integer, 0))),
                    left(coalesce(v_item->>'cover_url', ''), 600),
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
            insert into public.followed_podcasts (user_id, podcast_id, title, author, thumbnail, is_deleted, updated_at)
            values (
                v_uid,
                left(v_item->>'podcast_id', 128),
                left(coalesce(v_item->>'title', ''), 256),
                left(coalesce(v_item->>'author', ''), 256),
                left(coalesce(v_item->>'thumbnail', ''), 600),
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
            insert into public.recently_played (user_id, song_id, title, artist, album, duration, cover_url, played_at, updated_at)
            values (
                v_uid,
                left(v_item->>'song_id', 128),
                left(coalesce(v_item->>'title', ''), 256),
                left(coalesce(v_item->>'artist', ''), 256),
                left(coalesce(v_item->>'album', ''), 256),
                greatest(0, least(86400, coalesce((v_item->>'duration')::integer, 0))),
                left(coalesce(v_item->>'cover_url', ''), 600),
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

    return jsonb_build_object('server_time', v_now, 'ok', true);
end;
$$;

revoke execute on function public.pull_changes(timestamptz) from public, anon;
revoke execute on function public.push_changes(jsonb) from public, anon;
revoke execute on function public.enforce_user_row_cap() from public, anon;
grant execute on function public.pull_changes(timestamptz) to authenticated;
grant execute on function public.push_changes(jsonb) to authenticated;
grant execute on function public.enforce_user_row_cap() to authenticated;
