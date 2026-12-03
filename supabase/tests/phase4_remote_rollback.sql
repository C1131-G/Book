begin;
select set_config('cnot.test.owner', (select id::text from auth.users order by created_at limit 1), true);
select set_config('request.jwt.claim.sub', current_setting('cnot.test.owner'), true);
set local role authenticated;
do $$
declare u uuid := current_setting('cnot.test.owner')::uuid; n uuid := gen_random_uuid(); b uuid := gen_random_uuid(); e uuid := gen_random_uuid(); c int;
begin
 insert into public.cnot_notes(id,owner_id,title,updated_at_ms,created_at_ms,deleted) values(n,u,'Trash note',1,1,true);
 insert into public.cnot_books(id,owner_id,title,ownership,status,updated_at_ms,deleted) values(b,u,'Trash book','owned','unread',1,true);
 insert into public.cnot_connections(id,owner_id,from_type,from_id,to_type,to_id,updated_at_ms) values(e,u,'book',b,'note',n,1);
 select count(*) into c from public.cnot_connections where id=e;
 if c <> 1 then raise exception 'Owner cannot preserve trash link'; end if;
 perform set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000001',true);
 select count(*) into c from public.cnot_connections where id=e;
 if c <> 0 then raise exception 'Other owner can read trash link'; end if;
 begin
  insert into public.cnot_connections(id,owner_id,from_type,from_id,to_type,to_id,updated_at_ms)
  values(gen_random_uuid(),'00000000-0000-0000-0000-000000000001','book',b,'note',n,1);
  raise exception 'Other owner can link trash';
 exception when insufficient_privilege then null; end;
end $$;
rollback;
