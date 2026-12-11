package com.example.acis.repository

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.acis.data.Clima
import com.example.acis.data.Conformidad
import com.example.acis.data.DatosDemo
import com.example.acis.data.EstadoOt
import com.example.acis.data.OrdenTrabajo
import com.example.acis.data.Perfil
import com.example.acis.data.Prioridad
import com.example.acis.data.config.SessionStore
import com.example.acis.data.remote.ApiClient
import com.example.acis.data.remote.AsignarRequest
import com.example.acis.data.remote.CheckInRequest
import com.example.acis.data.remote.CrearOrdenRequest
import com.example.acis.data.remote.LoginRequest
import com.example.acis.data.remote.MotivoRequest
import com.example.acis.data.remote.OrdenDto
import com.example.acis.data.remote.RegistroRequest
import com.example.acis.data.remote.SolicitudRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap

/**
 * Repository (MVVM): capa que obtiene y entrega datos a los ViewModels.
 *
 * Tiene DOS fuentes:
 *  1) La API Spring Boot (real, guarda en MySQL).
 *  2) DatosDemo (respaldo si la API no está disponible).
 *
 * La UI no sabe de dónde vienen los datos: solo recibe OrdenTrabajo y una
 * etiqueta "fuente" que muestra en pantalla.
 */
class AcisRepository {

    companion object {
        /** Código de la OT ("OT-1041") -> id numérico que usa la API (1). */
        private val idsPorCodigo = ConcurrentHashMap<String, Long>()

        /** Últimas OT traídas desde la API, para que el detalle muestre datos reales. */
        private val ordenesApi = ConcurrentHashMap<String, OrdenTrabajo>()

        /** Fotos tomadas con la cámara (JPEG), por nombre, pendientes de subir. */
        private val fotosCamara = ConcurrentHashMap<String, ByteArray>()

        /** Fotos ya subidas ("OT|TIPO|nombre") para no duplicarlas si se reintenta el cierre. */
        private val fotosSubidas = ConcurrentHashMap.newKeySet<String>()

        /** Guarda la foto de la cámara para subirla al cerrar la OT. */
        fun guardarFotoCamara(nombre: String, bitmap: Bitmap) {
            val salida = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, salida)
            fotosCamara[nombre] = salida.toByteArray()
        }
    }

    /** true cuando hay una sesión real contra la API (no modo demostración). */
    fun usaApi(): Boolean = SessionStore.modoApi && SessionStore.authorization() != null

    // ------------------------------------------------------------------
    // LOGIN
    // ------------------------------------------------------------------

    /** HU-01: login contra la API. Si falla la red, usa el modo demostración. */
    suspend fun login(correo: String, clave: String): Result<Perfil> = withContext(Dispatchers.IO) {
        try {
            val respuesta = ApiClient.api().login(LoginRequest(correo.trim(), clave))
            val perfil = mapPerfil(respuesta.usuario.perfil)
            SessionStore.guardarSesion(respuesta.token, perfil, respuesta.usuario.correo ?: correo.trim())
            Result.success(perfil)
        } catch (e: HttpException) {
            if (e.code() == 401) {
                Result.failure(Exception("Correo o clave incorrectos. Inténtalo nuevamente."))
            } else {
                SessionStore.ultimoError = "HTTP ${e.code()}: ${e.message()}"
                modoDemo(correo, clave)
            }
        } catch (e: Exception) {
            SessionStore.ultimoError = "${e.javaClass.simpleName}: ${e.message}"
            modoDemo(correo, clave)
        }
    }

    // ------------------------------------------------------------------
    // LECTURA DE OT
    // ------------------------------------------------------------------

    /**
     * HU-13: obtiene las OT del técnico desde la API.
     * Devuelve también un texto con la fuente para demostrar en la UI si los
     * datos vinieron del servidor o del respaldo local.
     */
    suspend fun ordenesDelTecnico(nombre: String): Result<Pair<List<OrdenTrabajo>, String>> =
        withContext(Dispatchers.IO) {
            val autorizacion = SessionStore.authorization()
            val listaApi = mutableListOf<OrdenTrabajo>()
            val fuenteTexto = "Conectado a la API · ${SessionStore.baseUrl}"

            if (SessionStore.modoApi && autorizacion != null) {
                try {
                    val dtos = ApiClient.api().ordenes(autorizacion)

                    // Recordamos la equivalencia código -> id para poder enviar cambios.
                    dtos.forEach { dto -> idsPorCodigo[codigoDe(dto)] = dto.id }

                    listaApi.addAll(
                        dtos.map(::mapOrden)
                            .filter { it.tecnico == nombre }
                    )

                    ordenesApi.clear()
                    dtos.map(::mapOrden).forEach { ordenesApi[it.id] = it }
                } catch (e: Exception) {
                    // Si la API se cae, seguimos con los datos de ejemplo.
                    SessionStore.ultimoError = "${e.javaClass.simpleName}: ${e.message}"
                    SessionStore.modoApi = false
                    ordenesApi.clear()
                }
            }

            val demo = DatosDemo.ordenes
                .filter { it.tecnico == nombre }

            val combinadas = if (SessionStore.modoApi && autorizacion != null) {
                listaApi.distinctBy { it.id }.sortedBy { it.estado == EstadoOt.CERRADA }
            } else {
                demo.distinctBy { it.id }.sortedBy { it.estado == EstadoOt.CERRADA }
            }
            combinadas.forEach { ordenesApi[it.id] = it }

            val fuenteFinal = if (SessionStore.modoApi && autorizacion != null) {
                fuenteTexto
            } else {
                val detalle = SessionStore.ultimoError?.let { " · $it" } ?: ""
                "Modo demostración (API no disponible)$detalle"
            }

            Result.success(combinadas to fuenteFinal)
        }

    /**
     * Obtiene todas las OT desde la API (para Planificador o Cliente).
     */
    suspend fun todasLasOrdenesApi(): Result<Pair<List<OrdenTrabajo>, String>> =
        withContext(Dispatchers.IO) {
            val autorizacion = SessionStore.authorization()
            val listaApi = mutableListOf<OrdenTrabajo>()
            val fuenteTexto = "Conectado a la API · ${SessionStore.baseUrl}"

            if (SessionStore.modoApi && autorizacion != null) {
                try {
                    val dtos = ApiClient.api().ordenes(autorizacion)
                    dtos.forEach { dto -> idsPorCodigo[codigoDe(dto)] = dto.id }
                    listaApi.addAll(dtos.map(::mapOrden))
                    ordenesApi.clear()
                    dtos.map(::mapOrden).forEach { ordenesApi[it.id] = it }
                } catch (e: Exception) {
                    SessionStore.ultimoError = "${e.javaClass.simpleName}: ${e.message}"
                    SessionStore.modoApi = false
                    ordenesApi.clear()
                }
            }

            val demo = DatosDemo.ordenes.toList()
            val combinadas = if (SessionStore.modoApi && autorizacion != null) {
                listaApi.distinctBy { it.id }.sortedBy { it.estado == EstadoOt.CERRADA }
            } else {
                demo.distinctBy { it.id }.sortedBy { it.estado == EstadoOt.CERRADA }
            }
            combinadas.forEach { ordenesApi[it.id] = it }

            val fuenteFinal = if (SessionStore.modoApi && autorizacion != null) {
                fuenteTexto
            } else {
                val detalle = SessionStore.ultimoError?.let { " · $it" } ?: ""
                "Modo demostración (API no disponible)$detalle"
            }

            Result.success(combinadas to fuenteFinal)
        }

    /**
     * Búsqueda por código. Busca primero en memoria (incluyendo OT locales recién creadas) o en la API.
     */
    fun ordenPorId(id: String): OrdenTrabajo? =
        DatosDemo.ordenPorId(id) ?: ordenesApi[id]

    fun todasLasOrdenes(): List<OrdenTrabajo> = DatosDemo.ordenes.toList()

    /** Vuelve a pedir una OT a la API y actualiza la copia que usan las pantallas. */
    suspend fun refrescarOrden(codigo: String): OrdenTrabajo? = withContext(Dispatchers.IO) {
        val auth = SessionStore.authorization()
        val id = idsPorCodigo[codigo]
        if (!SessionStore.modoApi || auth == null || id == null) {
            return@withContext null
        }
        try {
            val nueva = mapOrden(ApiClient.api().orden(auth, id))
            ordenesApi[codigo] = nueva
            nueva
        } catch (e: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------
    // ESCRITURA: envía los cambios del técnico a la API (se guardan en MySQL)
    // ------------------------------------------------------------------

    suspend fun crearOt(
        equipoId: Long,
        tipo: String,
        prioridad: String,
        fecha: String,
        tecnicoId: Long?,
        descripcion: String
    ): Result<OrdenTrabajo> = withContext(Dispatchers.IO) {
        val auth = SessionStore.authorization()
        if (!SessionStore.modoApi || auth == null) {
            return@withContext Result.failure(Exception("Sin sesión con la API"))
        }
        try {
            val dto = ApiClient.api().crearOrden(
                auth,
                CrearOrdenRequest(
                    equipoId = equipoId,
                    tipo = tipo,
                    prioridad = prioridad,
                    fecha = fecha,
                    tecnicoId = tecnicoId,
                    descripcion = descripcion
                )
            )
            val codigo = codigoDe(dto)
            idsPorCodigo[codigo] = dto.id
            val orden = mapOrden(dto)
            ordenesApi[codigo] = orden
            Result.success(orden)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun solicitarMantencion(
        equipoId: Long,
        descripcion: String
    ): Result<OrdenTrabajo> = withContext(Dispatchers.IO) {
        val auth = SessionStore.authorization()
        if (!SessionStore.modoApi || auth == null) {
            return@withContext Result.failure(Exception("Sin sesión con la API"))
        }
        try {
            val dto = ApiClient.api().solicitarMantencion(
                auth,
                SolicitudRequest(equipoId = equipoId, descripcion = descripcion)
            )
            val codigo = codigoDe(dto)
            idsPorCodigo[codigo] = dto.id
            val orden = mapOrden(dto)
            ordenesApi[codigo] = orden
            Result.success(orden)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun asignarOt(
        codigo: String,
        tecnicoId: Long
    ): Result<OrdenTrabajo> = withContext(Dispatchers.IO) {
        val auth = SessionStore.authorization()
        val id = idsPorCodigo[codigo]
        if (!SessionStore.modoApi || auth == null || id == null) {
            return@withContext Result.failure(Exception("Sin sesión con la API o la OT no existe"))
        }
        try {
            val dto = ApiClient.api().asignacion(
                auth,
                id,
                AsignarRequest(tecnicoId = tecnicoId)
            )
            val cod = codigoDe(dto)
            idsPorCodigo[cod] = dto.id
            val orden = mapOrden(dto)
            ordenesApi[cod] = orden
            Result.success(orden)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** HU-15: aceptar la OT. */
    suspend fun aceptarOt(codigo: String): Result<Unit> =
        llamar(codigo) { auth, id -> ApiClient.api().aceptar(auth, id) }

    /** HU-16: rechazar la OT con motivo obligatorio. */
    suspend fun rechazarOt(codigo: String, motivo: String): Result<Unit> =
        llamar(codigo) { auth, id -> ApiClient.api().rechazo(auth, id, MotivoRequest(motivo)) }

    /** HU-17: check-in (solo si el técnico autorizó el uso de su ubicación). */
    suspend fun marcarCheckIn(codigo: String, ubicacionAutorizada: Boolean): Result<Unit> =
        llamar(codigo) { auth, id ->
            ApiClient.api().checkIn(auth, id, CheckInRequest(ubicacionAutorizada))
        }

    /** HU-18, HU-19, HU-22: diagnóstico, actividades y materiales. */
    suspend fun guardarRegistro(
        codigo: String,
        diagnostico: String,
        actividades: List<String>,
        materiales: List<String>
    ): Result<Unit> =
        llamar(codigo) { auth, id ->
            ApiClient.api().registro(
                auth, id, RegistroRequest(diagnostico, actividades, materiales)
            )
        }

    /**
     * HU-20/21: sube las fotos antes/después. Las de cámara se envían tal cual;
     * las simuladas se envían como una imagen de relleno generada en el equipo.
     */
    suspend fun subirFotos(
        codigo: String,
        antes: List<String>,
        despues: List<String>
    ): Result<Unit> =
        llamar(codigo) { auth, id ->
            subirGrupo(auth, id, codigo, "ANTES", antes)
            subirGrupo(auth, id, codigo, "DESPUES", despues)
        }

    /** HU-23: reportar un imprevisto (alternativa a cerrar la OT). */
    suspend fun reportarImprevisto(codigo: String, motivo: String): Result<Unit> =
        llamar(codigo) { auth, id -> ApiClient.api().imprevisto(auth, id, MotivoRequest(motivo)) }

    /** HU-24: check-out y tiempo de atención. */
    suspend fun marcarCheckOut(codigo: String): Result<Unit> =
        llamar(codigo) { auth, id -> ApiClient.api().checkOut(auth, id) }

    /** HU-25: cerrar la OT. Si falta algo, la API responde 400 indicando qué. */
    suspend fun cerrarOt(codigo: String): Result<Unit> =
        llamar(codigo) { auth, id -> ApiClient.api().cierre(auth, id) }

    // ------------------------------------------------------------------
    // Utilidades privadas
    // ------------------------------------------------------------------

    /**
     * Ejecuta una llamada de escritura contra la API.
     * Falla (sin guardar nada) si no hay sesión real, si la OT no vino de la API
     * o si el servidor responde con error; en ese caso el mensaje trae el detalle.
     */
    private suspend fun <T> llamar(
        codigo: String,
        bloque: suspend (String, Long) -> T
    ): Result<T> = withContext(Dispatchers.IO) {
        val auth = SessionStore.authorization()
        val id = idsPorCodigo[codigo]
        if (!SessionStore.modoApi || auth == null || id == null) {
            return@withContext Result.failure(
                Exception("Sin conexión con la API: este cambio no se guardó en la base de datos.")
            )
        }
        try {
            Result.success(bloque(auth, id))
        } catch (e: HttpException) {
            val detalle = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
            Result.failure(Exception("HTTP ${e.code()} ${detalle.orEmpty()}".trim()))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun subirGrupo(
        auth: String,
        id: Long,
        codigo: String,
        tipo: String,
        nombres: List<String>
    ) {
        nombres.forEach { nombre ->
            val clave = "$codigo|$tipo|$nombre"
            if (clave in fotosSubidas) return@forEach
            val bytes = fotosCamara[nombre] ?: jpegSimulado(nombre)
            ApiClient.api().subirFoto(
                auth,
                id,
                MultipartBody.Part.createFormData("tipo", tipo),
                MultipartBody.Part.createFormData(
                    "archivo",
                    "${tipo.lowercase()}.jpg",
                    bytes.toRequestBody("image/jpeg".toMediaType())
                )
            )
            fotosSubidas.add(clave)
        }
    }

    /** Imagen JPEG pequeña que representa una foto simulada del prototipo. */
    private fun jpegSimulado(nombre: String): ByteArray {
        val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888)
        val lienzo = Canvas(bitmap)
        lienzo.drawColor(Color.rgb(220, 232, 245))
        val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 60, 110)
            textSize = 22f
        }
        lienzo.drawText("Evidencia simulada", 20f, 110f, pincel)
        lienzo.drawText(nombre, 20f, 145f, pincel)
        val salida = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 80, salida)
        return salida.toByteArray()
    }

    private fun modoDemo(correo: String, clave: String): Result<Perfil> {
        val usuario = DatosDemo.usuarioPorCorreo(correo, clave)
            ?: return Result.failure(
                Exception("No se pudo conectar con la API y las credenciales tampoco son válidas.")
            )
        SessionStore.guardarModoDemo(usuario.perfil, usuario.correo)
        return Result.success(usuario.perfil)
    }

    private fun mapPerfil(valor: String?): Perfil =
        runCatching { Perfil.valueOf(valor?.trim()?.uppercase() ?: "") }
            .getOrDefault(Perfil.TECNICO)

    private fun codigoDe(d: OrdenDto): String =
        d.codigo?.takeIf { it.isNotBlank() } ?: "OT-${d.id}"

    /** Convierte el OrdenDto de la API al modelo que ya usa la app. */
    private fun mapOrden(d: OrdenDto): OrdenTrabajo = OrdenTrabajo(
        id = codigoDe(d),
        cliente = d.clienteNombre ?: "",
        local = d.localNombre ?: "",
        direccion = d.direccion ?: "",
        equipo = d.equipoNombre ?: "",
        exterior = d.equipoExterior,
        ubicacionEquipo = d.ubicacionEquipo ?: "",
        ultimaMantencion = d.ultimaMantencion ?: "",
        tipo = d.tipo,
        prioridad = runCatching { Prioridad.valueOf(d.prioridad.uppercase()) }
            .getOrDefault(Prioridad.MEDIA),
        estado = runCatching { EstadoOt.valueOf(d.estado.uppercase()) }
            .getOrDefault(EstadoOt.CREADA),
        tecnico = d.tecnicoNombre,
        fecha = d.fecha ?: "",
        clima = Clima.DESPEJADO,
        descripcion = d.descripcion ?: "",
        slaHoras = d.slaHoras ?: 0,
        tiempoRealMin = d.tiempoRealMin,
        diagnostico = d.diagnostico,
        actividades = d.actividades ?: emptyList(),
        materiales = d.materiales ?: emptyList(),
        conformidad = runCatching {
            Conformidad.valueOf((d.conformidad ?: "SIN_REVISAR").uppercase())
        }.getOrDefault(Conformidad.SIN_REVISAR),
        fechaConformidad = d.fechaConformidad,
        comentarioCliente = d.comentarioCliente,
        observacion = d.observacion,
        historial = emptyList(),
        checkIn = d.checkIn,
        checkOut = d.checkOut
    )
}
