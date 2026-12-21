<p align="center"><img src="brand/notipay-logo.svg" alt="NotiPay" width="320"></p>

# NotiPay

Captura de pagos para Android. NotiPay lee las notificaciones de pago que llegan a tu celular y las envía, en el
momento, a **tu propio backend**: sin cuentas, sin login y sin servidores de terceros de por medio.

> **Estado: versión 1.0, en desarrollo activo.** Hoy reconoce los pagos de **Yape**. Plin y otras billeteras se
> agregan con ejemplos reales de sus notificaciones; si quieres ayudar con eso, lee [Contribuir](#contribuir).

![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4)
![Licencia AGPL-3.0](https://img.shields.io/badge/Licencia-AGPL--3.0-blue)

## Qué hace

- **Captura**: escucha las notificaciones de las billeteras reconocidas y extrae monto, persona, tipo (ingreso, envío,
  pago, retiro), código de seguridad y fecha.
- **Envía a tu backend**: un `POST` en JSON por HTTPS, autenticado con un token `Bearer` que defines tú.
- **Valida el token**: al guardar la configuración, la app consulta tu backend y solo guarda el token si es válido.
- **No duplica**: cada pago lleva un `id_envio` único y la base local rechaza la misma transacción dos veces.
- **No pierde pagos**: si tu backend no responde, el pago queda guardado y se reintenta.
- **Sigue activa**: servicio en primer plano, arranque automático al reiniciar el celular, vigilancia periódica y una
  guía por marca (Xiaomi, Huawei, Honor, Oppo, Realme, OnePlus, Vivo) para el ahorro de batería.
- **Historial y diagnóstico**: búsqueda, filtros y estado de envío de cada pago, y registro de eventos del sistema.
- **Pago de prueba**: comprueba todo el recorrido sin esperar un pago real.

## Cómo funciona

```
Billetera digital ──notificación──▶ NotiPay ──POST JSON + Bearer──▶ Tu backend ──webhook / WebSocket / push──▶ Tus sistemas
```

Tu backend expone **una sola URL** (por ejemplo `https://tu-backend.com/notipay`):

| Método | Para qué | Respuesta esperada |
| ------ | -------- | ------------------ |
| `GET` | Validar el token (la app lo usa al tocar «Guardar») | `200 {"valid": true, "name": "Mi negocio"}`, o `401` |
| `POST` | Recibir un pago | `200 {"success": true}`; si el `id_envio` ya existía, `200 {"duplicate": true}` |

Un `401` o `403` marca el token como inválido en la app; cualquier otra falla se reintenta. Así llega cada pago:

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

`app_source` indica la billetera, o `PRUEBA` si el pago viene del botón «Enviar pago de prueba».

## Conectar tu backend

Todo lo necesario está en [integracion](integracion/README.md): el contrato completo, cómo probarlo con
`curl` y cómo avisar a tus sistemas en tiempo real (webhook, WebSocket o notificaciones push con Firebase Cloud
Messaging). La misma guía está dentro de la app, en **Config > Cómo implementarlo**, con el código listo para copiar.

| Lenguaje | Ejemplo |
| -------- | ------- |
| PHP 8.1+ | [php.php](integracion/ejemplos/php.php) |
| Laravel | [laravel.php](integracion/ejemplos/laravel.php) |
| Node.js (Express) | [node-express.js](integracion/ejemplos/node-express.js) |
| NestJS | [nestjs.controller.ts](integracion/ejemplos/nestjs.controller.ts) |
| C# (.NET 8) | [Program.cs](integracion/ejemplos/Program.cs) |
| Python (FastAPI) | [python_fastapi.py](integracion/ejemplos/python_fastapi.py) |
| Go 1.22+ | [main.go](integracion/ejemplos/main.go) |
| Rust (axum) | [main.rs](integracion/ejemplos/main.rs) |
| Java (Spring Boot 3) | [NotipayApplication.java](integracion/ejemplos/NotipayApplication.java) |

Todos validan el token en tiempo constante, guardan el pago y evitan duplicados; cada uno pasa las mismas pruebas del
contrato (Laravel, revisado solo en sintaxis). Si trabajas con un asistente de IA, [prompt-ia.txt](integracion/prompt-ia.txt)
le pide el endpoint completo para tu lenguaje y tu base de datos.

## Instalar y configurar

1. Descarga el APK de la [última versión](https://github.com/grupohaya/NotiPay/releases/latest) e instálalo en un
   celular con Android 7.0 o superior. Los APK oficiales están firmados con el certificado de SHA-256
   `0e61c1ef370972665689902aafd1ff42b11122787da308a793c120c16de6e296`.
2. En **Config**, toca **Acceso a notificaciones** y activa NotiPay. Si Android lo muestra como «ajuste restringido»
   (APK instalado desde un archivo, Android 13+), ve a Ajustes > Aplicaciones > NotiPay > menú de tres puntos >
   «Permitir ajustes restringidos».
3. Toca **Optimización de batería** y permite que NotiPay se ejecute sin restricciones.
4. Escribe la **URL del Backend** y el **Token de autenticación**, y toca **Guardar**.
5. En **Inicio**, deja encendido el switch de **Servicio de captura**.
6. Toca **Enviar pago de prueba** en Config y revisa que aparezca en el **Historial** con «OK».

## Compilar

Requisitos: JDK 21 y Android SDK 36. El proyecto usa Gradle 9 (wrapper incluido), AGP 9 y Kotlin 2.0.

```bash
./gradlew assembleDebug        # APK de desarrollo: app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # pruebas unitarias
./gradlew assembleRelease      # APK firmado (necesita el keystore)
```

La firma de release usa `notipay.keystore` (alias `notipay`) en la raíz del proyecto, con las contraseñas en
`keystore.properties` (`storePassword`, `keyPassword`) o en las variables `KEYSTORE_PASSWORD` y `KEY_PASSWORD`. Ninguno
de esos archivos va al repositorio. Para crear el keystore:

```bash
keytool -genkeypair -v -keystore notipay.keystore -alias notipay -keyalg RSA -keysize 2048 -validity 10000
```

Sin keystore, el build debug se firma con la llave de debug de Android. El build debug también permite HTTP en la red
local para probar con un backend en tu PC; el release solo acepta HTTPS (salvo `localhost` y `10.0.2.2`, el host del
emulador).

## Estructura

```
app/src/main/java/pe/notipay/app/
  TransactionNotificationListener.kt   lectura de notificaciones, extracción y envío
  TransactionNotificationMonitor.kt    servicio en primer plano
  NotificationServiceRestarter.kt      arranque tras reinicio o actualización
  NotificationListenerWatchdog.kt      vigilancia periódica del servicio
  SyncWorker.kt                        reintento de los pagos pendientes (WorkManager)
  SyncTokenValidator.kt                validación del token con el backend
  PagoDePrueba.kt                      notificación de pago de prueba
  DatabaseHelper.kt                    SQLite local, sin duplicados
  MainActivityCompose.kt               Inicio, Config e Historial
  ComoImplementarActivity.kt           guía «Cómo implementarlo»
  DeviceSetupActivity.kt               guía de ajustes por marca
integracion/   contrato, ejemplos de backend y prompt para IA (también van dentro de la app)
brand/         logo, ícono y su generador
```

## Privacidad y seguridad

- NotiPay solo procesa las notificaciones de las billeteras reconocidas y sus propios pagos de prueba; las de otras
  apps se descartan sin guardarse.
- Los pagos quedan en el celular y en tu backend. NotiPay no envía datos a nadie más.
- El token se guarda en el almacenamiento privado de la app y viaja solo a la URL que configuraste.
- Para reportar una vulnerabilidad, no abras un issue público: usa «Report a vulnerability» en la pestaña Security del
  repositorio.

## Hoja de ruta

- Plin y otras billeteras peruanas.
- Exportación del historial (Excel, PDF).
- Widget de resumen en la pantalla de inicio.

## Contribuir

Las contribuciones son bienvenidas: código, pruebas, nuevos ejemplos de backend y, sobre todo, **ejemplos de
notificaciones de otras billeteras** (con nombres, montos y códigos cambiados), que son lo que hace falta para
reconocerlas. Abre un issue para conversarlo o un pull request desde una rama de tu fork.

## Licencia

NotiPay se distribuye bajo la [GNU Affero General Public License v3.0](LICENSE). Puedes usar, estudiar, modificar y
redistribuir NotiPay; si lo modificas y lo distribuyes o lo ofreces como servicio en red, debes publicar tu código bajo
la misma licencia.

Excepción: los ejemplos de backend y el prompt de [integracion](integracion) están bajo
[MIT-0](integracion/LICENSE). Puedes copiarlos en tu backend sin publicar tu código ni dar atribución.

## Créditos

Basado en «yape-listener», el trabajo original de [Pierre Juarez](https://github.com/pierre-juarez), publicado
bajo la licencia MIT; su aviso se conserva en [NOTICE](NOTICE). Desarrollo y mantenimiento:
**Grupo Haya**.

NotiPay se construye con el apoyo de [Claude](https://www.anthropic.com/claude), de Anthropic, usado como asistente de
desarrollo mediante Claude Code. Las decisiones del producto y la responsabilidad sobre el proyecto son de sus
mantenedores.

## Aviso

NotiPay es un proyecto independiente, sin relación con Yape, BCP, Plin ni otras billeteras o bancos; sus marcas
pertenecen a sus dueños. Úsalo solo en celulares y cuentas que te pertenecen o que tienes autorización para
monitorear.
