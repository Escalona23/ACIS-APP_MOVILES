package com.example.acis.data.remote

import com.example.acis.config.AppConfig
import com.example.acis.config.SessionStore
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import java.util.concurrent.TimeUnit

/**
 * Cliente HTTP de la app.
 *
 * La URL NO queda fija en el APK: se lee de SessionStore, así que cada
 * estudiante puede apuntar la app a la PC donde tenga corriendo la API.
 *
 * Ejemplos:
 * - Túnel de VS Code: https://xxxx-8080.devtunnels.ms/api/
 * - PC en la misma red:  http://192.168.1.20:8080/api/
 * - Emulador:            http://10.0.2.2:8080/api/
 */
object ApiClient {
    private var urlEnCache: String? = null
    private var apiEnCache: ApiService? = null

    /** Timeouts amplios para redes Wi-Fi lentas o con cambio de red. */
    private val cliente: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(AppConfig.NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(AppConfig.NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(AppConfig.NETWORK_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(AppConfig.CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    /** Devuelve el servicio apuntando a la URL configurada en la app. */
    fun api(): ApiService {
        val url = SessionStore.baseUrl
        if (apiEnCache == null || urlEnCache != url) {
            apiEnCache = Retrofit.Builder()
                .baseUrl(url)
                .client(cliente)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(ApiService::class.java)
            urlEnCache = url
        }
        return apiEnCache!!
    }
}

interface ApiService {
    // ---------------- Sesión y lectura ----------------
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): LoginResponse

    @GET("auth/me")
    suspend fun yo(@Header("Authorization") authorization: String): UsuarioDto

    @GET("ordenes")
    suspend fun ordenes(@Header("Authorization") authorization: String): List<OrdenDto>

    @GET("ordenes/{id}")
    suspend fun orden(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long
    ): OrdenDto

    @GET("salud")
    suspend fun salud(): SaludDto

    // ---------------- Planificación (escritura) ----------------
    @POST("ordenes")
    suspend fun crearOrden(
        @Header("Authorization") authorization: String,
        @Body body: CrearOrdenRequest
    ): OrdenDto

    @PUT("ordenes/{id}/asignacion")
    suspend fun asignacion(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Body body: AsignarRequest
    ): OrdenDto

    // ---------------- Cliente (escritura) ----------------
    @POST("ordenes/solicitud")
    suspend fun solicitarMantencion(
        @Header("Authorization") authorization: String,
        @Body body: SolicitudRequest
    ): OrdenDto

    // ---------------- Técnico en terreno (escritura) ----------------
    @POST("ordenes/{id}/aceptar")
    suspend fun aceptar(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long
    )

    @POST("ordenes/{id}/rechazo")
    suspend fun rechazo(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Body body: MotivoRequest
    )

    @POST("ordenes/{id}/check-in")
    suspend fun checkIn(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Body body: CheckInRequest
    )

    @PUT("ordenes/{id}/registro")
    suspend fun registro(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Body body: RegistroRequest
    )

    @Multipart
    @POST("ordenes/{id}/fotos")
    suspend fun subirFoto(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Part tipo: MultipartBody.Part,
        @Part archivo: MultipartBody.Part
    )

    @POST("ordenes/{id}/imprevisto")
    suspend fun imprevisto(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long,
        @Body body: MotivoRequest
    )

    @POST("ordenes/{id}/check-out")
    suspend fun checkOut(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long
    )

    @POST("ordenes/{id}/cierre")
    suspend fun cierre(
        @Header("Authorization") authorization: String,
        @Path("id") id: Long
    )
}
