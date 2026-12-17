# JC Mantenimiento

App Android para un contratista de mantenimiento de planta física que trabaja en colegios públicos de Bogotá. Reemplaza el trabajo que hacía a mano en Excel y Word: **cotizaciones, informes de fotos de antes y después, bitácora diaria con ubicación, cuentas de cobro y el resumen del año para el contador**, desde el celular y en obra, incluso sin señal.

La hice para el negocio de mi papá, a partir de sus archivos reales: los documentos que genera la app copian celda por celda los formatos que él ya usaba con los colegios.

![Pantallas de la app](docs/capturas/vitrina.png)

> *English summary:* Android app (Kotlin + Jetpack Compose + Supabase) for a building-maintenance contractor working for public schools in Bogotá. It generates quotes and invoices as Excel or PDF files and before/after photo reports as Word files, keeps a daily work log with GPS and voice dictation, and works offline with automatic sync. Multi-company with per-company data isolation enforced by Postgres Row Level Security.

## Qué hace

| | |
|---|---|
| **Cotizaciones en Excel o PDF** | Ítems con cantidad y valor, totales con fórmulas y el formato exacto de la empresa. Se envían por WhatsApp o correo. Se pueden duplicar a otro colegio. |
| **Escribir o decirlo normal** | "Hoy instalé un bombillo en el salón 5" → *"Suministro e instalación de bombillo en el salón 5"*. Sin IA: un diccionario armado con la forma de escribir de la empresa, más sugerencias de trabajos ya cotizados con su precio. |
| **Fotos antes y después** | Cámara o galería; las fotos se comprimen (1600 px), llevan marcada la fecha y hora en que se tomaron, el colegio y el trabajo (evidencia), y salen dos informes en Word listos para el colegio. |
| **Bitácora del día** | Escrita o dictada por voz, con hora y GPS. Las notas del día se pueden pasar a una cotización. Recordatorio diario a las 5 p. m. |
| **Cuentas de cobro** | Consecutivo del año, valor escrito en letras ("Cinco millones noventa mil pesos (5.090.000) Mcte") y Excel o PDF con el formato de documento equivalente. |
| **Gastos (opcional)** | Materiales, ayudantes, transporte… ligados a una cotización para ver cuánto queda de cada trabajo. |
| **Resumen** | Hoy, semana, mes o año, por colegio: cuánto se cotizó, cuánto se cobró y qué se hizo; se comparte como mensaje de WhatsApp. Además, el **Excel del año para el contador** (por colegio, por mes, cuentas, cotizaciones y gastos, con fórmulas). |
| **Sin internet** | En los colegios a veces no hay señal: notas, fotos y cotizaciones quedan en el celular y se suben solas cuando vuelve la conexión, con su hora original. |
| **Varias empresas** | Cada empresa entra con su usuario y solo ve sus datos. |
| **Guía integrada** | 12 temas con pasos; el botón ? de cada pantalla abre la ayuda de esa parte. |

<p>
  <img src="docs/capturas/convertir.png" width="220" alt="Convertir una frase en un ítem de cotización">
  <img src="docs/capturas/sin-internet.png" width="220" alt="Cotización guardada sin internet">
  <img src="docs/capturas/tutorial.png" width="220" alt="Tutorial de bienvenida">
</p>

## Cómo está hecha

- **Kotlin + Jetpack Compose** (Material 3), una sola Activity con navegación por estado y un ViewModel.
- **Supabase** como backend: Postgres, Auth (usuario y contraseña) y Storage para las fotos. La app habla con su API REST con OkHttp, sin SDK.
- **Aislamiento por empresa en la base de datos**: cada tabla tiene Row Level Security con una función `mi_empresa()`; aunque alguien modifique la app, no puede leer datos de otra empresa. Esquema en [`supabase/`](supabase/).
- **Excel y Word generados a mano**: un `.xlsx` y un `.docx` son archivos zip con XML; la app los escribe directamente (estilos, bordes, celdas combinadas, fórmulas, imágenes), sin Apache POI ni otras librerías pesadas. Los **PDF** se dibujan con el `PdfDocument` de Android, con paginación.
- **Modo sin conexión**: copia local de lo descargado y una cola persistente de operaciones que se sincroniza al recuperar la red (`ConnectivityManager`), con ids locales que se mapean a las del servidor para no duplicar.
- **Convertidor de frases** con pruebas unitarias (`app/src/test`).
- **WorkManager** para el recordatorio diario, **R8** en la versión final (≈1,9 MB) y firma propia.

## Correrla

1. Crea un proyecto en [Supabase](https://supabase.com) y corre en el SQL Editor, en orden, `supabase/schema.sql`, `02_cuentas_cobro.sql`, `04_colegios_y_sin_internet.sql` y `05_gastos.sql` (cambia los datos de ejemplo de la empresa).
2. Crea un usuario en *Authentication* (`<usuario>@empresas.jcm.app`) y lígalo a la empresa con la plantilla `supabase/06_nueva_empresa.sql` (sirve para cada empresa nueva).
3. Crea `local.properties` en la raíz:
   ```properties
   sdk.dir=C\:\\ruta\\al\\Android\\Sdk
   supabase.url=https://<tu-proyecto>.supabase.co
   supabase.publishableKey=sb_publishable_...
   ```
4. `./gradlew assembleDebug` e instala `app/build/outputs/apk/debug/app-debug.apk`.

## Sobre este repositorio

- Es una **vitrina**: no incluye datos reales de la empresa ni de los colegios más allá de sus nombres públicos, ni la llave de firma, ni las claves del servidor. Las capturas usan datos de prueba.
- **Construida con Claude Code.** Yo definí qué necesitaba el negocio, revisé los formatos con los archivos reales y tomé las decisiones de producto; el código lo escribió Claude siguiendo esas decisiones y lo probamos juntos en el emulador.

Sebastián Castellanos
