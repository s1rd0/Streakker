begin;
insert into auth.users (id) values ('c3bb5621-fd99-4316-9e4c-e8565717f317'), ('fedf2b25-5c45-4814-b44f-34d7591f0a86');
set local role authenticated;
select set_config('request.jwt.claim.sub','c3bb5621-fd99-4316-9e4c-e8565717f317',true);
do $$
declare v uuid; fresh uuid;
begin
  insert into public.streakker_sync(habits) values ('[{"id":"test","name":"Spacer","days":[20000]}]') returning revision into v;
  update public.streakker_sync set habits='[{"id":"test","name":"Spacer","days":[20000,20001]}]' where revision=v returning revision into fresh;
  if fresh is null or fresh=v then raise exception 'missing new revision'; end if;
  update public.streakker_sync set habits='[{}]' where revision=v;
  if found then raise exception 'stale revision accepted'; end if;
  perform set_config('request.jwt.claim.sub','fedf2b25-5c45-4814-b44f-34d7591f0a86',true);
  if exists (select from public.streakker_sync) then raise exception 'cross-account read'; end if;
  update public.streakker_sync set habits='[{}]' where revision=fresh;
  if found then raise exception 'cross-account update'; end if;
  insert into public.streakker_sync(habits) values ('[{"id":"my","name":"Bieg","days":[]}]');
  if (select count(*) from public.streakker_sync) <> 1 then raise exception 'isolation failed'; end if;
end; $$;
select 'owner, revision, stale write and isolation passed' as checks,has_table_privilege('anon','public.streakker_sync','select') as anonymous_read;
rollback;
