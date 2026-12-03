alter table public.cnot_notes add column created_at_ms bigint not null default 0;
update public.cnot_notes set created_at_ms = updated_at_ms where created_at_ms = 0;
create function public.cnot_note_created_at() returns trigger language plpgsql set search_path = '' as $$
begin
  if tg_op = 'UPDATE' then new.created_at_ms := old.created_at_ms;
  elsif new.created_at_ms = 0 then new.created_at_ms := new.updated_at_ms;
  end if;
  return new;
end $$;
create trigger cnot_preserve_note_created_at before insert or update on public.cnot_notes
for each row execute function public.cnot_note_created_at();

create table public.cnot_books (
  id uuid primary key, owner_id uuid not null references auth.users(id) on delete cascade,
  title text not null check (length(trim(title)) > 0), author text not null default '', description text not null default '',
  ownership text not null check (ownership in ('owned','want_to_buy','other')),
  status text not null check (status in ('unread','reading','finished','paused')),
  rating integer check (rating between 1 and 5), review text not null default '',
  updated_at_ms bigint not null, deleted boolean not null default false, unique(owner_id,id)
);
create table public.cnot_chapters (
  id uuid primary key, owner_id uuid not null references auth.users(id) on delete cascade, book_id uuid not null,
  title text not null check (length(trim(title)) > 0), notes text not null default '', position integer not null,
  is_read boolean not null default false, updated_at_ms bigint not null, deleted boolean not null default false,
  unique(owner_id,book_id,id), foreign key(owner_id,book_id) references public.cnot_books(owner_id,id) on delete cascade
);
create table public.cnot_reading_sessions (
  id uuid primary key, owner_id uuid not null references auth.users(id) on delete cascade, book_id uuid not null, chapter_id uuid not null,
  read_date date not null, notes text not null default '', updated_at_ms bigint not null, deleted boolean not null default false,
  foreign key(owner_id,book_id,chapter_id) references public.cnot_chapters(owner_id,book_id,id) on delete cascade
);
create table public.cnot_book_covers (
  id uuid primary key, owner_id uuid not null references auth.users(id) on delete cascade, book_id uuid not null,
  mime_type text not null, storage_path text not null, updated_at_ms bigint not null, deleted boolean not null default false,
  foreign key(owner_id,book_id) references public.cnot_books(owner_id,id) on delete cascade,
  check (storage_path like owner_id::text || '/books/' || book_id::text || '/%')
);
create index cnot_books_owner on public.cnot_books(owner_id);
create index cnot_chapters_owner_book on public.cnot_chapters(owner_id,book_id);
create index cnot_reading_sessions_owner_date on public.cnot_reading_sessions(owner_id,read_date);
create index cnot_book_covers_owner_book on public.cnot_book_covers(owner_id,book_id);

do $$ declare table_name text; begin
  foreach table_name in array array['cnot_books','cnot_chapters','cnot_reading_sessions','cnot_book_covers'] loop
    execute format('alter table public.%I enable row level security', table_name);
    execute format('revoke all on public.%I from anon, authenticated', table_name);
    execute format('grant select, insert, update, delete on public.%I to authenticated', table_name);
    execute format('create policy %I on public.%I for select to authenticated using ((select auth.uid()) = owner_id)', table_name || '_select', table_name);
    execute format('create policy %I on public.%I for insert to authenticated with check ((select auth.uid()) = owner_id)', table_name || '_insert', table_name);
    execute format('create policy %I on public.%I for update to authenticated using ((select auth.uid()) = owner_id) with check ((select auth.uid()) = owner_id)', table_name || '_update', table_name);
    execute format('create policy %I on public.%I for delete to authenticated using ((select auth.uid()) = owner_id)', table_name || '_delete', table_name);
  end loop;
end $$;

alter table public.cnot_connections drop constraint cnot_connections_from_type_check;
alter table public.cnot_connections drop constraint cnot_connections_to_type_check;
alter table public.cnot_connections add constraint cnot_connections_from_type_check check (from_type in ('note','topic','book'));
alter table public.cnot_connections add constraint cnot_connections_to_type_check check (to_type in ('note','topic','book'));
drop policy cnot_connections_insert on public.cnot_connections;
drop policy cnot_connections_update on public.cnot_connections;
create policy cnot_connections_insert on public.cnot_connections for insert to authenticated with check (
  (select auth.uid()) = owner_id
  and ((from_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=from_id and not n.deleted))
    or (from_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=from_id and not t.deleted))
    or (from_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=from_id and not b.deleted)))
  and ((to_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=to_id and not n.deleted))
    or (to_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=to_id and not t.deleted))
    or (to_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=to_id and not b.deleted)))
);
create policy cnot_connections_update on public.cnot_connections for update to authenticated using ((select auth.uid()) = owner_id) with check (
  (select auth.uid()) = owner_id
  and ((from_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=from_id and not n.deleted))
    or (from_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=from_id and not t.deleted))
    or (from_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=from_id and not b.deleted)))
  and ((to_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=to_id and not n.deleted))
    or (to_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=to_id and not t.deleted))
    or (to_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=to_id and not b.deleted)))
);
