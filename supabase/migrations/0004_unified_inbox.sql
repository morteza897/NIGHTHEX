-- Unified inbox projection for the authenticated user.
-- The function is SECURITY INVOKER: all underlying table RLS policies remain in force.

create or replace function public.get_my_inbox()
returns table (
    item_type text,
    item_id uuid,
    title text,
    preview text,
    last_activity timestamptz,
    is_private boolean
)
language sql
stable
security invoker
set search_path = ''
as $$
    select
        'conversation'::text,
        c.id,
        coalesce(nullif(c.title, ''), 'گفت‌وگوی خصوصی'),
        coalesce(latest.body, ''),
        coalesce(latest.created_at, c.created_at),
        true
    from public.conversations c
    join public.conversation_members mine
      on mine.conversation_id = c.id
     and mine.user_id = (select auth.uid())
    left join lateral (
        select m.body, m.created_at
        from public.messages m
        where m.conversation_id = c.id
          and m.deleted_at is null
        order by m.created_at desc
        limit 1
    ) latest on true
    where public.is_account_active()

    union all

    select
        'channel'::text,
        ch.id,
        ch.name,
        coalesce(latest.body, ch.description, ''),
        coalesce(latest.created_at, ch.created_at),
        ch.is_private
    from public.channels ch
    join public.channel_members mine
      on mine.channel_id = ch.id
     and mine.user_id = (select auth.uid())
    left join lateral (
        select p.body, p.created_at
        from public.channel_posts p
        where p.channel_id = ch.id
          and p.deleted_at is null
        order by p.created_at desc
        limit 1
    ) latest on true
    where public.is_account_active()
    order by 5 desc;
$$;

revoke all on function public.get_my_inbox() from public, anon;
grant execute on function public.get_my_inbox() to authenticated;
