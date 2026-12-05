create or replace function public.admin_delete_nighthex_post(target_post_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare main_id uuid;
begin
    if lower(coalesce((select auth.jwt() ->> 'email'), '')) <> 'sfmorteza690@gmail.com'
       or not exists (select 1 from public.app_admins a where a.user_id=(select auth.uid())) then
        raise exception 'Administrator permission required' using errcode='42501';
    end if;
    select id into main_id from public.channels where lower(name)='nighthex' limit 1;
    if main_id is null then raise exception 'Main channel not found' using errcode='P0002'; end if;
    update public.channel_posts
       set deleted_at=now(), updated_at=now()
     where id=target_post_id and channel_id=main_id and deleted_at is null;
    if not found then raise exception 'Message was not found' using errcode='P0002'; end if;
end;
$$;
revoke all on function public.admin_delete_nighthex_post(uuid) from public,anon;
grant execute on function public.admin_delete_nighthex_post(uuid) to authenticated;
