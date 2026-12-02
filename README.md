# WASL

WASL is a native Android social networking app built with Kotlin and Jetpack Compose.

## Build
GitHub Actions builds a debug APK on every push to `main`.

## Authentication milestone
This commit creates the native authentication interface. Email/password, Google OAuth, and Facebook OAuth will be connected to Supabase in the next implementation step. OAuth requires provider credentials and callback configuration; the social buttons currently explain this setup rather than pretending to authenticate.
