# Videotutoriales de NotiPay

Cómo se construye cada videotutorial de la app. La serie son videos cortos, uno por flujo (configuración inicial,
historial, capturar una transacción, etc.), en español peruano, con una sola voz, grabados en un celular real en
vertical y con subtítulos quemados. Esta guía explica el método; cada tutorial vive en su propia carpeta copiada de
`_plantilla/`.

## Serie

| # | Carpeta | Video | Para quién |
| - | ------- | ----- | ---------- |
| 1 | `implementar-backend/` | Conecta NotiPay a tu backend: el contrato, el código de ejemplo, el prompt para IA, un pago de prueba que llega al backend y cómo avisar en tiempo real (webhook, WebSocket, push con Firebase) | Quien programa el backend |
| 2 | `configuracion-inicial/` | Configura NotiPay en tu celular: presentación, acceso a notificaciones, batería, URL y token, captura encendida y pago de prueba | Quien usa la app |

En los videos el pago es simulado: el de Config > «Enviar pago de prueba», difuminado en el montaje y presentado como
tal en la narración.

## Formato

- Resolución: vertical 1080x1920 (pantalla de celular), 25 fps.
- Idioma y voz: es-PE, una sola voz para toda la serie (ver «Voz»).
- Subtítulos quemados (siempre), más los archivos `.srt`/`.vtt` por si se publican aparte.
- Duración por video: corto, un flujo por video.

## Flujo de producción (cinco pasos)

1. **Guion** (`guion.md`): se describe el flujo real de la app, pantalla por pantalla, y la narración frase por frase.
   La narración manda: primero se escribe lo que se va a decir y recién después se graba la pantalla calzada a esa voz.
2. **Narración** (`narracion-tts.txt` → `narracion.mp3`): el texto se convierte a voz con ElevenLabs
   (`eleven_multilingual_v2`, es-PE). Al generar, pide los tiempos («with timestamps»); `tiempos_a_cues.py` los pasa
   a `cues.json`. Se escucha, y si no convence se regenera.
3. **Grabación** (`grabacion.mp4`): se graba la pantalla del celular siguiendo el guion, calzando cada acción al
   momento en que la voz la menciona (acción en el segundo T de la narración → se hace en pantalla en ese momento).
4. **Subtítulos** (`cues.json` → `subtitulos.srt`/`.vtt`): `make_subs.py` arma los subtítulos desde `cues.json`.
5. **Montaje** (`montage.sh`): une la grabación (a 25 fps) con la narración, aplica los efectos de `efectos.json`
   (difuminar zonas, láminas a pantalla completa) y quema los subtítulos; sale el `.mp4` final.

## Estructura de carpetas

```
docs/videos/
  README.md            # esta guía
  _plantilla/          # se copia por cada tutorial
    guion.md
    narracion-tts.txt
    cues.json
    make_subs.py
    montage.sh
    efectos.py         # filtro del montaje: difuminados, láminas y subtítulos (lee efectos.json si existe)
    tiempos_a_cues.py  # tiempos de la narración generada → cues.json
    receta.md
  <nombre-del-tutorial>/   # p. ej. configuracion-inicial/
```

Por cada tutorial: `cp -r _plantilla <nombre-del-tutorial>`, se llena `guion.md`, `narracion-tts.txt` y `cues.json`, se
deja la narración como `narracion.mp3` y la grabación como `grabacion.mp4` dentro de esa carpeta, y se corre el montaje.
Los `.mp4` y `.mp3` pesados no se suben al repositorio (ver `.gitignore`); en el repo quedan el guion, la receta, los
`cues.json`, los scripts y los `.srt`/`.vtt`.

## Voz

- Una sola voz para toda la serie, es-PE, modelo `eleven_multilingual_v2`.
- Por defecto David (voice_id `qRUgOhnxGASxirG4fKjv`); alternativa Pamela (`pmruOMcxgUotq2bYO5Ne`). El voice_id se pone
  arriba de cada `receta.md`.
- Los voice_id solo salen de `creative_list_voices` o de quien produce; nunca se inventan.

## Dicción (texto que recibe la voz)

- El texto para la voz puede diferir del subtítulo, para que suene bien.
- «NotiPay»: confirma cómo lo pronuncia la voz; si lo lee mal, escríbelo fonético en el texto TTS (p. ej. «Notipéi») y
  deja «NotiPay» en el subtítulo.
- «Yape»: debe sonar «Yá-pe»; si hace falta, escríbelo «Yape» igual y verifica la toma.
- Montos y números: escríbelos como se dicen («cien soles con cincuenta» suele sonar mejor que «S/ 100.50»).
- Verbos de acción en táctil: «toca», «desliza», «mantén presionado» (no «haz clic»).
- Tras «toca», el nombre del botón sin comillas en el texto TTS; en el subtítulo sí con mayúscula o comillas.

## Subtítulos

- Muestran el nombre y los botones tal como se ven en pantalla.
- `make_subs.py` parte las frases largas (máximo configurable) y aplica un desfase igual al del audio en el montaje.
- `narracion-tts.txt` lleva una frase por línea, en el mismo orden que `cues.json`: así `tiempos_a_cues.py` sabe qué
  tiempos van con cada subtítulo.
- Tamaño y posición en `efectos.py` (`FontSize`, `MarginV`). `MarginV` se mide en la escala de 288 líneas de libass:
  60 deja el subtítulo a unos 400 px del borde de abajo, sobre la barra de navegación y fuera de los botones de las
  redes sociales.

## Grabación en el celular (lo hace quien produce)

- Instala la app en el equipo (p. ej. un Huawei Y9) y graba la pantalla en vertical con el grabador del teléfono o con
  `adb screenrecord --size 1080x1920 /sdcard/grab.mp4` (luego `adb pull /sdcard/grab.mp4 grabacion.mp4`).
- Antes de grabar: limpia la barra de notificaciones (si usas «No molestar», deja a NotiPay como excepción), oculta
  datos personales de la barra de estado, sube el brillo, y usa **datos de prueba**: el pago de Config > «Enviar pago
  de prueba» (se difumina en el montaje), un token y una URL de prueba. Nunca token real, monto real de terceros, ni la
  URL de producción en pantalla.
- Calza las acciones a la narración: deja la pantalla quieta un segundo al inicio (sirve de ancla para recortar el
  arranque con `TRIM` en el montaje).

## Montaje

Dentro de la carpeta del tutorial, con `narracion.mp3` y `grabacion.mp4` presentes:

```bash
# TRIM = segundos a recortar del inicio de la grabación (lo que tarda en empezar la acción). Ajusta y reejecuta.
TRIM=1.5 ./montage.sh
```

Sale `<nombre-del-tutorial>.mp4` (1080x1920, 25 fps, subtítulos quemados) y los `subtitulos.srt`/`.vtt`.

Efectos (opcional): `efectos.json` en la carpeta del tutorial; el formato está al inicio de `efectos.py`. Los tiempos
pueden ir en segundos o por número de cue (`"fin 23"`, `"inicio 28 -0.2"`), y así siguen a la narración. Para ubicar
una zona a difuminar, `CUADRO=<segundo de la narración> TRIM=1.5 ./montage.sh` guarda ese cuadro en `cuadro.png`.

## Reglas

- Nada de datos reales (token, URL de producción, montos o nombres de terceros). Solo datos de prueba.
- Sin emojis ni adornos en el guion, la narración ni los subtítulos que se escriben aquí.
- Español peruano con tildes.
- Un flujo por video; la serie va de lo básico (configuración) a lo avanzado.

## Checklist por tutorial

- [ ] `guion.md` con el flujo real y la narración frase por frase.
- [ ] `narracion-tts.txt` revisado (dicción) y `narracion.mp3` generado y aprobado.
- [ ] `cues.json` con los tiempos por frase (`tiempos_a_cues.py` con los tiempos de la narración).
- [ ] `efectos.json` revisado con `cuadro.png`, si el video difumina algo o usa láminas.
- [ ] `grabacion.mp4` en vertical, con datos de prueba, calzada a la voz.
- [ ] Montaje corrido y revisado (subtítulos legibles, audio sincronizado).
- [ ] En el repo: guion, receta, `cues.json`, scripts y `.srt`/`.vtt` (sin los pesados).
