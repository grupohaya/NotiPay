# Receta: videotutorial «Configura NotiPay en tu celular»

Cómo se produce este video, para rehacerlo igual. Sigue la guía general de `../README.md`.

- Voz: David `qRUgOhnxGASxirG4fKjv`, es-PE, `eleven_multilingual_v2`.
- Entregables: `configuracion-inicial.mp4` (1080x1920, 25 fps) y `subtitulos.srt`/`.vtt`. El `.mp4` y el
  `narracion.mp3` no se suben al repositorio.

## Backend de prueba para la grabación

El ejemplo PHP del repositorio (PHP 8.1 o superior, con `pdo_sqlite`), con el token y el nombre de prueba. Desde la
raíz del repositorio:

```bash
mkdir -p /tmp/notipay-demo && cp docs/integracion/ejemplos/php.php /tmp/notipay-demo/
cd /tmp/notipay-demo
NOTIPAY_TOKEN=token-de-prueba-notipay NOTIPAY_NAME="Negocio de Prueba" php -S 0.0.0.0:8080 php.php
```

Para que el celular lo alcance, una de dos:

- **Túnel HTTPS temporal** (recomendado: en pantalla se ve una URL como la de un backend real). En otra terminal:
  `cloudflared tunnel --url http://localhost:8080`, y en NotiPay `https://<la-que-te-dé>.trycloudflare.com/notipay`.
  La URL cambia cada vez y deja de existir al cerrar el túnel.
- **Por adb** (cable o depuración inalámbrica): `adb reverse tcp:8080 tcp:8080`, y en NotiPay
  `http://127.0.0.1:8080/notipay`. Evita el firewall de la PC: con la IP de la PC en la red local, el celular no llegó
  al puerto 8080 en la prueba del 18/12/2026.

Para ver lo que llegó al backend:

```bash
cd /tmp/notipay-demo
php -r 'foreach ((new PDO("sqlite:pagos.sqlite"))->query("select monto, persona, app_source from notipay_pagos")->fetchAll(PDO::FETCH_NUM) as $r) echo implode(" | ", $r), "\n";'
```

Al terminar, cierra el servidor y el túnel (Ctrl+C) y, si usaste adb, `adb reverse --remove tcp:8080`.

## Pasos

1. **Guion** (`guion.md`): flujo real y narración frase por frase. Si cambias una frase, cámbiala en
   `narracion-tts.txt`, `cues.json` y la tabla del guion (misma posición en los tres).
2. **Narración**: genera `narracion.mp3` desde `narracion-tts.txt` con ElevenLabs (voz de arriba), pidiendo los
   tiempos por carácter («with timestamps»). Escucha y verifica la tabla de dicción del guion; si algo suena mal,
   ajusta el texto de la voz y regenera.
3. **cues.json**: guarda los tiempos en `tiempos.json` y corre `python3 tiempos_a_cues.py tiempos.json`. Si la
   narración no trae tiempos, transcribe `narracion.mp3` con tiempos por palabra y usa esa transcripción.
4. **Grabación** (`grabacion.mp4`): en el celular, vertical, con los datos de prueba del guion, calzada a la voz; deja
   la pantalla quieta un segundo al inicio. Prepara el celular como dice «Antes de grabar» en el guion (NotiPay recién
   instalada) y revisa las «Variantes según el celular» antes de generar la narración.
5. **Efectos**: con la grabación lista, mira dónde quedó la notificación del pago:
   `CUADRO=<segundo del cue 22> TRIM=<...> ./montage.sh` guarda `cuadro.png`. Ajusta `x`, `y`, `ancho` y `alto` en
   `efectos.json` para que el difuminado la tape. Los tiempos ya van por número de cue.
6. **Montaje**: `TRIM=<segundos a recortar del inicio> ./montage.sh`. Revisa que el difuminado tape el pago durante
   todo el tramo y que la lámina entre y salga con su frase.

## Notas

- Nada de datos reales (token, URL de producción, montos o nombres de terceros).
- Si cambia una pantalla de la app, actualiza el guion y regraba ese tramo.
- La lámina es la del video 1: se regenera desde `../implementar-backend/lamina-recorrido.html` y se copia aquí.
