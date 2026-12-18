package pe.notipay.app

import android.content.Context
import android.util.Log
import androidx.work.*
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Worker con ExpeditedWork para enviar notificaciones al backend con alta prioridad Se ejecuta
 * inmediatamente incluso en Doze Mode, garantizando envío en tiempo real
 */
class NotificationSyncWorker(appContext: Context, workerParams: WorkerParameters) :
        CoroutineWorker(appContext, workerParams) {

  companion object {
    private const val TAG = "NotificationSyncWorker"
    private const val WORK_TAG = "notification_sync"

    /**
     * Encola un trabajo expedito para enviar la notificación inmediatamente
     * @param context Contexto de la aplicación
     * @param transaccionJson Datos de la transacción en formato JSON
     * @param idEnvio ID único del envío
     */
    fun enqueueExpedited(context: Context, transaccionJson: String, idEnvio: String) {
      val inputData =
              Data.Builder()
                      .putString("transaccion", transaccionJson)
                      .putString("id_envio", idEnvio)
                      .build()

      // Constraints: Solo cuando hay conexión de red
      val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

      val workRequest =
              OneTimeWorkRequestBuilder<NotificationSyncWorker>()
                      .setInputData(inputData)
                      .setConstraints(constraints)
                      .addTag(WORK_TAG)
                      .addTag(idEnvio)
                      .setExpedited(
                              OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST
                      ) // Fallback si no hay cuota
                      .setBackoffCriteria(
                              BackoffPolicy.EXPONENTIAL,
                              WorkRequest.MIN_BACKOFF_MILLIS,
                              TimeUnit.MILLISECONDS
                      )
                      .build()

      WorkManager.getInstance(context)
              .enqueueUniqueWork(
                      idEnvio, // Nombre único para evitar duplicados
                      ExistingWorkPolicy.KEEP, // Si ya existe, mantener el existente
                      workRequest
              )

      Log.d(TAG, "Trabajo expedito encolado: $idEnvio")
      DiagnosticLogger.info(TAG, "WorkManager: Trabajo expedito encolado", idEnvio)
    }
  }

  override suspend fun doWork(): Result {
    val startTime = System.currentTimeMillis()

    try {
      // Indicar que es un trabajo expedito (alta prioridad)
      setForeground(createForegroundInfo())

      val transaccionJson = inputData.getString("transaccion") ?: return Result.failure()
      val idEnvio = inputData.getString("id_envio") ?: return Result.failure()

      Log.d(TAG, "Iniciando envío expedito: $idEnvio")
      DiagnosticLogger.info(TAG, "WorkManager: Iniciando envío expedito", idEnvio)

      // Enviar al backend
      val exitoso = enviarAlBackend(transaccionJson, idEnvio)

      val elapsed = System.currentTimeMillis() - startTime

      return if (exitoso) {
        Log.d(TAG, "Envío exitoso en ${elapsed}ms: $idEnvio")
        DiagnosticLogger.info(TAG, "WorkManager: Envío exitoso en ${elapsed}ms", idEnvio)

        // Actualizar BD como enviado
        actualizarEstadoBD(idEnvio, true)

        Result.success()
      } else {
        Log.w(TAG, "Envío falló, reintentando: $idEnvio")
        DiagnosticLogger.warn(TAG, "WorkManager: Envío falló, reintentando", idEnvio)
        Result.retry()
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error en worker: ${e.message}", e)
      DiagnosticLogger.error(TAG, "WorkManager: Error en worker", e)
      return Result.retry()
    }
  }

  /** Crea ForegroundInfo para el trabajo expedito Requerido para ExpeditedWork en Android 12+ */
  private fun createForegroundInfo(): ForegroundInfo {
    val notification =
            NotificationHelper.createSyncNotification(
                    applicationContext,
                    "Sincronizando transacción",
                    "Enviando al servidor..."
            )

    return ForegroundInfo(NotificationHelper.NOTIFICATION_ID_SYNC, notification)
  }

  /**
   * Envía la transacción al backend
   * @return true si el envío fue exitoso, false en caso contrario
   */
  private fun enviarAlBackend(transaccionJson: String, idEnvio: String): Boolean {
    var connection: HttpURLConnection? = null

    try {
      val prefs = applicationContext.getSharedPreferences("sync_config", Context.MODE_PRIVATE)
      val backendUrl = prefs.getString("backend_url", "") ?: ""

      if (backendUrl.isEmpty()) {
        Log.e(TAG, "Backend URL no configurada")
        DiagnosticLogger.error(TAG, "Backend URL no configurada")
        return false
      }

      val url = URL(backendUrl)
      connection = url.openConnection() as HttpURLConnection

      connection.apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = 15000 // 15 segundos
        readTimeout = 15000
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("User-Agent", "NotiPay/1.0")
        setRequestProperty("X-Request-ID", idEnvio)
      }

      // Enviar datos
      OutputStreamWriter(connection.outputStream).use { writer ->
        writer.write(transaccionJson)
        writer.flush()
      }

      val responseCode = connection.responseCode

      if (responseCode in 200..299) {
        Log.d(TAG, "Backend respondió: $responseCode")
        DiagnosticLogger.backendEnvio(idEnvio, true, responseCode)
        return true
      } else {
        Log.w(TAG, "Backend error: $responseCode")
        DiagnosticLogger.backendEnvio(idEnvio, false, responseCode)
        return false
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error enviando al backend: ${e.message}", e)
      DiagnosticLogger.error(TAG, "Error enviando al backend", e)
      return false
    } finally {
      connection?.disconnect()
    }
  }

  /** Actualiza el estado de la transacción en la BD local */
  private fun actualizarEstadoBD(idEnvio: String, exitoso: Boolean) {
    try {
      val dbHelper = DatabaseHelper(applicationContext)
      dbHelper.marcarComoEnviado(idEnvio, exitoso)
      Log.d(TAG, "BD actualizada: $idEnvio")
    } catch (e: Exception) {
      Log.e(TAG, "Error actualizando BD: ${e.message}")
    }
  }
}
