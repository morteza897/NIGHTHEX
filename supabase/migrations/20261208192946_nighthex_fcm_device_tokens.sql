create table if not exists public.nighthex_fcm_tokens (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  device_id text not null,
  fcm_token text not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint nighthex_fcm_tokens_user_device_unique unique (user_id, device_id),
  constraint nighthex_fcm_tokens_token_unique unique (fcm_token),
  constraint nighthex_fcm_tokens_device_id_length check (char_length(device_id) between 8 and 128),
  constraint nighthex_fcm_tokens_fcm_token_length check (char_length(fcm_token) between 20 and 4096)
);
create index if not exists nighthex_fcm_tokens_user_idx on public.nighthex_fcm_tokens(user_id);
alter table public.nighthex_fcm_tokens enable row level security;
revoke all on table public.nighthex_fcm_tokens from public, anon, authenticated;
grant select, insert, update, delete on table public.nighthex_fcm_tokens to service_role;
