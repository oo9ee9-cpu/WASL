-- Public read-only avatar bucket; uploads and changes are restricted to the authenticated owner folder.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('wasl-bot-avatars', 'wasl-bot-avatars', true, 5242880, array['image/jpeg','image/png','image/webp'])
on conflict (id) do update set public = true, file_size_limit = 5242880,
  allowed_mime_types = array['image/jpeg','image/png','image/webp'];

drop policy if exists wasl_bot_avatar_insert_own on storage.objects;
create policy wasl_bot_avatar_insert_own on storage.objects
  for insert to authenticated
  with check (bucket_id = 'wasl-bot-avatars' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists wasl_bot_avatar_update_own on storage.objects;
create policy wasl_bot_avatar_update_own on storage.objects
  for update to authenticated
  using (bucket_id = 'wasl-bot-avatars' and (storage.foldername(name))[1] = auth.uid()::text)
  with check (bucket_id = 'wasl-bot-avatars' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists wasl_bot_avatar_delete_own on storage.objects;
create policy wasl_bot_avatar_delete_own on storage.objects
  for delete to authenticated
  using (bucket_id = 'wasl-bot-avatars' and (storage.foldername(name))[1] = auth.uid()::text);
