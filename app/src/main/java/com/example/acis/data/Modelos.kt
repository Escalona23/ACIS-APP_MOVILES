package com.example.acis.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Perfil {
    TECNICO, PLANIFICADOR, CLIENTE
}

enum class EstadoOt(val etiqueta: String) {
    CREADA("Creada"),
    PENDIENTE_ASIGNACION("Pendiente de asignación"),
    ASIGNADA("Asignada"),
    ACEPTADA("Aceptada"),
    EN_EJECUCION("En ejecución"),
    PENDIENTE_IMPREVISTO("Pendiente por imprevisto"),
    CERRADA("Cerrada")
}

enum class Prioridad(val etiqueta: String) {
    ALTA("Alta"),
    MEDIA("Media"),
    BAJA("Baja")
}

enum class Clima(val icono: String, val etiqueta: String) {
    DESPEJADO("☀️", "Despejado"),
    LLUVIA("🌧️", "Lluvia"),
    VIENTO_FUERTE("💨", "Viento fuerte")
}

enum class Conformidad(val etiqueta: String) {
    SIN_REVISAR("Sin revisar"),
    APROBADA("Aprobada"),
    OBSERVADA("Observada con comentarios")
}

data class UsuarioPrueba(
    val correo: String,
    val clave: String,
    val perfil: Perfil,
    val etiqueta: String
)

data class Tecnico(
    val nombre: String,
    val correo: String,
    val id: Long = 1L
)

data class Equipo(
    val nombre: String,
    val tipo: String,
    val marca: String,
    val modelo: String,
    val exterior: Boolean,
    val ubicacion: String,
    val ultimaMantencion: String,
    val id: Long = 1L
)

data class Local(
    val nombre: String,
    val direccion: String,
    val equipos: List<Equipo>
)

data class Cliente(
    val nombre: String,
    val contacto: String,
    val slaHoras: Int,
    val locales: List<Local>
)

data class DiaAgenda(
    val etiqueta: String,
    val clima: Clima
)

data class Intervencion(
    val fecha: String,
    val tipo: String,
    val diagnostico: String
)

data class OrdenTrabajo(
    val id: String,
    val cliente: String,
    val local: String,
    val direccion: String,
    val equipo: String,
    val exterior: Boolean,
    val ubicacionEquipo: String,
    val ultimaMantencion: String,
    val tipo: String,
    val prioridad: Prioridad,
    val estado: EstadoOt,
    val tecnico: String?,
    val fecha: String,
    val clima: Clima,
    val descripcion: String,
    val slaHoras: Int,
    val tiempoRealMin: Int? = null,
    val diagnostico: String? = null,
    val actividades: List<String> = emptyList(),
    val materiales: List<String> = emptyList(),
    val conformidad: Conformidad = Conformidad.SIN_REVISAR,
    val fechaConformidad: String? = null,
    val comentarioCliente: String? = null,
    val observacion: String? = null,
    val historial: List<Intervencion> = emptyList(),
    val checkIn: String? = null,
    val checkOut: String? = null
)

class RegistroEjecucion {
    var ubicacionAutorizada by mutableStateOf(false)
    var checkInTexto by mutableStateOf("")
    var checkOutTexto by mutableStateOf("")
    var checkInMillis by mutableStateOf<Long?>(null)
    var checkOutMillis by mutableStateOf<Long?>(null)
    var tiempoAtencionMin by mutableStateOf<Int?>(null)
    var diagnostico by mutableStateOf("")
    val actividades = mutableStateListOf<String>()
    val materiales = mutableStateListOf<String>()
    val fotosAntes = mutableStateListOf<String>()
    val fotosDespues = mutableStateListOf<String>()
}

fun minutosATexto(minutos: Int): String {
    val horas = minutos / 60
    val mins = minutos % 60
    return if (horas > 0) "$horas h ${mins} min" else "$mins min"
}
