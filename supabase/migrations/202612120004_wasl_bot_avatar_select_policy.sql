-- Upsert requires the authenticated owner to read their own avatar object metadata.
drop policy if exists wasl_bot_avatar_select_own on storage.objects;
create policy wasl_bot_avatar_select_own on storage.objects
  for select to authenticated
  using (bucket_id = 'wasl-bot-avatars' and (storage.foldername(name))[1] = auth.uid()::text);
