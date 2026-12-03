-- Ensure the conversation creator can add the peer even before both membership rows exist.
create or replace function private.is_conversation_creator(p_conversation_id uuid)
returns boolean
language sql stable security definer
set search_path = ''
as $$
  select auth.uid() is not null and exists (
    select 1 from public.conversations c
    where c.id = p_conversation_id and c.created_by = auth.uid()
  );
$$;
revoke all on function private.is_conversation_creator(uuid) from public, anon;
grant execute on function private.is_conversation_creator(uuid) to authenticated;

drop policy if exists "creator adds conversation members" on public.conversation_members;
create policy "creator adds conversation members" on public.conversation_members
for insert to authenticated with check (
  user_id = (select auth.uid())
  or private.is_conversation_creator(conversation_id)
);
