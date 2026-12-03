-- WASL v1.3: secure direct/group messaging, media metadata, call signaling and security audit.
-- MFA secrets and factors remain in Supabase Auth; this migration never stores TOTP secrets.
create schema if not exists private;
revoke all on schema private from public, anon, authenticated;

create table if not exists public.conversations (
  id uuid primary key default gen_random_uuid(),
  kind text not null default 'direct' check (kind in ('direct','group')),
  title text,
  created_by uuid not null references auth.users(id) on delete cascade,
  direct_user_a uuid references auth.users(id) on delete cascade,
  direct_user_b uuid references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint conversations_direct_pair_check check (
    (kind = 'direct' and direct_user_a is not null and direct_user_b is not null
      and direct_user_a < direct_user_b and title is null)
    or (kind = 'group' and direct_user_a is null and direct_user_b is null)
  )
);
create unique index if not exists conversations_direct_pair_unique
  on public.conversations(direct_user_a, direct_user_b) where kind = 'direct';

create table if not exists public.conversation_members (
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  member_role text not null default 'member' check (member_role in ('owner','admin','member')),
  joined_at timestamptz not null default now(),
  last_read_at timestamptz,
  muted_until timestamptz,
  primary key (conversation_id, user_id)
);
create index if not exists conversation_members_user_idx on public.conversation_members(user_id, joined_at desc);

create or replace function private.is_conversation_member(p_conversation_id uuid)
returns boolean
language sql stable security definer
set search_path = ''
as $$
  select auth.uid() is not null and exists (
    select 1 from public.conversation_members cm
    where cm.conversation_id = p_conversation_id and cm.user_id = auth.uid()
  );
$$;
revoke all on function private.is_conversation_member(uuid) from public, anon;
grant usage on schema private to authenticated;
grant execute on function private.is_conversation_member(uuid) to authenticated;

create or replace function public.get_or_create_direct_conversation(p_other_user uuid)
returns uuid
language plpgsql security definer
set search_path = ''
as $$
declare
  v_me uuid := auth.uid();
  v_a uuid;
  v_b uuid;
  v_conversation uuid;
begin
  if v_me is null then raise exception 'Authentication required'; end if;
  if p_other_user is null or p_other_user = v_me then
    raise exception 'You cannot start a conversation with yourself';
  end if;
  if not exists (select 1 from public.profiles p where p.id = p_other_user) then
    raise exception 'User not found';
  end if;
  v_a := least(v_me, p_other_user);
  v_b := greatest(v_me, p_other_user);
  insert into public.conversations(kind, created_by, direct_user_a, direct_user_b)
  values ('direct', v_me, v_a, v_b)
  on conflict (direct_user_a, direct_user_b) where kind = 'direct' do nothing;
  select id into v_conversation from public.conversations
   where kind = 'direct' and direct_user_a = v_a and direct_user_b = v_b;
  insert into public.conversation_members(conversation_id, user_id, member_role)
  values (v_conversation, v_a, case when v_a = v_me then 'owner' else 'member' end),
         (v_conversation, v_b, case when v_b = v_me then 'owner' else 'member' end)
  on conflict do nothing;
  return v_conversation;
end;
$$;
revoke all on function public.get_or_create_direct_conversation(uuid) from public, anon;
grant execute on function public.get_or_create_direct_conversation(uuid) to authenticated;

create table if not exists public.chat_messages (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  message_type text not null default 'text'
    check (message_type in ('text','image','video','audio','file','location','system')),
  body text,
  reply_to uuid references public.chat_messages(id) on delete set null,
  forwarded_from uuid references public.chat_messages(id) on delete set null,
  edited_at timestamptz,
  deleted_at timestamptz,
  created_at timestamptz not null default now(),
  constraint chat_messages_content_check check (
    (message_type = 'system') or coalesce(length(trim(body)), 0) > 0
    or message_type in ('image','video','audio','file')
  )
);
create index if not exists chat_messages_conversation_created_idx
  on public.chat_messages(conversation_id, created_at desc);
create index if not exists chat_messages_sender_created_idx
  on public.chat_messages(sender_id, created_at desc);

create table if not exists public.message_attachments (
  id uuid primary key default gen_random_uuid(),
  message_id uuid not null references public.chat_messages(id) on delete cascade,
  uploaded_by uuid not null references auth.users(id) on delete cascade,
  bucket_id text not null default 'wasl-media',
  object_path text not null,
  mime_type text not null,
  file_name text not null,
  size_bytes bigint not null check (size_bytes >= 0),
  width integer,
  height integer,
  duration_ms bigint,
  created_at timestamptz not null default now(),
  unique(bucket_id, object_path)
);
create index if not exists message_attachments_message_idx on public.message_attachments(message_id);

create table if not exists public.message_receipts (
  message_id uuid not null references public.chat_messages(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  delivered_at timestamptz,
  read_at timestamptz,
  primary key(message_id, user_id)
);
create table if not exists public.message_reactions (
  message_id uuid not null references public.chat_messages(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  reaction text not null check (length(reaction) between 1 and 32),
  created_at timestamptz not null default now(),
  primary key(message_id, user_id, reaction)
);

create table if not exists public.calls (
  id uuid primary key default gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  caller_id uuid not null references auth.users(id) on delete cascade,
  callee_id uuid not null references auth.users(id) on delete cascade,
  call_type text not null check (call_type in ('audio','video')),
  status text not null default 'ringing'
    check (status in ('ringing','accepted','rejected','missed','ended','failed')),
  started_at timestamptz not null default now(),
  answered_at timestamptz,
  ended_at timestamptz,
  constraint calls_no_self check (caller_id <> callee_id)
);
create index if not exists calls_participants_started_idx
  on public.calls(caller_id, callee_id, started_at desc);

create table if not exists public.call_participants (
  call_id uuid not null references public.calls(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  joined_at timestamptz,
  left_at timestamptz,
  primary key(call_id, user_id)
);
create table if not exists public.call_signals (
  id bigint generated always as identity primary key,
  call_id uuid not null references public.calls(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  signal_type text not null check (signal_type in ('offer','answer','ice_candidate','hangup','busy')),
  payload jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);
create index if not exists call_signals_call_created_idx on public.call_signals(call_id, created_at);

create table if not exists public.user_devices (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  device_name text not null,
  platform text not null default 'android',
  push_token text,
  last_seen_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  unique(user_id, push_token)
);
create index if not exists user_devices_user_idx on public.user_devices(user_id);

create table if not exists public.security_events (
  id bigint generated always as identity primary key,
  user_id uuid not null references auth.users(id) on delete cascade,
  event_type text not null check (event_type in ('mfa_enrolled','mfa_removed','login_verified','password_changed','session_revoked','new_device')),
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);
create index if not exists security_events_user_created_idx on public.security_events(user_id, created_at desc);

-- RLS: every exposed application table is private to its participants/owner.
alter table public.conversations enable row level security;
alter table public.conversation_members enable row level security;
alter table public.chat_messages enable row level security;
alter table public.message_attachments enable row level security;
alter table public.message_receipts enable row level security;
alter table public.message_reactions enable row level security;
alter table public.calls enable row level security;
alter table public.call_participants enable row level security;
alter table public.call_signals enable row level security;
alter table public.user_devices enable row level security;
alter table public.security_events enable row level security;

grant usage on schema public to authenticated;
grant select, insert, update, delete on public.conversations, public.conversation_members,
  public.chat_messages, public.message_attachments, public.message_receipts,
  public.message_reactions, public.calls, public.call_participants,
  public.call_signals, public.user_devices, public.security_events to authenticated;
grant usage, select on all sequences in schema public to authenticated;

drop policy if exists "conversation members can read conversations" on public.conversations;
create policy "conversation members can read conversations" on public.conversations
for select to authenticated using (private.is_conversation_member(id));
drop policy if exists "users create conversations" on public.conversations;
create policy "users create conversations" on public.conversations
for insert to authenticated with check (created_by = (select auth.uid()));
drop policy if exists "conversation members can read membership" on public.conversation_members;
create policy "conversation members can read membership" on public.conversation_members
for select to authenticated using (private.is_conversation_member(conversation_id));
drop policy if exists "creator adds conversation members" on public.conversation_members;
create policy "creator adds conversation members" on public.conversation_members
for insert to authenticated with check (
  exists(select 1 from public.conversations c where c.id = conversation_id and c.created_by = (select auth.uid()))
  or user_id = (select auth.uid())
);
drop policy if exists "members update own membership" on public.conversation_members;
create policy "members update own membership" on public.conversation_members
for update to authenticated using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid()));

drop policy if exists "members read chat messages" on public.chat_messages;
create policy "members read chat messages" on public.chat_messages
for select to authenticated using (private.is_conversation_member(conversation_id));
drop policy if exists "members send as themselves" on public.chat_messages;
create policy "members send as themselves" on public.chat_messages
for insert to authenticated with check (
  sender_id = (select auth.uid()) and private.is_conversation_member(conversation_id)
);
drop policy if exists "sender edits own messages" on public.chat_messages;
create policy "sender edits own messages" on public.chat_messages
for update to authenticated using (sender_id = (select auth.uid()))
with check (sender_id = (select auth.uid()) and private.is_conversation_member(conversation_id));
drop policy if exists "sender deletes own messages" on public.chat_messages;
create policy "sender deletes own messages" on public.chat_messages
for delete to authenticated using (sender_id = (select auth.uid()));

drop policy if exists "members read attachments" on public.message_attachments;
create policy "members read attachments" on public.message_attachments
for select to authenticated using (
  exists(select 1 from public.chat_messages m where m.id = message_id and private.is_conversation_member(m.conversation_id))
);
drop policy if exists "sender adds attachments" on public.message_attachments;
create policy "sender adds attachments" on public.message_attachments
for insert to authenticated with check (
  uploaded_by = (select auth.uid()) and
  exists(select 1 from public.chat_messages m where m.id = message_id and m.sender_id = (select auth.uid()))
);
drop policy if exists "sender removes attachments" on public.message_attachments;
create policy "sender removes attachments" on public.message_attachments
for delete to authenticated using (uploaded_by = (select auth.uid()));

drop policy if exists "members read receipts" on public.message_receipts;
create policy "members read receipts" on public.message_receipts
for select to authenticated using (
  user_id = (select auth.uid()) or exists(
    select 1 from public.chat_messages m where m.id = message_id and m.sender_id = (select auth.uid())
  )
);
drop policy if exists "users update own receipts" on public.message_receipts;
create policy "users update own receipts" on public.message_receipts
for insert to authenticated with check (user_id = (select auth.uid()));
drop policy if exists "users change own receipts" on public.message_receipts;
create policy "users change own receipts" on public.message_receipts
for update to authenticated using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid()));

drop policy if exists "members read reactions" on public.message_reactions;
create policy "members read reactions" on public.message_reactions
for select to authenticated using (
  exists(select 1 from public.chat_messages m where m.id = message_id and private.is_conversation_member(m.conversation_id))
);
drop policy if exists "users react as themselves" on public.message_reactions;
create policy "users react as themselves" on public.message_reactions
for all to authenticated using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid()));

drop policy if exists "call parties read calls" on public.calls;
create policy "call parties read calls" on public.calls
for select to authenticated using (caller_id = (select auth.uid()) or callee_id = (select auth.uid()));
drop policy if exists "members start calls" on public.calls;
create policy "members start calls" on public.calls
for insert to authenticated with check (
  caller_id = (select auth.uid()) and caller_id <> callee_id and private.is_conversation_member(conversation_id)
);
drop policy if exists "call parties update calls" on public.calls;
create policy "call parties update calls" on public.calls
for update to authenticated using (caller_id = (select auth.uid()) or callee_id = (select auth.uid()))
with check (caller_id = (select auth.uid()) or callee_id = (select auth.uid()));

drop policy if exists "call parties read participants" on public.call_participants;
create policy "call parties read participants" on public.call_participants
for select to authenticated using (exists(select 1 from public.calls c where c.id = call_id and (c.caller_id = (select auth.uid()) or c.callee_id = (select auth.uid()))));
drop policy if exists "call parties manage participants" on public.call_participants;
create policy "call parties manage participants" on public.call_participants
for all to authenticated using (exists(select 1 from public.calls c where c.id = call_id and (c.caller_id = (select auth.uid()) or c.callee_id = (select auth.uid()))))
with check (exists(select 1 from public.calls c where c.id = call_id and (c.caller_id = (select auth.uid()) or c.callee_id = (select auth.uid()))));

drop policy if exists "call parties read signaling" on public.call_signals;
create policy "call parties read signaling" on public.call_signals
for select to authenticated using (exists(select 1 from public.calls c where c.id = call_id and (c.caller_id = (select auth.uid()) or c.callee_id = (select auth.uid()))));
drop policy if exists "call parties send signaling" on public.call_signals;
create policy "call parties send signaling" on public.call_signals
for insert to authenticated with check (
  sender_id = (select auth.uid()) and
  exists(select 1 from public.calls c where c.id = call_id and (c.caller_id = (select auth.uid()) or c.callee_id = (select auth.uid())))
);

drop policy if exists "users manage own devices" on public.user_devices;
create policy "users manage own devices" on public.user_devices
for all to authenticated using (user_id = (select auth.uid()))
with check (user_id = (select auth.uid()));
drop policy if exists "users read own security events" on public.security_events;
create policy "users read own security events" on public.security_events
for select to authenticated using (user_id = (select auth.uid()));
drop policy if exists "users add own security events" on public.security_events;
create policy "users add own security events" on public.security_events
for insert to authenticated with check (user_id = (select auth.uid()));

-- Private media bucket. Files use {uploader_uuid}/{conversation_uuid}/{filename}.
insert into storage.buckets(id, name, public, file_size_limit, allowed_mime_types)
values ('wasl-media', 'wasl-media', false, 52428800,
  array['image/jpeg','image/png','image/webp','image/gif','video/mp4','video/webm','audio/mpeg','audio/mp4','audio/aac','application/pdf'])
on conflict (id) do update set public = false, file_size_limit = excluded.file_size_limit,
  allowed_mime_types = excluded.allowed_mime_types;

drop policy if exists "WASL media upload own path" on storage.objects;
create policy "WASL media upload own path" on storage.objects
for insert to authenticated with check (
  bucket_id = 'wasl-media' and (storage.foldername(name))[1] = (select auth.uid()::text)
);
drop policy if exists "WASL media read conversation members" on storage.objects;
create policy "WASL media read conversation members" on storage.objects
for select to authenticated using (
  bucket_id = 'wasl-media' and private.is_conversation_member(((storage.foldername(name))[2])::uuid)
);
drop policy if exists "WASL media delete own path" on storage.objects;
create policy "WASL media delete own path" on storage.objects
for delete to authenticated using (
  bucket_id = 'wasl-media' and (storage.foldername(name))[1] = (select auth.uid()::text)
);

-- Realtime delivery for new messages and call signaling.
do $$
begin
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'chat_messages'
  ) then
    alter publication supabase_realtime add table public.chat_messages;
  end if;
  if not exists (
    select 1 from pg_publication_tables
    where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'call_signals'
  ) then
    alter publication supabase_realtime add table public.call_signals;
  end if;
end $$;
