package pe.notipay.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

object DeviceSetupHelper {

    enum class Brand(val displayName: String) {
        OPPO("Oppo"),
        REALME("Realme"),
        ONEPLUS("OnePlus"),
        XIAOMI("Xiaomi"),
        HUAWEI("Huawei"),
        HONOR("Honor"),
        VIVO("Vivo"),
        SAMSUNG("Samsung"),
        OTHER("Generico")
    }

    data class SetupStep(
        val order: Int,
        val title: String,
        val description: String,
        val openIntent: ((Context) -> Boolean)? = null
    )

    fun detectBrand(): Brand {
        val manufacturer = Build.MANUFACTURER.lowercase()
        val brand = Build.BRAND.lowercase()
        return when {
            manufacturer.contains("oppo") || brand.contains("oppo") -> Brand.OPPO
            manufacturer.contains("realme") || brand.contains("realme") -> Brand.REALME
            manufacturer.contains("oneplus") || brand.contains("oneplus") -> Brand.ONEPLUS
            manufacturer.contains("xiaomi") || manufacturer.contains("redmi") ||
                brand.contains("xiaomi") || brand.contains("redmi") -> Brand.XIAOMI
            manufacturer.contains("huawei") || brand.contains("huawei") -> Brand.HUAWEI
            manufacturer.contains("honor") || brand.contains("honor") -> Brand.HONOR
            manufacturer.contains("vivo") || brand.contains("vivo") -> Brand.VIVO
            manufacturer.contains("samsung") || brand.contains("samsung") -> Brand.SAMSUNG
            else -> Brand.OTHER
        }
    }

    /**
     * Retorna true si el dispositivo es de un fabricante que requiere
     * configuracion adicional para garantizar ejecucion en segundo plano.
     */
    fun requiresExtraSetup(): Boolean {
        return when (detectBrand()) {
            Brand.OPPO, Brand.REALME, Brand.ONEPLUS,
            Brand.XIAOMI, Brand.HUAWEI, Brand.HONOR,
            Brand.VIVO -> true
            Brand.SAMSUNG, Brand.OTHER -> false
        }
    }

    fun isMarkedAsConfigured(context: Context): Boolean {
        val prefs = context.getSharedPreferences("sync_config", Context.MODE_PRIVATE)
        return prefs.getBoolean("device_setup_completed", false)
    }

    fun markAsConfigured(context: Context) {
        val prefs = context.getSharedPreferences("sync_config", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("device_setup_completed", true).apply()
    }

    fun resetConfiguredFlag(context: Context) {
        val prefs = context.getSharedPreferences("sync_config", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("device_setup_completed", false).apply()
    }

    fun getStepsForCurrentDevice(): List<SetupStep> {
        return when (detectBrand()) {
            Brand.OPPO, Brand.REALME -> oppoSteps()
            Brand.ONEPLUS -> onePlusSteps()
            Brand.XIAOMI -> xiaomiSteps()
            Brand.HUAWEI, Brand.HONOR -> huaweiSteps()
            Brand.VIVO -> vivoSteps()
            Brand.SAMSUNG -> samsungSteps()
            Brand.OTHER -> genericSteps()
        }
    }

    fun getBrandWarning(): String {
        return when (detectBrand()) {
            Brand.OPPO, Brand.REALME -> "ColorOS/RealmeUI cierra apps en segundo plano de forma agresiva. Configura los siguientes pasos para que NotiPay capture todos tus pagos."
            Brand.ONEPLUS -> "OxygenOS puede pausar la app en reposo profundo. Configura los siguientes ajustes para evitarlo."
            Brand.XIAOMI -> "MIUI/HyperOS cierra apps en segundo plano. Realiza estos pasos para que NotiPay funcione sin interrupciones."
            Brand.HUAWEI, Brand.HONOR -> "EMUI/HarmonyOS gestiona apps de forma agresiva. Realiza estos pasos para mantener la captura activa."
            Brand.VIVO -> "FuntouchOS/OriginOS cierra apps en reposo. Configura los siguientes pasos para evitarlo."
            Brand.SAMSUNG -> "One UI puede aplicar restricciones a apps no usadas. Configura los siguientes ajustes."
            Brand.OTHER -> "Configura el dispositivo para asegurar que la app funcione en segundo plano."
        }
    }

    // ============================================================
    // PASOS POR FABRICANTE
    // ============================================================

    private fun oppoSteps(): List<SetupStep> = listOf(
        SetupStep(
            order = 1,
            title = "Desactivar optimización de batería",
            description = "Ajustes > Batería > NotiPay > No optimizar",
            openIntent = ::openBatteryOptimizationSettings
        ),
        SetupStep(
            order = 2,
            title = "Permitir inicio automático",
            description = "Administrador del teléfono > Permisos > Auto-arranque > Activar NotiPay",
            openIntent = ::openOppoAutoStart
        ),
        SetupStep(
            order = 3,
            title = "Actividad en segundo plano",
            description = "Ajustes > Batería > Uso en segundo plano > NotiPay > Permitir",
            openIntent = ::openOppoBackgroundActivity
        ),
        SetupStep(
            order = 4,
            title = "Bloquear en multitarea",
            description = "Abre la pantalla de recientes, mantén presionada la card de NotiPay y selecciona el ícono de candado.",
            openIntent = null
        ),
        SetupStep(
            order = 5,
            title = "Desactivar modo de sueño optimizado",
            description = "Ajustes > Batería > Más ajustes > Modo de sueño optimizado > Desactivar",
            openIntent = ::openBatterySettings
        ),
        SetupStep(
            order = 6,
            title = "Confirmar acceso a notificaciones",
            description = "Ajustes > Privacidad > Permisos especiales > Acceso a notificaciones > NotiPay",
            openIntent = ::openNotificationListenerSettings
        )
    )

    private fun onePlusSteps(): List<SetupStep> = listOf(
        SetupStep(
            order = 1,
            title = "Desactivar optimización de batería",
            description = "Ajustes > Batería > Optimización > NotiPay > No optimizar",
            openIntent = ::openBatteryOptimizationSettings
        ),
        SetupStep(
            order = 2,
            title = "Permitir inicio en cadena",
            description = "Ajustes > Apps > Inicio automático > Activar NotiPay",
            openIntent = ::openOnePlusChainLaunch
        ),
        SetupStep(
            order = 3,
            title = "Modo de sueño profundo",
            description = "Ajustes > Batería > Modo de sueño profundo > Excluir NotiPay",
            openIntent = ::openBatterySettings
        ),
        SetupStep(
            order = 4,
            title = "Bloquear en multitarea",
            description = "En la pantalla de recientes, desliza hacia abajo la card o usa el menu para bloquear.",
            openIntent = null
        ),
        SetupStep(
            order = 5,
            title = "Confirmar acceso a notificaciones",
            description = "Ajustes > Apps > Acceso especial > Acceso a notificaciones",
            openIntent = ::openNotificationListenerSettings
        )
    )

    private fun xiaomiSteps(): List<SetupStep> = listOf(
        SetupStep(
            order = 1,
            title = "Activar inicio automático",
            description = "Seguridad > Permisos > Inicio automático > Activar NotiPay",
            openIntent = ::openXiaomiAutoStart
        ),
        SetupStep(
            order = 2,
            title = "Desactivar restricciones de batería",
            description = "Ajustes > Apps > NotiPay > Ahorro batería > Sin restricciones",
            openIntent = ::openBatteryOptimizationSettings
        ),
        SetupStep(
            order = 3,
            title = "Permitir actividad en segundo plano",
            description = "Ajustes > Apps > NotiPay > Otros permisos > Iniciar en segundo plano",
            openIntent = ::openAppDetails
        ),
        SetupStep(
            order = 4,
            title = "Bloquear en multitarea",
            description = "Mantén presionada la card de NotiPay en la pantalla de recientes y selecciona el candado.",
            openIntent = null
        ),
        SetupStep(
            order = 5,
            title = "Confirmar acceso a notificaciones",
            description = "Ajustes > Notificaciones > Acceso a notificaciones > NotiPay",
            openIntent = ::openNotificationListenerSettings
        )
    )

    private fun huaweiSteps(): List<SetupStep> = listOf(
        SetupStep(
            order = 1,
            title = "App Launch manual",
            description = "Ajustes > Batería > App Launch > NotiPay > Desactivar gestión automática y activar las 3 opciones",
            openIntent = ::openHuaweiAppLaunch
        ),
        SetupStep(
            order = 2,
            title = "Apps protegidas",
            description = "Ajustes > Batería > Apps protegidas > Activar NotiPay",
            openIntent = ::openHuaweiProtectedApps
        ),
        SetupStep(
            order = 3,
            title = "Desactivar optimización de batería",
            description = "Ajustes > Batería > Optimización de batería > NotiPay > No permitir",
            openIntent = ::openBatteryOptimizationSettings
        ),
        SetupStep(
            order = 4,
            title = "Bloquear en multitarea",
            description = "Abre recientes, mantén presionada la card y selecciona el candado.",
            openIntent = null
        ),
        SetupStep(
            order = 5,
            title = "Confirmar acceso a notificaciones",
            description = "Ajustes > Apps > Acceso especial > Acceso a notificaciones",
            openIntent = ::openNotificationListenerSettings
        )
    )

    private fun vivoSteps(): List<SetupStep> = listOf(
        SetupStep(
            order = 1,
            title = "Permitir inicio automático",
            description = "iManager > Administración de apps > Inicio automático > Activar NotiPay",
            openIntent = ::openVivoAutoStart
        ),
        SetupStep(
            order = 2,
            title = "Alta consumo en segundo plano",
            description = "iManager > Batería > Alto consumo en segundo plano > Permitir NotiPay",
            openIntent = ::openVivoBackgroundHighPower
        ),
        SetupStep(
            order = 3,
            title = "Desactivar optimización de batería",
            description = "Ajustes > Batería > Optimización > NotiPay > No optimizar",
            openIntent = ::openBatteryOptimizationSettings
        ),
        SetupStep(
            order = 4,
            title = "Bloquear en multitarea",
            description = "En recientes, mantén presionada la card de NotiPay para bloquearla.",
            openIntent = null
        ),
        SetupStep(
            order = 5,
            title = "Confirmar acceso a notificaciones",
            description = "Ajustes > Más ajustes > Acceso a notificaciones > NotiPay",
            openIntent = ::openNotificationListenerSettings
        )
    )

    private fun samsungSteps(): List<SetupStep> = listOf(
        SetupStep(
            order = 1,
            title = "Desactivar optimización de batería",
            description = "Ajustes > Batería > Límites de uso en segundo plano > Apps sin restricciones > Agregar NotiPay",
            openIntent = ::openBatteryOptimizationSettings
        ),
        SetupStep(
            order = 2,
            title = "Desactivar pausar apps no usadas",
            description = "Ajustes > Batería > Límites de uso en segundo plano > Pausar apps no usadas > Desactivar",
            openIntent = ::openBatterySettings
        ),
        SetupStep(
            order = 3,
            title = "Confirmar acceso a notificaciones",
            description = "Ajustes > Notificaciones > Ajustes avanzados > Acceso a notificaciones",
            openIntent = ::openNotificationListenerSettings
        )
    )

    private fun genericSteps(): List<SetupStep> = listOf(
        SetupStep(
            order = 1,
            title = "Desactivar optimización de batería",
            description = "Permite que la app funcione sin restricciones de batería.",
            openIntent = ::openBatteryOptimizationSettings
        ),
        SetupStep(
            order = 2,
            title = "Acceso a notificaciones",
            description = "Confirma que NotiPay tiene acceso a notificaciones.",
            openIntent = ::openNotificationListenerSettings
        )
    )

    // ============================================================
    // INTENT HELPERS (devuelven true si se pudo abrir)
    // ============================================================

    private fun tryStartActivity(context: Context, intents: List<Intent>): Boolean {
        for (intent in intents) {
            try {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                return true
            } catch (_: Exception) {
                // probar siguiente
            }
        }
        return false
    }

    private fun openBatteryOptimizationSettings(context: Context): Boolean {
        val pkg = context.packageName
        val intents = mutableListOf<Intent>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            intents.add(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                    data = Uri.parse("package:$pkg")
                }
            )
            intents.add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        intents.add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$pkg")
        })
        return tryStartActivity(context, intents)
    }

    private fun openBatterySettings(context: Context): Boolean {
        return tryStartActivity(context, listOf(
            Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
            Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
        ))
    }

    private fun openNotificationListenerSettings(context: Context): Boolean {
        return tryStartActivity(context, listOf(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            Intent("android.settings.NOTIFICATION_LISTENER_SETTINGS")
        ))
    }

    private fun openAppDetails(context: Context): Boolean {
        return tryStartActivity(context, listOf(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        ))
    }

    private fun openOppoAutoStart(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
            componentIntent("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
            componentIntent("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
            componentIntent("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerUsageModelActivity"),
            componentIntent("com.oplus.safecenter", "com.oplus.safecenter.permission.startup.StartupAppListActivity"),
            componentIntent("com.coloros.safecenter", "com.coloros.privacypermissionsentry.PermissionTopActivity")
        )
        return tryStartActivity(context, intents) || openAppDetails(context)
    }

    private fun openOppoBackgroundActivity(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.coloros.oppoguardelf", "com.coloros.powermanager.fuelgaue.PowerSaverModeActivity"),
            componentIntent("com.coloros.safecenter", "com.coloros.powermanager.fuelgaue.PowerConsumptionActivity"),
            componentIntent("com.coloros.safecenter", "com.coloros.privacypermissionsentry.PermissionTopActivity"),
            componentIntent("com.oplus.battery", "com.oplus.powermanager.fuelgaue.PowerConsumptionActivity")
        )
        return tryStartActivity(context, intents) || openBatteryOptimizationSettings(context)
    }

    private fun openOnePlusChainLaunch(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity")
        )
        return tryStartActivity(context, intents) || openAppDetails(context)
    }

    private fun openXiaomiAutoStart(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
            componentIntent("com.miui.securitycenter", "com.miui.appmanager.ApplicationsDetailsActivity")
        )
        return tryStartActivity(context, intents) || openAppDetails(context)
    }

    private fun openHuaweiAppLaunch(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
            componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity")
        )
        return tryStartActivity(context, intents) || openAppDetails(context)
    }

    private fun openHuaweiProtectedApps(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.optimize.process.ProtectActivity"),
            componentIntent("com.huawei.systemmanager", "com.huawei.systemmanager.power.ui.HwPowerManagerActivity")
        )
        return tryStartActivity(context, intents) || openBatterySettings(context)
    }

    private fun openVivoAutoStart(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity"),
            componentIntent("com.iqoo.secure", "com.iqoo.secure.safeguard.SoftPermissionDetailActivity"),
            componentIntent("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
            componentIntent("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.PurviewTabActivity")
        )
        return tryStartActivity(context, intents) || openAppDetails(context)
    }

    private fun openVivoBackgroundHighPower(context: Context): Boolean {
        val intents = listOf(
            componentIntent("com.vivo.abe", "com.vivo.applicationbehaviorengine.ui.ExcessivePowerManagerActivity"),
            componentIntent("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager")
        )
        return tryStartActivity(context, intents) || openBatteryOptimizationSettings(context)
    }

    private fun componentIntent(pkg: String, cls: String): Intent {
        return Intent().apply { component = ComponentName(pkg, cls) }
    }
}
