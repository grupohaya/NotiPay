# Videotutorial: Conecta NotiPay a tu backend

Estado: borrador. Narración sin generar: los tiempos son estimados. Voz: David, es-PE. Primer video de la serie; el
segundo es `../configuracion-inicial/`.

Objetivo: quien programa el backend sabe qué debe responder su URL (GET valida el token, POST recibe el pago), sabe
dónde copiar el código de ejemplo o el prompt para IA, ve un pago de prueba viajar de NotiPay a su backend y conoce las
formas de avisar a sus sistemas en tiempo real (webhook, WebSocket, notificaciones push con Firebase Cloud Messaging).

## Antes de grabar

- NotiPay instalada, con «Acceso a notificaciones» y «Optimización de batería» ya concedidos (se explican en el video
  2) y el switch de «Servicio de captura» encendido.
- El backend de prueba encendido y alcanzable desde el celular (ver `receta.md`).
- En Config, la URL y el token vacíos, para escribirlos en cámara. En Historial, la lista vacía (ícono de basura).
- Barra de notificaciones limpia: borra las demás notificaciones y silencia chats y grupos. Si usas «No molestar», deja
  a NotiPay como excepción, o el pago de prueba no se verá.

## Flujo real (verificado)

Verificado el 18/12/2026 en una Galaxy Tab A9+ (Android 16) con el APK debug y el ejemplo PHP como backend de prueba:

1. Config > tarjeta «Backend» > «Cómo implementarlo» abre la guía, con las tarjetas «Tu backend» («Una sola URL, dos
   métodos»), «El pago que llega», «Código de ejemplo» (chips PHP, Laravel, Node.js, NestJS, C#, Python, Go, Rust y
   Java; botón «Copiar código»), «Con inteligencia artificial» («Copiar prompt»), «Avisar en tiempo real» (Webhook,
   WebSocket, Firebase Cloud Messaging) y «Cuando tu backend esté listo» («Volver a Config»).
2. Config, tarjeta «Backend»: «URL del Backend», «Token de autenticación» y «Guardar». Con un token equivocado sale
   «Token inválido o configuración inactiva. No se guardó». Con el correcto, «Token válido, guardado: Negocio de
   Prueba» y la insignia «Token OK».
3. «Enviar pago de prueba»: toast «Pago de prueba enviado. Revisa el Historial» y, en la barra, la notificación «Pago
   de prueba: Cliente Prueba te envió un pago por S/ 25.50. El cód. de seguridad es: NNNN» (código al azar).
4. «Historial»: fila «OK, INGRESO, Cliente Prueba, S/ 25.50». Al tocarla: «Detalles de Transacción», «Estado del
   Envío: Enviado exitosamente al backend».
5. El backend de prueba guardó el pago con `app_source` = `PRUEBA`.

Por ver en el celular de la grabación: el permiso de notificaciones que Android pide la primera vez que se toca
«Enviar pago de prueba» (Android 13 o superior), y si la notificación sale como banner arriba (en la tablet quedó
solo en la barra; por eso el guion la muestra deslizando la barra hacia abajo).

## Dicción

La voz recibe `narracion-tts.txt`, una frase por línea: la línea N es el cue N de `cues.json` y la fila N de la tabla.
Las pausas (`<break time="..." />`) dan tiempo a escribir o a que aparezca algo en pantalla. Verifica en la toma:

| En pantalla y subtítulo | En el texto de la voz | Nota |
| --- | --- | --- |
| NotiPay | NotiPay | Si suena mal, «Notipéi» |
| URL | u erre ele | |
| GET / POST | guet / póst | |
| JSON | yeison | |
| 200 / 401 | doscientos / cuatrocientos uno | |
| id_envio | i de envío | |
| PHP / C# | pe hache pe / ci sharp | |
| Node.js / NestJS | Node / Nest | |
| ERP | e erre pe | |
| IA | inteligencia artificial | |
| S/ 25.50 | veinticinco soles con cincuenta | |
| PRUEBA | prueba | En minúsculas, para que no lo deletree |

Las palabras en inglés quedan igual (backend, token, endpoint, webhook, WebSocket, Firebase Cloud Messaging, ChatGPT,
Claude, Gemini, Python, Rust, Java, Go). «Te yapean» es peruano a propósito: verifica que suene natural.

## Escenas y narración (subtítulos)

Inicio estimado a 14,5 caracteres por segundo, más las pausas. Con la narración generada, `tiempos_a_cues.py` pone los
tiempos reales en `cues.json`.

| #   | Inicio (aprox.) | Pantalla / acción | Narración (subtítulo) |
| --- | --------------- | ----------------- | --------------------- |
| 1 | 0:00.0 | Inicio de NotiPay. Pantalla quieta un segundo. | Hola. En este video vas a conectar NotiPay a tu propio backend, para que cada pago que recibes llegue a tu sistema. |
| 2 | 0:08.4 | Toca la pestaña «Config». En la tarjeta «Backend», toca «Cómo implementarlo». | Entra a «Config» y, en la tarjeta «Backend», toca «Cómo implementarlo». |
| 3 | 0:13.3 | Tarjeta «Tu backend»: «Una sola URL, dos métodos». | Aquí está lo que necesita tu backend: una sola URL, que responde a dos métodos. |
| 4 | 0:19.7 | Misma tarjeta, viñeta «GET: valida el token...». | Con GET valida el token: responde 200 si es válido y 401 si no lo es. |
| 5 | 0:26.6 | Viñeta «POST: recibe un pago en JSON...». | Con POST recibe cada pago en JSON. Guárdalo y responde 200. |
| 6 | 0:31.8 | Misma viñeta. | Si el pago ya existía, responde 200 igual, sin duplicarlo. |
| 7 | 0:36.7 | Viñeta del token («Authorization: Bearer»). | El token lo defines tú en tu backend y NotiPay lo envía en el encabezado Authorization. |
| 8 | 0:43.4 | Desliza hasta «El pago que llega»: el JSON de ejemplo. | Más abajo ves cómo llega cada pago: monto, persona, tipo, código de seguridad, fecha y un id_envio que no se repite. |
| 9 | 0:52.0 | Desliza hasta «Código de ejemplo». Toca los chips PHP, Node.js, C# y Rust; el código cambia. | En «Código de ejemplo» elige tu lenguaje: PHP, Laravel, Node.js, NestJS, C#, Python, Go, Rust o Java. |
| 10 | 1:00.5 | El código del lenguaje elegido. | Cada ejemplo valida el token, guarda el pago y evita duplicados. |
| 11 | 1:05.3 | Toca «Copiar código». | Toca «Copiar código» y llévalo a tu proyecto. |
| 12 | 1:08.8 | Desliza hasta «Con inteligencia artificial». Toca «Copiar prompt». | Si trabajas con inteligencia artificial, toca «Copiar prompt» y pégalo en tu asistente: ChatGPT, Claude o Gemini. |
| 13 | 1:16.9 | El texto del prompt; desliza despacio. | Cambia lo que está entre corchetes por tu lenguaje y tu base de datos, y la IA te arma el endpoint completo. |
| 14 | 1:26.2 | Mismo prompt. | Revisa siempre el código antes de publicarlo. |
| 15 | 1:29.8 | Desliza hasta «Avisar en tiempo real». | Después de guardar el pago, tu backend puede avisar a tus sistemas en tiempo real. |
| 16 | 1:35.9 | Viñeta «Webhook». | Con un webhook reenvías el pago a tu ERP, a tu tienda en línea o a un bot. |
| 17 | 1:41.9 | Viñeta «WebSocket». | Con WebSocket el panel de tu caja se actualiza al instante. |
| 18 | 1:46.5 | Viñeta «Notificaciones push con Firebase Cloud Messaging». | Y con las notificaciones push de Firebase Cloud Messaging (Google) avisas en el celular de cada cajero. |
| 19 | 1:54.3 | Desliza hasta «Cuando tu backend esté listo». Toca «Volver a Config». | Cuando tu backend esté listo, toca «Volver a Config». |
| 20 | 1:58.2 | Escribe la URL de prueba en «URL del Backend» y el token de prueba en «Token de autenticación». | Escribe la URL de tu backend y el token que definiste. |
| 21 | 2:04.9 | Toca «Guardar». Aparece «Token válido, guardado: Negocio de Prueba». | Toca «Guardar». NotiPay consulta tu backend y solo guarda el token si es válido. |
| 22 | 2:10.7 | Desliza un poco arriba: la insignia «Token OK». | Listo: «Token OK». |
| 23 | 2:12.3 | Toca «Enviar pago de prueba». Si Android pide permiso para notificaciones, toca «Permitir». | Ahora prueba el recorrido completo: toca «Enviar pago de prueba». |
| 24 | 2:18.1 | Desliza la barra de notificaciones hacia abajo: la notificación del pago. DIFUMINADA en el montaje. | Llega una notificación de pago, como cuando te yapean. |
| 25 | 2:22.2 | Misma notificación, difuminada. Cierra la barra. | En este video es un pago simulado. |
| 26 | 2:25.0 | Pestaña «Historial»: fila INGRESO, S/ 25.50, Cliente Prueba, con «OK». | NotiPay la captura y la registra en el «Historial»: un ingreso de S/ 25.50. |
| 27 | 2:32.1 | Toca la fila: «Detalles de Transacción», «Enviado exitosamente al backend». | Toca el pago: «Enviado exitosamente al backend». |
| 28 | 2:36.2 | LÁMINA «Así viaja cada pago» (lamina-recorrido.png). | Ese pago ya está en tu backend, marcado como PRUEBA para que no lo confundas con los reales. |
| 29 | 2:43.0 | LÁMINA (sigue). | Desde ahí, tus sistemas lo muestran al instante: con un webhook, un WebSocket o una notificación push. |
| 30 | 2:50.5 | Cierra el detalle. Pestaña «Inicio». | Y si tu backend no responde, NotiPay guarda el pago y lo vuelve a intentar. |
| 31 | 2:56.1 | Inicio, quieto. | En el siguiente video, configuramos NotiPay en el celular, paso a paso. |

## Efectos del montaje (`efectos.json`)

- **Difuminar el pago simulado**: desde el fin del cue 23 (el toque en «Enviar pago de prueba») hasta el fin del cue
  25 más medio segundo. La zona de arriba (x 0, y 40, 1080x660) con el texto «Notificación de pago (simulada)». Ajusta
  la zona con `CUADRO` para que tape la notificación, sea banner o barra desplegada, y nada más.
- **Lámina «Así viaja cada pago»** (`lamina-recorrido.png`): cues 28 y 29. Notificación de pago, NotiPay, tu backend
  y tus sistemas al instante (webhook, WebSocket, push con Firebase). Fuente: `lamina-recorrido.html`.

Los tiempos van por número de cue: siguen solos a la narración cuando `tiempos_a_cues.py` cambia `cues.json`.

## Datos de la grabación (solo de prueba)

- URL: la del backend de prueba (túnel temporal o `http://127.0.0.1:8080/notipay`, ver `receta.md`). Nunca la de
  producción.
- Token: `token-de-prueba-notipay`. Nombre que devuelve el backend: «Negocio de Prueba».
- Pago: el de «Enviar pago de prueba» (Cliente Prueba, S/ 25.50), difuminado en el montaje.
