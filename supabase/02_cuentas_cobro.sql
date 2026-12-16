-- Cuentas de cobro (documento equivalente) de cada empresa.
-- Pegar completo en Supabase > SQL Editor > Run (una sola vez).

create table public.cuentas_cobro (
  id uuid primary key default gen_random_uuid(),
  empresa_id uuid not null references public.empresas(id) on delete cascade,
  colegio_id uuid not null references public.colegios(id),
  numero int not null,                    -- el consecutivo: 19 -> "No. 19-2026"
  anio int not null,
  fecha date not null default current_date,
  valor numeric(14,2) not null,
  concepto text not null,
  cotizacion_id uuid references public.cotizaciones(id) on delete set null,
  created_at timestamptz default now(),
  unique (empresa_id, anio, numero)       -- no se puede repetir un número en el mismo año
);

alter table public.cuentas_cobro enable row level security;
grant select, insert, update, delete on public.cuentas_cobro to authenticated;
create policy "mis cuentas de cobro" on public.cuentas_cobro for all to authenticated
  using (empresa_id = public.mi_empresa()) with check (empresa_id = public.mi_empresa());

-- NIT de los colegios (sacados de las cuentas de cobro de 2026).
update public.colegios set nit = '900.179.332-4' where nombre = 'COLEGIO ALFONSO LOPEZ MICHELSEN IED';
update public.colegios set nit = '900.211.563-5' where nombre = 'COLEGIO GERMAN ARCINIEGAS IED';
update public.colegios set nit = '830.024.976-8' where nombre = 'COLEGIO ARBORIZADORA BAJA IED';
update public.colegios set nit = '900.174.479-5' where nombre = 'COLEGIO ORLANDO HIGUITA ROJAS IED';
update public.colegios set nit = '901.795.372-4' where nombre = 'COLEGIO MARIA CURREA MANRIQUE IED';

-- Texto que va debajo de la firma en la cuenta de cobro.
update public.empresas set regimen = 'PERSONA NATURAL -DECLARANTE DE RENTA' where nombre = 'Mi Empresa';
