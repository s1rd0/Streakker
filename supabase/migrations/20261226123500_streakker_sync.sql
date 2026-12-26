-- One owner-scoped document. Only the list of habits travels between devices.
create table public.streakker_sync (
  user_id uuid primary key default auth.uid() references auth.users(id) on delete cascade,
  revision uuid not null default gen_random_uuid(),
  habits jsonb not null,
  updated_at timestamptz not null default now(),
  constraint valid_habits check (
    jsonb_typeof(habits) = 'array' and jsonb_array_length(habits) > 0
    and octet_length(habits::text) <= 4194304
  )
);

alter table public.streakker_sync enable row level security;
revoke all on table public.streakker_sync from public, anon, authenticated;
grant select, insert(habits), update(habits) on table public.streakker_sync to authenticated;

create policy "Read own habits" on public.streakker_sync
  for select to authenticated using ((select auth.uid()) = user_id);
create policy "Create own habits" on public.streakker_sync
  for insert to authenticated with check ((select auth.uid()) = user_id);
create policy "Change own habits" on public.streakker_sync
  for update to authenticated using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);

-- A conditional PATCH on the previous revision is an atomic compare-and-swap.
create function public.streakker_next_revision() returns trigger
  language plpgsql security invoker set search_path = '' as $$
begin
  new.revision := gen_random_uuid();
  new.updated_at := now();
  return new;
end;
$$;
revoke all on function public.streakker_next_revision() from public, anon, authenticated;
create trigger streakker_revision before update on public.streakker_sync
  for each row execute function public.streakker_next_revision();
