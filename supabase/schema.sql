-- Esquema de J.C. Mantenimiento para Supabase.
-- Regla central: cada usuario pertenece a UNA sola empresa y solo ve los datos de esa empresa.
-- Los colegios son compartidos (todas las empresas trabajan en los mismos).
-- Pegar completo en Supabase > SQL Editor > Run.

create table public.empresas (
  id uuid primary key default gen_random_uuid(),
  nombre text not null,                 -- "J.C. Mantenimiento"
  nit text,
  representante text,                   -- quien firma las cotizaciones
  cargo text default 'Representante legal',
  regimen text,                         -- "Persona natural - declarante de renta"
  telefono text,
  forma_pago text default 'Transferencia electrónica',
  created_at timestamptz default now()
);

-- Une cada usuario (auth.users) con su empresa. Un usuario, una empresa: no se puede cambiar desde la app.
create table public.perfiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  empresa_id uuid not null references public.empresas(id) on delete restrict,
  usuario text not null unique
);

create table public.colegios (
  id uuid primary key default gen_random_uuid(),
  nombre text not null unique,
  nit text,
  sigla text,
  activo boolean default true
);

-- Lista de precios propia de cada empresa (privada).
create table public.items_precio (
  id uuid primary key default gen_random_uuid(),
  empresa_id uuid not null references public.empresas(id) on delete cascade,
  descripcion text not null,
  unidad text default 'und',
  valor_unitario numeric(14,2) not null default 0,
  updated_at timestamptz default now()
);

create table public.cotizaciones (
  id uuid primary key default gen_random_uuid(),
  empresa_id uuid not null references public.empresas(id) on delete cascade,
  colegio_id uuid not null references public.colegios(id),
  fecha date not null default current_date,
  titulo text not null,                 -- "Ornamentación Ágora"
  introduccion text default 'De acuerdo a su amable solicitud, me permito cotizar los siguientes trabajos:',
  estado text not null default 'borrador' check (estado in ('borrador','enviada','aprobada','rechazada')),
  created_at timestamptz default now()
);

create table public.cotizacion_items (
  id uuid primary key default gen_random_uuid(),
  cotizacion_id uuid not null references public.cotizaciones(id) on delete cascade,
  orden int not null default 1,
  cantidad numeric(12,2) not null default 1,
  unidad text default 'und',
  descripcion text not null,
  valor_unitario numeric(14,2) not null default 0
);

-- Lo que la persona va contando durante el día (texto o voz transcrita) con ubicación.
create table public.bitacora (
  id uuid primary key default gen_random_uuid(),
  empresa_id uuid not null references public.empresas(id) on delete cascade,
  colegio_id uuid references public.colegios(id),
  momento timestamptz not null default now(),
  texto text not null,
  lat double precision,
  lng double precision
);

-- Fotos de antes y después. El archivo va en Storage (bucket "fotos"), carpeta = empresa_id.
create table public.fotos (
  id uuid primary key default gen_random_uuid(),
  empresa_id uuid not null references public.empresas(id) on delete cascade,
  colegio_id uuid not null references public.colegios(id),
  trabajo text not null,                -- "Cubiertas", "Pintura patio interno"
  tipo text not null check (tipo in ('antes','despues')),
  descripcion text,
  storage_path text not null,
  momento timestamptz not null default now(),
  lat double precision,
  lng double precision
);

-- Empresa del usuario que hace la consulta.
create or replace function public.mi_empresa() returns uuid
language sql stable security definer set search_path = public as $$
  select empresa_id from public.perfiles where user_id = auth.uid()
$$;

-- Permisos explícitos (el proyecto se crea SIN "Grant API access to new tables automatically").
-- Solo usuarios con sesión (authenticated); los anónimos no tocan nada. RLS decide qué filas ve cada empresa.
revoke all on all tables in schema public from anon;
grant select, update on public.empresas to authenticated;
grant select on public.perfiles, public.colegios to authenticated;
grant select, insert, update, delete on public.items_precio, public.cotizaciones, public.cotizacion_items,
  public.bitacora, public.fotos to authenticated;
revoke execute on function public.mi_empresa() from public, anon;
grant execute on function public.mi_empresa() to authenticated;

alter table public.empresas         enable row level security;
alter table public.perfiles         enable row level security;
alter table public.colegios         enable row level security;
alter table public.items_precio     enable row level security;
alter table public.cotizaciones     enable row level security;
alter table public.cotizacion_items enable row level security;
alter table public.bitacora         enable row level security;
alter table public.fotos            enable row level security;

create policy "ver mi empresa"    on public.empresas for select to authenticated using (id = public.mi_empresa());
create policy "editar mi empresa" on public.empresas for update to authenticated using (id = public.mi_empresa()) with check (id = public.mi_empresa());
create policy "ver mi perfil"     on public.perfiles for select to authenticated using (user_id = auth.uid());
-- Sin políticas de insert/update en perfiles: solo el administrador asigna usuarios a empresas.
create policy "colegios para todos" on public.colegios for select to authenticated using (true);

create policy "mis precios"      on public.items_precio for all to authenticated using (empresa_id = public.mi_empresa()) with check (empresa_id = public.mi_empresa());
create policy "mis cotizaciones" on public.cotizaciones for all to authenticated using (empresa_id = public.mi_empresa()) with check (empresa_id = public.mi_empresa());
create policy "items de mis cotizaciones" on public.cotizacion_items for all to authenticated
  using (exists (select 1 from public.cotizaciones c where c.id = cotizacion_id and c.empresa_id = public.mi_empresa()))
  with check (exists (select 1 from public.cotizaciones c where c.id = cotizacion_id and c.empresa_id = public.mi_empresa()));
create policy "mi bitacora" on public.bitacora for all to authenticated using (empresa_id = public.mi_empresa()) with check (empresa_id = public.mi_empresa());
create policy "mis fotos"   on public.fotos    for all to authenticated using (empresa_id = public.mi_empresa()) with check (empresa_id = public.mi_empresa());

-- Storage: bucket privado "fotos"; cada empresa solo toca su carpeta (fotos/<empresa_id>/...).
insert into storage.buckets (id, name, public) values ('fotos', 'fotos', false) on conflict do nothing;
create policy "fotos de mi empresa" on storage.objects for all to authenticated
  using (bucket_id = 'fotos' and (storage.foldername(name))[1] = public.mi_empresa()::text)
  with check (bucket_id = 'fotos' and (storage.foldername(name))[1] = public.mi_empresa()::text);

-- Colegios actuales (sacados de las cotizaciones y cuentas de cobro).
insert into public.colegios (nombre, nit, sigla) values
  ('COLEGIO ALFONSO LOPEZ MICHELSEN IED', '900.179.332-4', 'ALM'),
  ('COLEGIO ORLANDO HIGUITA ROJAS IED', null, 'OHR'),
  ('COLEGIO ARBORIZADORA BAJA IED', null, null),
  ('COLEGIO GERMAN ARCINIEGAS IED', null, null),
  ('COLEGIO VILLAS DEL PROGRESO IED', null, null),
  ('COLEGIO MARIA CURREA MANRIQUE IED', null, null),
  ('COLEGIO LEONARDO POSADA IED', null, null)
on conflict (nombre) do nothing;

-- Primera empresa (cambia estos datos de ejemplo por los reales antes de correrlo).
insert into public.empresas (nombre, nit, representante, regimen)
values ('Mi Empresa', '000.000.000-0', 'Nombre del representante', 'Persona natural - declarante de renta');

-- PARA CREAR UN USUARIO DE EMPRESA:
-- 1) Supabase > Authentication > Users > Add user > Create new user.
--    Correo: <usuario>@empresas.jcm.app (ej. jcmantenimiento@empresas.jcm.app), contraseña, marcar "Auto Confirm User".
-- 2) Ligarlo a su empresa:
-- insert into public.perfiles (user_id, empresa_id, usuario)
-- select u.id, e.id, 'jcmantenimiento' from auth.users u, public.empresas e
-- where u.email = 'jcmantenimiento@empresas.jcm.app' and e.nombre = 'Mi Empresa';
