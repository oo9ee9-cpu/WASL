-- Cover the owner/user foreign keys for the bot registry and private bot chats.
create index if not exists wasl_bot_registry_owner_idx on public.wasl_bot_registry(owner_id);
create index if not exists wasl_bot_messages_user_idx on public.wasl_bot_messages(user_id);
