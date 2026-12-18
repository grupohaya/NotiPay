package pe.notipay.app

import android.content.Context
import android.os.PowerManager
import android.util.Log

/**
 * Logger de diagnostico para rastrear eventos cuando el dispositivo esta en reposo
 *
 * Uso:
 * DiagnosticLogger.init(context)
 * DiagnosticLogger.info("Tag", "Mensaje")
 * DiagnosticLogger.error("Tag", "Error", exception)
 */
object DiagnosticLogger {
    private const val TAG = "DiagnosticLogger"

    private var dbHelper: DatabaseHelper? = null
    private var powerManager: PowerManager? = null
    private var initialized = false

    /**
     * Inicializa el logger con el contexto de la aplicacion
     */
    fun init(context: Context) {
        if (!initialized) {
            dbHelper = DatabaseHelper(context.applicationContext)
            powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            initialized = true
            Log.d(TAG, "DiagnosticLogger inicializado")
        }
    }

    /**
     * Obtiene el estado actual de la pantalla
     */
    private fun getScreenState(): String {
        return try {
            val isOn = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.KITKAT_WATCH) {
                powerManager?.isInteractive ?: true
            } else {
                @Suppress("DEPRECATION")
                powerManager?.isScreenOn ?: true
            }
            if (isOn) "ON" else "OFF"
        } catch (e: Exception) {
            "UNKNOWN"
        }
    }

    /**
     * Log de nivel INFO
     */
    fun info(tag: String, mensaje: String, extraData: String? = null) {
        log("INFO", tag, mensaje, extraData)
    }

    /**
     * Log de nivel DEBUG
     */
    fun debug(tag: String, mensaje: String, extraData: String? = null) {
        log("DEBUG", tag, mensaje, extraData)
    }

    /**
     * Log de nivel WARN
     */
    fun warn(tag: String, mensaje: String, extraData: String? = null) {
        log("WARN", tag, mensaje, extraData)
    }

    /**
     * Log de nivel ERROR
     */
    fun error(tag: String, mensaje: String, exception: Exception? = null) {
        val extra = exception?.let { "${it.javaClass.simpleName}: ${it.message}" }
        log("ERROR", tag, mensaje, extra)
    }

    /**
     * Log especifico para notificaciones recibidas
     */
    fun notificacionRecibida(
            packageName: String,
            mensaje: String,
            monto: String,
            tipo: String
    ) {
        val screenState = getScreenState()
        val extra = """{"package":"$packageName","monto":"$monto","tipo":"$tipo","screen":"$screenState"}"""

        dbHelper?.insertarLog(
                nivel = "INFO",
                tag = "NOTIF_RECIBIDA",
                mensaje = mensaje.take(100), // Limitar longitud
                pantallaEstado = screenState,
                extraData = extra
        )

        Log.d(TAG, "[$screenState] Notificacion: $tipo S/$monto")
    }

    /**
     * Log especifico para envio al backend
     */
    fun backendEnvio(
            idEnvio: String,
            exito: Boolean,
            responseCode: Int? = null,
            error: String? = null,
            tiempoMs: Long? = null
    ) {
        val screenState = getScreenState()
        val nivel = if (exito) "INFO" else "ERROR"
        val mensaje = if (exito) {
            "Backend OK (${responseCode ?: 200}) en ${tiempoMs ?: 0}ms"
        } else {
            "Backend FALLO: ${error ?: "Error desconocido"}"
        }

        val extra = """{"id":"${idEnvio.take(8)}","code":$responseCode,"ms":$tiempoMs,"ok":$exito}"""

        dbHelper?.insertarLog(
                nivel = nivel,
                tag = "BACKEND",
                mensaje = mensaje,
                pantallaEstado = screenState,
                extraData = extra
        )

        val estado = if (exito) "OK" else "FAIL"
        Log.d(TAG, "[$screenState] Backend $estado: $mensaje")
    }

    /**
     * Log especifico para estado del servicio
     */
    fun servicioEstado(estado: String, detalle: String? = null) {
        val screenState = getScreenState()
        val extra = detalle?.let { """{"detalle":"$it"}""" }

        dbHelper?.insertarLog(
                nivel = "INFO",
                tag = "SERVICIO",
                mensaje = estado,
                pantallaEstado = screenState,
                extraData = extra
        )

        Log.d(TAG, "[$screenState] Servicio: $estado")
    }

    /**
     * Log especifico para WakeLock
     */
    fun wakeLock(accion: String, tipo: String) {
        val screenState = getScreenState()

        dbHelper?.insertarLog(
                nivel = "DEBUG",
                tag = "WAKELOCK",
                mensaje = "$accion: $tipo",
                pantallaEstado = screenState,
                extraData = null
        )

        Log.d(TAG, "[$screenState] WakeLock $accion: $tipo")
    }

    /**
     * Metodo generico de log
     */
    private fun log(nivel: String, tag: String, mensaje: String, extraData: String?) {
        val screenState = getScreenState()

        dbHelper?.insertarLog(
                nivel = nivel,
                tag = tag,
                mensaje = mensaje,
                pantallaEstado = screenState,
                extraData = extraData
        )

        // Tambien log al sistema Android
        when (nivel) {
            "ERROR" -> Log.e(tag, "[$screenState] $mensaje")
            "WARN" -> Log.w(tag, "[$screenState] $mensaje")
            "DEBUG" -> Log.d(tag, "[$screenState] $mensaje")
            else -> Log.i(tag, "[$screenState] $mensaje")
        }
    }

    /**
     * Obtiene los logs almacenados
     */
    fun getLogs(limite: Int = 100): List<DiagnosticLog> {
        return dbHelper?.obtenerLogs(limite) ?: emptyList()
    }

    /**
     * Obtiene solo los logs cuando la pantalla estaba apagada
     */
    fun getLogsPantallaApagada(limite: Int = 50): List<DiagnosticLog> {
        return dbHelper?.obtenerLogsPantallaApagada(limite) ?: emptyList()
    }

    /**
     * Limpia todos los logs
     */
    fun clearLogs() {
        dbHelper?.limpiarLogs()
        Log.d(TAG, "Logs limpiados")
    }

    /**
     * Elimina logs más antiguos que el número de días especificado
     * @param daysToKeep Número de días a mantener
     * @return Número de logs eliminados
     */
    fun deleteOldLogs(daysToKeep: Int): Int {
        val deletedCount = dbHelper?.eliminarLogsAntiguosPorDias(daysToKeep) ?: 0
        Log.d(TAG, "Eliminados $deletedCount logs más antiguos de $daysToKeep días")
        return deletedCount
    }

    /**
     * Cuenta total de logs
     */
    fun countLogs(): Int {
        return dbHelper?.contarLogs() ?: 0
    }

    /**
     * Estadisticas de logs por nivel
     */
    fun getStats(): Map<String, Int> {
        return dbHelper?.contarLogsPorNivel() ?: emptyMap()
    }
}
