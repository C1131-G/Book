begin;
select set_config('cnot.test.owner', (select id::text from auth.users order by created_at limit 1), true);
select set_config('request.jwt.claim.sub', current_setting('cnot.test.owner'), true);
set local role authenticated;
do $$
declare u uuid := current_setting('cnot.test.owner')::uuid; n uuid := gen_random_uuid(); b uuid := gen_random_uuid(); b2 uuid := gen_random_uuid(); ch uuid := gen_random_uuid(); sess uuid := gen_random_uuid(); cover uuid := gen_random_uuid(); link uuid := gen_random_uuid(); c int; created bigint;
begin
 if u is null then raise exception 'No test account'; end if;
 insert into public.cnot_notes(id,owner_id,title,updated_at_ms,created_at_ms) values(n,u,'test note',123,123);
 insert into public.cnot_notes(id,owner_id,title,updated_at_ms) values(n,u,'legacy edit',456)
 on conflict(id) do update set title=excluded.title, updated_at_ms=excluded.updated_at_ms, created_at_ms=excluded.created_at_ms;
 select created_at_ms into created from public.cnot_notes where id=n;
 if created <> 123 then raise exception 'Legacy edit changed creation date'; end if;
 insert into public.cnot_books(id,owner_id,title,ownership,status,updated_at_ms) values(b,u,'test book','owned','reading',1),(b2,u,'other book','owned','unread',1);
 insert into public.cnot_chapters(id,owner_id,book_id,title,position,updated_at_ms) values(ch,u,b,'chapter',1,1);
 insert into public.cnot_reading_sessions(id,owner_id,book_id,chapter_id,read_date,updated_at_ms) values(sess,u,b,ch,'2026-12-03',1);
 insert into public.cnot_book_covers(id,owner_id,book_id,mime_type,storage_path,updated_at_ms) values(cover,u,b,'image/png',u::text||'/books/'||b::text||'/'||cover::text,1);
 insert into public.cnot_connections(id,owner_id,from_type,from_id,to_type,to_id,updated_at_ms) values(link,u,'book',b,'note',n,1);
 select count(*) into c from public.cnot_reading_sessions where id=sess;
 if c <> 1 then raise exception 'Owner cannot read session'; end if;
 begin
  insert into public.cnot_reading_sessions(id,owner_id,book_id,chapter_id,read_date,updated_at_ms) values(gen_random_uuid(),u,b2,ch,'2026-12-03',1);
  raise exception 'Wrong book accepted for chapter';
 exception when foreign_key_violation then null; end;
 perform set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000001',true);
 select count(*) into c from public.cnot_books where id=b;
 if c <> 0 then raise exception 'Other user can read book'; end if;
 select count(*) into c from public.cnot_reading_sessions where id=sess;
 if c <> 0 then raise exception 'Other user can read session'; end if;
 begin
  insert into public.cnot_connections(id,owner_id,from_type,from_id,to_type,to_id,updated_at_ms)
  values(gen_random_uuid(),'00000000-0000-0000-0000-000000000001','book',b,'note',n,1);
  raise exception 'Other user can link private records';
 exception when insufficient_privilege then null; end;
end $$;
rollback;
