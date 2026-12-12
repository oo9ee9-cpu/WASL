# WASL Bot API

WASL bots are created and managed through the verified **WASLBOT** chat inside the Android app.

## Authentication

Use the generated bot token as a bearer token. The token is shown only once when a bot is created or its token is rotated. WASL stores only its SHA-256 hash.

```http
POST https://wvkyalwjjepquhvxfdka.supabase.co/functions/v1/wasl-bots
Authorization: Bearer <BOT_TOKEN>
apikey: <WASL_PUBLIC_ANON_KEY>
Content-Type: application/json
```

## Methods

### Get bot details

```json
{ "action": "getMe" }
```

### Receive user messages

```json
{ "action": "getUpdates" }
```

Poll this method from your bot service. Each returned update contains `update_id`, `message.chat.id`, `message.text`, and `message.date`. Updates are marked delivered when fetched.

### Reply to a user

```json
{
  "action": "sendMessage",
  "chat_id": "<message.chat.id>",
  "text": "Your reply"
}
```

A bot token is a password. Store it only on your server, never in a public repository or an Android client. Rotate it immediately if it is exposed. Token rotation invalidates the previous token.

## Current behavior

- User messages sent in WASL bot chats are queued for `getUpdates`.
- Bot replies sent with `sendMessage` appear in that user's WASL chat.
- A created bot needs a developer-controlled service that polls `getUpdates` and sends replies with `sendMessage`; creating a bot does not automatically create that service.
- The built-in WASLBOT account is verified. User-created bots are unverified until WASL administrators approve them.

Bot profiles also display their saved public link and avatar in WASL chat and username search.
