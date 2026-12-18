package pe.notipay.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Valida el token de sincronizacion contra el backend y recuerda si es valido.
 *
 * Contrato de NotiPay (docs/integracion): una sola URL. GET con "Authorization: Bearer <token>" valida el token
 * (2xx si es valido, 401 si no) y POST recibe cada pago. La app solo guarda un token si el backend lo acepta.
 * Despues, cada envio actualiza el estado: un 401/403 (token revocado) lo marca como invalido y un 2xx como valido.
 */
object SyncTokenValidator {
    private const val PREFS = "sync_config"
    private const val KEY_TOKEN = "auth_token"
    private const val KEY_BACKEND_URL = "backend_url"
    private const val KEY_VALIDATED = "token_validated"
    private const val KEY_CONFIG_NAME = "token_config_name"

    sealed class Result {
        /** El backend acepto el token; [configName] es el nombre de la configuracion en el backend. */
        data class Valid(val configName: String) : Result()

        /** El backend rechazo el token. */
        data class Invalid(val message: String) : Result()

        /** No se pudo validar (sin conexion, URL equivocada, error del servidor). */
        data class Error(val message: String) : Result()
    }

    /** Consulta al backend. Hace una llamada de red: no usar en el hilo principal. */
    fun validate(backendUrl: String, token: String): Result {
        if (backendUrl.isBlank()) return Result.Invalid("Ingresa la URL del backend")
        if (token.isBlank()) return Result.Invalid("Ingresa el token")

        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(backendUrl.trim()).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer ${token.trim()}")
                connectTimeout = 15000
                readTimeout = 15000
            }
            when (val code = connection.responseCode) {
                in 200..299 -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    Result.Valid(runCatching { JSONObject(body).optString("name") }.getOrDefault(""))
                }
                401, 403 -> Result.Invalid("Token inválido o configuración inactiva")
                404 -> Result.Error("La URL no existe en tu backend (HTTP 404)")
                405 -> Result.Error("Tu backend no responde GET en esta URL para validar el token (HTTP 405)")
                else -> Result.Error("El backend respondió HTTP $code")
            }
        } catch (e: Exception) {
            Result.Error("No se pudo conectar con el backend: ${e.message}")
        } finally {
            connection?.disconnect()
        }
    }

    fun isValidated(context: Context): Boolean = prefs(context).getBoolean(KEY_VALIDATED, false)

    fun configName(context: Context): String = prefs(context).getString(KEY_CONFIG_NAME, "") ?: ""

    /** Guarda la URL y el token que el backend acaba de aceptar. */
    fun saveValidated(context: Context, backendUrl: String, token: String, configName: String) {
        prefs(context).edit()
            .putString(KEY_BACKEND_URL, backendUrl.trim())
            .putString(KEY_TOKEN, token.trim())
            .putBoolean(KEY_VALIDATED, true)
            .putString(KEY_CONFIG_NAME, configName)
            .apply()
    }

    fun markInvalid(context: Context) {
        if (isValidated(context)) prefs(context).edit().putBoolean(KEY_VALIDATED, false).apply()
    }

    /** Actualiza el estado del token con la respuesta de un envio al backend. */
    fun onSendResult(context: Context, responseCode: Int) {
        when (responseCode) {
            in 200..299 -> if (!isValidated(context)) prefs(context).edit().putBoolean(KEY_VALIDATED, true).apply()
            401, 403 -> markInvalid(context)
        }
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
