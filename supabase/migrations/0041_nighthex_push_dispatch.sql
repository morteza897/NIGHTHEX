-- Secure server-side dispatch of FCM notifications for new NIGHTHEX channel posts.
create table if not exists private.nighthex_push_dispatch_auth (
    id boolean primary key default true check (id),
    token_hash bytea not null
);
revoke all on private.nighthex_push_dispatch_auth from public, anon, authenticated;

do $$
declare
    v_token text;
begin
    if not exists (select 1 from private.nighthex_push_dispatch_auth where id = true) then
        v_token := encode(extensions.gen_random_bytes(32), 'hex');
        insert into private.nighthex_push_dispatch_auth(id, token_hash)
        values (true, extensions.digest(v_token, 'sha256'));
        perform vault.create_secret(v_token, 'nighthex_push_dispatch_token',
            'Private webhook token for NIGHTHEX FCM dispatch Edge Function');
    elsif not exists (
        select 1 from vault.decrypted_secrets where name = 'nighthex_push_dispatch_token'
    ) then
        raise exception 'NIGHTHEX push dispatch token exists but Vault secret is missing; repair required';
    end if;
end;
$$;

create or replace function public.verify_nighthex_push_dispatch_token(p_token text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1 from private.nighthex_push_dispatch_auth a
        where a.id = true
          and a.token_hash = extensions.digest(coalesce(p_token, ''), 'sha256')
    );
$$;
revoke all on function public.verify_nighthex_push_dispatch_token(text) from public, anon, authenticated;
grant execute on function public.verify_nighthex_push_dispatch_token(text) to service_role;

create or replace function private.dispatch_nighthex_push_on_post()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_channel_name text;
    v_request_id bigint;
    v_token text;
begin
    select c.name into v_channel_name
    from public.channels c where c.id = new.channel_id;

    if lower(coalesce(v_channel_name, '')) <> 'nighthex' then
        return new;
    end if;

    select decrypted_secret into v_token
    from vault.decrypted_secrets
    where name = 'nighthex_push_dispatch_token';

    if v_token is null then
        raise warning 'NIGHTHEX push dispatch token is missing from Vault';
        return new;
    end if;

    select net.http_post(
        url := 'https://niobpeihvavxmtlkqnhs.supabase.co/functions/v1/nighthex-send-push',
        headers := jsonb_build_object(
            'Content-Type', 'application/json',
            'apikey', 'sb_publishable_ymWhXDMgiBqLVKrZ9pr_tg_2N0Q9lqY',
            'x-nighthex-push-token', v_token
        ),
        body := jsonb_build_object('post_id', new.id),
        timeout_milliseconds := 10000
    ) into v_request_id;

    return new;
end;
$$;
revoke all on function private.dispatch_nighthex_push_on_post() from public, anon, authenticated;

drop trigger if exists nighthex_push_after_post_insert on public.channel_posts;
create trigger nighthex_push_after_post_insert
after insert on public.channel_posts
for each row execute function private.dispatch_nighthex_push_on_post();
