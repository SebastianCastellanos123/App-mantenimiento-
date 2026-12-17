-- AGREGAR UNA EMPRESA NUEVA (plantilla: copiar, cambiar los datos y correr en Supabase > SQL Editor).
-- Cada empresa entra con su propio usuario y solo ve lo suyo (cotizaciones, fotos, bitácora,
-- cuentas de cobro, gastos y lista de precios). Los colegios sí son compartidos.
-- Nunca se arman cotizaciones de varias empresas para un mismo proceso.
--
-- PASO 1 (en el panel, no aquí): Authentication > Users > Add user > Create new user
--   Correo:      <usuario>@empresas.jcm.app      (ej. pintoresrojas@empresas.jcm.app)
--   Contraseña:  la que se le va a dar a la empresa
--   Marcar "Auto Confirm User".
--   En la app la empresa entra solo con <usuario> (sin el @...) y esa contraseña.
--
-- PASO 2: cambiar los datos de abajo y correr este archivo completo.

-- (si se corre dos veces no duplica la empresa)
insert into public.empresas (nombre, nit, representante, cargo, regimen)
select
  'Nombre de la empresa',                       -- sale en la cotización y en la cuenta de cobro
  '000.000.000-0',                              -- NIT
  'Nombre de quien firma',                      -- representante (firma de cotizaciones y cuentas)
  'Representante legal',                        -- cargo
  'PERSONA NATURAL -DECLARANTE DE RENTA'        -- régimen (sale abajo en la cuenta de cobro); o null
where not exists (select 1 from public.empresas where nombre = 'Nombre de la empresa');

insert into public.perfiles (user_id, empresa_id, usuario)
select u.id, e.id, 'usuario'                    -- el mismo <usuario> del paso 1
from auth.users u, public.empresas e
where u.email = 'usuario@empresas.jcm.app'     -- el correo del paso 1
  and e.nombre = 'Nombre de la empresa';        -- el mismo nombre de arriba

-- PASO 3: revisar que quedó ligada (debe salir una fila con el usuario y su empresa).
select p.usuario, e.nombre, e.nit
from public.perfiles p join public.empresas e on e.id = p.empresa_id
where p.usuario = 'usuario';

-- Notas:
-- * Un insert siempre dice "No rows returned": es normal; el select del paso 3 es la prueba.
-- * "duplicate key" en perfiles = ese usuario ya estaba ligado; no pasa nada.
-- * El nombre de la empresa tiene que ser distinto al de las que ya existen.
-- * La empresa nueva empieza con la lista de precios vacía: se llena sola con lo que vaya cotizando.
--   NO copiarle los precios de otra empresa.
-- * Su primera cuenta de cobro sale con el No. 1 del año; si ya venía con otro consecutivo,
--   lo cambia a mano en la primera (después sigue sola).
-- * Para corregir datos después: update public.empresas set nit = '...' where nombre = '...';
