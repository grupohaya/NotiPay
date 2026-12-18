package pe.notipay.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat

/** Helper para crear notificaciones del sistema */
object NotificationHelper {
  private const val CHANNEL_ID_FOREGROUND = "sync_foreground"
  private const val CHANNEL_ID_SYNC = "sync_notifications"

  const val NOTIFICATION_ID_FOREGROUND = 1001
  const val NOTIFICATION_ID_SYNC = 1002

  /** Inicializa los canales de notificación (Android 8.0+) */
  fun createNotificationChannels(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val notificationManager =
              context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

      // Canal para el servicio foreground
      val channelForeground =
              NotificationChannel(
                              CHANNEL_ID_FOREGROUND,
                              "Servicio de Escucha",
                              NotificationManager.IMPORTANCE_LOW
                      )
                      .apply {
                        description = "Mantiene el servicio de captura de notificaciones activo"
                        setShowBadge(false)
                      }

      // Canal para sincronización
      val channelSync =
              NotificationChannel(
                              CHANNEL_ID_SYNC,
                              "Sincronización",
                              NotificationManager.IMPORTANCE_LOW
                      )
                      .apply {
                        description = "Notificaciones de sincronización con el servidor"
                        setShowBadge(false)
                      }

      notificationManager.createNotificationChannel(channelForeground)
      notificationManager.createNotificationChannel(channelSync)
    }
  }

  /** Crea la notificación para el servicio foreground */
  fun createForegroundNotification(
          context: Context,
          title: String = "Capturando transacciones",
          message: String = "Servicio activo y escuchando"
  ): Notification {
    createNotificationChannels(context)

    return NotificationCompat.Builder(context, CHANNEL_ID_FOREGROUND)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true) // No se puede deslizar para cerrar
            .setShowWhen(false)
            .build()
  }

  /** Crea notificación para WorkManager sync */
  fun createSyncNotification(context: Context, title: String, message: String): Notification {
    createNotificationChannels(context)

    return NotificationCompat.Builder(context, CHANNEL_ID_SYNC)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
  }
}
