-- WASL BotFather-style bot management and private bot chats.
alter table public.wasl_bot_registry
  add column if not exists avatar_url text,
  add column if not exists public_link text,
  add column if not exists token_hash text,
  add column if not exists token_last4 text,
  add column if not exists token_rotated_at timestamptz,
  add column if not exists is_verified boolean not null default false,
  add column if not exists updated_at timestamptz not null default now();

create unique index if not exists wasl_bot_registry_username_lower_uidx
  on public.wasl_bot_registry (lower(username)) where username is not null;
create unique index if not exists wasl_bot_registry_token_hash_uidx
  on public.wasl_bot_registry (token_hash) where token_hash is not null;
create index if not exists wasl_bot_registry_enabled_username_idx
  on public.wasl_bot_registry (enabled, username);

alter table public.wasl_bot_registry
  drop constraint if exists wasl_bot_registry_username_format;
alter table public.wasl_bot_registry
  add constraint wasl_bot_registry_username_format
  check (username is null or username ~ '^[a-z0-9_]{3,29}bot$') not valid;
alter table public.wasl_bot_registry
  validate constraint wasl_bot_registry_username_format;

create table if not exists public.wasl_bot_messages (
  id uuid primary key default gen_random_uuid(),
  bot_id uuid not null references public.wasl_bot_registry(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  sender_type text not null check (sender_type in ('user','bot')),
  body text not null check (char_length(trim(body)) between 1 and 10000),
  delivered_at timestamptz,
  created_at timestamptz not null default now()
);
create index if not exists wasl_bot_messages_chat_idx
  on public.wasl_bot_messages (bot_id, user_id, created_at desc);
create index if not exists wasl_bot_messages_updates_idx
  on public.wasl_bot_messages (bot_id, created_at)
  where sender_type = 'user' and delivered_at is null;

alter table public.wasl_bot_registry enable row level security;
alter table public.wasl_bot_messages enable row level security;
drop policy if exists wasl_bots_owner on public.wasl_bot_registry;
drop policy if exists wasl_bot_registry_edge_only on public.wasl_bot_registry;
create policy wasl_bot_registry_edge_only on public.wasl_bot_registry
  for all to authenticated using (false) with check (false);
drop policy if exists wasl_bot_messages_edge_only on public.wasl_bot_messages;
create policy wasl_bot_messages_edge_only on public.wasl_bot_messages
  for all to authenticated using (false) with check (false);

revoke all on public.wasl_bot_registry from anon, authenticated;
revoke all on public.wasl_bot_messages from anon, authenticated;
grant all on public.wasl_bot_registry to service_role;
grant all on public.wasl_bot_messages to service_role;

comment on table public.wasl_bot_registry is 'WASL bot identities. Access is mediated by the wasl-bots Edge Function; bot tokens are stored only as SHA-256 hashes.';
comment on table public.wasl_bot_messages is 'Private per-user conversations with WASL bots. All access is mediated by the wasl-bots Edge Function.';
