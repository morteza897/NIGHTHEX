-- Random token used only for the scheduled Edge Function invocation.
create table if not exists private.nighthex_cleanup_auth (
    id boolean primary key default true check (id),
    token_hash bytea not null
);
revoke all on private.nighthex_cleanup_auth from public, anon, authenticated;

do $$
declare
    v_token text;
begin
    if not exists (select 1 from private.nighthex_cleanup_auth where id = true) then
        v_token := encode(extensions.gen_random_bytes(32), 'hex');
        insert into private.nighthex_cleanup_auth(id, token_hash)
        values (true, extensions.digest(v_token, 'sha256'));
        perform vault.create_secret(v_token, 'nighthex_cleanup_token',
            'Private token used only by the scheduled NIGHTHEX cleanup Edge Function');
    elsif not exists (
        select 1 from vault.decrypted_secrets where name = 'nighthex_cleanup_token'
    ) then
        raise exception 'NIGHTHEX cleanup token exists in database but Vault secret is missing; repair required';
    end if;
end;
$$;

create or replace function public.verify_nighthex_cleanup_token(p_token text)
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from private.nighthex_cleanup_auth a
        where a.id = true
          and a.token_hash = extensions.digest(coalesce(p_token, ''), 'sha256')
    );
$$;

revoke all on function public.verify_nighthex_cleanup_token(text) from public;
grant execute on function public.verify_nighthex_cleanup_token(text) to anon, authenticated;
