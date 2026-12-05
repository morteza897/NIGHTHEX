create table if not exists public.nighthex_push_tokens (
 id uuid primary key default gen_random_uuid(),
 user_id uuid not null references auth.users(id) on delete cascade,
 device_id text not null,
 fcm_token text not null,
 created_at timestamptz not null default now(),
 updated_at timestamptz not null default now(),
 constraint nighthex_push_tokens_user_device_unique unique (user_id, device_id),
 constraint nighthex_push_tokens_device_id_length check (char_length(device_id) between 8 and 128),
 constraint nighthex_push_tokens_fcm_token_length check (char_length(fcm_token) between 20 and 4096)
);
create index if not exists nighthex_push_tokens_user_idx on public.nighthex_push_tokens(user_id);
alter table public.nighthex_push_tokens enable row level security;
revoke all on table public.nighthex_push_tokens from public, anon, authenticated;
grant select on table public.nighthex_push_tokens to service_role;
create or replace function public.register_nighthex_push_token(p_device_id text, p_fcm_token text)
returns boolean language plpgsql security definer set search_path = '' as $$
declare v_user_id uuid := auth.uid();
begin
 if v_user_id is null then raise exception 'Authentication required'; end if;
 if p_device_id is null or char_length(p_device_id) not between 8 and 128 then raise exception 'Invalid device identifier'; end if;
 if p_fcm_token is null or char_length(p_fcm_token) not between 20 and 4096 then raise exception 'Invalid FCM token'; end if;
 insert into public.nighthex_push_tokens(user_id, device_id, fcm_token, updated_at)
 values (v_user_id, p_device_id, p_fcm_token, now())
 on conflict (user_id, device_id) do update set fcm_token = excluded.fcm_token, updated_at = now();
 return true;
end; $$;
create or replace function public.unregister_nighthex_push_token(p_device_id text)
returns boolean language plpgsql security definer set search_path = '' as $$
declare v_user_id uuid := auth.uid();
begin
 if v_user_id is null then raise exception 'Authentication required'; end if;
 delete from public.nighthex_push_tokens where user_id = v_user_id and device_id = p_device_id;
 return true;
end; $$;
revoke all on function public.register_nighthex_push_token(text, text) from public, anon;
revoke all on function public.unregister_nighthex_push_token(text) from public, anon;
grant execute on function public.register_nighthex_push_token(text, text) to authenticated;
grant execute on function public.unregister_nighthex_push_token(text) to authenticated;
