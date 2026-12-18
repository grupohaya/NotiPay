package pe.notipay.app

/** Configuracion general de la app. */
object AppConfig {

    /**
     * URL por defecto del backend: vacia. Cada usuario pone la de su propio backend en la pestana Config
     * (el contrato que debe cumplir esta en docs/integracion).
     */
    const val BACKEND_URL = ""

    /** Tiempo de espera para la conexion en milisegundos */
    const val CONNECTION_TIMEOUT = 10000

    /** Tiempo de espera para la lectura en milisegundos */
    const val READ_TIMEOUT = 10000
}
