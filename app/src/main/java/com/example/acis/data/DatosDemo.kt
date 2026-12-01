package com.example.acis.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Datos de ejemplo en memoria. No hay base de datos ni servidor: es un prototipo
 * de pantallas. Al cerrar la app los cambios se pierden.
 */
object DatosDemo {

    // ---------------------------------------------------------------
    // Sesión de prueba
    // ---------------------------------------------------------------
    const val tecnicoActual = "Carlos Muñoz"
    const val clienteActual = "Supermercado Cordillera"
    const val localActual = "Sucursal Independencia"

    val usuariosPrueba = listOf(
        UsuarioPrueba("tecnico@acis.cl", "1234", Perfil.TECNICO, "Carlos Muñoz (Técnico)"),
        UsuarioPrueba("jrojas@acis.cl", "1234", Perfil.TECNICO, "Javiera Rojas (Técnico)"),
        UsuarioPrueba("msoto@acis.cl", "1234", Perfil.TECNICO, "Matías Soto (Técnico)"),
        UsuarioPrueba("planificador@acis.cl", "1234", Perfil.PLANIFICADOR, "Planificador"),
        UsuarioPrueba("cliente@acis.cl", "1234", Perfil.CLIENTE, "Cliente")
    )

    fun autenticar(correo: String, clave: String): Perfil? {
        return usuarioPorCorreo(correo, clave)?.perfil
    }

    fun usuarioPorCorreo(correo: String, clave: String): UsuarioPrueba? {
        return usuariosPrueba.firstOrNull {
            it.correo.equals(correo.trim(), ignoreCase = true) && it.clave == clave
        }
    }

    fun obtenerNombreTecnico(correo: String?): String {
        return when (correo?.lowercase()?.trim()) {
            "jrojas@acis.cl" -> "Javiera Rojas"
            "msoto@acis.cl" -> "Matías Soto"
            else -> "Carlos Muñoz"
        }
    }

    // ---------------------------------------------------------------
    // Conexión simulada (modo sin conexión)
    // ---------------------------------------------------------------
    var sinConexion by mutableStateOf(false)
        private set
    var pendientesSync by mutableStateOf(0)
        private set
    var mensajeSync by mutableStateOf("")
        private set

    fun cambiarConexion(sinSenal: Boolean) {
        if (sinSenal) {
            mensajeSync = ""
        } else {
            mensajeSync = if (pendientesSync > 0) {
                "Se sincronizaron $pendientesSync registros, sin duplicados."
            } else {
                "Todo está sincronizado."
            }
            pendientesSync = 0
        }
        sinConexion = sinSenal
    }

    /** Cada acción del técnico queda "pendiente de enviar" si no hay señal. */
    fun registrarCambioLocal() {
        if (sinConexion) pendientesSync += 1
    }

    // ---------------------------------------------------------------
    // Agenda y pronóstico
    // ---------------------------------------------------------------
    val dias = listOf(
        DiaAgenda("Mar 27/10", Clima.DESPEJADO),
        DiaAgenda("Mié 28/10", Clima.LLUVIA),
        DiaAgenda("Jue 29/10", Clima.VIENTO_FUERTE),
        DiaAgenda("Vie 30/10", Clima.DESPEJADO),
        DiaAgenda("Lun 02/11", Clima.LLUVIA)
    )

    // ---------------------------------------------------------------
    // Catastro: clientes, locales, equipos y técnicos
    // ---------------------------------------------------------------
    val clientes = mutableStateListOf(
        Cliente(
            nombre = "Supermercado Cordillera",
            contacto = "Ana Pérez · ana.perez@cordillera.cl",
            slaHoras = 4,
            locales = listOf(
                Local(
                    nombre = "Sucursal Independencia",
                    direccion = "Av. Independencia 1250, Independencia",
                    equipos = listOf(
                        Equipo("Condensadora rooftop 1", "Condensadora", "FrioMax", "CX-450", true, "Azotea", "15/07/2026", 1L),
                        Equipo("Cámara frigorífica 1", "Cámara frigorífica", "PolarTec", "CF-220", false, "Bodega", "02/09/2026", 2L)
                    )
                ),
                Local(
                    nombre = "Sucursal Maipú",
                    direccion = "Av. Pajaritos 3400, Maipú",
                    equipos = listOf(
                        Equipo("Condensadora patio 1", "Condensadora", "FrioMax", "CX-300", true, "Patio exterior", "20/06/2026", 3L),
                        Equipo("Cámara frigorífica 2", "Cámara frigorífica", "PolarTec", "CF-180", false, "Bodega", "10/08/2026", 4L)
                    )
                )
            )
        ),
        Cliente(
            nombre = "Centro Comercial Los Alerces",
            contacto = "Marcelo Díaz · mdiaz@losalerces.cl",
            slaHoras = 6,
            locales = listOf(
                Local(
                    nombre = "Torre Oriente",
                    direccion = "Av. Apoquindo 4500, Las Condes",
                    equipos = listOf(
                        Equipo("Chiller central", "Chiller", "ClimaTec", "CH-900", true, "Patio técnico", "30/07/2026", 5L),
                        Equipo("Split sala técnica", "Split", "ClimaTec", "SP-120", false, "Sala técnica", "12/09/2026", 6L)
                    )
                )
            )
        ),
        Cliente(
            nombre = "Retail Moderna",
            contacto = "Paula Fuentes · pfuentes@retailmoderna.cl",
            slaHoras = 3,
            locales = listOf(
                Local(
                    nombre = "Tienda Costanera",
                    direccion = "Av. Andrés Bello 2425, Providencia",
                    equipos = listOf(
                        Equipo("Climatización tienda", "Rooftop", "ClimaTec", "RT-600", true, "Azotea", "05/08/2026", 7L),
                        Equipo("Vitrina refrigerada 3", "Vitrina", "PolarTec", "VR-90", false, "Salón de ventas", "18/09/2026", 8L)
                    )
                )
            )
        )
    )

    val tecnicos = mutableStateListOf(
        Tecnico("Carlos Muñoz", "tecnico@acis.cl", 1L),
        Tecnico("Javiera Rojas", "jrojas@acis.cl", 2L),
        Tecnico("Matías Soto", "msoto@acis.cl", 3L)
    )

    fun existeCorreoTecnico(correo: String): Boolean {
        return tecnicos.any { it.correo.equals(correo.trim(), ignoreCase = true) }
    }

    fun cargaTecnico(nombre: String): Int {
        return ordenes.count { it.tecnico == nombre && it.estado != EstadoOt.CERRADA }
    }

    fun agregarCliente(cliente: Cliente) {
        clientes.add(cliente)
    }

    fun agregarLocal(nombreCliente: String, local: Local) {
        val i = clientes.indexOfFirst { it.nombre == nombreCliente }
        if (i >= 0) {
            clientes[i] = clientes[i].copy(locales = clientes[i].locales + local)
        }
    }

    fun agregarEquipo(nombreCliente: String, nombreLocal: String, equipo: Equipo) {
        val i = clientes.indexOfFirst { it.nombre == nombreCliente }
        if (i < 0) return
        val cliente = clientes[i]
        val locales = cliente.locales.map {
            if (it.nombre == nombreLocal) it.copy(equipos = it.equipos + equipo) else it
        }
        clientes[i] = cliente.copy(locales = locales)
    }

    fun agregarTecnico(tecnico: Tecnico) {
        tecnicos.add(tecnico)
    }

    // ---------------------------------------------------------------
    // Órdenes de trabajo
    // ---------------------------------------------------------------
    private var siguienteNumero = 1001

    val ordenes = mutableStateListOf<OrdenTrabajo>()

    fun ordenPorId(id: String): OrdenTrabajo? = ordenes.firstOrNull { it.id == id }

    private fun actualizar(id: String, cambio: (OrdenTrabajo) -> OrdenTrabajo) {
        val i = ordenes.indexOfFirst { it.id == id }
        if (i >= 0) ordenes[i] = cambio(ordenes[i])
    }

    /** true si el tiempo real cumplió el SLA; null si la OT aún no tiene tiempo medido. */
    fun cumpleSla(ot: OrdenTrabajo): Boolean? {
        val real = ot.tiempoRealMin ?: return null
        return real <= ot.slaHoras * 60
    }

    // --- Acciones del técnico -----------------------------------------
    fun aceptar(id: String) {
        registrarCambioLocal()
        actualizar(id) { it.copy(estado = EstadoOt.ACEPTADA) }
    }

    fun rechazar(id: String, motivo: String) {
        registrarCambioLocal()
        actualizar(id) {
            it.copy(
                estado = EstadoOt.PENDIENTE_ASIGNACION,
                tecnico = null,
                observacion = "Rechazada por ${it.tecnico ?: "el técnico"}: $motivo"
            )
        }
    }

    fun marcarEnEjecucion(id: String) {
        actualizar(id) { it.copy(estado = EstadoOt.EN_EJECUCION) }
    }

    fun reportarImprevisto(id: String, motivo: String) {
        registrarCambioLocal()
        actualizar(id) {
            it.copy(estado = EstadoOt.PENDIENTE_IMPREVISTO, observacion = "Imprevisto: $motivo")
        }
    }

    fun cerrar(id: String, registro: RegistroEjecucion) {
        registrarCambioLocal()
        actualizar(id) {
            it.copy(
                estado = EstadoOt.CERRADA,
                tiempoRealMin = registro.tiempoAtencionMin,
                diagnostico = registro.diagnostico,
                actividades = registro.actividades.toList(),
                materiales = registro.materiales.toList(),
                conformidad = Conformidad.SIN_REVISAR,
                observacion = null
            )
        }
    }

    // --- Registro de la visita (uno por OT) ----------------------------
    private val registros = mutableMapOf<String, RegistroEjecucion>()

    fun registro(id: String): RegistroEjecucion = registros.getOrPut(id) { RegistroEjecucion() }

    // --- Acciones del planificador -------------------------------------
    fun crearOrden(
        cliente: Cliente,
        local: Local,
        equipo: Equipo,
        tipo: String,
        prioridad: Prioridad,
        dia: DiaAgenda,
        tecnico: String?,
        descripcion: String
    ): OrdenTrabajo {
        val ot = OrdenTrabajo(
            id = "OT-${siguienteNumero++}",
            cliente = cliente.nombre,
            local = local.nombre,
            direccion = local.direccion,
            equipo = equipo.nombre,
            exterior = equipo.exterior,
            ubicacionEquipo = equipo.ubicacion,
            ultimaMantencion = equipo.ultimaMantencion,
            tipo = tipo,
            prioridad = prioridad,
            estado = if (tecnico != null) EstadoOt.ASIGNADA else EstadoOt.CREADA,
            tecnico = tecnico,
            fecha = dia.etiqueta,
            clima = dia.clima,
            descripcion = descripcion,
            slaHoras = cliente.slaHoras
        )
        ordenes.add(0, ot)
        return ot
    }

    fun asignar(id: String, tecnico: String) {
        actualizar(id) { it.copy(tecnico = tecnico, estado = EstadoOt.ASIGNADA, observacion = null) }
    }

    fun reprogramar(id: String, dia: DiaAgenda) {
        actualizar(id) { it.copy(fecha = dia.etiqueta, clima = dia.clima) }
    }

    // --- Acciones del cliente -------------------------------------------
    fun solicitarMantencion(equipo: Equipo, descripcion: String): OrdenTrabajo {
        val cliente = clientes.firstOrNull { it.nombre == clienteActual }
        val local = cliente?.locales?.firstOrNull { it.nombre == localActual }
        val ot = OrdenTrabajo(
            id = "OT-${siguienteNumero++}",
            cliente = clienteActual,
            local = localActual,
            direccion = local?.direccion ?: "",
            equipo = equipo.nombre,
            exterior = equipo.exterior,
            ubicacionEquipo = equipo.ubicacion,
            ultimaMantencion = equipo.ultimaMantencion,
            tipo = "Correctiva",
            prioridad = Prioridad.MEDIA,
            estado = EstadoOt.CREADA,
            tecnico = null,
            fecha = "Por definir",
            clima = Clima.DESPEJADO,
            descripcion = descripcion,
            slaHoras = cliente?.slaHoras ?: 4,
            observacion = "Solicitada por el cliente"
        )
        ordenes.add(0, ot)
        return ot
    }

    fun aprobarTrabajo(id: String) {
        actualizar(id) {
            it.copy(conformidad = Conformidad.APROBADA, fechaConformidad = ahoraTexto())
        }
    }

    fun observarTrabajo(id: String, comentario: String) {
        actualizar(id) {
            it.copy(
                conformidad = Conformidad.OBSERVADA,
                fechaConformidad = ahoraTexto(),
                comentarioCliente = comentario
            )
        }
    }

    // --- Utilidades de fecha y hora --------------------------------------
    fun ahoraTexto(): String {
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date())
    }

    fun horaTexto(millis: Long): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
    }
}
