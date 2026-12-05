-- Schedule complete NIGHTHEX cleanup daily at 00:00 Asia/Tehran (20:30 UTC).
select cron.alter_job(
 job_id := (select jobid from cron.job where jobname = 'nighthex-daily-message-purge'),
 schedule := '30 20 * * *',
 command := 'select private.run_nighthex_daily_cleanup();',
 active := true
);
