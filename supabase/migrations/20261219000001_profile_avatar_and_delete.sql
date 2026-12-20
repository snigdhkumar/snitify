-- Snitify Cloud Sync Migration: 50 KB Base64 custom avatar + permanent account deletion
-- Run this in Supabase Dashboard -> SQL Editor on project `snitify`.

-- 1. Allow custom JPEG Base64 data URIs (~50 KB binary ≈ ~67 KB Base64) inside profiles.avatar_url
alter table public.profiles
    drop constraint if exists profiles_avatar_url_check;

alter table public.profiles
    add constraint profiles_avatar_url_check
    check (avatar_url is null or char_length(avatar_url) <= 75000);

-- 2. Update push_changes() profile branch so avatar_url accepts up to 75,000 chars
--    (replaces only the left(..., 600) clamp on avatar_url inside push_changes)
do $$
declare
    v_def text;
begin
    select pg_get_functiondef('public.push_changes(jsonb)'::regprocedure) into v_def;
    v_def := replace(
        v_def,
        $old$nullif(left(coalesce(p_payload->'profile'->>'avatar_url', ''), 600), '')$old$,
        $new$nullif(left(coalesce(p_payload->'profile'->>'avatar_url', ''), 75000), '')$new$
    );
    execute v_def;
end;
$$;

-- 3. Permanent self-service account deletion RPC (cascades to all 8 user tables)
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

    -- ON DELETE CASCADE removes profiles, user_preferences, favorites,
    -- playlists, playlist_songs, followed_podcasts, recently_played, sync_rate_limits.
    delete from auth.users where id = v_uid;
end;
$$;

revoke all on function public.delete_my_account() from public, anon;
grant execute on function public.delete_my_account() to authenticated;
