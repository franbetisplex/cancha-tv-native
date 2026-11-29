# Cancha TV

App Android que muestra https://cancha-tv-copy-1a6419b3.base44.app/ a pantalla completa.

- Paquete: `com.canchatv.nativeapp`
- Versión: `1.23` (código 23)
- Formato: Android TV (mando a distancia)
- Color de fondo: `#0B0F0C`

## Compilar la APK

1. Sube esta carpeta al repositorio.
2. En GitHub abre la pestaña **Actions** y espera a que termine *Compilar APK*.
3. Descarga la APK desde **Artifacts**.

## Cambiar la web

Edita `START_URL` en `app/src/main/java/com/canchatv/nativeapp/MainActivity.java`.

## Firma de la versión de publicación

Define los secretos del repositorio `KEYSTORE_PATH`, `KEYSTORE_PASSWORD`, `KEY_ALIAS` y
`KEY_PASSWORD` y ejecuta `gradle assembleRelease`.
