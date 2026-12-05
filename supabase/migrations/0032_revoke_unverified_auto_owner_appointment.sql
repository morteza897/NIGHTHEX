-- Do not auto-appoint an owner on unverified sign-up: that could let a third party
-- pre-register the owner's email and choose the initial password.
drop trigger if exists nighthex_auto_owner_role on auth.users;
drop function if exists private.grant_nighthex_owner_role();
