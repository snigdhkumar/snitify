# Building Snitify From Source (With or Without Supabase)

Snitify supports **two build modes** out of the box—no source code edits required.

## Mode A: Local-Only Build (Default — No Supabase Needed)

Clone the repository and build normally:

```bash
./gradlew assembleDebug
```

When `SUPABASE_URL`, `SUPABASE_PUBLISHABLE_KEY`, and `GOOGLE_WEB_CLIENT_ID` are omitted from `local.properties`:
- Snitify automatically uses `NoOpCloudSyncClient`.
- Zero network calls, zero background sync workers, zero extra memory usage.
- The Google Sign-In / Cloud Sync card in **Profile** is hidden automatically.
- All library features (Liked Songs, Playlists, Downloads, Local Files, Podcasts) work 100% offline in local SQLite.

---

## Mode B: Enable Google Sign-In & Cloud Sync (Your Own Supabase Project)

### 1. Apply the Database Schema & Security Policies
Create a new Supabase project and run the migration file in the **SQL Editor** (or via Supabase CLI / MCP):

```text
supabase/migrations/20261219000000_snitify_sync_schema.sql
```

This creates:
- Synced tables: `profiles`, `user_preferences`, `favorites`, `playlists`, `playlist_songs`, `followed_podcasts`, `recently_played`
- Strict **Row-Level Security (RLS)** (`TO authenticated`, cached `(select auth.uid()) = user_id`, zero `anon` access)
- **Anti-flood protections:**
  - `CHECK` field-length & payload-size limits (`<= 256 KB` per push, `<= 32 KB` prefs)
  - Hard per-user row caps via `BEFORE INSERT` triggers (`5,000` liked songs, `250` playlists, `2,000` songs/playlist, `20,000` total playlist songs, `500` followed podcasts, `20` recently played)
  - Per-user sliding-window rate limits (`12 pushes/min`, `120 pushes/hour`, `20 pulls/min`)
- Single-roundtrip `SECURITY INVOKER` RPCs: `push_changes(jsonb)` and `pull_changes(timestamptz)`

### 2. Configure Google OAuth
In **Google Cloud Console → APIs & Services → Credentials**:
1. Create a **Web application** OAuth 2.0 Client ID.
   - Authorised redirect URI: `https://<YOUR_PROJECT_REF>.supabase.co/auth/v1/callback`
   - Paste the **Client ID** and **Client Secret** into **Supabase Dashboard → Authentication → Providers → Google**.
2. Create **Android** OAuth 2.0 Client IDs for package `com.snitrix.snitify` using your **Debug SHA-1** and **Release SHA-1**.

### 3. Add Keys to `local.properties` (Never Commit!)
Copy `local.properties.example` entries into your gitignored `local.properties`:

```properties
SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
SUPABASE_PUBLISHABLE_KEY=sb_publishable_YOUR_KEY
GOOGLE_WEB_CLIENT_ID=YOUR_WEB_OAUTH_CLIENT_ID.apps.googleusercontent.com
```

> **Never** add your Supabase `service_role` / secret key, DB password, or Google OAuth Client Secret to `local.properties` or Android code.

For CI / GitHub Actions releases, set those same 3 keys as repository Secrets/environment variables—`app/build.gradle.kts` reads both `local.properties` and `System.getenv(...)`.
