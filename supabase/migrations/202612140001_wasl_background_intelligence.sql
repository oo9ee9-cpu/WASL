-- WASL Background Intelligence Batch 1
-- Search indexes and a bounded public channel/group discovery RPC.
create extension if not exists pg_trgm;

create index if not exists profiles_username_trgm_idx
  on public.profiles using gin (lower(username) gin_trgm_ops);
create index if not exists profiles_full_name_trgm_idx
  on public.profiles using gin (lower(full_name) gin_trgm_ops);
create index if not exists wasl_channels_public_username_trgm_idx
  on public.wasl_channels using gin (lower(coalesce(username,'')) gin_trgm_ops)
  where is_public = true;
create index if not exists wasl_channels_public_title_trgm_idx
  on public.wasl_channels using gin (lower(title) gin_trgm_ops)
  where is_public = true;
create index if not exists wasl_communities_public_name_trgm_idx
  on public.wasl_communities using gin (lower(name) gin_trgm_ops)
  where is_public = true;

create or replace function public.wasl_search_public_entities(
  p_query text,
  p_kind text default 'all',
  p_limit integer default 30
)
returns table (
  id uuid,
  owner_id uuid,
  title text,
  username text,
  description text,
  avatar_url text,
  entity_kind text,
  score real
)
language sql
stable
security definer
set search_path = public, extensions
as $$
  with q as (
    select lower(trim(regexp_replace(coalesce(p_query,''), '^@', ''))) as term
  ),
  channel_hits as (
    select c.id, c.owner_id, c.title, coalesce(c.username,'') as username,
           c.description, c.avatar_url, 'channel'::text as entity_kind,
           greatest(similarity(lower(c.title), q.term),
                    similarity(lower(coalesce(c.username,'')), q.term)) as score
    from public.wasl_channels c cross join q
    where c.is_public = true and length(q.term) >= 2
      and (lower(c.title) % q.term or lower(coalesce(c.username,'')) % q.term
           or lower(c.title) like '%' || q.term || '%'
           or lower(coalesce(c.username,'')) like '%' || q.term || '%')
      and p_kind in ('all','channel')
  ),
  group_hits as (
    select g.id, g.owner_id, g.name as title, coalesce(g.username,'') as username,
           g.description, g.avatar_url, 'group'::text as entity_kind,
           greatest(similarity(lower(g.name), q.term),
                    similarity(lower(coalesce(g.username,'')), q.term)) as score
    from public.wasl_communities g cross join q
    where g.is_public = true and length(q.term) >= 2
      and (lower(g.name) % q.term or lower(coalesce(g.username,'')) % q.term
           or lower(g.name) like '%' || q.term || '%'
           or lower(coalesce(g.username,'')) like '%' || q.term || '%')
      and p_kind in ('all','group')
  )
  select * from (
    select * from channel_hits
    union all
    select * from group_hits
  ) hits
  order by score desc, title asc
  limit least(greatest(coalesce(p_limit,30),1),50);
$$;

revoke all on function public.wasl_search_public_entities(text,text,integer) from public;
grant execute on function public.wasl_search_public_entities(text,text,integer) to authenticated;
