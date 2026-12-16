-- 1) Agregar y editar colegios desde la app (no borrar). Los colegios son compartidos por todas las empresas.
-- 2) La bitácora y las fotos guardan la hora real en que se hicieron aunque se suban después (modo sin internet):
--    la app ya manda "momento"; esto solo asegura que el valor por defecto siga siendo la hora del servidor.
-- Pegar completo en Supabase > SQL Editor > Run (una sola vez).

grant insert, update on public.colegios to authenticated;
create policy "agregar colegios" on public.colegios for insert to authenticated with check (true);
create policy "editar colegios"  on public.colegios for update to authenticated using (true) with check (true);
