# Videotutorial: Configura NotiPay en tu celular

Estado: borrador. Narración sin generar: los tiempos son estimados. Voz: David, es-PE. Segundo video de la serie; el
primero es `../implementar-backend/`.

Objetivo: quien usa la app la deja capturando pagos: da el acceso a notificaciones, quita la optimización de batería,
conecta la URL y el token de su backend, deja encendida la captura y comprueba todo con un pago de prueba.

## Antes de grabar

- NotiPay recién instalada: si ya estaba, desinstálala e instálala de nuevo (así vuelve la presentación y se quitan
  los permisos). El ícono a la vista en la pantalla de inicio.
- El backend de prueba encendido y alcanzable desde el celular (ver `receta.md`).
- Barra de notificaciones limpia: borra las demás notificaciones y silencia chats y grupos. Si usas «No molestar»,
  deja a NotiPay como excepción, o el pago de prueba no se verá.

## Flujo real (verificado)

Verificado el 18/12/2026 en una Galaxy Tab A9+ (Android 16, Samsung: sin la página extra de marca) con el APK debug:

1. Presentación: «Captura Automática», «Sincronización Instantánea» y «100% Confiable», con «Siguiente» y «Saltar»; en
   la última, «Comenzar». En Xiaomi, Huawei, Honor, Oppo, Realme, OnePlus y Vivo hay una cuarta página, «Tu
   dispositivo necesita ajustes», con «Configurar mi dispositivo» y «Configurar después».
2. Inicio sin permisos: arriba «Sin permisos»; «Servicio de captura» dice «Sin permisos de notificación» y «Habilita
   acceso en Config». El switch viene encendido.
3. Config, tarjeta «Permisos»: insignias «Sin permisos» o «Permisos OK», «Optimizar» o «Batería OK», y «Sin token»,
   «Token OK» o «Token inválido»; botones «Acceso a notificaciones» y «Optimización de batería».
4. Tarjeta «Backend»: «URL del Backend», «Token de autenticación», «Guardar». Token equivocado: «Token inválido o
   configuración inactiva. No se guardó». Token correcto: «Token válido, guardado: Negocio de Prueba».
5. Con todo listo, Inicio dice «Activo», «Capturando transacciones» y «Todo funcionando correctamente». En la barra
   queda la notificación silenciosa «NotiPay activo».
6. «Enviar pago de prueba» deja en «Historial» la fila «OK, INGRESO, Cliente Prueba, S/ 25.50», y el backend de
   prueba la recibe con `app_source` = `PRUEBA`.

Por ver en el celular de la grabación: las pantallas de Android (la lista de «Acceso a notificaciones», el diálogo de
batería y el permiso de notificaciones de Android 13 o superior) cambian de texto según la marca y la versión. Anota
cómo se llaman en ese celular y, si difieren mucho de lo que dice la voz, ajusta la frase.

## Variantes según el celular

- **Celular con la página extra** (Xiaomi, Huawei, Honor, Oppo, Realme, OnePlus o Vivo): en la tercera página el botón
  dice «Siguiente» y la cuarta trae «Configurar después». Cambia la frase 4:
  - Voz: `Toca Siguiente y, por ahora, Configurar después: lo vemos al final.`
  - Subtítulo: `Toca «Siguiente» y, por ahora, «Configurar después»: lo vemos al final.`
- **Celular sin la tarjeta «Configuración del dispositivo»** (Samsung y otros): las frases 26 y 27 no tienen qué
  mostrar. Quítalas de `narracion-tts.txt`, `cues.json` y esta tabla antes de generar la narración (los cues de
  `efectos.json` van antes y no cambian).
- **«Ajuste restringido»**: en Android 13 o superior, si el APK se instaló desde un archivo (WhatsApp, Drive, el
  navegador), «Acceso a notificaciones» puede salir bloqueado. Se habilita en Ajustes > Aplicaciones > NotiPay > menú de
  tres puntos > «Permitir ajustes restringidos». Si quieres mostrarlo, agrega después de la frase 7 (en la voz, en
  `cues.json` y en la tabla) `Si Android dice que es un ajuste restringido, abre la información de NotiPay, toca el
  menú de tres puntos y permite los ajustes restringidos.`, grábalo y suma 1 a los cues de `efectos.json`.

## Dicción

La voz recibe `narracion-tts.txt`, una frase por línea: la línea N es el cue N de `cues.json` y la fila N de la tabla.
Las pausas (`<break time="..." />`) dan tiempo a los ajustes de Android y a escribir. Verifica en la toma:

| En pantalla y subtítulo | En el texto de la voz | Nota |
| --- | --- | --- |
| NotiPay | NotiPay | Si suena mal, «Notipéi» |
| URL | u erre ele | |
| S/ 25.50 | veinticinco soles con cincuenta | |
| Firebase | Google | El subtítulo nombra el servicio; la voz, la empresa |
| OK | OK | |

«Switch», «backend», «token» y «webhook» quedan en inglés. «Te yapean» es peruano a propósito: verifica que suene
natural.

## Escenas y narración (subtítulos)

Inicio estimado a 14,5 caracteres por segundo, más las pausas. Con la narración generada, `tiempos_a_cues.py` pone los
tiempos reales en `cues.json`.

| #   | Inicio (aprox.) | Pantalla / acción | Narración (subtítulo) |
| --- | --------------- | ----------------- | --------------------- |
| 1 | 0:00.0 | Pantalla de inicio del celular con el ícono de NotiPay. Pantalla quieta un segundo; toca el ícono. | Hola. En este video dejas NotiPay lista para capturar los pagos que recibes en tu celular. |
| 2 | 0:06.7 | Splash de NotiPay y primera página: «Captura Automática». | La primera vez que la abres, verás una breve presentación. |
| 3 | 0:11.1 | Toca «Siguiente»: «Sincronización Instantánea». Toca «Siguiente»: «100% Confiable». | NotiPay detecta tus notificaciones de pago, las envía a tu backend aunque el celular esté en reposo, y no las duplica. |
| 4 | 0:19.7 | Toca «Comenzar». | Toca «Comenzar». |
| 5 | 0:21.1 | Inicio: arriba «Sin permisos»; en «Servicio de captura», «Sin permisos de notificación». | Estás en «Inicio». Arriba dice «Sin permisos»: vamos a darle los permisos que necesita. |
| 6 | 0:27.3 | Toca la pestaña «Config». En la tarjeta «Permisos», toca «Acceso a notificaciones». | Entra a «Config» y, en la tarjeta «Permisos», toca «Acceso a notificaciones». |
| 7 | 0:32.6 | Ajustes de Android: toca NotiPay, activa el permiso y confirma con «Permitir». | Busca NotiPay en la lista, activa el permiso y confirma con «Permitir». |
| 8 | 0:39.3 | Mismo ajuste, ya activado. | Con este permiso, NotiPay puede leer las notificaciones de pago. |
| 9 | 0:44.2 | Vuelve a NotiPay con Atrás: la insignia dice «Permisos OK». | Vuelve a la app: ahora dice «Permisos OK». |
| 10 | 0:47.4 | Toca «Optimización de batería». En el diálogo de Android, toca «Permitir». | Ahora toca «Optimización de batería» y elige «Permitir». |
| 11 | 0:52.4 | Insignia «Batería OK». | Así Android no detiene la captura cuando apagas la pantalla. |
| 12 | 0:57.0 | Tarjeta «Backend»: escribe la URL de prueba en «URL del Backend». | Ahora conecta tu backend. En «URL del Backend» escribe su dirección. |
| 13 | 1:04.1 | Escribe el token de prueba en «Token de autenticación». | En «Token de autenticación» escribe el token que definiste en tu backend. |
| 14 | 1:11.0 | Toca «Guardar»: «Token válido, guardado: Negocio de Prueba». Desliza arriba: «Token OK». | Toca «Guardar». NotiPay valida el token con tu backend y solo lo guarda si es correcto. |
| 15 | 1:17.3 | Insignia «Token OK». | Si sale «Token inválido», revisa que sea el mismo token de tu backend. |
| 16 | 1:22.5 | Muestra el botón «Cómo implementarlo», sin tocarlo. | ¿Aún no tienes backend? Toca «Cómo implementarlo» o mira el video anterior. |
| 17 | 1:28.0 | Pestaña «Inicio». «Servicio de captura»: el switch encendido. | Vuelve a «Inicio». En «Servicio de captura», deja el switch encendido. |
| 18 | 1:33.0 | «Capturando transacciones», «Todo funcionando correctamente»; arriba, «Activo». | Ahora dice «Capturando transacciones» y, arriba, «Activo». |
| 19 | 1:37.2 | Desliza la barra de notificaciones: «NotiPay activo». Ciérrala. | En tus notificaciones verás «NotiPay activo»: es lo que mantiene la captura encendida. |
| 20 | 1:43.9 | Pestaña «Config»: toca «Enviar pago de prueba». | Para comprobar que todo funciona, en «Config» toca «Enviar pago de prueba». |
| 21 | 1:49.3 | Si Android pregunta por las notificaciones de NotiPay, toca «Permitir». | Si Android te pregunta, permite las notificaciones de NotiPay. |
| 22 | 1:55.0 | Desliza la barra de notificaciones: la notificación del pago. DIFUMINADA en el montaje. | Llega una notificación de pago, como cuando te yapean. |
| 23 | 1:59.2 | Misma notificación, difuminada. Cierra la barra. | En este video es un pago simulado. |
| 24 | 2:02.0 | Pestaña «Historial»: fila INGRESO, S/ 25.50, Cliente Prueba, con «OK». | En «Historial» aparece el pago de S/ 25.50 con «OK»: ya llegó a tu backend. |
| 25 | 2:09.5 | LÁMINA «Así viaja cada pago» (lamina-recorrido.png). | Desde tu backend, el pago puede llegar al instante a tus sistemas, con un webhook o con notificaciones push (Firebase). |
| 26 | 2:18.1 | Pestaña «Config», desliza hasta «Configuración del dispositivo» (solo en las marcas que se nombran). | Si tu celular es Xiaomi, Huawei, Honor, Oppo, Realme, OnePlus o Vivo, en «Config» verás «Configuración del dispositivo». |
| 27 | 2:26.5 | Botón «Abrir tutorial paso a paso». | Toca «Abrir tutorial paso a paso» y síguelo, para que el celular no cierre NotiPay. |
| 28 | 2:32.5 | Pestaña «Inicio», todo en verde. Quieto. | Eso es todo. NotiPay trabaja en segundo plano: no necesitas tenerla abierta. |

## Efectos del montaje (`efectos.json`)

- **Difuminar el pago simulado**: desde el fin del cue 20 (el toque en «Enviar pago de prueba») hasta el fin del cue
  23 más medio segundo. La zona de arriba (x 0, y 40, 1080x660) con el texto «Notificación de pago (simulada)». Ajusta
  la zona con `CUADRO` para que tape la notificación, sea banner o barra desplegada, y nada más. El permiso de
  notificaciones de Android (cue 21) también queda bajo el difuminado si cae en esa zona: muévelo si hace falta.
- **Lámina «Así viaja cada pago»** (`lamina-recorrido.png`): cue 25. Fuente:
  `../implementar-backend/lamina-recorrido.html`.

Los tiempos van por número de cue: siguen solos a la narración cuando `tiempos_a_cues.py` cambia `cues.json`.

## Datos de la grabación (solo de prueba)

- URL: la del backend de prueba (túnel temporal o `http://127.0.0.1:8080/notipay`, ver `receta.md`). Nunca la de
  producción.
- Token: `token-de-prueba-notipay`. Nombre que devuelve el backend: «Negocio de Prueba».
- Pago: el de «Enviar pago de prueba» (Cliente Prueba, S/ 25.50), difuminado en el montaje.
