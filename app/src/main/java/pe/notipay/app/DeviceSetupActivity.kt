package pe.notipay.app

import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.notipay.app.ui.components.ModernizeCard
import pe.notipay.app.ui.components.ModernizePrimaryButton
import pe.notipay.app.ui.components.ModernizeSecondaryButton
import pe.notipay.app.ui.theme.NotiPayTheme

/**
 * Activity que muestra al usuario el tutorial paso-a-paso para configurar
 * su dispositivo cuando este es de un fabricante con gestion agresiva de bateria
 * (Oppo, Xiaomi, Huawei, Vivo, Realme, OnePlus, Honor).
 */
class DeviceSetupActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NotiPayTheme {
                DeviceSetupScreen(
                    onFinish = { markAsConfigured ->
                        if (markAsConfigured) {
                            DeviceSetupHelper.markAsConfigured(this)
                            Toast.makeText(this, "Configuración completada", Toast.LENGTH_SHORT).show()
                        }
                        finish()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceSetupScreen(onFinish: (markAsConfigured: Boolean) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val brand = remember { DeviceSetupHelper.detectBrand() }
    val steps = remember { DeviceSetupHelper.getStepsForCurrentDevice() }
    val warning = remember { DeviceSetupHelper.getBrandWarning() }
    val completedSteps = remember { mutableStateListOf<Int>() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Configuración del dispositivo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${brand.displayName} - ${Build.MODEL}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { onFinish(false) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Card de advertencia
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.medium,
                color = Color(0xFFFFAE1F).copy(alpha = 0.12f)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFFFAE1F),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Por que estos pasos?",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = warning,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 20.sp
                        )
                    }
                }
            }

            // Resumen de progreso
            Text(
                text = "Sigue estos pasos en orden. Toca cada uno para abrir la pantalla de ajustes correspondiente.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Pasos
            steps.forEach { step ->
                val isCompleted = completedSteps.contains(step.order)
                StepCard(
                    step = step,
                    isCompleted = isCompleted,
                    onOpen = {
                        val opened = step.openIntent?.invoke(context) ?: false
                        if (!opened && step.openIntent != null) {
                            Toast.makeText(
                                context,
                                "No se pudo abrir automáticamente. Configúralo manualmente.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                        if (!isCompleted) completedSteps.add(step.order)
                    },
                    onToggleCompleted = {
                        if (isCompleted) completedSteps.remove(step.order)
                        else completedSteps.add(step.order)
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Boton final
            ModernizePrimaryButton(
                text = "Marcar como configurado",
                onClick = { onFinish(true) },
                icon = Icons.Default.Check,
                modifier = Modifier.fillMaxWidth()
            )

            ModernizeSecondaryButton(
                text = "Recordar mas tarde",
                onClick = { onFinish(false) },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StepCard(
    step: DeviceSetupHelper.SetupStep,
    isCompleted: Boolean,
    onOpen: () -> Unit,
    onToggleCompleted: () -> Unit
) {
    ModernizeCard(
        containerColor = if (isCompleted)
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        else
            MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // Indicador numerico o check
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        if (isCompleted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isCompleted) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Completado",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        text = step.order.toString(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = step.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (step.openIntent != null) {
                        FilledTonalButton(
                            onClick = onOpen,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Abrir ajustes",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    TextButton(
                        onClick = onToggleCompleted,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = if (isCompleted) "Marcar pendiente" else "Marcar listo",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}
