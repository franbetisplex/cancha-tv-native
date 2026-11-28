# Cancha TV (Android TV)

App nativa: partidos con sus señales y resultados, y canales de la lista M3U.
Todo se recorre con el mando a distancia.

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
