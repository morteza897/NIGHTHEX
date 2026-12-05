create table if not exists public.nighthex_read_cursors (
  user_id uuid primary key references auth.users(id) on delete cascade,
  last_read_at timestamptz not null default 'epoch',
  updated_at timestamptz not null default now()
);
alter table public.nighthex_read_cursors enable row level security;
revoke all on public.nighthex_read_cursors from anon, authenticated;

create or replace function public.mark_nighthex_read()
returns timestamptz
language plpgsql
security definer
set search_path = public, pg_temp
as $$
declare v_now timestamptz := now();
begin
  if auth.uid() is null then raise exception 'Authentication required'; end if;
  insert into public.nighthex_read_cursors(user_id,last_read_at,updated_at)
  values(auth.uid(),v_now,v_now)
  on conflict(user_id) do update
    set last_read_at = greatest(public.nighthex_read_cursors.last_read_at, excluded.last_read_at),
        updated_at = excluded.updated_at;
  return v_now;
end;
$$;

create or replace function public.get_nighthex_unread_count()
returns bigint
language sql
stable
security definer
set search_path = public, pg_temp
as $$
  select count(*)
  from public.channel_posts p
  join public.channels c on c.id = p.channel_id
  left join public.nighthex_read_cursors r on r.user_id = auth.uid()
  where auth.uid() is not null
    and c.name = 'NIGHTHEX'
    and p.deleted_at is null
    and p.author_id <> auth.uid()
    and p.created_at > coalesce(r.last_read_at, 'epoch'::timestamptz);
$$;

revoke all on function public.mark_nighthex_read() from public, anon;
revoke all on function public.get_nighthex_unread_count() from public, anon;
grant execute on function public.mark_nighthex_read() to authenticated;
grant execute on function public.get_nighthex_unread_count() to authenticated;
