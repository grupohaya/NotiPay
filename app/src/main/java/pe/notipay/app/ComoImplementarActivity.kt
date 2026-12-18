package pe.notipay.app

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pe.notipay.app.ui.components.ModernizeCardWithTitle
import pe.notipay.app.ui.components.ModernizePrimaryButton
import pe.notipay.app.ui.components.ModernizeSecondaryButton
import pe.notipay.app.ui.theme.NotiPayTheme

/**
 * Guia "Como implementarlo": el contrato que debe cumplir el backend del usuario, codigo de ejemplo en varios
 * lenguajes y un prompt para IA. Los textos salen de docs/integracion (empaquetados como assets), los mismos de la
 * documentacion del repositorio.
 */
class ComoImplementarActivity : ComponentActivity() {

    private val ejemplos = listOf(
        "PHP" to "ejemplos/php.php",
        "Laravel" to "ejemplos/laravel.php",
        "Node.js" to "ejemplos/node-express.js",
        "NestJS" to "ejemplos/nestjs.controller.ts",
        "C#" to "ejemplos/Program.cs",
        "Python" to "ejemplos/python_fastapi.py",
        "Go" to "ejemplos/main.go",
        "Rust" to "ejemplos/main.rs",
        "Java" to "ejemplos/NotipayApplication.java",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NotiPayTheme { PantallaComoImplementar() } }
    }

    private fun leerAsset(ruta: String): String =
        runCatching { assets.open(ruta).bufferedReader().use { it.readText() } }.getOrDefault("")

    private fun copiar(etiqueta: String, texto: String) {
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(etiqueta, texto))
        // Desde Android 13 el sistema ya avisa que se copio
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            Toast.makeText(this, "$etiqueta copiado", Toast.LENGTH_SHORT).show()
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun PantallaComoImplementar() {
        var seleccionado by rememberSaveable { mutableStateOf(0) }
        val codigo = remember(seleccionado) { leerAsset(ejemplos[seleccionado].second) }
        val json = remember { leerAsset("notificacion-ejemplo.json") }
        val prompt = remember { leerAsset("prompt-ia.txt") }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Cómo implementarlo") },
                    navigationIcon = {
                        IconButton(onClick = { finish() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                        }
                    },
                )
            },
            containerColor = MaterialTheme.colorScheme.background,
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ModernizeCardWithTitle(title = "Tu backend", subtitle = "Una sola URL, dos métodos") {
                    Parrafo("NotiPay envía cada pago a tu backend. Tu backend necesita una sola URL, por ejemplo https://tu-backend.com/notipay, que responda así:")
                    Vineta("GET: valida el token. Responde 200 si es válido y 401 si no. NotiPay lo usa al tocar Guardar.")
                    Vineta("POST: recibe un pago en JSON. Guárdalo y responde 200. Si ya existía (mismo id_envio), responde 200 igual, sin duplicarlo.")
                    Vineta("El token llega en el header Authorization: Bearer <token>. Lo defines tú en tu backend y lo escribes en NotiPay.")
                    Vineta("Usa HTTPS. Si tu backend no responde, NotiPay guarda el pago y lo reintenta.")
                }

                ModernizeCardWithTitle(title = "El pago que llega", subtitle = "Cuerpo JSON del POST") {
                    BloqueDeCodigo(json)
                }

                ModernizeCardWithTitle(title = "Código de ejemplo", subtitle = "Elige tu lenguaje y cópialo") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ejemplos.forEachIndexed { indice, (nombre, _) ->
                            FilterChip(
                                selected = indice == seleccionado,
                                onClick = { seleccionado = indice },
                                label = { Text(nombre) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    BloqueDeCodigo(codigo)
                    Spacer(Modifier.height(12.dp))
                    ModernizePrimaryButton(
                        text = "Copiar código",
                        onClick = { copiar("Código", codigo) },
                        icon = Icons.Default.ContentCopy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                ModernizeCardWithTitle(title = "Con inteligencia artificial", subtitle = "Que la IA lo haga en tu stack") {
                    Parrafo("Copia este prompt, pégalo en tu asistente de IA (ChatGPT, Claude, Gemini, Copilot) y cambia lo que está entre corchetes por tu lenguaje, tu framework y tu base de datos. Te entrega el endpoint, la tabla y los comandos para probarlo. Revisa el código antes de publicarlo.")
                    Spacer(Modifier.height(12.dp))
                    ModernizePrimaryButton(
                        text = "Copiar prompt",
                        onClick = { copiar("Prompt", prompt) },
                        icon = Icons.Default.ContentCopy,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    BloqueDeCodigo(prompt, ajustarLineas = true)
                }

                ModernizeCardWithTitle(title = "Avisar en tiempo real", subtitle = "Después de guardar el pago") {
                    Vineta("Webhook: reenvía el pago a otro sistema (tu ERP, tu tienda, un bot).")
                    Vineta("WebSocket: actualiza al instante el panel web de tu caja.")
                    Vineta("Notificaciones push con Firebase Cloud Messaging: avisa en el celular de cada cajero.")
                }

                ModernizeCardWithTitle(title = "Cuando tu backend esté listo", subtitle = "Conéctalo con NotiPay") {
                    Parrafo("En Config, escribe la URL y el token, y toca Guardar: NotiPay valida el token. Después toca Enviar pago de prueba y revisa que llegue a tu sistema.")
                    Spacer(Modifier.height(12.dp))
                    ModernizeSecondaryButton(
                        text = "Volver a Config",
                        onClick = { finish() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    @Composable
    private fun Parrafo(texto: String) {
        Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }

    @Composable
    private fun Vineta(texto: String) {
        Row(modifier = Modifier.padding(top = 6.dp)) {
            Text("•  ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            Text(texto, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }

    @Composable
    private fun BloqueDeCodigo(texto: String, ajustarLineas: Boolean = false) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = Color(0xFF1E1E2E),
        ) {
            SelectionContainer {
                Text(
                    text = texto,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = Color(0xFFE6E6F0),
                    softWrap = ajustarLineas,
                    modifier = Modifier
                        .then(if (ajustarLineas) Modifier else Modifier.horizontalScroll(rememberScrollState()))
                        .padding(12.dp),
                )
            }
        }
    }
}
