package pe.notipay.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import pe.notipay.app.ui.components.*
import pe.notipay.app.ui.theme.*

/** Pantalla principal de la app con estilo Modernize */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
        serviceEnabled: Boolean = true,
        hasPermission: Boolean = false,
        hasBatteryOptimization: Boolean = true,
        tokenConfigured: Boolean = false,
        transactionCount: Int = 0,
        onServiceToggle: (Boolean) -> Unit = {},
        onRequestPermission: () -> Unit = {},
        onRequestBatteryOptimization: () -> Unit = {},
        onOpenAppSettings: () -> Unit = {},
        onSaveConfig: (String, String) -> Unit = { _, _ -> },
        onRefreshHistory: () -> Unit = {},
        onClearHistory: () -> Unit = {}
) {
  var token by remember { mutableStateOf("") }
  var backendUrl by remember { mutableStateOf("") }
  var showHistory by remember { mutableStateOf(false) }

  Scaffold(
          topBar = {
            TopAppBar(
                    title = {
                      Text(
                              "NotiPay",
                              style = MaterialTheme.typography.headlineSmall,
                              fontWeight = FontWeight.Bold
                      )
                    },
                    colors =
                            TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                            )
            )
          },
          containerColor = MaterialTheme.colorScheme.background
  ) { paddingValues ->
    Column(
            modifier =
                    Modifier.fillMaxSize()
                            .padding(paddingValues)
                            .padding(16.dp)
                            .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Estado del Servicio Card
      ModernizeCardWithTitle(
              title = "Estado del Servicio",
              subtitle = "Controla la captura de notificaciones"
      ) {
        Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
                    text = if (serviceEnabled) "Captura Activa" else "Captura Pausada",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                    text =
                            if (serviceEnabled) "Las transacciones están siendo capturadas"
                            else "Las transacciones están pausadas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Switch(
                  checked = serviceEnabled,
                  onCheckedChange = onServiceToggle,
                  colors =
                          SwitchDefaults.colors(
                                  checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                  checkedTrackColor = MaterialTheme.colorScheme.primary
                          )
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Status Badges
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          StatusBadge(
                  text = if (hasPermission) "Permisos OK" else "Sin Permisos",
                  isActive = hasPermission
          )
          StatusBadge(
                  text = if (hasBatteryOptimization) "Batería OK" else "Optimización",
                  isActive = !hasBatteryOptimization
          )
          StatusBadge(
                  text = if (tokenConfigured) "Token OK" else "Sin Token",
                  isActive = tokenConfigured
          )
        }
      }

      // Configuración de Permisos Card
      ModernizeCardWithTitle(
              title = "Configuración de Permisos",
              subtitle = "Configura los permisos necesarios"
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          ModernizePrimaryButton(
                  text = "Gestionar Permisos",
                  onClick = onRequestPermission,
                  icon = Icons.Default.Settings,
                  modifier = Modifier.fillMaxWidth()
          )
          ModernizeSecondaryButton(
                  text = "Optimización de Batería",
                  onClick = onRequestBatteryOptimization,
                  icon = Icons.Default.Settings,
                  modifier = Modifier.fillMaxWidth()
          )
          ModernizeSecondaryButton(
                  text = "Configuración de la App",
                  onClick = onOpenAppSettings,
                  icon = Icons.Default.Phone,
                  modifier = Modifier.fillMaxWidth()
          )
        }
      }

      // Configuración Backend Card
      ModernizeCardWithTitle(
              title = "Configuración Backend",
              subtitle = "Configura la conexión con el servidor"
      ) {
        OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Token de Autenticación") },
                placeholder = { Text("Ingresa tu token") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                colors =
                        OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it },
                label = { Text("URL del Backend") },
                placeholder = { Text("https://api.ejemplo.com") },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                colors =
                        OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline
                        )
        )

        Spacer(modifier = Modifier.height(12.dp))

        ModernizePrimaryButton(
                text = "Guardar Configuración",
                onClick = { onSaveConfig(token, backendUrl) },
                icon = Icons.Default.Check,
                modifier = Modifier.fillMaxWidth()
        )
      }

      // Historial Card
      ModernizeCardWithTitle(
              title = "Historial de Transacciones",
              subtitle = "$transactionCount transacciones registradas",
              action = {
                IconButton(onClick = { showHistory = !showHistory }) {
                  Icon(
                          imageVector =
                                  if (showHistory) Icons.Default.KeyboardArrowUp
                                  else Icons.Default.KeyboardArrowDown,
                          contentDescription = "Expandir historial"
                  )
                }
              }
      ) {
        if (showHistory) {
          Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            ModernizeSecondaryButton(
                    text = "Refrescar",
                    onClick = onRefreshHistory,
                    icon = Icons.Default.Refresh,
                    modifier = Modifier.weight(1f)
            )
            ModernizeSecondaryButton(
                    text = "Limpiar",
                    onClick = onClearHistory,
                    icon = Icons.Default.Delete,
                    modifier = Modifier.weight(1f)
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          Text(
                  text = "El historial de transacciones aparecerá aquí",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      // Información Card
      ModernizeCard {
        Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Icon(
                  imageVector = Icons.Default.Info,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary
          )
          Column {
            Text(
                    text = "Acerca de NotiPay",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                    text = "Versión 1.0 - Tema Modernize",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}
