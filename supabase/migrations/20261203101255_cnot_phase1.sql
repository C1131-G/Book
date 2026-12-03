-- Cnot data is separate from the other applications in this Supabase project.
create table public.cnot_notes (
  id uuid primary key,
  owner_id uuid not null references auth.users(id) on delete cascade,
  title text not null default '', body text not null default '',
  group_name text not null default '', tags text not null default '', daily_date date,
  updated_at_ms bigint not null, deleted boolean not null default false,
  unique (owner_id, id), unique (owner_id, daily_date)
);
create table public.cnot_photos (
  id uuid primary key,
  owner_id uuid not null references auth.users(id) on delete cascade,
  note_id uuid not null,
  mime_type text not null, storage_path text not null,
  updated_at_ms bigint not null, deleted boolean not null default false,
  foreign key (owner_id, note_id) references public.cnot_notes(owner_id, id) on delete cascade,
  check (storage_path like owner_id::text || '/' || note_id::text || '/%')
);
create index cnot_photos_owner_note on public.cnot_photos(owner_id, note_id);
alter table public.cnot_notes enable row level security;
alter table public.cnot_photos enable row level security;
revoke all on public.cnot_notes, public.cnot_photos from anon, authenticated;
grant select, insert, update, delete on public.cnot_notes, public.cnot_photos to authenticated;
create policy cnot_notes_owner_select on public.cnot_notes for select to authenticated using ((select auth.uid()) = owner_id);
create policy cnot_notes_owner_insert on public.cnot_notes for insert to authenticated with check ((select auth.uid()) = owner_id);
create policy cnot_notes_owner_update on public.cnot_notes for update to authenticated using ((select auth.uid()) = owner_id) with check ((select auth.uid()) = owner_id);
create policy cnot_notes_owner_delete on public.cnot_notes for delete to authenticated using ((select auth.uid()) = owner_id);
create policy cnot_photos_owner_select on public.cnot_photos for select to authenticated using ((select auth.uid()) = owner_id);
create policy cnot_photos_owner_insert on public.cnot_photos for insert to authenticated with check ((select auth.uid()) = owner_id);
create policy cnot_photos_owner_update on public.cnot_photos for update to authenticated using ((select auth.uid()) = owner_id) with check ((select auth.uid()) = owner_id);
create policy cnot_photos_owner_delete on public.cnot_photos for delete to authenticated using ((select auth.uid()) = owner_id);
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('cnot-photos', 'cnot-photos', false, 10485760, array['image/jpeg','image/png','image/webp','image/heic','image/heif','image/gif'])
on conflict (id) do nothing;
create policy cnot_photo_read on storage.objects for select to authenticated using (bucket_id = 'cnot-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy cnot_photo_insert on storage.objects for insert to authenticated with check (bucket_id = 'cnot-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy cnot_photo_update on storage.objects for update to authenticated using (bucket_id = 'cnot-photos' and (storage.foldername(name))[1] = (select auth.uid())::text) with check (bucket_id = 'cnot-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy cnot_photo_delete on storage.objects for delete to authenticated using (bucket_id = 'cnot-photos' and (storage.foldername(name))[1] = (select auth.uid())::text);
