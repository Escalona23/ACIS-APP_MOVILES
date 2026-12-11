package com.example.acis.data.config

/**
 * Constantes y configuraciones globales de la aplicación ACIS.
 * Centraliza URLs por defecto, puertos, timeouts y preferencias generales.
 */
object AppConfig {
    /** IP local del emulador Android para conectarse a la PC host. */
    const val DEFAULT_EMULATOR_HOST = "10.0.2.2"

    /** Puerto por defecto de la API Spring Boot. */
    const val DEFAULT_API_PORT = "8081"

    /** URL base por defecto de la API. */
    const val DEFAULT_BASE_URL = "http://$DEFAULT_EMULATOR_HOST:$DEFAULT_API_PORT/api/"

    /** Nombre de las preferencias SharedPreferences. */
    const val PREFS_NAME = "acis_sesion"

    /** Timeouts de red para OkHttpClient (en segundos). */
    const val NETWORK_TIMEOUT_SECONDS = 30L

    /** Duración de la sesión en horas. */
    const val SESSION_EXPIRATION_HOURS = 12
}
