# WASL

WASL is a native Android social networking app built with Kotlin and Jetpack Compose.

## Build
GitHub Actions builds a debug APK on every push to `main`.

## Authentication milestone
This commit creates the native authentication interface. Email/password, Google OAuth, and Facebook OAuth will be connected to Supabase in the next implementation step. OAuth requires provider credentials and callback configuration; the social buttons currently explain this setup rather than pretending to authenticate.


## Username registration and login setup

The Android client now registers with Supabase Auth using email/password and user metadata, including a required unique username. The database trigger stores each username in `public.profiles`; a case-insensitive unique index prevents duplicate usernames. Sign-in accepts either an email address or a username.

Before username login can work in the live Supabase project:

1. Run `supabase/migrations/202612020001_profiles_username.sql` in the Supabase SQL Editor (or apply it with the Supabase CLI).
2. Deploy `supabase/functions/username-login` with the Supabase CLI.
3. Ensure the Edge Function has the standard `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and `SUPABASE_SERVICE_ROLE_KEY` secrets. The service-role key stays server-side and must never be embedded in the Android app.

Email/password registration, email sign-in, and password recovery use the Supabase Auth REST API. If email confirmation is enabled in Supabase, the user must confirm their email before signing in. Google and Facebook still require provider credentials and redirect configuration in Supabase and the respective provider consoles; their buttons are not active OAuth flows until configured.
