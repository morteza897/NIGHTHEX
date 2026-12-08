create table if not exists public.conversation_read_cursors (
  conversation_id uuid not null references public.conversations(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  last_read_at timestamptz not null default 'epoch',
  updated_at timestamptz not null default now(),
  primary key (conversation_id, user_id)
);
alter table public.conversation_read_cursors enable row level security;
revoke all on public.conversation_read_cursors from public, anon, authenticated;

create or replace function public.mark_conversation_read(p_conversation_id uuid)
returns timestamptz language plpgsql security definer set search_path = ''
as $function$
declare v_user_id uuid := (select auth.uid()); v_now timestamptz := now();
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if not public.is_account_active() then raise exception 'Account access is disabled' using errcode = '42501'; end if;
  if not exists (select 1 from public.conversation_members cm where cm.conversation_id = p_conversation_id and cm.user_id = v_user_id) then
    raise exception 'Conversation membership required' using errcode = '42501';
  end if;
  insert into public.conversation_read_cursors(conversation_id,user_id,last_read_at,updated_at)
  values(p_conversation_id,v_user_id,v_now,v_now)
  on conflict (conversation_id,user_id) do update
    set last_read_at = greatest(public.conversation_read_cursors.last_read_at, excluded.last_read_at),
        updated_at = excluded.updated_at;
  return v_now;
end;
$function$;

create or replace function public.get_conversation_unread_counts()
returns table(conversation_id uuid, unread_count bigint)
language sql stable security definer set search_path = ''
as $function$
  select cm.conversation_id, count(m.id)::bigint
  from public.conversation_members cm
  left join public.conversation_read_cursors rc on rc.conversation_id = cm.conversation_id and rc.user_id = (select auth.uid())
  left join public.messages m on m.conversation_id = cm.conversation_id
    and m.deleted_at is null and m.sender_id <> (select auth.uid())
    and m.created_at > coalesce(rc.last_read_at, 'epoch'::timestamptz)
  where (select auth.uid()) is not null and (select public.is_account_active())
    and cm.user_id = (select auth.uid())
  group by cm.conversation_id;
$function$;

revoke all on function public.mark_conversation_read(uuid) from public, anon;
revoke all on function public.get_conversation_unread_counts() from public, anon;
grant execute on function public.mark_conversation_read(uuid) to authenticated;
grant execute on function public.get_conversation_unread_counts() to authenticated;
