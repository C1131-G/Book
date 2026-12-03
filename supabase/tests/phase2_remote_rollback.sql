begin;
select set_config('cnot.test.owner', (select id::text from auth.users order by created_at limit 1), true);
select set_config('request.jwt.claim.sub', current_setting('cnot.test.owner'), true);
set local role authenticated;
do $$
declare u uuid := current_setting('cnot.test.owner')::uuid; n uuid := gen_random_uuid(); t uuid := gen_random_uuid(); l uuid := gen_random_uuid(); c int;
begin
 if u is null then raise exception 'No test account'; end if;
 insert into public.cnot_notes(id,owner_id,title,updated_at_ms) values(n,u,'test note',1);
 insert into public.cnot_topics(id,owner_id,title,updated_at_ms) values(t,u,'test topic',1);
 insert into public.cnot_connections(id,owner_id,from_type,from_id,to_type,to_id,updated_at_ms) values(l,u,'note',n,'topic',t,1);
 select count(*) into c from public.cnot_connections where id=l;
 if c <> 1 then raise exception 'Owner cannot read connection'; end if;
 perform set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000001',true);
 select count(*) into c from public.cnot_topics where id=t;
 if c <> 0 then raise exception 'Other account can read topic'; end if;
 select count(*) into c from public.cnot_connections where id=l;
 if c <> 0 then raise exception 'Other account can read connection'; end if;
 begin
  insert into public.cnot_connections(id,owner_id,from_type,from_id,to_type,to_id,updated_at_ms)
   values(gen_random_uuid(),u,'note',n,'topic',t,1);
  raise exception 'Other account can insert connection';
 exception when insufficient_privilege then null; end;
 begin
  insert into public.cnot_connections(id,owner_id,from_type,from_id,to_type,to_id,updated_at_ms)
   values(gen_random_uuid(),'00000000-0000-0000-0000-000000000001','note',n,'topic',t,1);
  raise exception 'Other account can link another owner''s records';
 exception when insufficient_privilege then null; end;
end $$;
rollback;
