-- Run database retention and dispatch the privileged Storage API cleanup.
create or replace function private.run_nighthex_daily_cleanup()
returns bigint
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_request_id bigint;
begin
    perform private.purge_nighthex_daily_content();
    select net.http_post(
        url := 'https://niobpeihvavxmtlkqnhs.supabase.co/functions/v1/nighthex-daily-cleanup',
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'apikey', 'sb_publishable_ymWhXDMgiBqLVKrZ9pr_tg_2N0Q9lqY',
            'x-nighthex-cleanup-token',
                (select decrypted_secret from vault.decrypted_secrets where name = 'nighthex_cleanup_token')
        ),
        body := jsonb_build_object('scheduled_at', now(), 'timezone', 'Asia/Tehran'),
        timeout_milliseconds := 10000
    ) into v_request_id;
    return v_request_id;
end;
$$;
revoke all on function private.run_nighthex_daily_cleanup() from public, anon, authenticated;
