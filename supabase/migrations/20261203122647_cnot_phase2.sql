create table public.cnot_topics (
  id uuid primary key,
  owner_id uuid not null references auth.users(id) on delete cascade,
  title text not null check (length(trim(title)) > 0),
  description text not null default '',
  group_name text not null default '',
  updated_at_ms bigint not null,
  deleted boolean not null default false,
  unique (owner_id, id)
);
create index cnot_topics_owner on public.cnot_topics(owner_id);
create table public.cnot_connections (
  id uuid primary key,
  owner_id uuid not null references auth.users(id) on delete cascade,
  from_type text not null check (from_type in ('note','topic')),
  from_id uuid not null,
  to_type text not null check (to_type in ('note','topic')),
  to_id uuid not null,
  updated_at_ms bigint not null,
  deleted boolean not null default false,
  check ((from_type || ':' || from_id::text) < (to_type || ':' || to_id::text)),
  unique (owner_id, from_type, from_id, to_type, to_id)
);
create index cnot_connections_owner on public.cnot_connections(owner_id);
alter table public.cnot_topics enable row level security;
alter table public.cnot_connections enable row level security;
revoke all on public.cnot_topics, public.cnot_connections from anon, authenticated;
grant select, insert, update, delete on public.cnot_topics, public.cnot_connections to authenticated;
create policy cnot_topics_select on public.cnot_topics for select to authenticated using ((select auth.uid()) = owner_id);
create policy cnot_topics_insert on public.cnot_topics for insert to authenticated with check ((select auth.uid()) = owner_id);
create policy cnot_topics_update on public.cnot_topics for update to authenticated using ((select auth.uid()) = owner_id) with check ((select auth.uid()) = owner_id);
create policy cnot_topics_delete on public.cnot_topics for delete to authenticated using ((select auth.uid()) = owner_id);
create policy cnot_connections_select on public.cnot_connections for select to authenticated using ((select auth.uid()) = owner_id);
create policy cnot_connections_insert on public.cnot_connections for insert to authenticated with check (
  (select auth.uid()) = owner_id
  and ((from_type = 'note' and exists (select 1 from public.cnot_notes n where n.owner_id = cnot_connections.owner_id and n.id = from_id and not n.deleted))
       or (from_type = 'topic' and exists (select 1 from public.cnot_topics t where t.owner_id = cnot_connections.owner_id and t.id = from_id and not t.deleted)))
  and ((to_type = 'note' and exists (select 1 from public.cnot_notes n where n.owner_id = cnot_connections.owner_id and n.id = to_id and not n.deleted))
       or (to_type = 'topic' and exists (select 1 from public.cnot_topics t where t.owner_id = cnot_connections.owner_id and t.id = to_id and not t.deleted)))
);
create policy cnot_connections_update on public.cnot_connections for update to authenticated using ((select auth.uid()) = owner_id) with check (
  (select auth.uid()) = owner_id
  and ((from_type = 'note' and exists (select 1 from public.cnot_notes n where n.owner_id = cnot_connections.owner_id and n.id = from_id and not n.deleted))
       or (from_type = 'topic' and exists (select 1 from public.cnot_topics t where t.owner_id = cnot_connections.owner_id and t.id = from_id and not t.deleted)))
  and ((to_type = 'note' and exists (select 1 from public.cnot_notes n where n.owner_id = cnot_connections.owner_id and n.id = to_id and not n.deleted))
       or (to_type = 'topic' and exists (select 1 from public.cnot_topics t where t.owner_id = cnot_connections.owner_id and t.id = to_id and not t.deleted)))
);
create policy cnot_connections_delete on public.cnot_connections for delete to authenticated using ((select auth.uid()) = owner_id);
