# Receta: videotutorial «<NOMBRE DEL FLUJO>»

Cómo se produjo este video, para rehacerlo igual. Sigue la guía general de `../README.md`.

- Voz: <David `qRUgOhnxGASxirG4fKjv` / Pamela `pmruOMcxgUotq2bYO5Ne`>, es-PE, `eleven_multilingual_v2`.
- Entregables: `<nombre-del-tutorial>.mp4` (1080x1920, 25 fps) y `subtitulos.srt`/`.vtt`. El `.mp4` y el
  `narracion.mp3` no se suben al repositorio.

## Pasos

1. **Guion** (`guion.md`): flujo real y narración frase por frase.
2. **Narración**: genera `narracion.mp3` desde `narracion-tts.txt` con ElevenLabs (voz de arriba). Escucha y verifica
   la pronunciación de «NotiPay» y «Yape»; si suena mal, ajusta el texto TTS (fonético) y regenera.
3. **cues.json**: guarda los tiempos por palabra de la narración en `tiempos.json` (la respuesta «with timestamps» de
   ElevenLabs, o una transcripción de `narracion.mp3` con tiempos por palabra) y corre
   `python3 tiempos_a_cues.py tiempos.json`: pone el inicio y el fin reales de cada frase.
4. **Grabación** (`grabacion.mp4`): en el celular, vertical, con datos de prueba, calzada a la voz; deja la pantalla
   quieta un segundo al inicio.
5. **Efectos** (si el guion los pide): ubica cada zona con `CUADRO=<segundo de la narración> TRIM=<...> ./montage.sh`,
   que guarda `cuadro.png` (1080x1920), y anota los tiempos y coordenadas en `efectos.json` (formato en `efectos.py`).
6. **Montaje**: `TRIM=<segundos a recortar del inicio> ./montage.sh`. Ajusta `TRIM` y, si hace falta, el `FontSize` y
   el `MarginV` de los subtítulos (en `efectos.py`) mirando el resultado.

## Notas

- Nada de datos reales (token, URL de producción, montos o nombres de terceros).
- Si cambia una pantalla de la app, actualiza el guion y regraba ese tramo.
