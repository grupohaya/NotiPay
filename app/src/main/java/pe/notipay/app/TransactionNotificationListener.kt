package pe.notipay.app

import android.app.Notification
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.Executors
import java.util.concurrent.ThreadPoolExecutor
import org.json.JSONObject

class TransactionNotificationListener : NotificationListenerService() {
    private val TAG = "NotiPay"

    // Pool de threads reutilizables (mejor rendimiento que crear threads individuales)
    private val executor = Executors.newFixedThreadPool(3) as ThreadPoolExecutor

    // Cache de SharedPreferences (evita lecturas repetidas del disco)
    private lateinit var prefs: SharedPreferences
    private var dbHelper: DatabaseHelper? = null

    // WakeLock para despertar dispositivo al enviar al backend
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    // Regex compilados (solo se compilan una vez, no en cada notificacion)
    private val regexMonto = """S/\s*([0-9,]+\.?[0-9]*)""".toRegex()
    private val regexYapePrefix = """^Yape!\s+""".toRegex(RegexOption.IGNORE_CASE)
    private val regexEnvio = """^(.+?)\s+te\s+envi[oó]""".toRegex(RegexOption.IGNORE_CASE)
    private val regexEnviaste =
            """(?:Enviaste|Pagaste)\s+(?:a\s+)?(.+?)(?:\s+por\s+S/)""".toRegex(
                    RegexOption.IGNORE_CASE
            )
    private val regexRecibiste =
            """Recibiste\s+(?:de\s+)?(.+?)(?:\s+por\s+S/|\s*$)""".toRegex(RegexOption.IGNORE_CASE)
    private val regexInicial = """[A-Z]\.?""".toRegex()
    private val regexCodigo =
            """c[oó]d(?:igo)?\.?\s+de\s+seguridad\s+(?:es:?\s*)?(\d{3,4})""".toRegex(
                    RegexOption.IGNORE_CASE
            )

    // SimpleDateFormat reutilizable (thread-local para seguridad)
    private val dateFormatter =
            ThreadLocal.withInitial { SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()) }

    // Device ID cacheado (no leer del sistema cada vez)
    private val deviceId: String by lazy {
        android.provider.Settings.Secure.getString(
                contentResolver,
                android.provider.Settings.Secure.ANDROID_ID
        )
    }

    override fun onCreate() {
        super.onCreate()
        try {
            prefs = getSharedPreferences("sync_config", MODE_PRIVATE)
            dbHelper = DatabaseHelper(this)

            // Inicializar logger de diagnostico
            DiagnosticLogger.init(this)
            DiagnosticLogger.servicioEstado("INICIANDO", "onCreate llamado")

            // INICIAR COMO FOREGROUND SERVICE (Prioridad máxima)
            iniciarComoForegroundService()

            // Inicializar WakeLocks para despertar dispositivo al enviar
            inicializarWakeLocks()

            Log.d(TAG, "Servicio iniciado - Pool: ${executor.poolSize} threads")
            DiagnosticLogger.servicioEstado("INICIADO", "Pool: ${executor.poolSize} threads")

            // Iniciar servicio monitor en foreground
            iniciarServicioMonitor()
        } catch (e: Exception) {
            Log.e(TAG, "Error al iniciar: ${e.message}")
            DiagnosticLogger.error(TAG, "Error al iniciar servicio", e)
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d(TAG, "Listener CONECTADO")
        DiagnosticLogger.servicioEstado("LISTENER_CONECTADO", "onListenerConnected")

        // Guardar estado de conexión
        prefs.edit()
            .putBoolean("listener_connected", true)
            .putLong("listener_connected_timestamp", System.currentTimeMillis())
            .apply()

        // Programar JobService de verificacion
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.LOLLIPOP) {
                NotificationListenerWatchdog.scheduleJob(this)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al programar watchdog: ${e.message}")
            DiagnosticLogger.error(TAG, "Error al programar watchdog", e)
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.w(TAG, "Listener DESCONECTADO - Intentando reconectar...")
        DiagnosticLogger.warn(TAG, "LISTENER_DESCONECTADO - Intentando reconectar")

        // Guardar estado de desconexión
        prefs.edit()
            .putBoolean("listener_connected", false)
            .putLong("listener_disconnected_timestamp", System.currentTimeMillis())
            .apply()

        // Solicitar reconexion inmediata (API 24+)
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
                requestRebind(
                        android.content.ComponentName(this, TransactionNotificationListener::class.java)
                )
                Log.d(TAG, "Rebind solicitado")
                DiagnosticLogger.info(TAG, "Rebind solicitado")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al solicitar rebind: ${e.message}")
            DiagnosticLogger.error(TAG, "Error al solicitar rebind", e)
        }

        // Enviar broadcast para reiniciar servicios
        try {
            val intent = android.content.Intent(this, NotificationServiceRestarter::class.java)
            intent.action = "RESTART_NOTIFICATION_LISTENER"
            sendBroadcast(intent)
            Log.d(TAG, "Broadcast de reinicio enviado")
            DiagnosticLogger.info(TAG, "Broadcast de reinicio enviado")
        } catch (e: Exception) {
            Log.e(TAG, "Error al enviar broadcast: ${e.message}")
            DiagnosticLogger.error(TAG, "Error al enviar broadcast", e)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        // Filtro ultra-rapido: solo packages de apps de pago (< 0.1ms)
        val appSource = when (sbn.packageName) {
            "com.bcp.innovacxion.yapeapp" -> "YAPE"
            // Pago de prueba que publica la propia app (Config > Enviar pago de prueba)
            packageName -> if (PagoDePrueba.esNotificacionDePrueba(sbn)) PagoDePrueba.APP_SOURCE else return
            // TODO: Agregar soporte para estas apps
            // "pe.indigital.tunki.user" -> "AGORA"
            // "pe.com.interbank.mobilebanking" -> "PLIN"
            // "com.bcp.bank.bcp" -> "BCP"
            // "com.bitel.bipay" -> "BIPAY"
            else -> return
        }

        // CRITICO: Ignorar notificaciones de resumen de grupo (no tienen datos de transaccion)
        if (sbn.notification.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) {
            Log.d(TAG, "Notificacion de grupo ignorada - es solo un resumen")
            DiagnosticLogger.info("NOTIF_POSTED", "Notificacion de grupo/resumen ignorada")
            return
        }

        // LOG CRITICO: Detectar si pantalla esta apagada
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        val isScreenOn =
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT_WATCH
                ) {
                    powerManager.isInteractive
                } else {
                    @Suppress("DEPRECATION") powerManager.isScreenOn
                }

        val estadoPantalla = if (isScreenOn) "ENCENDIDA" else "APAGADA"
        val timestamp = System.currentTimeMillis()
        Log.d(TAG, "Notificacion $appSource recibida - Pantalla: $estadoPantalla - Hora: $timestamp")

        // LOG DE DIAGNOSTICO CRITICO
        DiagnosticLogger.info(
                "NOTIF_POSTED",
                "Notificacion $appSource detectada - Pantalla: $estadoPantalla",
                """{"timestamp":$timestamp,"screen":"${if (isScreenOn) "ON" else "OFF"}","app":"$appSource"}"""
        )

        // Validacion rapida de servicio activo
        if (!prefs.getBoolean("service_enabled", true)) {
            Log.d(TAG, "Servicio pausado")
            DiagnosticLogger.info("NOTIF_POSTED", "Servicio pausado - notificacion ignorada")
            return
        }

        // Actualizar timestamp de última actividad
        prefs.edit()
            .putLong("listener_last_activity", System.currentTimeMillis())
            .apply()

        // Adquirir WakeLock ANTES de procesar (critico para modo reposo)
        adquirirWakeLocks()

        // Enviar a pool de threads (libera onNotificationPosted inmediatamente)
        executor.execute { procesarNotificacion(sbn, appSource) }
    }

    private fun procesarNotificacion(sbn: StatusBarNotification, appSource: String) {
        val startTime = System.currentTimeMillis()

        try {
            val extras =
                    sbn.notification?.extras
                            ?: run {
                                DiagnosticLogger.warn(TAG, "Notificacion sin extras - ignorada")
                                liberarWakeLocks()
                                return
                            }

            // Extraccion rapida de datos
            val mensaje = extras.getString(Notification.EXTRA_TEXT) ?: ""

            // Validacion temprana: debe contener "S/" o ser tipo conocido
            if (!mensaje.contains("S/") &&
                            !mensaje.contains("Recibiste", ignoreCase = true) &&
                            !mensaje.contains("Enviaste", ignoreCase = true) &&
                            !mensaje.contains("Pagaste", ignoreCase = true)
            ) {
                Log.d(TAG, "Descartada: No es transaccion")
                DiagnosticLogger.debug(TAG, "Descartada: No es transaccion", mensaje.take(50))
                liberarWakeLocks()
                return
            }

            val timestamp = sbn.postTime

            // Extraccion paralela de datos (regex precompilados)
            val monto = extraerMonto(mensaje)
            val tipo = detectarTipo(mensaje)

            // Filtro temprano por tipo
            if (tipo == "OTRO") {
                Log.d(TAG, "Tipo: OTRO")
                DiagnosticLogger.debug(TAG, "Tipo OTRO - descartada", mensaje.take(50))
                liberarWakeLocks()
                return
            }

            // Descartar capturas sin importe real: Yape postea notificaciones
            // previas/colapsadas ("Recibiste un pago" sin "S/ <monto>") donde
            // extraerMonto cae a su fallback "0.00". Un pago Yape real nunca es
            // 0.00, asi que evitamos mandar el duplicado espurio al backend.
            val montoNum = monto.toDoubleOrNull() ?: 0.0
            if (montoNum <= 0.0) {
                Log.d(TAG, "Descartada: monto 0.00 (notificacion sin importe real)")
                DiagnosticLogger.debug(TAG, "Descartada: monto 0.00", mensaje.take(80))
                liberarWakeLocks()
                return
            }

            val persona = extraerPersona(mensaje)
            val codigoSeguridad = extraerCodigoSeguridad(mensaje)

            // LOG DE NOTIFICACION VALIDA
            DiagnosticLogger.notificacionRecibida(
                    packageName = sbn.packageName,
                    mensaje = mensaje.take(80),
                    monto = monto,
                    tipo = tipo
            )

            // Generar hash unico para deduplicacion
            // Combina: mensaje + monto + tipo + codigo seguridad + timestamp
            // El codigo de seguridad es UNICO por transaccion, garantiza 0% duplicados
            val timestampRedondeado = (timestamp / 60000) * 60000 // Redondear a minuto
            val hashNotificacion =
                    generarHashNotificacion(
                            mensaje,
                            monto,
                            tipo,
                            codigoSeguridad,
                            timestampRedondeado
                    )

            // Construccion rapida de JSON
            val idEnvio = UUID.randomUUID().toString()
            val transaccion =
                    JSONObject().apply {
                        put("id_envio", idEnvio)
                        put("monto", monto)
                        put("persona", persona)
                        put("tipo", tipo)
                        put("codigo_seguridad", codigoSeguridad)
                        put("fecha", formatearFecha(timestamp))
                        put("timestamp", timestamp)
                        put("mensaje_completo", mensaje)
                        put("dispositivo_id", deviceId)
                        put("app_source", appSource)
                    }

            val elapsed = System.currentTimeMillis() - startTime

            // BD y Backend en paralelo (fire-and-forget para BD)
            try {
                val insertado =
                        dbHelper?.insertarTransaccion(
                                idEnvio = idEnvio,
                                monto = monto,
                                persona = persona,
                                tipo = tipo,
                                fecha = formatearFecha(timestamp),
                                timestamp = timestamp,
                                mensajeCompleto = mensaje,
                                hashNotificacion = hashNotificacion,
                                codigoSeguridad = codigoSeguridad,
                                appSource = appSource
                        )

                // Si insertado == -1, significa que ya existe (CONFLICT_IGNORE)
                if (insertado == -1L) {
                    Log.d(
                            TAG,
                            "Duplicado detectado y descartado - Hash: ${hashNotificacion.take(8)}"
                    )
                    DiagnosticLogger.info(TAG, "Duplicado descartado", hashNotificacion.take(8))
                    liberarWakeLocks()
                    return // No continuar con el backend si es duplicado
                }

                Log.d(TAG, "Procesado en ${elapsed}ms - $appSource $tipo S/$monto")
                DiagnosticLogger.info(TAG, "Guardado en BD: $appSource $tipo S/$monto en ${elapsed}ms")
            } catch (e: Exception) {
                Log.e(TAG, "BD: ${e.message}")
                DiagnosticLogger.error(TAG, "Error BD", e)
            }

            // ENVIAR INMEDIATAMENTE mientras WakeLock está activa
            Log.d(TAG, "Enviando INMEDIATAMENTE al backend (WakeLock activa)")
            DiagnosticLogger.info(TAG, "Envío inmediato con WakeLock activa", idEnvio)

            // Reintentar hasta 5 veces con delays progresivos
            var exito = false
            var intentos = 0
            val maxIntentos = 5

            while (!exito && intentos < maxIntentos) {
                intentos++
                exito = enviarAlBackend(transaccion, idEnvio)

                if (!exito && intentos < maxIntentos) {
                    // Delay progresivo: 2s, 4s, 8s, 16s
                    val delay = 2000L * (1 shl (intentos - 1)) // 2^(n-1) * 2000ms
                    Log.d(TAG, "Intento $intentos/$maxIntentos fallido - reintentando en ${delay}ms")
                    DiagnosticLogger.info(TAG, "Reintento $intentos/$maxIntentos en ${delay}ms", idEnvio.take(8))
                    Thread.sleep(delay)
                }
            }

            if (exito) {
                Log.d(TAG, "Enviado exitosamente al backend (intentos: $intentos)")
            } else {
                Log.w(TAG, "Falló después de $maxIntentos intentos - se reintentará en 5 min")
                DiagnosticLogger.warn(TAG, "Falló después de $maxIntentos intentos", idEnvio.take(8))
            }

            // Liberar WakeLock después de los intentos
            liberarWakeLocks()

        } catch (e: Exception) {
            Log.e(TAG, "Error: ${e.message}", e)
            DiagnosticLogger.error(TAG, "Error procesando notificacion", e)
            liberarWakeLocks()
        }
    }

    private fun enviarAlBackend(transaccion: JSONObject, idEnvio: String): Boolean {
        val startTime = System.currentTimeMillis()
        var connection: HttpURLConnection? = null

        DiagnosticLogger.info("BACKEND", "Iniciando envio al backend", idEnvio.take(8))

        try {
            // Configuracion cacheada
            val backendUrl =
                    prefs.getString("backend_url", AppConfig.BACKEND_URL) ?: AppConfig.BACKEND_URL

            // Obtener token de configuración manual (no JWT)
            val syncToken = prefs.getString("auth_token", "") ?: ""

            // Validacion temprana
            if (backendUrl.isEmpty()) {
                Log.w(TAG, "Backend URL vacia")
                dbHelper?.marcarComoEnviado(idEnvio, false, "URL no configurada")
                DiagnosticLogger.backendEnvio(idEnvio, false, null, "URL no configurada", 0)
                return false
            }

            connection =
                    (URL(backendUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("Connection", "close") // No mantener conexion abierta

                        if (syncToken.isNotEmpty()) {
                            setRequestProperty("Authorization", "Bearer $syncToken")
                        }

                        // Timeouts aumentados para modo reposo (red puede estar lenta)
                        connectTimeout = 10000 // 10s
                        readTimeout = 10000 // 10s
                        doOutput = true
                        useCaches = false
                    }

            // Envio eficiente con use (auto-close)
            connection.outputStream.use { output ->
                OutputStreamWriter(output, "UTF-8").use { writer ->
                    writer.write(transaccion.toString())
                    writer.flush() // Forzar envío inmediato del buffer
                }
            }

            val responseCode = connection.responseCode
            SyncTokenValidator.onSendResult(this, responseCode)
            val elapsed = System.currentTimeMillis() - startTime

            return when {
                responseCode in 200..299 -> {
                    Log.d(TAG, "Backend OK: ${elapsed}ms ($responseCode)")
                    dbHelper?.marcarComoEnviado(idEnvio, true)
                    DiagnosticLogger.backendEnvio(idEnvio, true, responseCode, null, elapsed)
                    true
                }
                responseCode in 400..499 -> {
                    Log.e(TAG, "Error cliente: $responseCode")
                    dbHelper?.marcarComoEnviado(idEnvio, false, "HTTP $responseCode")
                    DiagnosticLogger.backendEnvio(
                            idEnvio,
                            false,
                            responseCode,
                            "Error cliente",
                            elapsed
                    )
                    false
                }
                responseCode in 500..599 -> {
                    Log.e(TAG, "Error servidor: $responseCode - Reintentar despues")
                    dbHelper?.marcarComoEnviado(idEnvio, false, "HTTP $responseCode")
                    DiagnosticLogger.backendEnvio(
                            idEnvio,
                            false,
                            responseCode,
                            "Error servidor",
                            elapsed
                    )
                    false
                }
                else -> {
                    Log.w(TAG, "Response inusual: $responseCode")
                    dbHelper?.marcarComoEnviado(idEnvio, false, "HTTP $responseCode")
                    DiagnosticLogger.backendEnvio(
                            idEnvio,
                            false,
                            responseCode,
                            "Response inusual",
                            elapsed
                    )
                    false
                }
            }
        } catch (e: java.net.SocketTimeoutException) {
            val elapsed = System.currentTimeMillis() - startTime
            Log.e(TAG, "Timeout (${elapsed}ms)")
            dbHelper?.marcarComoEnviado(idEnvio, false, "Timeout")
            DiagnosticLogger.backendEnvio(idEnvio, false, null, "Timeout", elapsed)
            return false
        } catch (e: java.net.UnknownHostException) {
            val elapsed = System.currentTimeMillis() - startTime
            Log.e(TAG, "Sin conexion internet")
            dbHelper?.marcarComoEnviado(idEnvio, false, "Sin internet")
            DiagnosticLogger.backendEnvio(idEnvio, false, null, "Sin internet", elapsed)
            return false
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startTime
            Log.e(TAG, "${e.javaClass.simpleName}: ${e.message}")
            dbHelper?.marcarComoEnviado(idEnvio, false, e.message)
            DiagnosticLogger.backendEnvio(
                    idEnvio,
                    false,
                    null,
                    "${e.javaClass.simpleName}: ${e.message}",
                    elapsed
            )
            return false
        } finally {
            connection?.disconnect()
        }
    }

    // Metodos de extraccion optimizados con regex precompilados
    private fun extraerMonto(mensaje: String): String {
        return regexMonto.find(mensaje)?.groupValues?.get(1)?.replace(",", "") ?: "0.00"
    }

    private fun extraerPersona(mensaje: String): String {
        val mensajeLimpio = mensaje.replace(regexYapePrefix, "")

        // Busqueda secuencial optimizada (early return)
        regexEnvio.find(mensajeLimpio)?.let {
            return formatearNombre(it.groupValues[1].trim())
        }

        regexEnviaste.find(mensajeLimpio)?.let {
            return formatearNombre(it.groupValues[1].trim())
        }

        regexRecibiste.find(mensajeLimpio)?.let {
            return formatearNombre(it.groupValues[1].trim())
        }

        return "Desconocido"
    }

    private fun formatearNombre(nombreCompleto: String): String {
        val partes = nombreCompleto.split("""\s+""".toRegex())
        if (partes.isEmpty()) return "Desconocido"

        var primerNombre: String? = null
        var primerApellido: String? = null

        for (parte in partes) {
            if (!regexInicial.matches(parte)) {
                if (primerNombre == null) {
                    primerNombre = parte
                } else {
                    primerApellido = parte
                    break
                }
            }
        }

        return when {
            primerNombre != null && primerApellido != null -> "$primerNombre $primerApellido"
            primerNombre != null -> primerNombre
            else -> partes[0]
        }
    }

    private fun detectarTipo(mensaje: String): String {
        return when {
            mensaje.contains("Recibiste", ignoreCase = true) -> "INGRESO"
            mensaje.contains("te envió un pago", ignoreCase = true) -> "INGRESO"
            mensaje.contains("te enviaron", ignoreCase = true) -> "INGRESO"
            mensaje.contains("Enviaste", ignoreCase = true) -> "EGRESO"
            mensaje.contains("Pagaste", ignoreCase = true) -> "PAGO"
            mensaje.contains("Retiraste", ignoreCase = true) -> "RETIRO"
            else -> "OTRO"
        }
    }

    private fun extraerCodigoSeguridad(mensaje: String): String {
        return regexCodigo.find(mensaje)?.groupValues?.get(1) ?: ""
    }

    private fun formatearFecha(timestamp: Long): String {
        return dateFormatter.get()!!.format(Date(timestamp))
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown() // Liberar recursos del pool
        Log.d(TAG, "Servicio detenido")

        // Intentar reiniciar el servicio
        try {
            val intent = android.content.Intent(this, NotificationServiceRestarter::class.java)
            intent.action = "RESTART_NOTIFICATION_LISTENER"
            sendBroadcast(intent)
            Log.d(TAG, "Broadcast de reinicio enviado desde onDestroy")
        } catch (e: Exception) {
            Log.e(TAG, "Error al enviar broadcast: ${e.message}")
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        // No action needed
    }

    /**
     * Inicia el NotificationListener como Foreground Service Garantiza ejecución continua incluso
     * en Doze Mode y con pantalla apagada
     */
    private fun iniciarComoForegroundService() {
        try {
            val notification =
                    NotificationHelper.createForegroundNotification(
                            this,
                            "Capturando pagos",
                            "Servicio activo - Envío en tiempo real"
                    )

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10+ requiere especificar el tipo de servicio foreground
                startForeground(
                        NotificationHelper.NOTIFICATION_ID_FOREGROUND,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                )
            } else {
                startForeground(NotificationHelper.NOTIFICATION_ID_FOREGROUND, notification)
            }

            Log.d(TAG, "Servicio iniciado como FOREGROUND")
            DiagnosticLogger.servicioEstado("FOREGROUND", "Servicio en primer plano activo")
        } catch (e: Exception) {
            Log.e(TAG, "Error iniciando foreground service: ${e.message}")
            DiagnosticLogger.error(TAG, "Error iniciando foreground service", e)
        }
    }

    /** Inicia el servicio monitor en foreground que mantiene activo el listener */
    private fun iniciarServicioMonitor() {
        try {
            val intent = android.content.Intent(this, TransactionNotificationMonitor::class.java)

            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                androidx.core.content.ContextCompat.startForegroundService(this, intent)
            } else {
                startService(intent)
            }

            Log.d(TAG, "Servicio monitor iniciado")
        } catch (e: Exception) {
            Log.e(TAG, "Error al iniciar servicio monitor: ${e.message}")
        }
    }

    /**
     * Genera un hash SHA-256 unico para identificar notificaciones duplicadas Combina: mensaje +
     * monto + tipo + codigo_seguridad + timestamp
     *
     * El codigo de seguridad de Yape es UNICO por transaccion, garantizando 0% de falsos positivos
     * en la deduplicacion.
     */
    private fun generarHashNotificacion(
            mensaje: String,
            monto: String,
            tipo: String,
            codigoSeguridad: String,
            timestamp: Long
    ): String {
        // Si hay codigo de seguridad, usalo (es lo mas unico)
        val contenido =
                if (codigoSeguridad.isNotEmpty()) {
                    "$codigoSeguridad|$monto|$tipo|$timestamp"
                } else {
                    // Fallback sin codigo: mensaje completo + datos
                    "$mensaje|$monto|$tipo|$timestamp"
                }

        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val hashBytes = digest.digest(contenido.toByteArray())
            hashBytes.joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            // Fallback: usar hashCode si SHA-256 falla
            contenido.hashCode().toString()
        }
    }

    /** Inicializa los WakeLocks necesarios para mantener CPU activa durante el envio */
    private fun inicializarWakeLocks() {
        try {
            // PARTIAL_WAKE_LOCK - Mantiene CPU activa SIN encender pantalla
            // Este es el tipo correcto para operaciones en segundo plano
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock =
                    powerManager.newWakeLock(
                            PowerManager.PARTIAL_WAKE_LOCK,
                            "NotiPay::CpuWakeLock"
                    )
            wakeLock?.setReferenceCounted(false)

            // WifiManager WakeLock - Mantiene WiFi activo en modo de alto rendimiento
            val wifiManager =
                    applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            wifiLock =
                    wifiManager.createWifiLock(
                            WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                            "NotiPay::WifiLock"
                    )
            wifiLock?.setReferenceCounted(false)

            Log.d(TAG, "WakeLocks inicializados (PARTIAL_WAKE_LOCK)")
            DiagnosticLogger.wakeLock("INICIALIZADO", "PARTIAL_WAKE_LOCK + WIFI_HIGH_PERF")
        } catch (e: Exception) {
            Log.e(TAG, "Error al inicializar WakeLocks: ${e.message}")
            DiagnosticLogger.error(TAG, "Error inicializando WakeLocks", e)
        }
    }

    /**
     * Adquiere WakeLocks para mantener CPU activa y garantizar conexion de red Timeout: 60 segundos
     * (suficiente para enviar al backend incluso con red lenta)
     */
    private fun adquirirWakeLocks() {
        try {
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(60000) // 60 segundos - mas tiempo para redes lentas
                Log.d(TAG, "CPU WakeLock adquirido (60s)")
                DiagnosticLogger.wakeLock("ADQUIRIDO", "CPU (60s timeout)")
            }

            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
                Log.d(TAG, "WiFi WakeLock adquirido")
                DiagnosticLogger.wakeLock("ADQUIRIDO", "WiFi")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al adquirir WakeLocks: ${e.message}")
            DiagnosticLogger.error(TAG, "Error adquiriendo WakeLocks", e)
        }
    }

    /** Libera WakeLocks despues de enviar al backend */
    private fun liberarWakeLocks() {
        try {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
                Log.d(TAG, "CPU WakeLock liberado")
                DiagnosticLogger.wakeLock("LIBERADO", "CPU")
            }

            if (wifiLock?.isHeld == true) {
                wifiLock?.release()
                Log.d(TAG, "WiFi WakeLock liberado")
                DiagnosticLogger.wakeLock("LIBERADO", "WiFi")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error al liberar WakeLocks: ${e.message}")
            DiagnosticLogger.error(TAG, "Error liberando WakeLocks", e)
        }
    }
}
