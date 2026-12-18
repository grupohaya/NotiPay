package pe.notipay.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class TransaccionLocal(
        val id: Long,
        val idEnvio: String,
        val monto: String,
        val persona: String,
        val tipo: String,
        val fecha: String,
        val timestamp: Long,
        val mensajeCompleto: String,
        val enviadoAlBackend: Boolean,
        val errorEnvio: String?,
        val codigoSeguridad: String = "",
        val appSource: String = ""
)

class DatabaseHelper(context: Context) :
        SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "transacciones.db"
        private const val DATABASE_VERSION = 5 // Incrementado para agregar codigo_seguridad y app_source
        private const val TABLE_TRANSACCIONES = "transacciones"
        private const val TABLE_CONFIG = "configuracion"
        private const val TABLE_LOGS = "diagnostic_logs"

        // Columnas transacciones
        private const val COL_ID = "id"
        private const val COL_ID_ENVIO = "id_envio"
        private const val COL_MONTO = "monto"
        private const val COL_PERSONA = "persona"
        private const val COL_TIPO = "tipo"
        private const val COL_FECHA = "fecha"
        private const val COL_TIMESTAMP = "timestamp"
        private const val COL_MENSAJE_COMPLETO = "mensaje_completo"
        private const val COL_ENVIADO = "enviado_al_backend"
        private const val COL_ERROR = "error_envio"
        private const val COL_HASH_NOTIFICACION = "hash_notificacion" // Para deduplicación
        private const val COL_CODIGO_SEGURIDAD = "codigo_seguridad"
        private const val COL_APP_SOURCE = "app_source"

        // Columnas configuración
        private const val COL_CONFIG_KEY = "clave"
        private const val COL_CONFIG_VALUE = "valor"

        // Columnas logs de diagnóstico
        private const val COL_LOG_ID = "id"
        private const val COL_LOG_TIMESTAMP = "timestamp"
        private const val COL_LOG_NIVEL = "nivel"
        private const val COL_LOG_TAG = "tag"
        private const val COL_LOG_MENSAJE = "mensaje"
        private const val COL_LOG_PANTALLA = "pantalla_estado"
        private const val COL_LOG_EXTRA = "extra_data"
    }

    override fun onCreate(db: SQLiteDatabase) {
        // Tabla de transacciones
        val createTableTransacciones =
                """
            CREATE TABLE $TABLE_TRANSACCIONES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_ID_ENVIO TEXT UNIQUE,
                $COL_MONTO TEXT,
                $COL_PERSONA TEXT,
                $COL_TIPO TEXT,
                $COL_FECHA TEXT,
                $COL_TIMESTAMP INTEGER,
                $COL_MENSAJE_COMPLETO TEXT,
                $COL_ENVIADO INTEGER DEFAULT 0,
                $COL_ERROR TEXT,
                $COL_HASH_NOTIFICACION TEXT UNIQUE,
                $COL_CODIGO_SEGURIDAD TEXT,
                $COL_APP_SOURCE TEXT
            )
        """.trimIndent()
        db.execSQL(createTableTransacciones)

        // Tabla de configuración
        val createTableConfig =
                """
            CREATE TABLE $TABLE_CONFIG (
                $COL_CONFIG_KEY TEXT PRIMARY KEY,
                $COL_CONFIG_VALUE TEXT
            )
        """.trimIndent()
        db.execSQL(createTableConfig)

        // Tabla de logs de diagnóstico
        crearTablaLogs(db)
    }

    private fun crearTablaLogs(db: SQLiteDatabase) {
        val createTableLogs =
                """
            CREATE TABLE IF NOT EXISTS $TABLE_LOGS (
                $COL_LOG_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_LOG_TIMESTAMP INTEGER,
                $COL_LOG_NIVEL TEXT,
                $COL_LOG_TAG TEXT,
                $COL_LOG_MENSAJE TEXT,
                $COL_LOG_PANTALLA TEXT,
                $COL_LOG_EXTRA TEXT
            )
        """.trimIndent()
        db.execSQL(createTableLogs)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            // Agregar tabla de configuración
            val createTableConfig =
                    """
                CREATE TABLE IF NOT EXISTS $TABLE_CONFIG (
                    $COL_CONFIG_KEY TEXT PRIMARY KEY,
                    $COL_CONFIG_VALUE TEXT
                )
            """.trimIndent()
            db.execSQL(createTableConfig)
        }
        if (oldVersion < 3) {
            // Agregar columna hash_notificacion para deduplicación
            try {
                db.execSQL(
                        "ALTER TABLE $TABLE_TRANSACCIONES ADD COLUMN $COL_HASH_NOTIFICACION TEXT"
                )
                // Crear índice único en hash_notificacion
                db.execSQL(
                        "CREATE UNIQUE INDEX IF NOT EXISTS idx_hash_notificacion ON $TABLE_TRANSACCIONES($COL_HASH_NOTIFICACION)"
                )
            } catch (e: Exception) {
                // Si falla, la columna ya existe o hay otro error
                android.util.Log.e(
                        "DatabaseHelper",
                        "Error al agregar hash_notificacion: ${e.message}"
                )
            }
        }
        if (oldVersion < 4) {
            // Agregar tabla de logs de diagnóstico
            crearTablaLogs(db)
        }
        if (oldVersion < 5) {
            // Agregar columnas codigo_seguridad y app_source
            try {
                db.execSQL(
                        "ALTER TABLE $TABLE_TRANSACCIONES ADD COLUMN $COL_CODIGO_SEGURIDAD TEXT"
                )
                db.execSQL(
                        "ALTER TABLE $TABLE_TRANSACCIONES ADD COLUMN $COL_APP_SOURCE TEXT"
                )
            } catch (e: Exception) {
                android.util.Log.e(
                        "DatabaseHelper",
                        "Error al agregar codigo_seguridad/app_source: ${e.message}"
                )
            }
        }
    }

    // Métodos para configuración
    fun guardarConfig(clave: String, valor: String) {
        val db = writableDatabase
        val values =
                ContentValues().apply {
                    put(COL_CONFIG_KEY, clave)
                    put(COL_CONFIG_VALUE, valor)
                }
        db.insertWithOnConflict(TABLE_CONFIG, null, values, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun obtenerConfig(clave: String, valorDefault: String = ""): String {
        val db = readableDatabase
        val cursor =
                db.query(
                        TABLE_CONFIG,
                        arrayOf(COL_CONFIG_VALUE),
                        "$COL_CONFIG_KEY = ?",
                        arrayOf(clave),
                        null,
                        null,
                        null
                )
        cursor.use {
            return if (it.moveToFirst()) {
                it.getString(0) ?: valorDefault
            } else {
                valorDefault
            }
        }
    }

    fun insertarTransaccion(
            idEnvio: String,
            monto: String,
            persona: String,
            tipo: String,
            fecha: String,
            timestamp: Long,
            mensajeCompleto: String,
            hashNotificacion: String, // Hash para deduplicación
            codigoSeguridad: String = "",
            appSource: String = ""
    ): Long {
        val db = writableDatabase
        val values =
                ContentValues().apply {
                    put(COL_ID_ENVIO, idEnvio)
                    put(COL_MONTO, monto)
                    put(COL_PERSONA, persona)
                    put(COL_TIPO, tipo)
                    put(COL_FECHA, fecha)
                    put(COL_TIMESTAMP, timestamp)
                    put(COL_MENSAJE_COMPLETO, mensajeCompleto)
                    put(COL_ENVIADO, 0)
                    put(COL_HASH_NOTIFICACION, hashNotificacion)
                    put(COL_CODIGO_SEGURIDAD, codigoSeguridad)
                    put(COL_APP_SOURCE, appSource)
                }
        // CONFLICT_IGNORE: si el hash ya existe, ignora silenciosamente (no hay duplicado)
        return db.insertWithOnConflict(
                TABLE_TRANSACCIONES,
                null,
                values,
                SQLiteDatabase.CONFLICT_IGNORE
        )
    }

    fun marcarComoEnviado(idEnvio: String, exito: Boolean, error: String? = null) {
        val db = writableDatabase
        val values =
                ContentValues().apply {
                    put(COL_ENVIADO, if (exito) 1 else 0)
                    put(COL_ERROR, error)
                }
        db.update(TABLE_TRANSACCIONES, values, "$COL_ID_ENVIO = ?", arrayOf(idEnvio))
    }

    fun obtenerTransacciones(limite: Int = 50): List<TransaccionLocal> {
        val transacciones = mutableListOf<TransaccionLocal>()
        val db = readableDatabase
        val cursor =
                db.query(
                        TABLE_TRANSACCIONES,
                        null,
                        null,
                        null,
                        null,
                        null,
                        "$COL_TIMESTAMP DESC",
                        limite.toString()
                )

        cursor.use {
            while (it.moveToNext()) {
                transacciones.add(
                        TransaccionLocal(
                                id = it.getLong(it.getColumnIndexOrThrow(COL_ID)),
                                idEnvio = it.getString(it.getColumnIndexOrThrow(COL_ID_ENVIO)),
                                monto = it.getString(it.getColumnIndexOrThrow(COL_MONTO)),
                                persona = it.getString(it.getColumnIndexOrThrow(COL_PERSONA)) ?: "",
                                tipo = it.getString(it.getColumnIndexOrThrow(COL_TIPO)),
                                fecha = it.getString(it.getColumnIndexOrThrow(COL_FECHA)),
                                timestamp = it.getLong(it.getColumnIndexOrThrow(COL_TIMESTAMP)),
                                mensajeCompleto =
                                        it.getString(it.getColumnIndexOrThrow(COL_MENSAJE_COMPLETO))
                                                ?: "",
                                enviadoAlBackend =
                                        it.getInt(it.getColumnIndexOrThrow(COL_ENVIADO)) == 1,
                                errorEnvio = it.getString(it.getColumnIndexOrThrow(COL_ERROR)),
                                codigoSeguridad = it.getString(it.getColumnIndexOrThrow(COL_CODIGO_SEGURIDAD)) ?: "",
                                appSource = it.getString(it.getColumnIndexOrThrow(COL_APP_SOURCE)) ?: ""
                        )
                )
            }
        }
        return transacciones
    }

    fun contarTransacciones(): Int {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT COUNT(*) FROM $TABLE_TRANSACCIONES", null)
        cursor.use {
            return if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    fun contarPendientes(): Int {
        val db = readableDatabase
        val cursor =
                db.rawQuery(
                        "SELECT COUNT(*) FROM $TABLE_TRANSACCIONES WHERE $COL_ENVIADO = 0",
                        null
                )
        cursor.use {
            return if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    /**
     * Obtiene transacciones pendientes de envío al backend
     */
    fun obtenerTransaccionesPendientes(limite: Int = 20): List<TransaccionLocal> {
        val transacciones = mutableListOf<TransaccionLocal>()
        val db = readableDatabase
        val cursor =
                db.query(
                        TABLE_TRANSACCIONES,
                        null,
                        "$COL_ENVIADO = ?",
                        arrayOf("0"),
                        null,
                        null,
                        "$COL_TIMESTAMP ASC", // Más antiguas primero
                        limite.toString()
                )

        cursor.use {
            while (it.moveToNext()) {
                transacciones.add(
                        TransaccionLocal(
                                id = it.getLong(it.getColumnIndexOrThrow(COL_ID)),
                                idEnvio = it.getString(it.getColumnIndexOrThrow(COL_ID_ENVIO)),
                                monto = it.getString(it.getColumnIndexOrThrow(COL_MONTO)),
                                persona = it.getString(it.getColumnIndexOrThrow(COL_PERSONA)) ?: "",
                                tipo = it.getString(it.getColumnIndexOrThrow(COL_TIPO)),
                                fecha = it.getString(it.getColumnIndexOrThrow(COL_FECHA)),
                                timestamp = it.getLong(it.getColumnIndexOrThrow(COL_TIMESTAMP)),
                                mensajeCompleto =
                                        it.getString(it.getColumnIndexOrThrow(COL_MENSAJE_COMPLETO))
                                                ?: "",
                                enviadoAlBackend =
                                        it.getInt(it.getColumnIndexOrThrow(COL_ENVIADO)) == 1,
                                errorEnvio = it.getString(it.getColumnIndexOrThrow(COL_ERROR)),
                                codigoSeguridad = it.getString(it.getColumnIndexOrThrow(COL_CODIGO_SEGURIDAD)) ?: "",
                                appSource = it.getString(it.getColumnIndexOrThrow(COL_APP_SOURCE)) ?: ""
                        )
                )
            }
        }
        return transacciones
    }

    fun limpiarHistorial() {
        val db = writableDatabase
        db.delete(TABLE_TRANSACCIONES, null, null)
    }

    // MÉTODOS PARA LOGS DE DIAGNÓSTICO

    /**
     * Inserta un log de diagnóstico
     * @param nivel INFO, WARN, ERROR, DEBUG
     * @param tag Identificador del componente (ej: "NotificationListener")
     * @param mensaje Descripción del evento
     * @param pantallaEstado Estado de la pantalla: "ON", "OFF", "UNKNOWN"
     * @param extraData Datos adicionales en formato JSON o texto
     */
    fun insertarLog(
            nivel: String,
            tag: String,
            mensaje: String,
            pantallaEstado: String = "UNKNOWN",
            extraData: String? = null
    ) {
        try {
            val db = writableDatabase
            val values =
                    ContentValues().apply {
                        put(COL_LOG_TIMESTAMP, System.currentTimeMillis())
                        put(COL_LOG_NIVEL, nivel)
                        put(COL_LOG_TAG, tag)
                        put(COL_LOG_MENSAJE, mensaje)
                        put(COL_LOG_PANTALLA, pantallaEstado)
                        put(COL_LOG_EXTRA, extraData)
                    }
            db.insert(TABLE_LOGS, null, values)

            // Limpiar logs antiguos (mantener solo últimos 500)
            limpiarLogsAntiguos()
        } catch (e: Exception) {
            android.util.Log.e("DatabaseHelper", "Error al insertar log: ${e.message}")
        }
    }

    /**
     * Obtiene los logs de diagnóstico más recientes
     */
    fun obtenerLogs(limite: Int = 100): List<DiagnosticLog> {
        val logs = mutableListOf<DiagnosticLog>()
        try {
            val db = readableDatabase
            val cursor =
                    db.query(
                            TABLE_LOGS,
                            null,
                            null,
                            null,
                            null,
                            null,
                            "$COL_LOG_TIMESTAMP DESC",
                            limite.toString()
                    )

            cursor.use {
                while (it.moveToNext()) {
                    logs.add(
                            DiagnosticLog(
                                    id = it.getLong(it.getColumnIndexOrThrow(COL_LOG_ID)),
                                    timestamp = it.getLong(it.getColumnIndexOrThrow(COL_LOG_TIMESTAMP)),
                                    nivel = it.getString(it.getColumnIndexOrThrow(COL_LOG_NIVEL)) ?: "INFO",
                                    tag = it.getString(it.getColumnIndexOrThrow(COL_LOG_TAG)) ?: "",
                                    mensaje = it.getString(it.getColumnIndexOrThrow(COL_LOG_MENSAJE)) ?: "",
                                    pantallaEstado = it.getString(it.getColumnIndexOrThrow(COL_LOG_PANTALLA)) ?: "UNKNOWN",
                                    extraData = it.getString(it.getColumnIndexOrThrow(COL_LOG_EXTRA))
                            )
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("DatabaseHelper", "Error al obtener logs: ${e.message}")
        }
        return logs
    }

    /**
     * Obtiene logs filtrados por estado de pantalla (para diagnóstico de reposo)
     */
    fun obtenerLogsPantallaApagada(limite: Int = 50): List<DiagnosticLog> {
        val logs = mutableListOf<DiagnosticLog>()
        try {
            val db = readableDatabase
            val cursor =
                    db.query(
                            TABLE_LOGS,
                            null,
                            "$COL_LOG_PANTALLA = ?",
                            arrayOf("OFF"),
                            null,
                            null,
                            "$COL_LOG_TIMESTAMP DESC",
                            limite.toString()
                    )

            cursor.use {
                while (it.moveToNext()) {
                    logs.add(
                            DiagnosticLog(
                                    id = it.getLong(it.getColumnIndexOrThrow(COL_LOG_ID)),
                                    timestamp = it.getLong(it.getColumnIndexOrThrow(COL_LOG_TIMESTAMP)),
                                    nivel = it.getString(it.getColumnIndexOrThrow(COL_LOG_NIVEL)) ?: "INFO",
                                    tag = it.getString(it.getColumnIndexOrThrow(COL_LOG_TAG)) ?: "",
                                    mensaje = it.getString(it.getColumnIndexOrThrow(COL_LOG_MENSAJE)) ?: "",
                                    pantallaEstado = it.getString(it.getColumnIndexOrThrow(COL_LOG_PANTALLA)) ?: "OFF",
                                    extraData = it.getString(it.getColumnIndexOrThrow(COL_LOG_EXTRA))
                            )
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("DatabaseHelper", "Error al obtener logs pantalla apagada: ${e.message}")
        }
        return logs
    }

    /**
     * Cuenta logs por nivel para estadísticas
     */
    fun contarLogsPorNivel(): Map<String, Int> {
        val conteo = mutableMapOf<String, Int>()
        try {
            val db = readableDatabase
            val cursor = db.rawQuery(
                    "SELECT $COL_LOG_NIVEL, COUNT(*) as total FROM $TABLE_LOGS GROUP BY $COL_LOG_NIVEL",
                    null
            )
            cursor.use {
                while (it.moveToNext()) {
                    val nivel = it.getString(0) ?: "UNKNOWN"
                    val total = it.getInt(1)
                    conteo[nivel] = total
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("DatabaseHelper", "Error al contar logs: ${e.message}")
        }
        return conteo
    }

    /**
     * Limpia logs antiguos manteniendo solo los últimos 500
     */
    private fun limpiarLogsAntiguos() {
        try {
            val db = writableDatabase
            db.execSQL(
                    """
                DELETE FROM $TABLE_LOGS WHERE $COL_LOG_ID NOT IN (
                    SELECT $COL_LOG_ID FROM $TABLE_LOGS ORDER BY $COL_LOG_TIMESTAMP DESC LIMIT 500
                )
            """.trimIndent()
            )
        } catch (e: Exception) {
            // Ignorar errores de limpieza
        }
    }

    /**
     * Limpia todos los logs
     */
    fun limpiarLogs() {
        try {
            val db = writableDatabase
            db.delete(TABLE_LOGS, null, null)
        } catch (e: Exception) {
            android.util.Log.e("DatabaseHelper", "Error al limpiar logs: ${e.message}")
        }
    }

    /**
     * Elimina logs más antiguos que el número de días especificado
     * @param daysToKeep Número de días a mantener (por defecto 7)
     * @return Número de logs eliminados
     */
    fun eliminarLogsAntiguosPorDias(daysToKeep: Int = 7): Int {
        return try {
            val db = writableDatabase
            val cutoffTime = System.currentTimeMillis() - (daysToKeep * 24 * 60 * 60 * 1000L)
            val deletedCount = db.delete(TABLE_LOGS, "$COL_LOG_TIMESTAMP < ?", arrayOf(cutoffTime.toString()))
            android.util.Log.d("DatabaseHelper", "Eliminados $deletedCount logs más antiguos de $daysToKeep días")
            deletedCount
        } catch (e: Exception) {
            android.util.Log.e("DatabaseHelper", "Error al eliminar logs antiguos: ${e.message}")
            0
        }
    }

    /**
     * Cuenta total de logs
     */
    fun contarLogs(): Int {
        return try {
            val db = readableDatabase
            val cursor = db.rawQuery("SELECT COUNT(*) FROM $TABLE_LOGS", null)
            cursor.use {
                if (it.moveToFirst()) it.getInt(0) else 0
            }
        } catch (e: Exception) {
            0
        }
    }
}

/**
 * Data class para logs de diagnóstico
 */
data class DiagnosticLog(
        val id: Long,
        val timestamp: Long,
        val nivel: String,
        val tag: String,
        val mensaje: String,
        val pantallaEstado: String,
        val extraData: String?
)
