# DemoSAFETECHAndroid

Plantilla Android Studio adaptada como demo visual para SAFETECH y sus soluciones PASO.

## Qué incluye

- `MainActivity.java` como pantalla principal.
- `RecyclerView` en 2 columnas con tarjetas visuales.
- `MaterialToolbar` con búsqueda funcional en tiempo real.
- `BottomNavigationView` fijo con filtros por sección.
- Tema Material 3 DayNight.
- Recursos vectoriales propios, degradados XML y modo oscuro.
- Sin credenciales, sin backend y sin datos sensibles.

## Cómo abrir

1. Descomprime el ZIP.
2. Abre la carpeta del proyecto en Android Studio.
3. Espera la sincronización de Gradle.
4. Ejecuta en un emulador o dispositivo físico.

## Dónde modificar

- Datos del menú: `app/src/main/java/com/ivanbarajas/premiumdashboard/MainActivity.java`, método `configureData()`.
- Diseño general: `app/src/main/res/layout/activity_main.xml`.
- Diseño de tarjeta: `app/src/main/res/layout/item_dashboard.xml`.
- Colores y modo oscuro: `res/values/colors.xml` y `res/values-night/colors.xml`.
- Íconos y fondos: `res/drawable/`.

## Notas

El proyecto usa Java para que sea fácil de copiar, entender y adaptar. Puedes migrarlo luego a Kotlin o Jetpack Compose si decides crecer la app.
