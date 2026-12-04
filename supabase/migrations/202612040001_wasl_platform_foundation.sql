-- WASL Platform Foundation — Batch 1
-- Core cloud data model for channels, communities, topics, polls, stories,
-- saved content, scheduling, moderation, bot registrations, settings and analytics.
-- Existing authentication and direct-message tables are intentionally preserved.

create extension if not exists pgcrypto;

create table if not exists public.wasl_channels (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 120),
  username text unique,
  description text not null default '',
  avatar_url text,
  is_public boolean not null default true,
  linked_group_id uuid,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table if not exists public.wasl_channel_members (
  channel_id uuid not null references public.wasl_channels(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null default 'subscriber' check (role in ('owner','admin','editor','moderator','subscriber')),
  joined_at timestamptz not null default now(),
  notifications_enabled boolean not null default true,
  primary key(channel_id,user_id)
);

create table if not exists public.wasl_channel_posts (
  id uuid primary key default gen_random_uuid(),
  channel_id uuid not null references public.wasl_channels(id) on delete cascade,
  author_id uuid references auth.users(id) on delete set null,
  content text not null default '',
  media jsonb not null default '[]'::jsonb,
  is_silent boolean not null default false,
  scheduled_for timestamptz,
  published_at timestamptz,
  edited_at timestamptz,
  views_count bigint not null default 0,
  forwards_count bigint not null default 0,
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_channel_comments (
  id uuid primary key default gen_random_uuid(),
  post_id uuid not null references public.wasl_channel_posts(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  parent_id uuid references public.wasl_channel_comments(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 10000),
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_communities (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  name text not null check (char_length(name) between 1 and 120),
  description text not null default '',
  avatar_url text,
  is_public boolean not null default true,
  slow_mode_seconds integer not null default 0 check (slow_mode_seconds >= 0),
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_community_members (
  community_id uuid not null references public.wasl_communities(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null default 'member' check (role in ('owner','admin','moderator','member','restricted','banned')),
  joined_at timestamptz not null default now(),
  primary key(community_id,user_id)
);

create table if not exists public.wasl_topics (
  id uuid primary key default gen_random_uuid(),
  community_id uuid not null references public.wasl_communities(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 120),
  description text not null default '',
  created_by uuid references auth.users(id) on delete set null,
  is_closed boolean not null default false,
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_topic_messages (
  id uuid primary key default gen_random_uuid(),
  topic_id uuid not null references public.wasl_topics(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 20000),
  media jsonb not null default '[]'::jsonb,
  reply_to uuid references public.wasl_topic_messages(id) on delete set null,
  edited_at timestamptz,
  deleted_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_polls (
  id uuid primary key default gen_random_uuid(),
  creator_id uuid not null references auth.users(id) on delete cascade,
  channel_post_id uuid references public.wasl_channel_posts(id) on delete cascade,
  topic_id uuid references public.wasl_topics(id) on delete cascade,
  question text not null check (char_length(question) between 1 and 1000),
  is_anonymous boolean not null default false,
  allows_multiple boolean not null default false,
  correct_option_id uuid,
  closes_at timestamptz,
  created_at timestamptz not null default now(),
  check (num_nonnulls(channel_post_id,topic_id) <= 1)
);

create table if not exists public.wasl_poll_options (
  id uuid primary key default gen_random_uuid(),
  poll_id uuid not null references public.wasl_polls(id) on delete cascade,
  label text not null check (char_length(label) between 1 and 500),
  position integer not null default 0
);

alter table public.wasl_polls drop constraint if exists wasl_polls_correct_option_id_fkey;
alter table public.wasl_polls add constraint wasl_polls_correct_option_id_fkey
  foreign key(correct_option_id) references public.wasl_poll_options(id) on delete set null;

create table if not exists public.wasl_poll_votes (
  poll_id uuid not null references public.wasl_polls(id) on delete cascade,
  option_id uuid not null references public.wasl_poll_options(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key(poll_id,option_id,user_id)
);

create table if not exists public.wasl_stories (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  media_url text not null,
  caption text not null default '',
  audience text not null default 'contacts' check (audience in ('everyone','contacts','close_friends','custom')),
  expires_at timestamptz not null default (now() + interval '24 hours'),
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_story_views (
  story_id uuid not null references public.wasl_stories(id) on delete cascade,
  viewer_id uuid not null references auth.users(id) on delete cascade,
  viewed_at timestamptz not null default now(),
  primary key(story_id,viewer_id)
);

create table if not exists public.wasl_saved_items (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  item_type text not null check (item_type in ('text','link','image','video','file','audio')),
  body text not null default '',
  storage_path text,
  metadata jsonb not null default '{}'::jsonb,
  folder_name text not null default 'عام',
  reminder_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_scheduled_messages (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  recipient_id uuid references auth.users(id) on delete cascade,
  channel_id uuid references public.wasl_channels(id) on delete cascade,
  topic_id uuid references public.wasl_topics(id) on delete cascade,
  body text not null,
  media jsonb not null default '[]'::jsonb,
  send_silently boolean not null default false,
  scheduled_for timestamptz not null,
  status text not null default 'pending' check (status in ('pending','processing','sent','failed','cancelled')),
  created_at timestamptz not null default now(),
  check (num_nonnulls(recipient_id,channel_id,topic_id) = 1)
);

create table if not exists public.wasl_message_reactions (
  id uuid primary key default gen_random_uuid(),
  message_id uuid not null,
  user_id uuid not null references auth.users(id) on delete cascade,
  reaction text not null check (char_length(reaction) between 1 and 32),
  created_at timestamptz not null default now(),
  unique(message_id,user_id,reaction)
);

create table if not exists public.wasl_message_revisions (
  id uuid primary key default gen_random_uuid(),
  message_id uuid not null,
  editor_id uuid not null references auth.users(id) on delete cascade,
  previous_content text not null,
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_moderation_actions (
  id uuid primary key default gen_random_uuid(),
  community_id uuid references public.wasl_communities(id) on delete cascade,
  channel_id uuid references public.wasl_channels(id) on delete cascade,
  moderator_id uuid not null references auth.users(id) on delete cascade,
  target_user_id uuid not null references auth.users(id) on delete cascade,
  action text not null check (action in ('warn','mute','unmute','restrict','ban','unban','delete_content')),
  reason text not null default '',
  expires_at timestamptz,
  created_at timestamptz not null default now(),
  check (num_nonnulls(community_id,channel_id) = 1)
);

create table if not exists public.wasl_bot_registry (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id) on delete cascade,
  name text not null check (char_length(name) between 1 and 100),
  username text unique,
  description text not null default '',
  webhook_url text,
  enabled boolean not null default false,
  permissions jsonb not null default '[]'::jsonb,
  created_at timestamptz not null default now()
);

create table if not exists public.wasl_user_settings (
  user_id uuid primary key references auth.users(id) on delete cascade,
  privacy jsonb not null default '{}'::jsonb,
  notifications jsonb not null default '{}'::jsonb,
  appearance jsonb not null default '{}'::jsonb,
  data_saver jsonb not null default '{}'::jsonb,
  security jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);

create table if not exists public.wasl_device_sessions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  device_name text not null default '',
  platform text not null default '',
  last_seen_at timestamptz not null default now(),
  created_at timestamptz not null default now(),
  revoked_at timestamptz
);

create table if not exists public.wasl_analytics_events (
  id bigint generated always as identity primary key,
  actor_id uuid references auth.users(id) on delete set null,
  event_type text not null,
  entity_type text not null,
  entity_id uuid,
  metadata jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now()
);

create index if not exists wasl_channel_posts_channel_created_idx on public.wasl_channel_posts(channel_id,created_at desc);
create index if not exists wasl_channel_posts_schedule_idx on public.wasl_channel_posts(scheduled_for) where published_at is null;
create index if not exists wasl_community_members_user_idx on public.wasl_community_members(user_id);
create index if not exists wasl_topic_messages_topic_created_idx on public.wasl_topic_messages(topic_id,created_at desc);
create index if not exists wasl_scheduled_pending_idx on public.wasl_scheduled_messages(scheduled_for) where status='pending';
create index if not exists wasl_stories_expiry_idx on public.wasl_stories(expires_at);
create index if not exists wasl_saved_items_user_created_idx on public.wasl_saved_items(user_id,created_at desc);
create index if not exists wasl_analytics_entity_idx on public.wasl_analytics_events(entity_type,entity_id,created_at desc);
create index if not exists wasl_device_sessions_user_idx on public.wasl_device_sessions(user_id,last_seen_at desc);

-- Row-level security: private user data is owner-only; community content is
-- visible to members (or everyone when the parent entity is public).
do $$
declare t text;
begin
  foreach t in array array[
    'wasl_channels','wasl_channel_members','wasl_channel_posts','wasl_channel_comments',
    'wasl_communities','wasl_community_members','wasl_topics','wasl_topic_messages',
    'wasl_polls','wasl_poll_options','wasl_poll_votes','wasl_stories','wasl_story_views',
    'wasl_saved_items','wasl_scheduled_messages','wasl_message_reactions',
    'wasl_message_revisions','wasl_moderation_actions','wasl_bot_registry',
    'wasl_user_settings','wasl_device_sessions','wasl_analytics_events'
  ] loop
    execute format('alter table public.%I enable row level security',t);
  end loop;
end $$;


-- Internal membership helpers live outside the exposed public API schema.
create schema if not exists wasl_private;
revoke all on schema wasl_private from public, anon, authenticated;
grant usage on schema wasl_private to authenticated;

create or replace function wasl_private.is_channel_member(p_channel uuid)
returns boolean language sql stable security definer set search_path = ''
as $$ select auth.uid() is not null and exists(
  select 1 from public.wasl_channel_members
  where channel_id=p_channel and user_id=(select auth.uid())
) $$;

create or replace function wasl_private.is_community_member(p_community uuid)
returns boolean language sql stable security definer set search_path = ''
as $$ select auth.uid() is not null and exists(
  select 1 from public.wasl_community_members
  where community_id=p_community and user_id=(select auth.uid())
) $$;

create or replace function wasl_private.is_community_moderator(p_community uuid)
returns boolean language sql stable security definer set search_path = ''
as $$ select auth.uid() is not null and exists(
  select 1 from public.wasl_community_members
  where community_id=p_community and user_id=(select auth.uid())
    and role in ('owner','admin','moderator')
) $$;

create or replace function wasl_private.is_channel_publisher(p_channel uuid)
returns boolean language sql stable security definer set search_path = ''
as $$ select auth.uid() is not null and (
  exists(select 1 from public.wasl_channels c where c.id=p_channel and c.owner_id=(select auth.uid()))
  or exists(select 1 from public.wasl_channel_members
    where channel_id=p_channel and user_id=(select auth.uid()) and role in ('owner','admin','editor'))
) $$;

revoke all on function wasl_private.is_channel_member(uuid) from public, anon;
revoke all on function wasl_private.is_community_member(uuid) from public, anon;
revoke all on function wasl_private.is_community_moderator(uuid) from public, anon;
revoke all on function wasl_private.is_channel_publisher(uuid) from public, anon;
grant execute on function wasl_private.is_channel_member(uuid) to authenticated;
grant execute on function wasl_private.is_community_member(uuid) to authenticated;
grant execute on function wasl_private.is_community_moderator(uuid) to authenticated;
grant execute on function wasl_private.is_channel_publisher(uuid) to authenticated;

drop policy if exists wasl_channels_read on public.wasl_channels;
create policy wasl_channels_read on public.wasl_channels for select to authenticated
using (is_public or owner_id=auth.uid() or wasl_private.is_channel_member(id));
drop policy if exists wasl_channels_owner_insert on public.wasl_channels;
create policy wasl_channels_owner_insert on public.wasl_channels for insert to authenticated with check(owner_id=auth.uid());
drop policy if exists wasl_channels_owner_update on public.wasl_channels;
create policy wasl_channels_owner_update on public.wasl_channels for update to authenticated using(owner_id=auth.uid()) with check(owner_id=auth.uid());
drop policy if exists wasl_channels_owner_delete on public.wasl_channels;
create policy wasl_channels_owner_delete on public.wasl_channels for delete to authenticated using(owner_id=auth.uid());

drop policy if exists wasl_channel_members_read on public.wasl_channel_members;
create policy wasl_channel_members_read on public.wasl_channel_members for select to authenticated
using(user_id=auth.uid() or exists(select 1 from public.wasl_channels c where c.id=channel_id and (c.is_public or c.owner_id=auth.uid())));
drop policy if exists wasl_channel_members_join on public.wasl_channel_members;
create policy wasl_channel_members_join on public.wasl_channel_members for insert to authenticated with check(user_id=auth.uid());
drop policy if exists wasl_channel_members_leave on public.wasl_channel_members;
create policy wasl_channel_members_leave on public.wasl_channel_members for delete to authenticated using(user_id=auth.uid());

drop policy if exists wasl_channel_posts_read on public.wasl_channel_posts;
create policy wasl_channel_posts_read on public.wasl_channel_posts for select to authenticated
using(exists(select 1 from public.wasl_channels c where c.id=channel_id and (c.is_public or c.owner_id=auth.uid() or wasl_private.is_channel_member(c.id))));
drop policy if exists wasl_channel_posts_author_insert on public.wasl_channel_posts;
create policy wasl_channel_posts_author_insert on public.wasl_channel_posts for insert to authenticated
with check(author_id=auth.uid() and wasl_private.is_channel_publisher(channel_id));
drop policy if exists wasl_channel_posts_author_update on public.wasl_channel_posts;
create policy wasl_channel_posts_author_update on public.wasl_channel_posts for update to authenticated
using(author_id=auth.uid() or exists(select 1 from public.wasl_channels c where c.id=channel_id and c.owner_id=auth.uid()))
with check(author_id=auth.uid() or exists(select 1 from public.wasl_channels c where c.id=channel_id and c.owner_id=auth.uid()));

drop policy if exists wasl_channel_comments_read on public.wasl_channel_comments;
create policy wasl_channel_comments_read on public.wasl_channel_comments for select to authenticated
using(exists(select 1 from public.wasl_channel_posts p join public.wasl_channels c on c.id=p.channel_id
  where p.id=post_id and (c.is_public or c.owner_id=auth.uid() or wasl_private.is_channel_member(c.id))));
drop policy if exists wasl_channel_comments_insert on public.wasl_channel_comments;
create policy wasl_channel_comments_insert on public.wasl_channel_comments for insert to authenticated with check(user_id=auth.uid());
drop policy if exists wasl_channel_comments_delete on public.wasl_channel_comments;
create policy wasl_channel_comments_delete on public.wasl_channel_comments for delete to authenticated using(user_id=auth.uid());

drop policy if exists wasl_communities_read on public.wasl_communities;
create policy wasl_communities_read on public.wasl_communities for select to authenticated
using(is_public or owner_id=auth.uid() or wasl_private.is_community_member(id));
drop policy if exists wasl_communities_insert on public.wasl_communities;
create policy wasl_communities_insert on public.wasl_communities for insert to authenticated with check(owner_id=auth.uid());
drop policy if exists wasl_communities_update on public.wasl_communities;
create policy wasl_communities_update on public.wasl_communities for update to authenticated using(owner_id=auth.uid()) with check(owner_id=auth.uid());
drop policy if exists wasl_communities_delete on public.wasl_communities;
create policy wasl_communities_delete on public.wasl_communities for delete to authenticated using(owner_id=auth.uid());

drop policy if exists wasl_community_members_read on public.wasl_community_members;
create policy wasl_community_members_read on public.wasl_community_members for select to authenticated
using(user_id=auth.uid() or exists(select 1 from public.wasl_communities c where c.id=community_id and (c.is_public or c.owner_id=auth.uid())));
drop policy if exists wasl_community_members_join on public.wasl_community_members;
create policy wasl_community_members_join on public.wasl_community_members for insert to authenticated with check(user_id=auth.uid());
drop policy if exists wasl_community_members_leave on public.wasl_community_members;
create policy wasl_community_members_leave on public.wasl_community_members for delete to authenticated using(user_id=auth.uid());

drop policy if exists wasl_topics_read on public.wasl_topics;
create policy wasl_topics_read on public.wasl_topics for select to authenticated
using(exists(select 1 from public.wasl_communities c where c.id=community_id and (c.is_public or wasl_private.is_community_member(c.id))));
drop policy if exists wasl_topics_insert on public.wasl_topics;
create policy wasl_topics_insert on public.wasl_topics for insert to authenticated
with check(created_by=auth.uid() and wasl_private.is_community_moderator(community_id));
drop policy if exists wasl_topics_update on public.wasl_topics;
create policy wasl_topics_update on public.wasl_topics for update to authenticated
using(exists(select 1 from public.wasl_community_members m where m.community_id=community_id and m.user_id=auth.uid() and m.role in ('owner','admin','moderator')));

drop policy if exists wasl_topic_messages_read on public.wasl_topic_messages;
create policy wasl_topic_messages_read on public.wasl_topic_messages for select to authenticated
using(exists(select 1 from public.wasl_topics t join public.wasl_communities c on c.id=t.community_id where t.id=topic_id and (c.is_public or exists(select 1 from public.wasl_community_members m where m.community_id=c.id and m.user_id=auth.uid()))));
drop policy if exists wasl_topic_messages_insert on public.wasl_topic_messages;
create policy wasl_topic_messages_insert on public.wasl_topic_messages for insert to authenticated
with check(sender_id=auth.uid() and exists(select 1 from public.wasl_topics t join public.wasl_community_members m on m.community_id=t.community_id where t.id=topic_id and m.user_id=auth.uid() and m.role not in ('banned','restricted')));

drop policy if exists wasl_polls_read on public.wasl_polls;
create policy wasl_polls_read on public.wasl_polls for select to authenticated
using(creator_id=auth.uid()
  or (channel_post_id is not null and exists(select 1 from public.wasl_channel_posts p join public.wasl_channels c on c.id=p.channel_id
      where p.id=channel_post_id and (c.is_public or c.owner_id=auth.uid() or wasl_private.is_channel_member(c.id))))
  or (topic_id is not null and exists(select 1 from public.wasl_topics t join public.wasl_communities c on c.id=t.community_id
      where t.id=topic_id and (c.is_public or c.owner_id=auth.uid() or wasl_private.is_community_member(c.id)))));
drop policy if exists wasl_polls_insert on public.wasl_polls;
create policy wasl_polls_insert on public.wasl_polls for insert to authenticated with check(creator_id=auth.uid());
drop policy if exists wasl_poll_options_read on public.wasl_poll_options;
create policy wasl_poll_options_read on public.wasl_poll_options for select to authenticated
using(exists(select 1 from public.wasl_polls p where p.id=poll_id
  and (p.creator_id=auth.uid()
    or (p.channel_post_id is not null and exists(select 1 from public.wasl_channel_posts cp join public.wasl_channels c on c.id=cp.channel_id
      where cp.id=p.channel_post_id and (c.is_public or c.owner_id=auth.uid() or wasl_private.is_channel_member(c.id))))
    or (p.topic_id is not null and exists(select 1 from public.wasl_topics t join public.wasl_communities c on c.id=t.community_id
      where t.id=p.topic_id and (c.is_public or c.owner_id=auth.uid() or wasl_private.is_community_member(c.id)))))));
drop policy if exists wasl_poll_options_insert on public.wasl_poll_options;
create policy wasl_poll_options_insert on public.wasl_poll_options for insert to authenticated
with check(exists(select 1 from public.wasl_polls p where p.id=poll_id and p.creator_id=auth.uid()));
drop policy if exists wasl_poll_votes_read on public.wasl_poll_votes;
create policy wasl_poll_votes_read on public.wasl_poll_votes for select to authenticated
using(user_id=auth.uid() or exists(select 1 from public.wasl_polls p where p.id=poll_id and p.creator_id=auth.uid()));
drop policy if exists wasl_poll_votes_insert on public.wasl_poll_votes;
create policy wasl_poll_votes_insert on public.wasl_poll_votes for insert to authenticated
with check(user_id=auth.uid() and exists(select 1 from public.wasl_polls p where p.id=poll_id and (p.closes_at is null or p.closes_at>now())));

drop policy if exists wasl_stories_read on public.wasl_stories;
create policy wasl_stories_read on public.wasl_stories for select to authenticated
using(expires_at>now() and (audience='everyone' or user_id=auth.uid()));
drop policy if exists wasl_stories_insert on public.wasl_stories;
create policy wasl_stories_insert on public.wasl_stories for insert to authenticated with check(user_id=auth.uid());
drop policy if exists wasl_stories_delete on public.wasl_stories;
create policy wasl_stories_delete on public.wasl_stories for delete to authenticated using(user_id=auth.uid());

drop policy if exists wasl_story_views_owner_read on public.wasl_story_views;
create policy wasl_story_views_owner_read on public.wasl_story_views for select to authenticated
using(exists(select 1 from public.wasl_stories s where s.id=story_id and s.user_id=auth.uid()) or viewer_id=auth.uid());
drop policy if exists wasl_story_views_insert on public.wasl_story_views;
create policy wasl_story_views_insert on public.wasl_story_views for insert to authenticated with check(viewer_id=auth.uid());

drop policy if exists wasl_saved_items_owner on public.wasl_saved_items;
create policy wasl_saved_items_owner on public.wasl_saved_items for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
drop policy if exists wasl_scheduled_owner on public.wasl_scheduled_messages;
create policy wasl_scheduled_owner on public.wasl_scheduled_messages for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
drop policy if exists wasl_reactions_owner on public.wasl_message_reactions;
create policy wasl_reactions_owner on public.wasl_message_reactions for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
drop policy if exists wasl_revisions_read_owner on public.wasl_message_revisions;
create policy wasl_revisions_read_owner on public.wasl_message_revisions for select to authenticated using(editor_id=auth.uid());
drop policy if exists wasl_revisions_insert_owner on public.wasl_message_revisions;
create policy wasl_revisions_insert_owner on public.wasl_message_revisions for insert to authenticated with check(editor_id=auth.uid());
drop policy if exists wasl_moderation_read on public.wasl_moderation_actions;
create policy wasl_moderation_read on public.wasl_moderation_actions for select to authenticated using(moderator_id=auth.uid() or target_user_id=auth.uid());
drop policy if exists wasl_moderation_insert on public.wasl_moderation_actions;
create policy wasl_moderation_insert on public.wasl_moderation_actions for insert to authenticated with check(moderator_id=auth.uid());
drop policy if exists wasl_bots_owner on public.wasl_bot_registry;
create policy wasl_bots_owner on public.wasl_bot_registry for all to authenticated using(owner_id=auth.uid()) with check(owner_id=auth.uid());
drop policy if exists wasl_settings_owner on public.wasl_user_settings;
create policy wasl_settings_owner on public.wasl_user_settings for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
drop policy if exists wasl_sessions_owner on public.wasl_device_sessions;
create policy wasl_sessions_owner on public.wasl_device_sessions for all to authenticated using(user_id=auth.uid()) with check(user_id=auth.uid());
drop policy if exists wasl_analytics_insert_self on public.wasl_analytics_events;
create policy wasl_analytics_insert_self on public.wasl_analytics_events for insert to authenticated with check(actor_id=auth.uid());
drop policy if exists wasl_analytics_read_self on public.wasl_analytics_events;
create policy wasl_analytics_read_self on public.wasl_analytics_events for select to authenticated using(actor_id=auth.uid());

grant select,insert,update,delete on all tables in schema public to authenticated;
grant usage,select on all sequences in schema public to authenticated;

comment on table public.wasl_channels is 'WASL broadcast channels and channel membership.';
comment on table public.wasl_communities is 'WASL communities, large groups and moderation configuration.';
comment on table public.wasl_analytics_events is 'Append-only event stream for engagement and product analytics.';
