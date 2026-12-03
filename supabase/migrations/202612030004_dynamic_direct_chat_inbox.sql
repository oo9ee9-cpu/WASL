-- Dynamic inbox rows for the signed-in user. Only direct conversations the caller belongs to are returned.
create or replace function public.get_my_direct_conversations()
returns table (
  conversation_id uuid,
  other_user_id uuid,
  username text,
  full_name text,
  avatar_url text,
  last_message text,
  last_message_at timestamptz
)
language sql
stable
security definer
set search_path = ''
as $$
  select
    c.id,
    p.id,
    p.username,
    p.full_name,
    p.avatar_url,
    coalesce(m.body, case when m.message_type = 'image' then '📷 صورة'
                          when m.message_type = 'video' then '🎬 فيديو'
                          when m.message_type = 'audio' then '🎤 رسالة صوتية'
                          when m.message_type = 'file' then '📎 ملف'
                          else '' end, ''),
    coalesce(m.created_at, c.updated_at)
  from public.conversations c
  join public.conversation_members mine
    on mine.conversation_id = c.id and mine.user_id = auth.uid()
  join public.profiles p
    on p.id = case when c.direct_user_a = auth.uid() then c.direct_user_b else c.direct_user_a end
  left join lateral (
    select cm.body, cm.message_type, cm.created_at
    from public.chat_messages cm
    where cm.conversation_id = c.id and cm.deleted_at is null
    order by cm.created_at desc
    limit 1
  ) m on true
  where auth.uid() is not null and c.kind = 'direct'
  order by coalesce(m.created_at, c.updated_at) desc;
$$;
revoke all on function public.get_my_direct_conversations() from public, anon;
grant execute on function public.get_my_direct_conversations() to authenticated;
