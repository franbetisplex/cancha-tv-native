# Cancha TV (Android TV)

App nativa: partidos con sus señales y resultados, y canales de la lista M3U.
Todo se recorre con el mando a distancia.

## Versión

- Última: **v1.24** (versionCode 29) — [cancha-tv-native-v29.apk](https://github.com/franbetisplex/cancha-tv-native/releases/download/apk/cancha-tv-native-v29.apk)
- En M+ LaLiga se abre siempre la **Señal 4** y en DAZN LaLiga la señal numerada, marcada con ★; el resto de canales no cambia.
- Toda la app resuelve los nombres por el DNS de Cloudflare (**1.1.1.1**), en `CloudflareDns.java`.
- En el móvil se maneja con el dedo: partidos en vertical, canales en dos columnas, y en el reproductor barra táctil con volver, pausa, saltos y pantalla completa.

## Datos

En `app/src/main/java/com/canchatv/nativeapp/Config.java`:

- `STREAMS_URL`: lista M3U con los canales.
- `MATCHES_URL`: JSON con los partidos.

Formato del JSON de partidos:

```json
[
  {
    "competition": "LaLiga EA Sports",
    "time": "16:15",
    "home": "Malaga",
    "away": "Athletic Club",
    "status": "scheduled",
    "homeScore": null,
    "awayScore": null,
    "signals": [
      { "name": "DAZN", "url": "https://.../dazn.m3u8" },
      { "name": "LaLiga TV Bar", "url": "https://.../bar.m3u8" }
    ]
  }
]
```

Si el partido ya se ha jugado, pon `homeScore` y `awayScore` con el resultado.
