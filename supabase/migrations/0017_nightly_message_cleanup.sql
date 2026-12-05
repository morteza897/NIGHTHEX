-- NIGHTHEX daily disappearing messages.
-- Tehran is UTC+03:30 year-round; 00:00 Tehran = 20:30 UTC.
-- The cutoff protects messages created on the new local day if a run starts late.

create schema if not exists private;

create table if not exists private.nighthex_daily_purge_runs (
    id bigint generated always as identity primary key,
    started_at timestamptz not null default now(),
    cutoff_at timestamptz not null,
    deleted_messages bigint not null default 0,
    deleted_channel_posts bigint not null default 0,
    completed_at timestamptz not null default now()
);

revoke all on private.nighthex_daily_purge_runs from public, anon, authenticated;

create or replace function private.purge_nighthex_daily_content()
returns void
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_cutoff timestamptz;
    v_messages bigint := 0;
    v_posts bigint := 0;
begin
    -- Serialize overlapping/manual runs.
    perform pg_catalog.pg_advisory_xact_lock(
        pg_catalog.hashtextextended('nighthex-daily-content-purge', 0)
    );

    v_cutoff := (
        date_trunc('day', now() at time zone 'Asia/Tehran')
        at time zone 'Asia/Tehran'
    );

    if to_regclass('public.messages') is not null then
        execute 'delete from public.messages where created_at < $1'
        using v_cutoff;
        get diagnostics v_messages = row_count;
    end if;

    if to_regclass('public.channel_posts') is not null then
        execute 'delete from public.channel_posts where created_at < $1'
        using v_cutoff;
        get diagnostics v_posts = row_count;
    end if;

    insert into private.nighthex_daily_purge_runs
        (cutoff_at, deleted_messages, deleted_channel_posts, completed_at)
    values
        (v_cutoff, v_messages, v_posts, now());
end;
$$;

revoke all on function private.purge_nighthex_daily_content() from public, anon, authenticated;

create extension if not exists pg_cron with schema pg_catalog;

do $$
begin
    if not exists (
        select 1 from cron.job where jobname = 'nighthex-daily-message-purge'
    ) then
        perform cron.schedule(
            'nighthex-daily-message-purge',
            '30 20 * * *',
            'select private.purge_nighthex_daily_content();'
        );
    else
        perform cron.alter_job(
            job_id := (select jobid from cron.job where jobname = 'nighthex-daily-message-purge'),
            schedule := '30 20 * * *',
            command := 'select private.purge_nighthex_daily_content();',
            active := true
        );
    end if;
end;
$$;
