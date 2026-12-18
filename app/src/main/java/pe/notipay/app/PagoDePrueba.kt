package pe.notipay.app

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlin.random.Random

/**
 * Pago de prueba: NotiPay publica una notificacion con el mismo texto que una de pago real y la captura por el
 * camino normal (permiso de acceso a notificaciones, lectura, historial y envio al backend con app_source "PRUEBA").
 * Sirve para probar todo el recorrido sin esperar un pago real.
 */
object PagoDePrueba {
    private const val CHANNEL_ID = "notipay_pago_prueba"
    private const val EXTRA_PRUEBA = "pe.notipay.app.PAGO_PRUEBA"
    const val APP_SOURCE = "PRUEBA"

    /** Solo las notificaciones que publica [publicar] (de NotiPay y con la marca de prueba). */
    fun esNotificacionDePrueba(sbn: StatusBarNotification): Boolean =
        sbn.notification?.extras?.getBoolean(EXTRA_PRUEBA, false) == true

    fun puedePublicar(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Publica la notificacion de prueba. El codigo de seguridad es aleatorio para que cada prueba sea un pago nuevo. */
    fun publicar(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Pagos de prueba", NotificationManager.IMPORTANCE_HIGH)
            )
        }

        val codigo = Random.nextInt(1000, 10000)
        val texto = "Cliente Prueba te envió un pago por S/ 25.50. El cód. de seguridad es: $codigo"
        val notificacion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("Pago de prueba")
            .setContentText(texto)
            .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .addExtras(Bundle().apply { putBoolean(EXTRA_PRUEBA, true) })
            .build()

        manager.notify(codigo, notificacion)
    }
}
