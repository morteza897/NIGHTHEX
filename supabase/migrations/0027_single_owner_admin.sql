-- NIGHTHEX has exactly one administrator/owner account.
create unique index if not exists app_admins_single_owner
on public.app_admins ((true));
