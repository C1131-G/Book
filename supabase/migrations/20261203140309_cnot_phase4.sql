-- Keep links while an owned item is in recoverable trash.
drop policy cnot_connections_insert on public.cnot_connections;
drop policy cnot_connections_update on public.cnot_connections;
create policy cnot_connections_insert on public.cnot_connections for insert to authenticated with check (
  (select auth.uid()) = owner_id
  and ((from_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=from_id))
    or (from_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=from_id))
    or (from_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=from_id)))
  and ((to_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=to_id))
    or (to_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=to_id))
    or (to_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=to_id)))
);
create policy cnot_connections_update on public.cnot_connections for update to authenticated using ((select auth.uid()) = owner_id) with check (
  (select auth.uid()) = owner_id
  and ((from_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=from_id))
    or (from_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=from_id))
    or (from_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=from_id)))
  and ((to_type='note' and exists(select 1 from public.cnot_notes n where n.owner_id=cnot_connections.owner_id and n.id=to_id))
    or (to_type='topic' and exists(select 1 from public.cnot_topics t where t.owner_id=cnot_connections.owner_id and t.id=to_id))
    or (to_type='book' and exists(select 1 from public.cnot_books b where b.owner_id=cnot_connections.owner_id and b.id=to_id)))
);
