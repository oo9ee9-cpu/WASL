-- Faster incremental polling for the signed-in user's direct-message inbox.
create index if not exists messages_sender_created_at_idx
  on public.messages(sender_id, created_at desc);
create index if not exists messages_recipient_created_at_idx
  on public.messages(recipient_id, created_at desc);
