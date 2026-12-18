package pe.notipay.app

import android.content.Context
import android.util.Log
import androidx.work.*
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import org.json.JSONObject

/**
 * WorkManager Worker para sincronizacion de transacciones pendientes
 *
 * Este Worker usa trabajo expedito para:
 * - Enviar transacciones pendientes al backend
 * - Reintentar envios fallidos
 * - Funcionar incluso durante Doze mode
 */
class SyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    companion object {
        private const val TAG = "SyncWorker"
        const val WORK_NAME = "notipay_sync_worker"

        /**
         * Programa el worker para ejecutarse periodicamente
         */
        fun schedule(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            // Worker periodico cada 15 minutos (minimo permitido por Android)
            val periodicWork = PeriodicWorkRequestBuilder<SyncWorker>(
                15, TimeUnit.MINUTES,
                5, TimeUnit.MINUTES // Flex interval
            )
                .setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    WorkRequest.MIN_BACKOFF_MILLIS,
                    TimeUnit.MILLISECONDS
                )
                .addTag("sync")
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                periodicWork
            )

            Log.d(TAG, "Worker periodico programado")
            DiagnosticLogger.info(TAG, "Worker periodico programado (15 min)")
        }

        /**
         * Ejecuta el worker inmediatamente como trabajo expedito
         */
        fun runNow(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val expeditedWork = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .addTag("sync_immediate")
                .build()

            WorkManager.getInstance(context).enqueue(expeditedWork)
            Log.d(TAG, "Worker expedito iniciado")
            DiagnosticLogger.info(TAG, "Worker expedito ejecutado")
        }

        /**
         * Programa un reintento después de 5 minutos si hay fallos
         */
        fun scheduleRetryIn5Minutes(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val retryWork = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .setInitialDelay(5, TimeUnit.MINUTES)
                .addTag("sync_retry_5min")
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "sync_retry_5min",
                ExistingWorkPolicy.REPLACE,
                retryWork
            )

            Log.d(TAG, "Reintento programado en 5 minutos")
            DiagnosticLogger.info(TAG, "Reintento programado en 5 min")
        }

        /**
         * Envia una transaccion especifica al backend
         * Para uso manual desde la UI
         */
        fun enviarTransaccion(
            context: Context,
            transaccion: TransaccionLocal,
            backendUrl: String,
            syncToken: String,
            dbHelper: DatabaseHelper
        ): Boolean {
            var connection: HttpURLConnection? = null
            val startTime = System.currentTimeMillis()

            try {
                val json = JSONObject().apply {
                    put("id_envio", transaccion.idEnvio)
                    put("monto", transaccion.monto)
                    put("persona", transaccion.persona)
                    put("tipo", transaccion.tipo)
                    put("codigo_seguridad", transaccion.codigoSeguridad.ifEmpty { "MANUAL" })
                    put("fecha", transaccion.fecha)
                    put("timestamp", transaccion.timestamp)
                    put("mensaje_completo", transaccion.mensajeCompleto)
                    put("dispositivo_id", android.provider.Settings.Secure.getString(
                        context.contentResolver,
                        android.provider.Settings.Secure.ANDROID_ID
                    ))
                    put("app_source", transaccion.appSource.ifEmpty { "sync_manual" })
                }

                connection = (URL(backendUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                    setRequestProperty("Connection", "close")

                    if (syncToken.isNotEmpty()) {
                        setRequestProperty("Authorization", "Bearer $syncToken")
                    }

                    connectTimeout = 15000
                    readTimeout = 15000
                    doOutput = true
                    useCaches = false
                }

                connection.outputStream.use { output ->
                    OutputStreamWriter(output, "UTF-8").use { writer ->
                        writer.write(json.toString())
                        writer.flush()
                    }
                }

                val responseCode = connection.responseCode
                SyncTokenValidator.onSendResult(context, responseCode)
                val elapsed = System.currentTimeMillis() - startTime

                return when {
                    responseCode in 200..299 -> {
                        dbHelper.marcarComoEnviado(transaccion.idEnvio, true)
                        DiagnosticLogger.backendEnvio(transaccion.idEnvio, true, responseCode, null, elapsed)
                        Log.d(TAG, "${transaccion.idEnvio.take(8)} enviado manualmente (${elapsed}ms)")
                        true
                    }
                    else -> {
                        dbHelper.marcarComoEnviado(transaccion.idEnvio, false, "HTTP $responseCode")
                        DiagnosticLogger.backendEnvio(transaccion.idEnvio, false, responseCode, "HTTP $responseCode", elapsed)
                        Log.w(TAG, "${transaccion.idEnvio.take(8)} fallo: $responseCode")
                        false
                    }
                }
            } catch (e: Exception) {
                val elapsed = System.currentTimeMillis() - startTime
                dbHelper.marcarComoEnviado(transaccion.idEnvio, false, e.message)
                DiagnosticLogger.backendEnvio(transaccion.idEnvio, false, null, e.message, elapsed)
                Log.e(TAG, "Error envio manual: ${e.message}")
                return false
            } finally {
                connection?.disconnect()
            }
        }
    }

    override suspend fun doWork(): Result {
        Log.d(TAG, "Worker iniciado - Sincronizando pendientes...")
        DiagnosticLogger.info(TAG, "Worker ejecutando sincronizacion")

        val dbHelper = DatabaseHelper(applicationContext)
        val prefs = applicationContext.getSharedPreferences("sync_config", Context.MODE_PRIVATE)
        val backendUrl = prefs.getString("backend_url", AppConfig.BACKEND_URL) ?: AppConfig.BACKEND_URL

        // Obtener token de configuración manual (no JWT)
        val syncToken = prefs.getString("auth_token", "") ?: ""

        if (backendUrl.isEmpty()) {
            Log.w(TAG, "Backend URL no configurada")
            DiagnosticLogger.warn(TAG, "Backend URL vacia - Worker finalizado")
            return Result.success()
        }

        // Obtener transacciones pendientes
        val pendientes = dbHelper.obtenerTransaccionesPendientes()

        if (pendientes.isEmpty()) {
            Log.d(TAG, "No hay transacciones pendientes")
            DiagnosticLogger.info(TAG, "Sin pendientes - Worker OK")
            return Result.success()
        }

        Log.d(TAG, "Enviando ${pendientes.size} transacciones pendientes...")
        DiagnosticLogger.info(TAG, "Procesando ${pendientes.size} pendientes")

        var enviadas = 0
        var fallidas = 0

        for (transaccion in pendientes) {
            // Reintentar hasta 5 veces con delays progresivos
            var exito = false
            var intentos = 0
            val maxIntentos = 5

            while (!exito && intentos < maxIntentos) {
                intentos++
                exito = enviarAlBackend(transaccion, backendUrl, syncToken, dbHelper)

                if (!exito && intentos < maxIntentos) {
                    // Delay progresivo: 2s, 4s, 8s, 16s
                    val delay = 2000L * (1 shl (intentos - 1)) // 2^(n-1) * 2000ms
                    Log.d(TAG, "Intento $intentos/$maxIntentos fallido - reintentando en ${delay}ms")
                    DiagnosticLogger.info(TAG, "Reintento $intentos/$maxIntentos en ${delay}ms", transaccion.idEnvio.take(8))
                    Thread.sleep(delay)
                }
            }

            if (exito) {
                enviadas++
                Log.d(TAG, "${transaccion.idEnvio.take(8)} enviado exitosamente (intentos: $intentos)")
            } else {
                fallidas++
                Log.w(TAG, "${transaccion.idEnvio.take(8)} falló después de $maxIntentos intentos")
            }

            // Pequena pausa entre transacciones para no saturar
            if (pendientes.size > 5) {
                Thread.sleep(200)
            }
        }

        Log.d(TAG, "Sync completado: $enviadas enviadas, $fallidas fallidas")
        DiagnosticLogger.info(TAG, "Sync: $enviadas OK, $fallidas FAIL")

        // Si hay fallidas después de 5 intentos cada una, programar reintento en 5 min
        if (fallidas > 0) {
            scheduleRetryIn5Minutes(applicationContext)
            Log.d(TAG, "Hay $fallidas pendientes - reintento programado en 5 min")
        }

        return if (fallidas > 0 && enviadas == 0) {
            Result.retry() // Reintentar si todo falló
        } else {
            Result.success()
        }
    }

    private fun enviarAlBackend(
        transaccion: TransaccionLocal,
        backendUrl: String,
        syncToken: String,
        dbHelper: DatabaseHelper
    ): Boolean {
        var connection: HttpURLConnection? = null
        val startTime = System.currentTimeMillis()

        try {
            val json = JSONObject().apply {
                put("id_envio", transaccion.idEnvio)
                put("monto", transaccion.monto)
                put("persona", transaccion.persona)
                put("tipo", transaccion.tipo)
                put("codigo_seguridad", transaccion.codigoSeguridad.ifEmpty { "MANUAL" })
                put("fecha", transaccion.fecha)
                put("timestamp", transaccion.timestamp)
                put("mensaje_completo", transaccion.mensajeCompleto)
                put("dispositivo_id", android.provider.Settings.Secure.getString(
                    applicationContext.contentResolver,
                    android.provider.Settings.Secure.ANDROID_ID
                ))
                put("app_source", transaccion.appSource.ifEmpty { "sync_manual" })
            }

            connection = (URL(backendUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Connection", "close")

                if (syncToken.isNotEmpty()) {
                    setRequestProperty("Authorization", "Bearer $syncToken")
                }

                connectTimeout = 15000 // 15s
                readTimeout = 15000 // 15s
                doOutput = true
                useCaches = false
            }

            connection.outputStream.use { output ->
                OutputStreamWriter(output, "UTF-8").use { writer ->
                    writer.write(json.toString())
                    writer.flush() // Forzar envío inmediato del buffer
                }
            }

            val responseCode = connection.responseCode
            val elapsed = System.currentTimeMillis() - startTime

            return when {
                responseCode in 200..299 -> {
                    dbHelper.marcarComoEnviado(transaccion.idEnvio, true)
                    DiagnosticLogger.backendEnvio(transaccion.idEnvio, true, responseCode, null, elapsed)
                    Log.d(TAG, "${transaccion.idEnvio.take(8)} enviado (${elapsed}ms)")
                    true
                }
                else -> {
                    dbHelper.marcarComoEnviado(transaccion.idEnvio, false, "HTTP $responseCode")
                    DiagnosticLogger.backendEnvio(transaccion.idEnvio, false, responseCode, "HTTP $responseCode", elapsed)
                    Log.w(TAG, "${transaccion.idEnvio.take(8)} fallo: $responseCode")
                    false
                }
            }
        } catch (e: Exception) {
            val elapsed = System.currentTimeMillis() - startTime
            dbHelper.marcarComoEnviado(transaccion.idEnvio, false, e.message)
            DiagnosticLogger.backendEnvio(transaccion.idEnvio, false, null, e.message, elapsed)
            Log.e(TAG, "Error: ${e.message}")
            return false
        } finally {
            connection?.disconnect()
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = androidx.core.app.NotificationCompat.Builder(
            applicationContext,
            "sync_monitor"
        )
            .setContentTitle("Sincronizando...")
            .setContentText("Enviando transacciones pendientes")
            .setSmallIcon(android.R.drawable.ic_menu_upload)
            .setOngoing(true)
            .build()

        return ForegroundInfo(9998, notification)
    }
}
