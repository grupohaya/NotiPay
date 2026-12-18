package pe.notipay.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import pe.notipay.app.ui.components.*
import pe.notipay.app.ui.theme.NotiPayTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivityCompose : ComponentActivity() {

    private lateinit var dbHelper: DatabaseHelper
    private var refreshKey by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dbHelper = DatabaseHelper(this)
        iniciarServicioMonitorSiEsNecesario()

        // Verificar si debe abrir directamente la tab de Config
        val openConfigTab = intent.getBooleanExtra("open_config_tab", false)

        setContent { NotiPayTheme { MainScreenWithTabs(initialTab = if (openConfigTab) 1 else 0) } }
    }

    private fun formatTimestamp(timestamp: Long): String {
        val formatter = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        return formatter.format(Date(timestamp))
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun MainScreenWithTabs(initialTab: Int = 0) {
        var selectedTab by remember { mutableStateOf(initialTab) }

        LaunchedEffect(Unit) {
            DiagnosticLogger.init(this@MainActivityCompose)
        }

        Scaffold(
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            // Android 15+ dibuja la app detras de la barra de estado: dejar ese espacio libre
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Text(
                            "NotiPay",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            "Sincronización de transacciones",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Home, contentDescription = "Inicio") },
                        label = { Text("Inicio") },
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.Default.Settings, contentDescription = "Config") },
                        label = { Text("Config") },
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    NavigationBarItem(
                        icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Historial") },
                        label = { Text("Historial") },
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }
            },
            containerColor = MaterialTheme.colorScheme.background
        ) { paddingValues ->
            Box(modifier = Modifier.padding(paddingValues)) {
                when (selectedTab) {
                    0 -> TabInicio()
                    1 -> TabConfig()
                    2 -> TabHistorial()
                }
            }
        }
    }

    // TAB INICIO
    @Composable
    fun TabInicio() {
        val prefs = getSharedPreferences("sync_config", MODE_PRIVATE)

        var serviceEnabled by remember { mutableStateOf(prefs.getBoolean("service_enabled", true)) }
        var hasPermission by remember { mutableStateOf(isNotificationServiceEnabled()) }
        var hasBatteryOptimization by remember { mutableStateOf(isBatteryOptimizationEnabled()) }
        var listenerConnected by remember { mutableStateOf(prefs.getBoolean("listener_connected", false)) }
        var lastActivity by remember { mutableStateOf(prefs.getLong("listener_last_activity", 0)) }
        var savedToken by remember { mutableStateOf(prefs.getString("auth_token", "") ?: "") }
        var tokenValidated by remember { mutableStateOf(SyncTokenValidator.isValidated(this)) }
        var configName by remember { mutableStateOf(SyncTokenValidator.configName(this)) }
        var transactionCount by remember { mutableStateOf(dbHelper.contarTransacciones()) }
        var pendingCount by remember { mutableStateOf(dbHelper.contarPendientes()) }

        // Auto-refresh permissions status when returning to the app
        LaunchedEffect(refreshKey) {
            hasPermission = isNotificationServiceEnabled()
            hasBatteryOptimization = isBatteryOptimizationEnabled()
            listenerConnected = prefs.getBoolean("listener_connected", false)
            lastActivity = prefs.getLong("listener_last_activity", 0)
            transactionCount = dbHelper.contarTransacciones()
            pendingCount = dbHelper.contarPendientes()
            savedToken = prefs.getString("auth_token", "") ?: ""
            tokenValidated = SyncTokenValidator.isValidated(this@MainActivityCompose)
            configName = SyncTokenValidator.configName(this@MainActivityCompose)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            // Header con gradiente y la configuracion del backend a la que se envia
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF6C63FF),
                                Color(0xFF5048E5)
                            )
                        )
                    )
                    .padding(24.dp)
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Captura de pagos",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (tokenValidated && configName.isNotEmpty()) {
                                Text(
                                    text = configName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                            }
                        }

                        // Estado del servicio en el header
                        val statusColor = when {
                            !serviceEnabled || !hasPermission -> Color(0xFFFA896B) // Rojo: Sin permisos
                            listenerConnected -> Color(0xFF13DEB9) // Verde: Conectado
                            else -> Color(0xFFFFAE1F) // Amarillo: Permisos pero no conectado
                        }
                        val statusText = when {
                            !serviceEnabled -> "Inactivo"
                            !hasPermission -> "Sin permisos"
                            !listenerConnected -> "Desconectado"
                            else -> "Activo"
                        }

                        Surface(
                            shape = CircleShape,
                            color = statusColor
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Tarjeta de estadísticas principal
                ModernizeCardWithTitle(
                    title = "Resumen de hoy",
                    subtitle = "Transacciones capturadas"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StatCard(
                            value = transactionCount.toString(),
                            label = "Total",
                            icon = Icons.AutoMirrored.Filled.List,
                            modifier = Modifier.weight(1f),
                            valueColor = Color(0xFF6C63FF)
                        )
                        StatCard(
                            value = (transactionCount - pendingCount).toString(),
                            label = "Enviados",
                            icon = Icons.Default.Check,
                            modifier = Modifier.weight(1f),
                            valueColor = Color(0xFF13DEB9)
                        )
                        StatCard(
                            value = pendingCount.toString(),
                            label = "Fallidos",
                            icon = Icons.Default.Warning,
                            modifier = Modifier.weight(1f),
                            valueColor = Color(0xFFFFAE1F)
                        )
                    }
                }

                // Control del servicio
                ModernizeCardWithTitle(
                    title = "Servicio de captura",
                    subtitle = "Activar o desactivar captura"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val title = when {
                                !serviceEnabled -> "Servicio pausado"
                                !hasPermission -> "Sin permisos de notificación"
                                !listenerConnected -> "Listener desconectado"
                                else -> "Capturando transacciones"
                            }
                            val subtitle = when {
                                !serviceEnabled -> "Activa el switch para capturar"
                                !hasPermission -> "Habilita acceso en Config"
                                !listenerConnected -> "Reactiva en Settings de Android"
                                else -> "Todo funcionando correctamente"
                            }

                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Switch(
                            checked = serviceEnabled,
                            onCheckedChange = { checked ->
                                serviceEnabled = checked
                                prefs.edit().putBoolean("service_enabled", checked).apply()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF6C63FF),
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFFE0E0E0),
                                uncheckedBorderColor = Color(0xFFBDBDBD)
                            )
                        )
                    }
                }

                // Estado de permisos
                ModernizeCardWithTitle(
                    title = "Estado del sistema",
                    subtitle = "Permisos y optimizaciones"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadge(
                                text = if (listenerConnected) "Sync activo" else if (hasPermission) "Sync OFF" else "Sin acceso",
                                isActive = listenerConnected,
                                icon = if (listenerConnected) Icons.Default.Check else if (hasPermission) Icons.Default.Warning else Icons.Default.Close,
                                modifier = Modifier.weight(1f)
                            )
                            StatusBadge(
                                text = if (!hasBatteryOptimization) "Batería OK" else "Optimizar",
                                isActive = !hasBatteryOptimization,
                                icon = if (!hasBatteryOptimization) Icons.Default.Check else Icons.Default.Warning,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        StatusBadge(
                            text = when {
                                tokenValidated -> "Backend configurado"
                                savedToken.isNotEmpty() -> "Token inválido"
                                else -> "Falta configurar token"
                            },
                            isActive = tokenValidated,
                            icon = if (tokenValidated) Icons.Default.Check else Icons.Default.Close,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }

    // TAB CONFIG
    @Composable
    fun TabConfig() {
        val prefs = getSharedPreferences("sync_config", MODE_PRIVATE)
        var token by remember { mutableStateOf(prefs.getString("auth_token", "") ?: "") }
        var backendUrl by remember {
            mutableStateOf(prefs.getString("backend_url", AppConfig.BACKEND_URL) ?: AppConfig.BACKEND_URL)
        }
        var hasPermission by remember { mutableStateOf(isNotificationServiceEnabled()) }
        var hasBatteryOptimization by remember { mutableStateOf(isBatteryOptimizationEnabled()) }
        var savedToken by remember { mutableStateOf(token) }
        var tokenValidated by remember { mutableStateOf(SyncTokenValidator.isValidated(this)) }
        var validating by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()

        // Pago de prueba: NotiPay publica una notificacion de pago y la captura por el camino normal
        val enviarPagoDePrueba = {
            val context = this@MainActivityCompose
            when {
                !isNotificationServiceEnabled() ->
                    Toast.makeText(context, "Primero activa Acceso a notificaciones", Toast.LENGTH_LONG).show()
                !prefs.getBoolean("service_enabled", true) ->
                    Toast.makeText(context, "Activa el Servicio de captura en Inicio", Toast.LENGTH_LONG).show()
                else -> {
                    PagoDePrueba.publicar(context)
                    Toast.makeText(context, "Pago de prueba enviado. Revisa el Historial", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val permisoNotificaciones = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { concedido ->
            if (concedido) enviarPagoDePrueba()
            else Toast.makeText(
                this@MainActivityCompose,
                "Permite las notificaciones de NotiPay para enviar el pago de prueba",
                Toast.LENGTH_LONG
            ).show()
        }

        // Auto-refresh permissions status
        LaunchedEffect(refreshKey) {
            hasPermission = isNotificationServiceEnabled()
            hasBatteryOptimization = isBatteryOptimizationEnabled()
            tokenValidated = SyncTokenValidator.isValidated(this@MainActivityCompose)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // Permisos
            ModernizeCardWithTitle(
                title = "Permisos",
                subtitle = "Configuración necesaria"
            ) {
                // Status badges
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusBadge(
                            text = if (hasPermission) "Permisos OK" else "Sin permisos",
                            isActive = hasPermission,
                            icon = if (hasPermission) Icons.Default.Check else Icons.Default.Close,
                            modifier = Modifier.weight(1f)
                        )
                        StatusBadge(
                            text = if (!hasBatteryOptimization) "Batería OK" else "Optimizar",
                            isActive = !hasBatteryOptimization,
                            icon = if (!hasBatteryOptimization) Icons.Default.Check else Icons.Default.Warning,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    StatusBadge(
                        text = when {
                            tokenValidated -> "Token OK"
                            savedToken.isNotEmpty() -> "Token inválido"
                            else -> "Sin token"
                        },
                        isActive = tokenValidated,
                        icon = if (tokenValidated) Icons.Default.Check else Icons.Default.Close,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernizePrimaryButton(
                        text = "Acceso a notificaciones",
                        onClick = { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                        icon = Icons.Default.Notifications,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ModernizeSecondaryButton(
                        text = "Optimización de batería",
                        onClick = { abrirConfigBateria() },
                        icon = Icons.Default.Settings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Backend Config
            ModernizeCardWithTitle(
                title = "Backend",
                subtitle = "Configuración del servidor"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    ModernizeSecondaryButton(
                        text = "Cómo implementarlo",
                        onClick = {
                            startActivity(Intent(this@MainActivityCompose, ComoImplementarActivity::class.java))
                        },
                        icon = Icons.Default.Code,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = backendUrl,
                        onValueChange = { backendUrl = it },
                        label = { Text("URL del Backend") },
                        placeholder = { Text("https://tu-backend.com/notipay") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        singleLine = true
                    )

                    OutlinedTextField(
                        value = token,
                        onValueChange = { token = it },
                        label = { Text("Token de autenticación") },
                        placeholder = { Text("El token que definiste en tu backend") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        singleLine = true
                    )

                    // Solo se guarda un token que el backend acepta (GET a la misma URL, ver docs/integracion)
                    ModernizePrimaryButton(
                        text = if (validating) "Validando token..." else "Guardar",
                        enabled = !validating,
                        onClick = {
                            validating = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    SyncTokenValidator.validate(backendUrl, token)
                                }
                                validating = false
                                val context = this@MainActivityCompose
                                when (result) {
                                    is SyncTokenValidator.Result.Valid -> {
                                        SyncTokenValidator.saveValidated(context, backendUrl, token, result.configName)
                                        dbHelper.guardarConfig("auth_token", token.trim())
                                        dbHelper.guardarConfig("backend_url", backendUrl.trim())
                                        savedToken = token.trim()
                                        tokenValidated = true
                                        val detalle = if (result.configName.isNotEmpty()) ": ${result.configName}" else ""
                                        Toast.makeText(context, "Token válido, guardado$detalle", Toast.LENGTH_SHORT).show()
                                    }
                                    is SyncTokenValidator.Result.Invalid -> {
                                        if (token.trim() == savedToken) SyncTokenValidator.markInvalid(context)
                                        tokenValidated = SyncTokenValidator.isValidated(context)
                                        Toast.makeText(context, "${result.message}. No se guardó", Toast.LENGTH_LONG).show()
                                    }
                                    is SyncTokenValidator.Result.Error -> {
                                        Toast.makeText(context, "${result.message}. No se guardó", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        },
                        icon = Icons.Default.Check,
                        modifier = Modifier.fillMaxWidth()
                    )

                    ModernizeSecondaryButton(
                        text = "Enviar pago de prueba",
                        onClick = {
                            val context = this@MainActivityCompose
                            when {
                                PagoDePrueba.puedePublicar(context) -> enviarPagoDePrueba()
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                                    permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
                                else -> Toast.makeText(
                                    context,
                                    "Activa las notificaciones de NotiPay en Ajustes",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        },
                        icon = Icons.Default.NotificationsActive,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Configuracion especial del dispositivo (Oppo, Xiaomi, Huawei, Vivo, etc.)
            if (DeviceSetupHelper.requiresExtraSetup()) {
                val deviceConfigured = remember(refreshKey) {
                    mutableStateOf(DeviceSetupHelper.isMarkedAsConfigured(this@MainActivityCompose))
                }

                ModernizeCardWithTitle(
                    title = "Configuración del dispositivo",
                    subtitle = "${DeviceSetupHelper.detectBrand().displayName} ${Build.MODEL}"
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = if (deviceConfigured.value)
                            Color(0xFF13DEB9).copy(alpha = 0.12f)
                        else
                            Color(0xFFFFAE1F).copy(alpha = 0.12f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (deviceConfigured.value) Icons.Default.Check else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (deviceConfigured.value) Color(0xFF13DEB9) else Color(0xFFFFAE1F)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (deviceConfigured.value)
                                    "Tu dispositivo está configurado. Si la app deja de capturar, revisa los pasos nuevamente."
                                else
                                    "Tu marca de celular cierra apps en segundo plano de forma agresiva. Sigue el tutorial paso a paso para evitar perder transacciones.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    ModernizePrimaryButton(
                        text = if (deviceConfigured.value) "Revisar configuración" else "Abrir tutorial paso a paso",
                        onClick = {
                            startActivity(Intent(this@MainActivityCompose, DeviceSetupActivity::class.java))
                        },
                        icon = Icons.Default.Settings,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Diagnostico
            ModernizeCardWithTitle(
                title = "Diagnóstico",
                subtitle = "Logs del sistema"
            ) {
                var showLogsDialog by remember { mutableStateOf(false) }
                var logCount by remember { mutableStateOf(DiagnosticLogger.countLogs()) }
                var logRetentionDays by remember {
                    mutableStateOf(prefs.getInt("log_retention_days", 30).toString())
                }

                if (showLogsDialog) {
                    LogsDialog(onDismiss = { showLogsDialog = false })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ModernizePrimaryButton(
                        text = "Ver logs ($logCount)",
                        onClick = { showLogsDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    ModernizeSecondaryButton(
                        text = "Limpiar",
                        onClick = {
                            DiagnosticLogger.clearLogs()
                            logCount = 0
                            Toast.makeText(this@MainActivityCompose, "Logs eliminados", Toast.LENGTH_SHORT).show()
                        },
                        icon = Icons.Default.Delete,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Configuración de retención de logs
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Retención de Logs",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Los logs más antiguos se eliminarán automáticamente después del número de días especificado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = logRetentionDays,
                            onValueChange = {
                                if (it.all { char -> char.isDigit() } && it.length <= 3) {
                                    logRetentionDays = it
                                }
                            },
                            label = { Text("Días a mantener") },
                            placeholder = { Text("30") },
                            modifier = Modifier.weight(1f),
                            shape = MaterialTheme.shapes.medium,
                            singleLine = true
                        )

                        ModernizeSecondaryButton(
                            text = "Aplicar",
                            onClick = {
                                val days = logRetentionDays.toIntOrNull() ?: 30
                                if (days > 0) {
                                    prefs.edit().putInt("log_retention_days", days).apply()
                                    val deleted = DiagnosticLogger.deleteOldLogs(days)
                                    logCount = DiagnosticLogger.countLogs()
                                    Toast.makeText(
                                        this@MainActivityCompose,
                                        "Configuración guardada. Eliminados $deleted logs antiguos",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    Toast.makeText(
                                        this@MainActivityCompose,
                                        "Ingrese un número válido mayor a 0",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            icon = Icons.Default.Check,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Info
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "NotiPay v1.0",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    // TAB HISTORIAL
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun TabHistorial() {
        var todasTransacciones by remember { mutableStateOf(dbHelper.obtenerTransacciones(1000)) }
        var selectedTransaction by remember { mutableStateOf<TransaccionLocal?>(null) }

        // Estados de búsqueda y filtros
        var showSearch by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var filterEstado by remember { mutableStateOf("Todos") }
        var sortBy by remember { mutableStateOf("Fecha ↓") }

        // Filtros de fecha
        var showFiltersSheet by remember { mutableStateOf(false) }
        var dateFilterType by remember { mutableStateOf("Este mes") } // Todas, Hoy, Esta semana, Este mes, Este año, Rango
        var dateRangeStart by remember { mutableStateOf<Long?>(null) }
        var dateRangeEnd by remember { mutableStateOf<Long?>(null) }

        // Aplicar filtros
        val transaccionesFiltradas = remember(todasTransacciones, searchQuery, filterEstado, sortBy, dateFilterType, dateRangeStart, dateRangeEnd) {
            var result = todasTransacciones

            // Filtro de búsqueda
            if (searchQuery.isNotEmpty()) {
                result = result.filter {
                    it.persona.contains(searchQuery, ignoreCase = true) ||
                    it.monto.contains(searchQuery) ||
                    it.codigoSeguridad.contains(searchQuery, ignoreCase = true)
                }
            }

            // Filtro de estado
            result = when (filterEstado) {
                "Enviados" -> result.filter { it.enviadoAlBackend }
                "Pendientes" -> result.filter { !it.enviadoAlBackend }
                else -> result
            }

            // Filtro de fecha
            result = when (dateFilterType) {
                "Hoy" -> {
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val startOfDay = cal.timeInMillis
                    result.filter { it.timestamp >= startOfDay }
                }
                "Esta semana" -> {
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val startOfWeek = cal.timeInMillis
                    result.filter { it.timestamp >= startOfWeek }
                }
                "Este mes" -> {
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.DAY_OF_MONTH, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val startOfMonth = cal.timeInMillis
                    result.filter { it.timestamp >= startOfMonth }
                }
                "Este año" -> {
                    val cal = Calendar.getInstance()
                    cal.set(Calendar.DAY_OF_YEAR, 1)
                    cal.set(Calendar.HOUR_OF_DAY, 0)
                    cal.set(Calendar.MINUTE, 0)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    val startOfYear = cal.timeInMillis
                    result.filter { it.timestamp >= startOfYear }
                }
                "Rango" -> {
                    if (dateRangeStart != null && dateRangeEnd != null) {
                        result.filter { it.timestamp >= dateRangeStart!! && it.timestamp <= dateRangeEnd!! }
                    } else {
                        result
                    }
                }
                else -> result // "Todas"
            }

            // Ordenamiento
            when (sortBy) {
                "Fecha ↓" -> result.sortedByDescending { it.timestamp }
                "Fecha ↑" -> result.sortedBy { it.timestamp }
                "Monto ↓" -> result.sortedByDescending { it.monto.toDoubleOrNull() ?: 0.0 }
                "Monto ↑" -> result.sortedBy { it.monto.toDoubleOrNull() ?: 0.0 }
                else -> result
            }
        }

        val transactionCount = transaccionesFiltradas.size
        val pendingCount = transaccionesFiltradas.count { !it.enviadoAlBackend }
        val montoTotal = transaccionesFiltradas.sumOf { it.monto.toDoubleOrNull() ?: 0.0 }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Header con estadísticas y acciones
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Stats row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            Text(
                                text = "$transactionCount transacciones",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = "$pendingCount pendientes",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "Total",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "S/ ${String.format("%.2f", montoTotal)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                    // Action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Botón de búsqueda
                        IconButton(onClick = { showSearch = !showSearch }) {
                            Icon(
                                imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = if (showSearch) "Cerrar búsqueda" else "Buscar",
                                tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Botón de filtros
                        IconButton(onClick = { showFiltersSheet = true }) {
                            Icon(
                                imageVector = Icons.Default.FilterAlt,
                                contentDescription = "Filtros",
                                tint = if (filterEstado != "Todos" || dateFilterType != "Este mes" || sortBy != "Fecha ↓")
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Botón refrescar
                        IconButton(onClick = { todasTransacciones = dbHelper.obtenerTransacciones(1000) }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Refrescar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Botón enviar pendientes
                        IconButton(
                            onClick = {
                                enviarPendientesManualmente()
                                Toast.makeText(this@MainActivityCompose, "Enviando pendientes...", Toast.LENGTH_SHORT).show()
                            },
                            enabled = pendingCount > 0
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Enviar pendientes",
                                tint = if (pendingCount > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.outline
                            )
                        }

                        // Botón limpiar
                        IconButton(
                            onClick = {
                                dbHelper.limpiarHistorial()
                                todasTransacciones = emptyList()
                                Toast.makeText(this@MainActivityCompose, "Historial limpiado", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Limpiar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Barra de búsqueda (solo visible cuando showSearch = true)
            if (showSearch) {
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar por nombre, monto, código...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Limpiar")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (transaccionesFiltradas.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.List,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.outlineVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Sin transacciones",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Las transacciones aparecerán aquí",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(transaccionesFiltradas) { t ->
                        TransactionCard(
                            tipo = t.tipo,
                            monto = t.monto,
                            persona = t.persona,
                            fecha = t.fecha,
                            enviado = t.enviadoAlBackend,
                            error = t.errorEnvio,
                            onClick = { selectedTransaction = t }
                        )
                    }
                }
            }
        }

        // Dialog para mostrar detalles
        selectedTransaction?.let { transaction ->
            TransactionDetailDialog(
                transaction = transaction,
                onDismiss = { selectedTransaction = null }
            )
        }

        // ModalBottomSheet para TODOS los filtros
        if (showFiltersSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

            ModalBottomSheet(
                onDismissRequest = { showFiltersSheet = false },
                sheetState = sheetState,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 32.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Filtros y Ordenar",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )

                        if (filterEstado != "Todos" || dateFilterType != "Este mes" || sortBy != "Fecha ↓") {
                            TextButton(onClick = {
                                filterEstado = "Todos"
                                dateFilterType = "Este mes"
                                dateRangeStart = null
                                dateRangeEnd = null
                                sortBy = "Fecha ↓"
                            }) {
                                Text("Limpiar todo")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Ordenar por
                    FilterSectionWithSelect(
                        title = "Ordenar por",
                        icon = Icons.AutoMirrored.Filled.Sort,
                        selectedValue = sortBy,
                        options = listOf("Fecha ↓", "Fecha ↑", "Monto ↓", "Monto ↑"),
                        onOptionSelected = { sortBy = it }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    // Estado
                    FilterSectionWithSelect(
                        title = "Estado",
                        icon = Icons.Default.CheckCircle,
                        selectedValue = filterEstado,
                        options = listOf("Todos", "Enviados", "Pendientes"),
                        onOptionSelected = { filterEstado = it }
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(16.dp))

                    // Período (Fecha)
                    FilterSectionWithSelect(
                        title = "Período",
                        icon = Icons.Default.DateRange,
                        selectedValue = dateFilterType,
                        options = listOf("Todas", "Hoy", "Esta semana", "Este mes", "Este año", "Rango personalizado"),
                        onOptionSelected = { option ->
                            if (option == "Rango personalizado") {
                                dateFilterType = "Rango"
                            } else {
                                dateFilterType = option
                                dateRangeStart = null
                                dateRangeEnd = null
                            }
                        }
                    )

                    // Selector de rango personalizado (si está activo)
                    if (dateFilterType == "Rango") {
                        Spacer(modifier = Modifier.height(16.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(16.dp))

                        DateRangeSection(
                            dateRangeStart = dateRangeStart,
                            dateRangeEnd = dateRangeEnd,
                            onApply = { start, end ->
                                dateRangeStart = start
                                dateRangeEnd = end
                                showFiltersSheet = false
                            },
                            onError = { message ->
                                Toast.makeText(this@MainActivityCompose, message, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    // COMPONENTES AUXILIARES

    @Composable
    fun TransactionDetailDialog(
        transaction: TransaccionLocal,
        onDismiss: () -> Unit
    ) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.85f),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Detalles de Transacción",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar")
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Contenido en scroll
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Estado del Envío
                        Column {
                            Text(
                                text = "Estado del Envío",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                color = if (transaction.enviadoAlBackend)
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                else
                                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (transaction.enviadoAlBackend)
                                                Icons.Default.CheckCircle
                                            else
                                                Icons.Default.Error,
                                            contentDescription = null,
                                            tint = if (transaction.enviadoAlBackend)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = if (transaction.enviadoAlBackend)
                                                "Enviado exitosamente al backend"
                                            else
                                                "No se pudo enviar al backend",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (transaction.enviadoAlBackend)
                                                MaterialTheme.colorScheme.primary
                                            else
                                                MaterialTheme.colorScheme.error
                                        )
                                    }
                                    if (!transaction.enviadoAlBackend) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Warning,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = transaction.errorEnvio ?: "Error desconocido - verifique la configuración del token y backend",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        // Tipo
                        DetailRow(
                            label = "Tipo",
                            value = transaction.tipo
                        )

                        // Monto
                        DetailRow(
                            label = "Monto",
                            value = "S/ ${transaction.monto}",
                            valueWeight = FontWeight.Bold
                        )

                        // Persona
                        DetailRow(
                            label = "Persona",
                            value = transaction.persona
                        )

                        // Fecha
                        DetailRow(
                            label = "Fecha",
                            value = transaction.fecha
                        )

                        HorizontalDivider()

                        // ID de Envío
                        DetailRow(
                            label = "ID de Envío",
                            value = transaction.idEnvio
                        )

                        // Timestamp
                        DetailRow(
                            label = "Fecha y Hora de Captura",
                            value = formatTimestamp(transaction.timestamp)
                        )

                        // Mensaje Completo
                        if (transaction.mensajeCompleto.isNotEmpty()) {
                            HorizontalDivider()
                            Column {
                                Text(
                                    text = "Mensaje Completo",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = transaction.mensajeCompleto,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                    }
                }
            }
        }
    }

    @Composable
    fun DetailRow(
        label: String,
        value: String,
        valueColor: Color = MaterialTheme.colorScheme.onSurface,
        valueWeight: FontWeight = FontWeight.Normal
    ) {
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = valueColor,
                fontWeight = valueWeight
            )
        }
    }

    @Composable
    fun LogsDialog(onDismiss: () -> Unit) {
        val logs = remember { DiagnosticLogger.getLogs(100) }
        val dateFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.95f)
                    .fillMaxHeight(0.8f),
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Logs (${logs.size})",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar")
                        }
                    }

                    HorizontalDivider()

                    if (logs.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Sin logs",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(logs) { log ->
                                val bgColor = when (log.nivel) {
                                    "ERROR" -> Color(0xFFFA896B).copy(alpha = 0.1f)
                                    "WARN" -> Color(0xFFFFAE1F).copy(alpha = 0.1f)
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                }
                                val screenIndicator = if (log.pantallaEstado == "OFF") "REPOSO" else ""

                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.small,
                                    color = bgColor
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = log.tag,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                if (screenIndicator.isNotEmpty()) {
                                                    Surface(
                                                        shape = MaterialTheme.shapes.extraSmall,
                                                        color = Color(0xFFFFAE1F).copy(alpha = 0.2f)
                                                    ) {
                                                        Text(
                                                            text = screenIndicator,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color(0xFFFFAE1F),
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = dateFormatter.format(Date(log.timestamp)),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = log.mensaje,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // FUNCIONES AUXILIARES

    private fun enviarPendientesManualmente() {
        Thread {
            try {
                val prefs = getSharedPreferences("sync_config", MODE_PRIVATE)
                val backendUrl = prefs.getString("backend_url", AppConfig.BACKEND_URL) ?: AppConfig.BACKEND_URL
                val syncToken = prefs.getString("auth_token", "") ?: ""

                if (backendUrl.isEmpty() || syncToken.isEmpty()) {
                    runOnUiThread {
                        Toast.makeText(this, "Configura token y URL primero", Toast.LENGTH_LONG).show()
                    }
                    return@Thread
                }

                val pendientes = dbHelper.obtenerTransaccionesPendientes(50)

                if (pendientes.isEmpty()) {
                    runOnUiThread {
                        Toast.makeText(this, "No hay pendientes", Toast.LENGTH_SHORT).show()
                    }
                    return@Thread
                }

                var enviados = 0
                var fallidos = 0

                pendientes.forEach { transaccion ->
                    val exito = SyncWorker.enviarTransaccion(
                        context = this@MainActivityCompose,
                        transaccion = transaccion,
                        backendUrl = backendUrl,
                        syncToken = syncToken,
                        dbHelper = dbHelper
                    )

                    if (exito) enviados++ else fallidos++
                }

                runOnUiThread {
                    val mensaje = "Enviados: $enviados | Fallidos: $fallidos"
                    Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show()

                    // Refrescar UI
                    refreshKey++
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "Error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun abrirConfigBateria() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
                if (powerManager.isIgnoringBatteryOptimizations(packageName)) {
                    Toast.makeText(this, "Ya está configurado", Toast.LENGTH_SHORT).show()
                    return
                }
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                intent.data = Uri.parse("package:$packageName")
                startActivity(intent)
            } catch (e: Exception) {
                try {
                    startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                } catch (e2: Exception) {
                    Toast.makeText(this, "No se pudo abrir", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshKey++
        iniciarServicioMonitorSiEsNecesario()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            NotificationListenerWatchdog.scheduleJob(this)
        }
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(packageName)
    }

    private fun isBatteryOptimizationEnabled(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
            return powerManager?.let { !it.isIgnoringBatteryOptimizations(packageName) } ?: false
        }
        return false
    }

    private fun iniciarServicioMonitorSiEsNecesario() {
        try {
            val prefs = getSharedPreferences("sync_config", MODE_PRIVATE)
            val serviceEnabled = prefs.getBoolean("service_enabled", true)
            if (serviceEnabled && isNotificationServiceEnabled()) {
                val intent = Intent(this, TransactionNotificationMonitor::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    androidx.core.content.ContextCompat.startForegroundService(this, intent)
                } else {
                    startService(intent)
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Error: ${e.message}")
        }
    }

    // COMPONENTES DE FILTROS PROFESIONALES

    /**
     * Sección de filtro general con select (dropdown)
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun FilterSectionWithSelect(
        title: String,
        icon: ImageVector,
        selectedValue: String,
        options: List<String>,
        onOptionSelected: (String) -> Unit
    ) {
        var expanded by remember { mutableStateOf(false) }

        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it }
            ) {
                OutlinedTextField(
                    value = selectedValue,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                onOptionSelected(option)
                                expanded = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }
        }
    }

    /**
     * Sección de filtro de fecha con select (dropdown) - DEPRECADO, usar FilterSectionWithSelect
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun DateFilterSectionWithSelect(
        title: String,
        icon: ImageVector,
        selectedValue: String,
        options: List<String>,
        onOptionSelected: (String) -> Unit
    ) {
        var expanded by remember { mutableStateOf(false) }

        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = it }
            ) {
                OutlinedTextField(
                    value = selectedValue,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(type = ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    },
                    colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors()
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    options.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            onClick = {
                                onOptionSelected(option)
                                expanded = false
                            },
                            contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding
                        )
                    }
                }
            }
        }
    }

    /**
     * Sección de rango de fechas personalizado
     */
    @Composable
    private fun DateRangeSection(
        dateRangeStart: Long?,
        dateRangeEnd: Long?,
        onApply: (Long, Long) -> Unit,
        onError: (String) -> Unit
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Rango personalizado",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            // Input de fecha inicio
            var startDateText by remember {
                mutableStateOf(
                    if (dateRangeStart != null) {
                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(dateRangeStart))
                    } else ""
                )
            }
            OutlinedTextField(
                value = startDateText,
                onValueChange = { startDateText = it },
                label = { Text("Fecha inicio") },
                placeholder = { Text("dd/MM/yyyy") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Input de fecha fin
            var endDateText by remember {
                mutableStateOf(
                    if (dateRangeEnd != null) {
                        SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(Date(dateRangeEnd))
                    } else ""
                )
            }
            OutlinedTextField(
                value = endDateText,
                onValueChange = { endDateText = it },
                label = { Text("Fecha fin") },
                placeholder = { Text("dd/MM/yyyy") },
                modifier = Modifier.fillMaxWidth(),
                leadingIcon = { Icon(Icons.Default.DateRange, contentDescription = null) },
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            ModernizePrimaryButton(
                text = "Aplicar rango",
                onClick = {
                    try {
                        val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
                        if (startDateText.isNotEmpty() && endDateText.isNotEmpty()) {
                            val startDate = formatter.parse(startDateText)
                            val endDate = formatter.parse(endDateText)

                            if (startDate != null && endDate != null) {
                                val calStart = Calendar.getInstance().apply {
                                    time = startDate
                                    set(Calendar.HOUR_OF_DAY, 0)
                                    set(Calendar.MINUTE, 0)
                                    set(Calendar.SECOND, 0)
                                    set(Calendar.MILLISECOND, 0)
                                }

                                val calEnd = Calendar.getInstance().apply {
                                    time = endDate
                                    set(Calendar.HOUR_OF_DAY, 23)
                                    set(Calendar.MINUTE, 59)
                                    set(Calendar.SECOND, 59)
                                    set(Calendar.MILLISECOND, 999)
                                }

                                onApply(calStart.timeInMillis, calEnd.timeInMillis)
                            } else {
                                onError("Formato de fecha inválido")
                            }
                        } else {
                            onError("Completa ambas fechas")
                        }
                    } catch (e: Exception) {
                        onError("Error: ${e.message}")
                    }
                },
                icon = Icons.Default.Check,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
