create table if not exists public.post_likes (
  post_id uuid not null references public.posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key(post_id,user_id)
);
create table if not exists public.post_comments (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  content text not null check (char_length(content) between 1 and 5000),
  created_at timestamptz not null default now()
);
create table if not exists public.post_reports (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.posts(id) on delete cascade,
  reporter_id uuid not null references auth.users(id) on delete cascade,
  reason text not null default 'other',
  details text not null default '',
  created_at timestamptz not null default now(),
  unique(post_id,reporter_id)
);
alter table public.post_likes enable row level security;
alter table public.post_comments enable row level security;
alter table public.post_reports enable row level security;
grant select,insert,delete on public.post_likes to authenticated;
grant select,insert,delete on public.post_comments to authenticated;
grant insert,select on public.post_reports to authenticated;
drop policy if exists post_likes_read on public.post_likes;
create policy post_likes_read on public.post_likes for select to authenticated using (true);
drop policy if exists post_likes_insert_own on public.post_likes;
create policy post_likes_insert_own on public.post_likes for insert to authenticated with check (user_id=(select auth.uid()));
drop policy if exists post_likes_delete_own on public.post_likes;
create policy post_likes_delete_own on public.post_likes for delete to authenticated using (user_id=(select auth.uid()));
drop policy if exists post_comments_read on public.post_comments;
create policy post_comments_read on public.post_comments for select to authenticated using (exists(select 1 from public.posts p where p.id=post_id));
drop policy if exists post_comments_insert_own on public.post_comments;
create policy post_comments_insert_own on public.post_comments for insert to authenticated with check (user_id=(select auth.uid()) and exists(select 1 from public.posts p where p.id=post_id));
drop policy if exists post_reports_insert_own on public.post_reports;
create policy post_reports_insert_own on public.post_reports for insert to authenticated with check (reporter_id=(select auth.uid()));
drop policy if exists post_reports_read_own on public.post_reports;
create policy post_reports_read_own on public.post_reports for select to authenticated using (reporter_id=(select auth.uid()));
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values ('post-media','post-media',true,104857600,array['image/jpeg','image/png','image/webp','video/mp4','video/quicktime','video/webm'])
on conflict (id) do update set public=true, file_size_limit=104857600, allowed_mime_types=excluded.allowed_mime_types;
drop policy if exists post_media_upload_own on storage.objects;
create policy post_media_upload_own on storage.objects for insert to authenticated
with check (bucket_id='post-media' and (storage.foldername(name))[1]=(select auth.uid())::text);
drop policy if exists post_media_read_public on storage.objects;
create policy post_media_read_public on storage.objects for select to public using (bucket_id='post-media');
