-- Channel message reports and timed per-channel suspensions.
create table if not exists private.nighthex_channel_suspensions (
  channel_id uuid not null references public.channels(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  suspended_by uuid not null references auth.users(id),
  reason text not null check (char_length(trim(reason)) between 3 and 500),
  created_at timestamptz not null default now(),
  expires_at timestamptz not null,
  primary key(channel_id,user_id),
  check (expires_at > created_at)
);
create index if not exists nighthex_channel_suspensions_active_idx
  on private.nighthex_channel_suspensions(channel_id,user_id,expires_at);

create table if not exists private.nighthex_message_reports (
  id uuid primary key default extensions.gen_random_uuid(),
  channel_id uuid not null references public.channels(id) on delete cascade,
  post_id uuid not null references public.channel_posts(id) on delete cascade,
  reporter_id uuid not null references auth.users(id),
  reported_user_id uuid not null references auth.users(id),
  message_text text not null,
  reason text not null check (char_length(trim(reason)) between 3 and 1000),
  status text not null default 'pending' check (status in ('pending','reviewed','dismissed','action_taken')),
  created_at timestamptz not null default now(),
  reviewed_by uuid references auth.users(id),
  reviewed_at timestamptz,
  unique(post_id,reporter_id)
);
create index if not exists nighthex_message_reports_status_created_idx
  on private.nighthex_message_reports(status,created_at desc);
create index if not exists nighthex_message_reports_target_idx
  on private.nighthex_message_reports(reported_user_id,created_at desc);

alter table private.nighthex_channel_suspensions enable row level security;
alter table private.nighthex_message_reports enable row level security;
revoke all on private.nighthex_channel_suspensions,private.nighthex_message_reports from public,anon,authenticated;

create or replace function private.nighthex_impl_is_channel_member(target_channel uuid)
returns boolean
language sql stable security definer
set search_path=''
as $$
  select public.is_account_active()
    and exists (
      select 1 from public.channel_members cm
      where cm.channel_id=target_channel and cm.user_id=(select auth.uid())
    )
    and not exists (
      select 1 from private.nighthex_channel_suspensions s
      where s.channel_id=target_channel
        and s.user_id=(select auth.uid())
        and s.expires_at>now()
    );
$$;

create or replace function private.nighthex_impl_report_channel_post(p_post_id uuid,p_reason text)
returns uuid
language plpgsql volatile security definer
set search_path=''
as $$
declare v_report_id uuid; v_post record; v_reporter uuid := (select auth.uid());
begin
  if v_reporter is null then raise exception 'Authentication required' using errcode='28000'; end if;
  if not public.is_account_active() then raise exception 'Account access is disabled' using errcode='42501'; end if;
  if char_length(trim(coalesce(p_reason,''))) not between 3 and 1000 then
    raise exception 'Please provide a report reason (3-1000 characters)' using errcode='22023';
  end if;
  select p.id,p.channel_id,p.author_id,p.body,c.name
    into v_post
  from public.channel_posts p
  join public.channels c on c.id=p.channel_id
  join public.channel_members cm on cm.channel_id=p.channel_id and cm.user_id=v_reporter
  where p.id=p_post_id and p.deleted_at is null
    and not exists(select 1 from private.nighthex_channel_suspensions s
      where s.channel_id=p.channel_id and s.user_id=v_reporter and s.expires_at>now());
  if v_post.id is null then raise exception 'Message not found or channel access denied' using errcode='42501'; end if;
  if v_post.author_id=v_reporter then raise exception 'You cannot report your own message' using errcode='22023'; end if;
  insert into private.nighthex_message_reports(channel_id,post_id,reporter_id,reported_user_id,message_text,reason)
  values(v_post.channel_id,v_post.id,v_reporter,v_post.author_id,coalesce(v_post.body,''),trim(p_reason))
  returning id into v_report_id;
  return v_report_id;
exception when unique_violation then
  raise exception 'You have already reported this message' using errcode='23505';
end;
$$;

create or replace function public.report_channel_post(p_post_id uuid,p_reason text)
returns uuid language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_report_channel_post(p_post_id,p_reason); $$;
revoke all on function public.report_channel_post(uuid,text) from public,anon,authenticated;
grant execute on function public.report_channel_post(uuid,text) to authenticated,service_role;
grant execute on function private.nighthex_impl_report_channel_post(uuid,text) to authenticated,service_role;

create or replace function private.nighthex_impl_admin_list_message_reports()
returns table(
 report_id uuid, channel_id uuid, channel_name text, post_id uuid,
 reporter_id uuid, reporter_username text, reporter_display_name text,
 reported_user_id uuid, reported_username text, reported_display_name text,
 message_text text, reason text, status text, created_at timestamptz
)
language plpgsql stable security definer set search_path=''
as $$
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
   raise exception 'Administrator permission required' using errcode='42501';
 end if;
 return query
 select r.id,r.channel_id,c.name,r.post_id,r.reporter_id,
        coalesce(rp.username,''),coalesce(rp.display_name,''),
        r.reported_user_id,coalesce(tp.username,''),coalesce(tp.display_name,''),
        r.message_text,r.reason,r.status,r.created_at
 from private.nighthex_message_reports r
 join public.channels c on c.id=r.channel_id
 left join public.user_profiles rp on rp.id=r.reporter_id
 left join public.user_profiles tp on tp.id=r.reported_user_id
 order by case when r.status='pending' then 0 else 1 end,r.created_at desc
 limit 300;
end;
$$;

create or replace function public.admin_list_message_reports()
returns table(
 report_id uuid, channel_id uuid, channel_name text, post_id uuid,
 reporter_id uuid, reporter_username text, reporter_display_name text,
 reported_user_id uuid, reported_username text, reported_display_name text,
 message_text text, reason text, status text, created_at timestamptz
)
language sql stable security invoker set search_path=''
as $$ select * from private.nighthex_impl_admin_list_message_reports(); $$;
revoke all on function public.admin_list_message_reports() from public,anon,authenticated;
grant execute on function public.admin_list_message_reports() to authenticated,service_role;
grant execute on function private.nighthex_impl_admin_list_message_reports() to authenticated,service_role;

create or replace function private.nighthex_impl_admin_set_report_status(p_report_id uuid,p_status text)
returns boolean language plpgsql volatile security definer set search_path=''
as $$
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
   raise exception 'Administrator permission required' using errcode='42501';
 end if;
 if p_status not in ('reviewed','dismissed','action_taken') then
   raise exception 'Invalid report status' using errcode='22023';
 end if;
 update private.nighthex_message_reports
 set status=p_status,reviewed_by=(select auth.uid()),reviewed_at=now()
 where id=p_report_id;
 return found;
end;
$$;
create or replace function public.admin_set_report_status(p_report_id uuid,p_status text)
returns boolean language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_admin_set_report_status($1,$2); $$;
revoke all on function public.admin_set_report_status(uuid,text) from public,anon,authenticated;
grant execute on function public.admin_set_report_status(uuid,text) to authenticated,service_role;
grant execute on function private.nighthex_impl_admin_set_report_status(uuid,text) to authenticated,service_role;

create or replace function private.nighthex_impl_admin_suspend_channel_member(
 p_channel_id uuid,p_username text,p_hours integer,p_reason text
) returns timestamptz
language plpgsql volatile security definer set search_path=''
as $$
declare v_user_id uuid; v_expires timestamptz;
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
   raise exception 'Administrator permission required' using errcode='42501';
 end if;
 if p_hours not in (1,6,12,24,72,168) then raise exception 'Invalid suspension duration' using errcode='22023'; end if;
 if char_length(trim(coalesce(p_reason,''))) not between 3 and 500 then raise exception 'A reason is required' using errcode='22023'; end if;
 select id into v_user_id from public.user_profiles where lower(username)=lower(trim(p_username)) limit 1;
 if v_user_id is null then raise exception 'Member not found' using errcode='P0002'; end if;
 if v_user_id=(select auth.uid()) then raise exception 'Administrator cannot suspend own account' using errcode='42501'; end if;
 if not exists(select 1 from public.channel_members where channel_id=p_channel_id and user_id=v_user_id) then
   raise exception 'Member is not in this channel' using errcode='P0002';
 end if;
 if exists(select 1 from public.app_admins where user_id=v_user_id) then raise exception 'Cannot suspend an administrator' using errcode='42501'; end if;
 v_expires := now() + make_interval(hours=>p_hours);
 insert into private.nighthex_channel_suspensions(channel_id,user_id,suspended_by,reason,created_at,expires_at)
 values(p_channel_id,v_user_id,(select auth.uid()),trim(p_reason),now(),v_expires)
 on conflict(channel_id,user_id) do update set
   suspended_by=excluded.suspended_by,reason=excluded.reason,
   created_at=excluded.created_at,expires_at=excluded.expires_at;
 delete from public.nighthex_push_tokens where user_id=v_user_id;
 return v_expires;
end;
$$;
create or replace function public.admin_suspend_channel_member(p_channel_id uuid,p_username text,p_hours integer,p_reason text)
returns timestamptz language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_admin_suspend_channel_member($1,$2,$3,$4); $$;
revoke all on function public.admin_suspend_channel_member(uuid,text,integer,text) from public,anon,authenticated;
grant execute on function public.admin_suspend_channel_member(uuid,text,integer,text) to authenticated,service_role;
grant execute on function private.nighthex_impl_admin_suspend_channel_member(uuid,text,integer,text) to authenticated,service_role;

create or replace function private.nighthex_impl_admin_list_channel_suspensions(p_channel_id uuid)
returns table(user_id uuid,username text,display_name text,reason text,expires_at timestamptz)
language plpgsql stable security definer set search_path=''
as $$
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
   raise exception 'Administrator permission required' using errcode='42501';
 end if;
 return query
 select s.user_id,coalesce(p.username,''),coalesce(p.display_name,''),s.reason,s.expires_at
 from private.nighthex_channel_suspensions s
 left join public.user_profiles p on p.id=s.user_id
 where s.channel_id=p_channel_id and s.expires_at>now()
 order by s.expires_at;
end;
$$;
create or replace function public.admin_list_channel_suspensions(p_channel_id uuid)
returns table(user_id uuid,username text,display_name text,reason text,expires_at timestamptz)
language sql stable security invoker set search_path=''
as $$ select * from private.nighthex_impl_admin_list_channel_suspensions($1); $$;
revoke all on function public.admin_list_channel_suspensions(uuid) from public,anon,authenticated;
grant execute on function public.admin_list_channel_suspensions(uuid) to authenticated,service_role;
grant execute on function private.nighthex_impl_admin_list_channel_suspensions(uuid) to authenticated,service_role;

create or replace function private.nighthex_impl_admin_unsuspend_channel_member(p_channel_id uuid,p_username text)
returns boolean language plpgsql volatile security definer set search_path=''
as $$
declare v_user_id uuid;
begin
 if not exists(select 1 from public.app_admins a where a.user_id=(select auth.uid())) then raise exception 'Administrator permission required' using errcode='42501'; end if;
 select id into v_user_id from public.user_profiles where lower(username)=lower(trim(p_username)) limit 1;
 if v_user_id is null then return false; end if;
 delete from private.nighthex_channel_suspensions where channel_id=p_channel_id and user_id=v_user_id;
 return found;
end;
$$;
create or replace function public.admin_unsuspend_channel_member(p_channel_id uuid,p_username text)
returns boolean language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_admin_unsuspend_channel_member($1,$2); $$;
revoke all on function public.admin_unsuspend_channel_member(uuid,text) from public,anon,authenticated;
grant execute on function public.admin_unsuspend_channel_member(uuid,text) to authenticated,service_role;
grant execute on function private.nighthex_impl_admin_unsuspend_channel_member(uuid,text) to authenticated,service_role;

revoke all on all functions in schema private from public,anon;
