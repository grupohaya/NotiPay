package pe.notipay.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * BroadcastReceiver que reinicia el servicio de notificaciones cuando se mata o cuando el
 * dispositivo se reinicia
 */
class NotificationServiceRestarter : BroadcastReceiver() {

  companion object {
    private const val TAG = "ServiceRestarter"
  }

  override fun onReceive(context: Context?, intent: Intent?) {
    if (context == null || intent == null) return

    val action = intent.action
    Log.d(TAG, "BroadcastReceiver activado: $action")

    when (action) {
      Intent.ACTION_BOOT_COMPLETED -> {
        Log.d(TAG, "Dispositivo reiniciado - Iniciando servicio")
        reiniciarServicio(context)
      }
      Intent.ACTION_MY_PACKAGE_REPLACED -> {
        Log.d(TAG, "App actualizada - Reiniciando servicio")
        reiniciarServicio(context)
      }
      "android.service.notification.NotificationListenerService" -> {
        Log.d(TAG, "Servicio de notificación desconectado - Reiniciando")
        reiniciarServicio(context)
      }
      Intent.ACTION_PACKAGE_RESTARTED -> {
        if (intent.data?.schemeSpecificPart == context.packageName) {
          Log.d(TAG, "App reiniciada - Iniciando servicio")
          reiniciarServicio(context)
        }
      }
      "RESTART_NOTIFICATION_LISTENER" -> {
        Log.d(TAG, "Reinicio manual solicitado")
        reiniciarServicio(context)
      }
    }
  }

  private fun reiniciarServicio(context: Context) {
    try {
      // Verificar si el servicio está habilitado en SharedPreferences
      val prefs = context.getSharedPreferences("sync_config", Context.MODE_PRIVATE)
      val serviceEnabled = prefs.getBoolean("service_enabled", true)

      if (!serviceEnabled) {
        Log.d(TAG, "Servicio deshabilitado por el usuario - No reiniciar")
        return
      }

      // Verificar si tenemos permiso de escucha de notificaciones
      if (!isNotificationServiceEnabled(context)) {
        Log.w(TAG, "Sin permiso de notificaciones - No se puede reiniciar")
        return
      }

      // Iniciar TransactionNotificationMonitor como Foreground Service
      val intent = Intent(context, TransactionNotificationMonitor::class.java)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        ContextCompat.startForegroundService(context, intent)
      } else {
        context.startService(intent)
      }

      Log.d(TAG, "Servicio monitor iniciado correctamente")
    } catch (e: Exception) {
      Log.e(TAG, "Error al reiniciar servicio: ${e.message}", e)
    }
  }

  private fun isNotificationServiceEnabled(context: Context): Boolean {
    val packageName = context.packageName
    val flat =
            android.provider.Settings.Secure.getString(
                    context.contentResolver,
                    "enabled_notification_listeners"
            )
    return flat?.contains(packageName) == true
  }
}
