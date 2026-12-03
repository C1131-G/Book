begin;
select set_config('cnot.test.owner', (select id::text from auth.users order by created_at limit 1), true);
select set_config('cnot.test.note', gen_random_uuid()::text, true);
select set_config('request.jwt.claim.sub', current_setting('cnot.test.owner'), true);
set local role authenticated;
do $$
declare n uuid := current_setting('cnot.test.note')::uuid; u uuid := current_setting('cnot.test.owner')::uuid; c int;
begin
 if u is null then raise exception 'No test account'; end if;
 insert into public.cnot_notes(id, owner_id, title, updated_at_ms) values (n,u,'rls verification',1);
 select count(*) into c from public.cnot_notes where id=n;
 if c <> 1 then raise exception 'Owner cannot read own note'; end if;
 update public.cnot_notes set title='edited' where id=n;
 get diagnostics c = row_count;
 if c <> 1 then raise exception 'Owner cannot update note'; end if;
 begin
  update public.cnot_notes set owner_id='00000000-0000-0000-0000-000000000001' where id=n;
  raise exception 'Owner can reassign note';
 exception when insufficient_privilege then null; end;
 insert into storage.objects(bucket_id,name) values ('cnot-photos',u::text || '/' || n::text || '/test');
 perform set_config('request.jwt.claim.sub','00000000-0000-0000-0000-000000000001',true);
 select count(*) into c from public.cnot_notes where id=n;
 if c <> 0 then raise exception 'Other owner can read note'; end if;
 update public.cnot_notes set title='forbidden' where id=n;
 get diagnostics c = row_count;
 if c <> 0 then raise exception 'Other owner can update note'; end if;
 delete from public.cnot_notes where id=n;
 get diagnostics c = row_count;
 if c <> 0 then raise exception 'Other owner can delete note'; end if;
 select count(*) into c from storage.objects where bucket_id='cnot-photos' and name=u::text || '/' || n::text || '/test';
 if c <> 0 then raise exception 'Other owner can read photo'; end if;
 begin
  insert into public.cnot_notes(id, owner_id, title, updated_at_ms) values (gen_random_uuid(),u,'forbidden',1);
  raise exception 'Other owner can insert note';
 exception when insufficient_privilege then null; end;
end $$;
rollback;
