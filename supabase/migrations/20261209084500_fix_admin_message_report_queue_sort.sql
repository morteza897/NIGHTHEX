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
 order by case when all_reports.status='pending' then 0 else 1 end,all_reports.created_at desc
 limit 300;
end;
$$;
revoke all on function private.nighthex_impl_admin_list_message_reports() from public,anon;
grant execute on function private.nighthex_impl_admin_list_message_reports() to authenticated,service_role;
