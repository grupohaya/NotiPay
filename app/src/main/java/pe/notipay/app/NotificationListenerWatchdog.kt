package pe.notipay.app

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * JobService que verifica periódicamente que el NotificationListener esté activo y lo reinicia
 * si es necesario. Funciona como capa de respaldo adicional.
 *
 * Este servicio se ejecuta incluso si:
 * - La app está cerrada
 * - La pantalla está apagada
 * - El dispositivo está en Doze Mode
 */
class NotificationListenerWatchdog : JobService() {

  companion object {
    private const val TAG = "ListenerWatchdog"
    private const val JOB_ID = 1001
    private const val CHECK_INTERVAL_MS = 15 * 60 * 1000L // 15 minutos

    /** Programa el JobService para que verifique periódicamente */
    fun scheduleJob(context: Context) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) {
        Log.w(TAG, "JobScheduler no disponible en API < 21")
        return
      }

      val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
      val componentName = ComponentName(context, NotificationListenerWatchdog::class.java)

      val jobInfo =
              JobInfo.Builder(JOB_ID, componentName)
                      .setPeriodic(CHECK_INTERVAL_MS)
                      .setRequiredNetworkType(JobInfo.NETWORK_TYPE_NONE) // No requiere red
                      .setPersisted(true) // Sobrevive a reinicios del dispositivo
                      .apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                          // Permitir que se ejecute incluso en bajo batería (API 26+)
                          setRequiresBatteryNotLow(false)
                          setRequiresCharging(false)
                          setRequiresDeviceIdle(false)
                        }
                      }
                      .build()

      val result = jobScheduler.schedule(jobInfo)

      if (result == JobScheduler.RESULT_SUCCESS) {
        Log.d(TAG, "Job programado correctamente (cada 15 min)")
      } else {
        Log.e(TAG, "Error al programar Job")
      }
    }

    /** Cancela el JobService */
    fun cancelJob(context: Context) {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.LOLLIPOP) return

      val jobScheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler
      jobScheduler.cancel(JOB_ID)
      Log.d(TAG, "Job cancelado")
    }
  }

  override fun onStartJob(params: JobParameters?): Boolean {
    Log.d(TAG, "Verificando estado del listener...")

    // Ejecutar verificación en background
    Thread {
              try {
                verificarYReiniciarServicio()
              } finally {
                // Informar que el job terminó
                jobFinished(params, false)
              }
            }
            .start()

    // true = trabajo en background activo
    return true
  }

  override fun onStopJob(params: JobParameters?): Boolean {
    Log.w(TAG, "Job detenido prematuramente")
    // true = reprogramar el job
    return true
  }

  private fun verificarYReiniciarServicio() {
    try {
      // 1. Verificar si el servicio está habilitado en preferencias
      val prefs = getSharedPreferences("sync_config", MODE_PRIVATE)
      val serviceEnabled = prefs.getBoolean("service_enabled", true)

      if (!serviceEnabled) {
        Log.d(TAG, "Servicio deshabilitado por el usuario")
        return
      }

      // 2. Verificar si tenemos permiso de notificaciones
      if (!isNotificationServiceEnabled()) {
        Log.w(TAG, "Sin permiso de notificaciones")
        return
      }

      // 3. Verificar si el servicio monitor está activo
      if (!isServiceRunning(TransactionNotificationMonitor::class.java)) {
        Log.w(TAG, "Servicio monitor NO activo - Reiniciando...")
        reiniciarServicioMonitor()
      } else {
        Log.d(TAG, "Servicio monitor activo")
      }

      // 4. Solicitar rebind del NotificationListener (API 24+)
      try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          android.service.notification.NotificationListenerService.requestRebind(
                  ComponentName(this, TransactionNotificationListener::class.java)
          )
          Log.d(TAG, "Rebind solicitado")
        }
      } catch (e: Exception) {
        Log.e(TAG, "Error al solicitar rebind: ${e.message}")
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error en verificación: ${e.message}", e)
    }
  }

  private fun isNotificationServiceEnabled(): Boolean {
    val packageName = packageName
    val flat =
            android.provider.Settings.Secure.getString(
                    contentResolver,
                    "enabled_notification_listeners"
            )
    return flat?.contains(packageName) == true
  }

  private fun isServiceRunning(serviceClass: Class<*>): Boolean {
    val manager = getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
    @Suppress("DEPRECATION")
    for (service in manager.getRunningServices(Int.MAX_VALUE)) {
      if (serviceClass.name == service.service.className) {
        return true
      }
    }
    return false
  }

  private fun reiniciarServicioMonitor() {
    try {
      val intent = Intent(this, TransactionNotificationMonitor::class.java)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ContextCompat.startForegroundService(this, intent)
      } else {
        startService(intent)
      }

      Log.d(TAG, "Servicio monitor reiniciado")
    } catch (e: Exception) {
      Log.e(TAG, "Error al reiniciar servicio: ${e.message}", e)
    }
  }
}
