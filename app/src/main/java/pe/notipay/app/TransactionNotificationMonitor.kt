package pe.notipay.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.annotation.SuppressLint
import android.util.Log
import androidx.core.app.NotificationCompat

/**
 * Servicio en primer plano (Foreground Service) que monitorea y garantiza que
 * TransactionNotificationListener siempre este activo
 *
 * Este servicio:
 * - Mantiene una notificacion permanente (Android Oreo+)
 * - Mantiene un PARTIAL_WAKE_LOCK para que la CPU no entre en suspension profunda
 * - Verifica periodicamente que el listener este activo
 * - Previene que el sistema mate el servicio por optimizacion de bateria
 */
class TransactionNotificationMonitor : Service() {

  companion object {
    private const val TAG = "NotiPayMonitor"
    // Usar el mismo ID que NotificationHelper para unificar notificaciones
    private const val NOTIFICATION_ID = 1001
    private const val CHANNEL_ID = "sync_monitor"
    private const val CHANNEL_NAME = "Monitor de NotiPay"
  }

  // WakeLocks permanentes para mantener el servicio activo
  private var cpuWakeLock: PowerManager.WakeLock? = null
  private var wifiLock: WifiManager.WifiLock? = null

  override fun onCreate() {
    super.onCreate()
    Log.d(TAG, "Monitor de servicio iniciado")

    // Inicializar logger de diagnostico
    DiagnosticLogger.init(this)
    DiagnosticLogger.servicioEstado("MONITOR_INICIANDO", "onCreate")

    // Crear canal de notificacion (Android Oreo+)
    createNotificationChannel()

    // Iniciar como foreground service
    startForeground(NOTIFICATION_ID, createNotification())

    // Adquirir WakeLocks permanentes
    adquirirWakeLocksPermanentes()

    DiagnosticLogger.servicioEstado("MONITOR_INICIADO", "Foreground + WakeLocks")
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    Log.d(TAG, "Monitor recibio comando START")

    // Asegurar que estamos en foreground
    startForeground(NOTIFICATION_ID, createNotification())

    // Verificar que el NotificationListenerService tenga permisos
    verificarYSolicitarRebind()

    // START_STICKY: Android reiniciara el servicio si lo mata
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? {
    return null
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val importance = NotificationManager.IMPORTANCE_LOW
      val channel =
              NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = "Mantiene activo el servicio de captura"
                setShowBadge(false)
                enableLights(false)
                enableVibration(false)
                setSound(null, null)
              }

      val notificationManager =
              getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      notificationManager.createNotificationChannel(channel)
      Log.d(TAG, "Canal de notificacion creado")
    }
  }

  private fun createNotification(): Notification {
    // Intent para abrir la app al tocar la notificacion
    val intent = Intent(this, MainActivityCompose::class.java)
    val pendingIntent =
            PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    } else {
                      PendingIntent.FLAG_UPDATE_CURRENT
                    }
            )

    return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("NotiPay activo")
            .setContentText("Capturando transacciones")
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setOngoing(true) // No se puede deslizar para eliminar
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .setVisibility(
                    NotificationCompat.VISIBILITY_SECRET
            ) // No mostrar en pantalla de bloqueo
            .build()
  }

  private fun verificarYSolicitarRebind() {
    try {
      // Solicitar reconexion del NotificationListenerService (API 24+)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        android.service.notification.NotificationListenerService.requestRebind(
                android.content.ComponentName(this, TransactionNotificationListener::class.java)
        )
        Log.d(TAG, "Solicitado rebind del listener")
      }
    } catch (e: Exception) {
      Log.e(TAG, "Error al solicitar rebind: ${e.message}")
    }
  }

  override fun onDestroy() {
    super.onDestroy()
    Log.w(TAG, "Monitor destruido - Programando reinicio")
    DiagnosticLogger.servicioEstado("MONITOR_DESTRUIDO", "onDestroy")

    // Liberar WakeLocks
    liberarWakeLocksPermanentes()

    // Enviar broadcast para reiniciar el servicio
    val restartIntent = Intent(this, NotificationServiceRestarter::class.java)
    restartIntent.action = "RESTART_NOTIFICATION_LISTENER"
    sendBroadcast(restartIntent)
  }

  /**
   * Adquiere WakeLocks permanentes para mantener el servicio activo
   * - PARTIAL_WAKE_LOCK: Mantiene CPU activa sin encender pantalla
   * - WiFi Lock: Mantiene conexion WiFi activa
   */
  private fun adquirirWakeLocksPermanentes() {
    try {
      // CPU WakeLock - PARTIAL_WAKE_LOCK mantiene CPU activa
      val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
      cpuWakeLock =
              powerManager.newWakeLock(
                      PowerManager.PARTIAL_WAKE_LOCK,
                      "NotiPayMonitor::CpuWakeLock"
              )
      cpuWakeLock?.setReferenceCounted(false)
      cpuWakeLock?.acquire() // Sin timeout - permanente mientras el servicio este activo

      // WiFi WakeLock - Mantiene WiFi en modo de alto rendimiento
      val wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
      @Suppress("DEPRECATION")
      wifiLock =
              wifiManager.createWifiLock(
                      WifiManager.WIFI_MODE_FULL_HIGH_PERF,
                      "NotiPayMonitor::WifiLock"
              )
      wifiLock?.setReferenceCounted(false)
      wifiLock?.acquire()

      Log.d(TAG, "WakeLocks permanentes adquiridos")
      DiagnosticLogger.wakeLock("PERMANENTE_ADQUIRIDO", "CPU + WiFi (Monitor)")
    } catch (e: Exception) {
      Log.e(TAG, "Error al adquirir WakeLocks permanentes: ${e.message}")
      DiagnosticLogger.error(TAG, "Error adquiriendo WakeLocks permanentes", e)
    }
  }

  /** Libera los WakeLocks permanentes */
  private fun liberarWakeLocksPermanentes() {
    try {
      if (cpuWakeLock?.isHeld == true) {
        cpuWakeLock?.release()
        Log.d(TAG, "CPU WakeLock permanente liberado")
      }
      if (wifiLock?.isHeld == true) {
        wifiLock?.release()
        Log.d(TAG, "WiFi WakeLock permanente liberado")
      }
      DiagnosticLogger.wakeLock("PERMANENTE_LIBERADO", "CPU + WiFi (Monitor)")
    } catch (e: Exception) {
      Log.e(TAG, "Error al liberar WakeLocks: ${e.message}")
    }
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    super.onTaskRemoved(rootIntent)
    Log.w(TAG, "App removida de recientes - Manteniendo servicio")

    // Reiniciar el servicio aunque se cierre la app
    val restartIntent = Intent(applicationContext, this::class.java)
    val restartAlarmIntent =
            PendingIntent.getService(
                    applicationContext,
                    1,
                    restartIntent,
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
                    } else {
                      PendingIntent.FLAG_ONE_SHOT
                    }
            )

    val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarmManager.set(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            android.os.SystemClock.elapsedRealtime() + 1000,
            restartAlarmIntent
    )
  }
}
