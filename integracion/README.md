# Conectar NotiPay a tu backend

NotiPay captura en el celular las notificaciones de pago y las envía a **tu** backend. Para recibirlas, tu backend
necesita una sola URL que cumpla el contrato de esta página. Hay código listo en varios lenguajes en
[`ejemplos/`](ejemplos/) y un prompt para que una IA lo genere en tu stack ([`prompt-ia.txt`](prompt-ia.txt)). Los dos
también se ven dentro de la app, en Config > Backend > «Cómo implementarlo».

## El contrato

Una sola URL, por ejemplo `https://tu-backend.com/notipay`. Es la que se escribe en NotiPay, en «URL del Backend».

| Método | Para qué                                    | Qué responder                                                       |
| ------ | ------------------------------------------- | ------------------------------------------------------------------- |
| `GET`  | Validar el token cuando se toca «Guardar»   | `200` y `{"valid": true, "name": "Mi negocio"}` si es válido; si no, `401` |
| `POST` | Recibir un pago capturado (JSON, ver abajo) | `200` y `{"success": true}`; también `200` si el pago ya existía    |

### Autenticación

NotiPay envía el header `Authorization: Bearer <token>` en el `GET` y en cada `POST`.

- El token lo defines tú en tu backend: un secreto largo y aleatorio, por ejemplo en la variable de entorno
  `NOTIPAY_TOKEN`. El mismo valor se escribe en NotiPay, en «Token de autenticación».
- Compara el token en tiempo constante (`hash_equals`, `crypto.timingSafeEqual`, `hmac.compare_digest`, etc.).
- Si falta o no coincide, responde `401`.
- En el `GET`, el campo `name` es opcional. Si lo envías, NotiPay lo muestra en la pantalla de Inicio.

### El pago que llega en el POST

```json
{
  "id_envio": "3f8b2c1e-7d4a-4b9e-9c21-5a6f0e8d1b23",
  "monto": "25.50",
  "persona": "Cliente Prueba",
  "tipo": "INGRESO",
  "codigo_seguridad": "123",
  "fecha": "18/12/2026 15:30:00",
  "timestamp": 1797625800000,
  "mensaje_completo": "Cliente Prueba te envió un pago por S/ 25.50. El cód. de seguridad es: 123",
  "dispositivo_id": "a1b2c3d4e5f60718",
  "app_source": "YAPE"
}
```

| Campo              | Tipo   | Qué es                                                                       |
| ------------------ | ------ | ---------------------------------------------------------------------------- |
| `id_envio`         | texto  | Identificador único del envío (UUID). Úsalo como clave única.                |
| `monto`            | texto  | Monto con punto decimal, por ejemplo `"25.50"`. Guárdalo como decimal.       |
| `persona`          | texto  | Nombre de quien paga o recibe.                                               |
| `tipo`             | texto  | `INGRESO`, `EGRESO`, `PAGO` o `RETIRO`.                                      |
| `codigo_seguridad` | texto  | Código de la operación, si la notificación lo trae. Puede venir vacío.       |
| `fecha`            | texto  | `dd/MM/yyyy HH:mm:ss`, en la hora del celular.                               |
| `timestamp`        | número | Milisegundos desde 1970.                                                     |
| `mensaje_completo` | texto  | Texto completo de la notificación.                                           |
| `dispositivo_id`   | texto  | Identificador del celular que capturó el pago.                               |
| `app_source`       | texto  | App de origen del pago, por ejemplo `YAPE`.                                  |

### Respuestas y reintentos

- **2xx:** NotiPay marca el pago como enviado.
- **401 o 403:** NotiPay marca el token como inválido y deja el pago pendiente.
- **Cualquier otra respuesta, o sin respuesta:** el pago queda pendiente y NotiPay lo reintenta más tarde (cada 15
  minutos aproximadamente).

Por los reintentos, el mismo pago puede llegar más de una vez. Guarda `id_envio` con índice único y, si ya existe,
responde `200` igual, sin duplicarlo. Responde rápido: NotiPay espera hasta 15 segundos.

### HTTPS

La URL debe ser HTTPS. Para probar con un backend en tu computadora, publícalo con un túnel (por ejemplo `ngrok http
8080` o `cloudflared tunnel --url http://localhost:8080`). Las versiones de prueba (debug) de NotiPay también aceptan
`http://` en tu red local.

## Después de recibir el pago: avisar en tiempo real

NotiPay entrega el pago a tu backend en segundos. Desde ahí, lleva el aviso a donde lo necesites:

- **Webhook:** reenvía el pago a otro sistema (tu ERP, tu tienda, un bot) con un `POST` a su URL.
- **WebSocket o Server-Sent Events:** actualiza al instante el panel web de tu caja, sin recargar.
- **Notificaciones push con Firebase Cloud Messaging (FCM):** avisa en el celular de cada cajero o vendedor
  ("Pago recibido: S/ 25.50").

Hazlo después de responder a NotiPay, o en una cola, para no demorar la respuesta.

Para probar todo el recorrido sin esperar un pago real, usa «Enviar pago de prueba» en Config: NotiPay publica una
notificación de prueba, la captura y la envía a tu backend con `"app_source": "PRUEBA"`.

## Probar tu backend

Con el token de tu backend en lugar de `TU_TOKEN`:

```bash
# 1) Validar el token: debe responder 200
curl -i https://tu-backend.com/notipay -H "Authorization: Bearer TU_TOKEN"

# 2) Enviar un pago de prueba: debe responder 200 (y 200 otra vez si lo repites, sin duplicarlo)
curl -i -X POST https://tu-backend.com/notipay \
  -H "Authorization: Bearer TU_TOKEN" -H "Content-Type: application/json" \
  -d @notificacion-ejemplo.json

# 3) Token equivocado: debe responder 401
curl -i https://tu-backend.com/notipay -H "Authorization: Bearer token-equivocado"
```

## Ejemplos

Todos implementan el contrato completo en la ruta `/notipay`, leen el token de `NOTIPAY_TOKEN` (y el nombre opcional de
`NOTIPAY_NAME`) y escuchan en el puerto 8080 (o `PORT`). Para ser cortos guardan los pagos en memoria, salvo PHP, que
usa SQLite. En producción cambia ese almacenamiento por tu base de datos, con `id_envio` como clave única.

| Archivo                                                         | Lenguaje / framework            | Cómo correrlo                                                    |
| --------------------------------------------------------------- | ------------------------------- | ---------------------------------------------------------------- |
| [`php.php`](ejemplos/php.php)                                   | PHP 8.1+ sin framework (SQLite) | `NOTIPAY_TOKEN=... php -S 0.0.0.0:8080 php.php`                  |
| [`laravel.php`](ejemplos/laravel.php)                           | Laravel 10 u 11                 | Ruta en `routes/api.php` + migración (ver el archivo)            |
| [`node-express.js`](ejemplos/node-express.js)                   | Node.js con Express             | `npm install express` y `NOTIPAY_TOKEN=... node node-express.js` |
| [`nestjs.controller.ts`](ejemplos/nestjs.controller.ts)         | NestJS                          | Registra el controlador en tu módulo                             |
| [`Program.cs`](ejemplos/Program.cs)                             | C# con ASP.NET Core (.NET 8)    | `dotnet new web`, reemplaza `Program.cs`, `dotnet run`           |
| [`python_fastapi.py`](ejemplos/python_fastapi.py)               | Python con FastAPI              | `pip install fastapi uvicorn` y `python python_fastapi.py`       |
| [`main.go`](ejemplos/main.go)                                   | Go 1.22+ (solo librería estándar) | `go run main.go`                                               |
| [`main.rs`](ejemplos/main.rs)                                   | Rust con Axum                   | Dependencias en el encabezado del archivo, `cargo run`           |
| [`NotipayApplication.java`](ejemplos/NotipayApplication.java)   | Java con Spring Boot 3          | Proyecto Spring Boot con `spring-boot-starter-web`               |

## Con inteligencia artificial

[`prompt-ia.txt`](prompt-ia.txt) es un prompt listo para pegar en tu asistente de IA (ChatGPT, Claude, Gemini, Copilot,
etc.). Reemplaza lo que está entre corchetes por tu lenguaje, framework y base de datos, y te entrega el endpoint, el
modelo, la migración y los comandos para probarlo. Revisa el código que te entregue antes de publicarlo.

Estos archivos se empaquetan tal cual dentro de la app (`app/build.gradle.kts` los toma como assets). Si cambias el
contrato, cambia aquí y en la app a la vez.

## Licencia de los ejemplos

Los ejemplos de `ejemplos/`, el prompt y el JSON de esta carpeta están bajo [MIT-0](LICENSE): cópialos y adáptalos en
tu backend sin publicar tu código ni dar atribución. El resto de NotiPay es AGPL-3.0 (ver el `LICENSE` de la raíz).
