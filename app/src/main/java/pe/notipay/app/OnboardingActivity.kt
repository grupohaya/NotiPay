package pe.notipay.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import pe.notipay.app.ui.theme.NotiPayTheme

/**
 * Pantalla de onboarding que explica cómo funciona la app
 */
class OnboardingActivity : ComponentActivity() {
    private lateinit var onboardingPrefs: OnboardingPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onboardingPrefs = OnboardingPrefs(this)

        setContent {
            NotiPayTheme {
                OnboardingScreen(
                    showDeviceSetupPage = DeviceSetupHelper.requiresExtraSetup(),
                    onOpenDeviceSetup = {
                        startActivity(Intent(this, DeviceSetupActivity::class.java))
                    },
                    onFinish = {
                        onboardingPrefs.setNotFirstTime()
                        startActivity(Intent(this, MainActivityCompose::class.java))
                        finish()
                    }
                )
            }
        }
    }
}

data class OnboardingPage(
    val title: String,
    val description: String,
    val icon: ImageVector,
    val backgroundColor: Color,
    val isDeviceSetup: Boolean = false
)

@Composable
fun OnboardingScreen(
    showDeviceSetupPage: Boolean = false,
    onOpenDeviceSetup: () -> Unit = {},
    onFinish: () -> Unit
) {
    val pages = buildList {
        add(OnboardingPage(
            title = "Captura Automática",
            description = "Detecta y registra automáticamente las notificaciones de pago que recibes en tu celular, en tiempo real",
            icon = Icons.Default.Notifications,
            backgroundColor = Color(0xFF6C63FF)
        ))
        add(OnboardingPage(
            title = "Sincronización Instantánea",
            description = "Envía las transacciones a tu backend inmediatamente, incluso cuando el dispositivo está en reposo",
            icon = Icons.Default.Sync,
            backgroundColor = Color(0xFF5E55F9)
        ))
        add(OnboardingPage(
            title = "100% Confiable",
            description = "Sistema anti-duplicados y reintentos automáticos garantizan que no pierdas ninguna transacción",
            icon = Icons.Default.Security,
            backgroundColor = Color(0xFF5048E5)
        ))
        if (showDeviceSetupPage) {
            add(OnboardingPage(
                title = "Tu dispositivo necesita ajustes",
                description = "Detectamos un ${DeviceSetupHelper.detectBrand().displayName}. Estos celulares cierran apps en segundo plano de forma agresiva. Te guiaremos para configurarlo en 1 minuto.",
                icon = Icons.Default.Warning,
                backgroundColor = Color(0xFFFFAE1F),
                isDeviceSetup = true
            ))
        }
    }

    val pagerState = rememberPagerState(pageCount = { pages.size })
    val scope = rememberCoroutineScope()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                OnboardingPageContent(pages[page])
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 32.dp)
                ) {
                    repeat(pages.size) { index ->
                        Box(
                            modifier = Modifier
                                .size(if (pagerState.currentPage == index) 24.dp else 8.dp, 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (pagerState.currentPage == index)
                                        Color(0xFF6C63FF)
                                    else
                                        Color(0xFFE0E0E0)
                                )
                        )
                    }
                }

                val isLastPage = pagerState.currentPage == pages.size - 1
                val isDeviceSetupPage = pages[pagerState.currentPage].isDeviceSetup

                Button(
                    onClick = {
                        when {
                            isDeviceSetupPage -> {
                                onOpenDeviceSetup()
                                onFinish()
                            }
                            isLastPage -> onFinish()
                            else -> scope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDeviceSetupPage) Color(0xFFFFAE1F) else Color(0xFF6C63FF)
                    )
                ) {
                    Text(
                        text = when {
                            isDeviceSetupPage -> "Configurar mi dispositivo"
                            isLastPage -> "Comenzar"
                            else -> "Siguiente"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (!isLastPage) {
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = "Saltar",
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    }
                } else if (isDeviceSetupPage) {
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.padding(top = 8.dp)
                    ) {
                        Text(
                            text = "Configurar después",
                            color = Color.Gray,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OnboardingPageContent(page: OnboardingPage) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(200.dp)
                .clip(CircleShape)
                .background(page.backgroundColor.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = page.icon,
                contentDescription = null,
                modifier = Modifier.size(100.dp),
                tint = page.backgroundColor
            )
        }

        Spacer(modifier = Modifier.height(48.dp))

        Text(
            text = page.title,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1A1A1A),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = page.description,
            fontSize = 16.sp,
            color = Color(0xFF757575),
            textAlign = TextAlign.Center,
            lineHeight = 24.sp
        )
    }
}
