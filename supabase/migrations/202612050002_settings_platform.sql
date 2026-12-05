-- WASL settings foundation. Idempotent migration; inactive-account purge is intentionally NOT scheduled.
alter table public.profiles add column if not exists is_deactivated boolean not null default false;

create table if not exists public.user_settings(
 user_id uuid primary key references auth.users(id) on delete cascade,
 data jsonb not null default '{}'::jsonb,
 updated_at timestamptz not null default now()
);
-- Preserve the pre-existing legacy settings column while adding the new JSON payload column.
alter table public.user_settings add column if not exists data jsonb not null default '{}'::jsonb;
alter table public.user_settings enable row level security;
drop policy if exists settings_own_all on public.user_settings;
create policy settings_own_all on public.user_settings for all to authenticated using(auth.uid()=user_id) with check(auth.uid()=user_id);

create or replace view public.user_privacy_public with (security_invoker=true) as
select user_id,data->>'vis_last_seen' vis_last_seen,data->>'vis_online' vis_online,
 data->>'hide_typing' hide_typing,data->>'hide_read_receipts' hide_read_receipts,
 data->>'who_add_groups' who_add_groups,data->>'who_message_first' who_message_first,
 data->>'away_on' away_on,data->>'away_message' away_message from public.user_settings;
grant select on public.user_privacy_public to authenticated;

create table if not exists public.user_devices(
 id text primary key,user_id uuid not null references auth.users(id) on delete cascade,
 device_name text not null,last_active timestamptz,revoked boolean not null default false,created_at timestamptz not null default now()
);
alter table public.user_devices enable row level security;
drop policy if exists devices_own_all on public.user_devices;
create policy devices_own_all on public.user_devices for all to authenticated using(auth.uid()=user_id) with check(auth.uid()=user_id);

create table if not exists public.blocked_users(
 blocker_id uuid not null references auth.users(id) on delete cascade,
 blocked_id uuid not null references auth.users(id) on delete cascade,created_at timestamptz not null default now(),
 primary key(blocker_id,blocked_id),check(blocker_id<>blocked_id)
);
alter table public.blocked_users enable row level security;
drop policy if exists blocked_own_all on public.blocked_users;
create policy blocked_own_all on public.blocked_users for all to authenticated using(auth.uid()=blocker_id) with check(auth.uid()=blocker_id);

create table if not exists public.profile_photos(
 id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users(id) on delete cascade,
 url text not null,path text not null,created_at timestamptz not null default now()
);
alter table public.profile_photos enable row level security;
drop policy if exists photos_select_all on public.profile_photos;
drop policy if exists photos_own_write on public.profile_photos;
create policy photos_select_all on public.profile_photos for select to authenticated using(true);
create policy photos_own_write on public.profile_photos for all to authenticated using(auth.uid()=user_id) with check(auth.uid()=user_id);

create table if not exists public.account_activity(
 id bigint generated always as identity primary key,user_id uuid not null references auth.users(id) on delete cascade,
 event text not null,device text,created_at timestamptz not null default now()
);
alter table public.account_activity enable row level security;
drop policy if exists activity_own_select on public.account_activity;
drop policy if exists activity_own_insert on public.account_activity;
create policy activity_own_select on public.account_activity for select to authenticated using(auth.uid()=user_id);
create policy activity_own_insert on public.account_activity for insert to authenticated with check(auth.uid()=user_id);

create table if not exists public.verification_requests(
 id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users(id) on delete cascade,
 full_name text not null,reason text not null,link text,status text not null default 'pending',created_at timestamptz not null default now()
);
alter table public.verification_requests enable row level security;
drop policy if exists verify_own_select on public.verification_requests;
drop policy if exists verify_own_insert on public.verification_requests;
create policy verify_own_select on public.verification_requests for select to authenticated using(auth.uid()=user_id);
create policy verify_own_insert on public.verification_requests for insert to authenticated with check(auth.uid()=user_id);

create table if not exists public.support_tickets(
 id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users(id) on delete cascade,
 subject text not null,message text not null,device text,status text not null default 'open',created_at timestamptz not null default now()
);
alter table public.support_tickets enable row level security;
drop policy if exists tickets_own on public.support_tickets;
create policy tickets_own on public.support_tickets for all to authenticated using(auth.uid()=user_id) with check(auth.uid()=user_id);

create table if not exists public.bug_reports(
 id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users(id) on delete cascade,
 description text not null,screenshot_path text,device text,app_version text,created_at timestamptz not null default now()
);
alter table public.bug_reports enable row level security;
drop policy if exists bugs_own on public.bug_reports;
create policy bugs_own on public.bug_reports for all to authenticated using(auth.uid()=user_id) with check(auth.uid()=user_id);

create table if not exists public.feature_requests(
 id uuid primary key default gen_random_uuid(),user_id uuid not null references auth.users(id) on delete cascade,
 title text not null,details text,votes_count int not null default 0,created_at timestamptz not null default now()
);
create table if not exists public.feature_votes(
 request_id uuid not null references public.feature_requests(id) on delete cascade,
 user_id uuid not null references auth.users(id) on delete cascade,primary key(request_id,user_id)
);
alter table public.feature_requests enable row level security;
alter table public.feature_votes enable row level security;
drop policy if exists features_select_all on public.feature_requests;
drop policy if exists features_insert_own on public.feature_requests;
drop policy if exists votes_select_all on public.feature_votes;
drop policy if exists votes_own_write on public.feature_votes;
create policy features_select_all on public.feature_requests for select to authenticated using(true);
create policy features_insert_own on public.feature_requests for insert to authenticated with check(auth.uid()=user_id);
create policy votes_select_all on public.feature_votes for select to authenticated using(true);
create policy votes_own_write on public.feature_votes for all to authenticated using(auth.uid()=user_id) with check(auth.uid()=user_id);

create or replace function public.bump_feature_votes() returns trigger language plpgsql security definer set search_path=public as $$
begin
 if tg_op='INSERT' then update public.feature_requests set votes_count=votes_count+1 where id=new.request_id;
 elsif tg_op='DELETE' then update public.feature_requests set votes_count=greatest(votes_count-1,0) where id=old.request_id; end if;
 return null;
end $$;
drop trigger if exists trg_feature_votes on public.feature_votes;
create trigger trg_feature_votes after insert or delete on public.feature_votes for each row execute function public.bump_feature_votes();
revoke all on function public.bump_feature_votes() from public,anon,authenticated;

create table if not exists public.app_config(
 id int primary key default 1,latest_version_code int not null default 1,latest_version_name text not null default '1.0',
 download_url text,changelog text,privacy_url text,terms_url text,privacy_text text,terms_text text,check(id=1)
);
insert into public.app_config(id) values(1) on conflict(id) do nothing;
alter table public.app_config enable row level security;
drop policy if exists config_read_all on public.app_config;
create policy config_read_all on public.app_config for select to authenticated using(true);

insert into storage.buckets(id,name,public) values('avatars','avatars',true) on conflict(id) do nothing;
insert into storage.buckets(id,name,public) values('bug-reports','bug-reports',false) on conflict(id) do nothing;
drop policy if exists avatars_public_read on storage.objects;
drop policy if exists avatars_upload_own on storage.objects;
drop policy if exists avatars_update_own on storage.objects;
drop policy if exists avatars_delete_own on storage.objects;
create policy avatars_public_read on storage.objects for select using(bucket_id='avatars');
create policy avatars_upload_own on storage.objects for insert to authenticated with check(bucket_id='avatars' and (storage.foldername(name))[1]=auth.uid()::text);
create policy avatars_update_own on storage.objects for update to authenticated using(bucket_id='avatars' and (storage.foldername(name))[1]=auth.uid()::text);
create policy avatars_delete_own on storage.objects for delete to authenticated using(bucket_id='avatars' and (storage.foldername(name))[1]=auth.uid()::text);
drop policy if exists bugs_upload_own on storage.objects;
create policy bugs_upload_own on storage.objects for insert to authenticated with check(bucket_id='bug-reports' and (storage.foldername(name))[1]=auth.uid()::text);

create or replace function public.delete_my_account() returns void language plpgsql security definer set search_path=public,auth as $$
begin
 if auth.uid() is null then raise exception 'not authenticated'; end if;
 delete from auth.users where id=auth.uid();
end $$;
revoke all on function public.delete_my_account() from public,anon;
grant execute on function public.delete_my_account() to authenticated;

create or replace function public.clear_my_chats() returns void language plpgsql security definer set search_path=public as $$
begin
 if auth.uid() is null then raise exception 'not authenticated'; end if;
 delete from public.messages where sender_id=auth.uid() or recipient_id=auth.uid();
end $$;
revoke all on function public.clear_my_chats() from public,anon;
grant execute on function public.clear_my_chats() to authenticated;

-- Privileged maintenance only. Not granted to app users and deliberately not cron-scheduled.
create or replace function public.purge_inactive_accounts() returns void language plpgsql security definer set search_path=public,auth as $$
begin
 delete from auth.users u using public.user_settings s
 where s.user_id=u.id and coalesce((s.data->>'self_destruct_months')::int,0)>0
 and coalesce(u.last_sign_in_at,u.created_at)<now()-make_interval(months=>(s.data->>'self_destruct_months')::int);
end $$;
revoke all on function public.purge_inactive_accounts() from public,anon,authenticated;


-- Explicit Data API grants; row access remains restricted by the policies above.
grant usage on schema public to authenticated;
grant select,insert,update,delete on public.user_settings,public.user_devices,public.blocked_users,public.profile_photos,public.account_activity,public.verification_requests,public.support_tickets,public.bug_reports,public.feature_requests,public.feature_votes,public.app_config to authenticated;
grant usage,select on all sequences in schema public to authenticated;
drop policy if exists avatars_public_read on storage.objects;
create policy avatars_public_read on storage.objects for select using(bucket_id='avatars');
