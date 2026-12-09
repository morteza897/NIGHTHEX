-- Include private/direct conversation messages in the same administrator report queue.
create table if not exists private.nighthex_direct_message_reports (
  id uuid primary key default extensions.gen_random_uuid(),
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  message_id uuid not null references public.messages(id) on delete cascade,
  reporter_id uuid not null references auth.users(id),
  reported_user_id uuid not null references auth.users(id),
  message_text text not null,
  reason text not null check (char_length(trim(reason)) between 3 and 1000),
  status text not null default 'pending' check (status in ('pending','reviewed','dismissed','action_taken')),
  created_at timestamptz not null default now(),
  reviewed_by uuid references auth.users(id),
  reviewed_at timestamptz,
  unique(message_id,reporter_id)
);
create index if not exists nighthex_direct_reports_status_created_idx
  on private.nighthex_direct_message_reports(status,created_at desc);
alter table private.nighthex_direct_message_reports enable row level security;
revoke all on private.nighthex_direct_message_reports from public,anon,authenticated;

create or replace function private.nighthex_impl_report_direct_message(p_message_id uuid,p_reason text)
returns uuid language plpgsql volatile security definer set search_path=''
as $$
declare v_report_id uuid; v_message record; v_reporter uuid := (select auth.uid());
begin
 if v_reporter is null then raise exception 'Authentication required' using errcode='28000'; end if;
 if not public.is_account_active() then raise exception 'Account access is disabled' using errcode='42501'; end if;
 if char_length(trim(coalesce(p_reason,''))) not between 3 and 1000 then
   raise exception 'Please provide a report reason (3-1000 characters)' using errcode='22023';
 end if;
 select m.id,m.conversation_id,m.sender_id,m.body
 into v_message
 from public.messages m
 join public.conversation_members cm on cm.conversation_id=m.conversation_id and cm.user_id=v_reporter
 where m.id=p_message_id and m.deleted_at is null;
 if v_message.id is null then raise exception 'Message not found or conversation access denied' using errcode='42501'; end if;
 if v_message.sender_id=v_reporter then raise exception 'You cannot report your own message' using errcode='22023'; end if;
 insert into private.nighthex_direct_message_reports(
   conversation_id,message_id,reporter_id,reported_user_id,message_text,reason
 ) values(
   v_message.conversation_id,v_message.id,v_reporter,v_message.sender_id,coalesce(v_message.body,''),trim(p_reason)
 ) returning id into v_report_id;
 return v_report_id;
exception when unique_violation then
 raise exception 'You have already reported this message' using errcode='23505';
end;
$$;
create or replace function public.report_direct_message(p_message_id uuid,p_reason text)
returns uuid language sql volatile security invoker set search_path=''
as $$ select private.nighthex_impl_report_direct_message($1,$2); $$;
revoke all on function public.report_direct_message(uuid,text) from public,anon,authenticated;
grant execute on function public.report_direct_message(uuid,text) to authenticated,service_role;
grant execute on function private.nighthex_impl_report_direct_message(uuid,text) to authenticated,service_role;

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
 select * from (
   select r.id as report_id,r.channel_id,c.name as channel_name,r.post_id,
          r.reporter_id,coalesce(rp.username,''),coalesce(rp.display_name,''),
          r.reported_user_id,coalesce(tp.username,''),coalesce(tp.display_name,''),
          r.message_text,r.reason,r.status,r.created_at
   from private.nighthex_message_reports r
   join public.channels c on c.id=r.channel_id
   left join public.user_profiles rp on rp.id=r.reporter_id
   left join public.user_profiles tp on tp.id=r.reported_user_id
   union all
   select r.id as report_id,null::uuid as channel_id,
          coalesce(nullif(c.title,''),'Direct message') as channel_name,
          r.message_id as post_id,
          r.reporter_id,coalesce(rp.username,''),coalesce(rp.display_name,''),
          r.reported_user_id,coalesce(tp.username,''),coalesce(tp.display_name,''),
          r.message_text,r.reason,r.status,r.created_at
   from private.nighthex_direct_message_reports r
   join public.conversations c on c.id=r.conversation_id
   left join public.user_profiles rp on rp.id=r.reporter_id
   left join public.user_profiles tp on tp.id=r.reported_user_id
 ) all_reports
 order by case when status='pending' then 0 else 1 end,created_at desc
 limit 300;
end;
$$;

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
 if found then return true; end if;
 update private.nighthex_direct_message_reports
 set status=p_status,reviewed_by=(select auth.uid()),reviewed_at=now()
 where id=p_report_id;
 return found;
end;
$$;

revoke all on all functions in schema private from public,anon;
