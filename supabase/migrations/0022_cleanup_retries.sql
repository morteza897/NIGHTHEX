-- Retry the idempotent cleanup dispatch after midnight in case Storage API
-- or network processing was temporarily unavailable at the exact boundary.
select cron.schedule(
  'nighthex-daily-cleanup-retry-5m',
  '35 20 * * *',
  'select private.run_nighthex_daily_cleanup();'
);
select cron.schedule(
  'nighthex-daily-cleanup-retry-15m',
  '45 20 * * *',
  'select private.run_nighthex_daily_cleanup();'
);