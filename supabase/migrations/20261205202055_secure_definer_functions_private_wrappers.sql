-- Move authenticated SECURITY DEFINER implementations out of the exposed public schema.
-- Keep stable public RPC names as SECURITY INVOKER wrappers so Android clients and RLS
-- continue to use the same API while privileged code remains in the private schema.

grant usage on schema private to authenticated, service_role;

do $migration$
declare
  r record;
  v_types text;
  v_volatility text;
  v_call text;
  v_body text;
  v_impl text;
  v_is_table boolean;
begin
  for r in
    select p.oid, p.proname, p.pronargs, p.provolatile,
           pg_get_function_arguments(p.oid) as all_args,
           pg_get_function_result(p.oid) as result_type,
           p.proargtypes::oid[] as argtypes
    from pg_proc p
    join pg_namespace n on n.oid=p.pronamespace
    where n.nspname='public'
      and p.prosecdef
      and has_function_privilege('authenticated',p.oid,'EXECUTE')
      and p.proname in (
        'admin_delete_nighthex_post','admin_kick_nighthex_member',
        'admin_list_nighthex_members','admin_set_user_blocked_by_username',
        'get_main_channel_id','get_my_account_access','get_my_device_sessions',
        'get_nighthex_unread_count','get_or_create_nighthex_ntfy_topic',
        'is_account_active','is_channel_member','is_conversation_member',
        'mark_nighthex_read','register_my_device','register_nighthex_push_token',
        'release_my_device','revoke_my_device_session','unregister_nighthex_push_token'
      )
    order by p.proname
  loop
    v_impl := 'nighthex_impl_' || r.proname;
    select coalesce(string_agg(format_type(t, null), ', ' order by ord), '')
      into v_types
    from unnest(r.argtypes) with ordinality as a(t,ord);

    if to_regprocedure('private.' || v_impl || '(' || v_types || ')') is not null then
      raise exception 'Implementation name collision for %', r.proname;
    end if;

    execute format('alter function %s set schema private', r.oid::regprocedure);
    execute format('alter function private.%I(%s) rename to %I', r.proname, v_types, v_impl);

    select coalesce(string_agg('$' || i::text, ', ' order by i), '')
      into v_call
    from generate_series(1,r.pronargs) as g(i);

    v_volatility := case r.provolatile
      when 'i' then 'IMMUTABLE'
      when 's' then 'STABLE'
      else 'VOLATILE'
    end;
    v_is_table := r.result_type like 'TABLE(%';

    if v_is_table then
      v_body := format('select * from private.%I(%s)', v_impl, v_call);
    else
      v_body := format('select private.%I(%s)', v_impl, v_call);
    end if;

    execute format(
      'create function public.%I(%s) returns %s language sql %s security invoker set search_path = '''' as %L',
      r.proname, r.all_args, r.result_type, v_volatility, v_body
    );

    execute format('revoke all on function public.%I(%s) from public, anon, authenticated', r.proname, v_types);
    execute format('grant execute on function public.%I(%s) to authenticated, service_role', r.proname, v_types);
    execute format('grant execute on function private.%I(%s) to authenticated, service_role', v_impl, v_types);
  end loop;
end
$migration$;
