-- Real user-to-user follow graph. Counts are maintained transactionally by triggers.
create table if not exists public.user_follows (
  follower_id uuid not null references auth.users(id) on delete cascade,
  following_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  constraint user_follows_pk primary key (follower_id, following_id),
  constraint user_follows_not_self check (follower_id <> following_id)
);
create index if not exists user_follows_following_idx on public.user_follows(following_id, created_at desc);
create index if not exists user_follows_follower_idx on public.user_follows(follower_id, created_at desc);

alter table public.user_follows enable row level security;
drop policy if exists user_follows_read_public on public.user_follows;
create policy user_follows_read_public on public.user_follows
  for select to anon, authenticated using (true);
drop policy if exists user_follows_insert_self on public.user_follows;
create policy user_follows_insert_self on public.user_follows
  for insert to authenticated with check (follower_id = auth.uid() and follower_id <> following_id);
drop policy if exists user_follows_delete_self on public.user_follows;
create policy user_follows_delete_self on public.user_follows
  for delete to authenticated using (follower_id = auth.uid());

create or replace function public.sync_user_follow_counts()
returns trigger language plpgsql security definer set search_path = public
as $$
begin
  if tg_op = 'INSERT' then
    update public.profiles set following_count = coalesce(following_count, 0) + 1 where id = new.follower_id;
    update public.profiles set followers_count = coalesce(followers_count, 0) + 1 where id = new.following_id;
    return new;
  elsif tg_op = 'DELETE' then
    update public.profiles set following_count = greatest(coalesce(following_count, 0) - 1, 0) where id = old.follower_id;
    update public.profiles set followers_count = greatest(coalesce(followers_count, 0) - 1, 0) where id = old.following_id;
    return old;
  end if;
  return null;
end;
$$;
drop trigger if exists user_follows_sync_counts on public.user_follows;
create trigger user_follows_sync_counts
after insert or delete on public.user_follows
for each row execute function public.sync_user_follow_counts();

-- Reconcile any old cached counters against the actual relationship table.
update public.profiles p set
  followers_count = (select count(*)::integer from public.user_follows f where f.following_id = p.id),
  following_count = (select count(*)::integer from public.user_follows f where f.follower_id = p.id);
