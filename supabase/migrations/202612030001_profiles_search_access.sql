-- Allow signed-in WASL members to discover public profiles by username.
-- Profile fields exposed to clients are limited by the select list in the app.
alter table public.profiles add column if not exists avatar_url text;

grant usage on schema public to authenticated;
grant select on table public.profiles to authenticated;

alter table public.profiles enable row level security;

drop policy if exists "Users can view their own profile" on public.profiles;
drop policy if exists "Authenticated users can search profiles" on public.profiles;
create policy "Authenticated users can search profiles"
  on public.profiles
  for select
  to authenticated
  using (true);

-- Keep profile updates restricted to the profile owner.
drop policy if exists "Users can update their own profile" on public.profiles;
create policy "Users can update their own profile"
  on public.profiles
  for update
  to authenticated
  using ((select auth.uid()) = id)
  with check ((select auth.uid()) = id);
