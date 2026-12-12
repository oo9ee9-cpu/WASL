-- Dedicated message thread for WASL support tickets.
create sequence if not exists public.support_ticket_number_seq start with 6373652;
alter table public.support_tickets
  add column if not exists ticket_number bigint;
alter table public.support_tickets
  alter column ticket_number set default nextval('public.support_ticket_number_seq');
update public.support_tickets
  set ticket_number = nextval('public.support_ticket_number_seq')
  where ticket_number is null;
alter table public.support_tickets
  alter column ticket_number set not null;
create unique index if not exists support_tickets_ticket_number_uidx
  on public.support_tickets(ticket_number);

create table if not exists public.support_messages (
  id uuid primary key default gen_random_uuid(),
  ticket_id uuid not null references public.support_tickets(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  sender_role text not null default 'user' check (sender_role in ('user','support')),
  message text not null check (length(trim(message)) > 0),
  created_at timestamptz not null default now()
);
create index if not exists support_messages_ticket_created_idx
  on public.support_messages(ticket_id, created_at);

alter table public.support_messages enable row level security;
drop policy if exists support_messages_read_own on public.support_messages;
drop policy if exists support_messages_insert_own on public.support_messages;
create policy support_messages_read_own on public.support_messages
  for select to authenticated
  using (user_id = auth.uid() and exists (
    select 1 from public.support_tickets t
    where t.id = ticket_id and t.user_id = auth.uid()
  ));
create policy support_messages_insert_own on public.support_messages
  for insert to authenticated
  with check (
    user_id = auth.uid()
    and sender_role = 'user'
    and exists (
      select 1 from public.support_tickets t
      where t.id = ticket_id and t.user_id = auth.uid()
    )
  );
-- Staff replies should be inserted only by a trusted server using the service-role key.
-- Never embed the service-role key in the Android application.
