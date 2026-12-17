-- Gastos por trabajo (opcional en la app): materiales, ayudantes, transporte...
-- Sirven para ver la ganancia (lo cobrado menos lo gastado). Cada empresa ve solo los suyos.
-- Pegar completo en Supabase > SQL Editor > Run (una sola vez).

create table public.gastos (
  id            uuid primary key default gen_random_uuid(),
  empresa_id    uuid not null references public.empresas(id) on delete cascade,
  colegio_id    uuid not null references public.colegios(id),
  cotizacion_id uuid references public.cotizaciones(id) on delete set null,
  fecha         date not null default current_date,
  tipo          text not null default 'materiales',
  descripcion   text not null,
  valor         numeric(14,2) not null check (valor >= 0),
  created_at    timestamptz not null default now()
);
create index gastos_empresa_fecha on public.gastos (empresa_id, fecha);
create index gastos_colegio on public.gastos (colegio_id);

grant select, insert, update, delete on public.gastos to authenticated;
alter table public.gastos enable row level security;
create policy "mis gastos" on public.gastos for all to authenticated
  using (empresa_id = public.mi_empresa()) with check (empresa_id = public.mi_empresa());
