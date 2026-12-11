package com.example.acis.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.acis.data.DatosDemo
import com.example.acis.data.EstadoOt
import com.example.acis.data.OrdenTrabajo
import com.example.acis.data.RegistroEjecucion
import com.example.acis.repository.AcisRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EjecucionOtUiState(
    val ot: OrdenTrabajo? = null,
    val paso: Int = 0,
    val mostrarImprevisto: Boolean = false,
    val motivoImprevisto: String = "",
    val errorImprevisto: Boolean = false,
    val errorCierre: String? = null,
    val cerrarCompletado: Boolean = false,
    val navegarAtras: Boolean = false,
    /** Texto corto para avisar (Toast) el resultado de un envío a la API. */
    val mensaje: String? = null,
    /** true mientras se envía algo a la API (evita doble toque). */
    val enviando: Boolean = false
)

class EjecucionOtViewModel : ViewModel() {
    private val repositorio = AcisRepository()
    private val _uiState = MutableStateFlow(EjecucionOtUiState())
    val uiState: StateFlow<EjecucionOtUiState> = _uiState.asStateFlow()

    private var otId: String = ""

    fun cargar(id: String) {
        otId = id
        val ot = repositorio.ordenPorId(id)
        _uiState.update { it.copy(ot = ot) }
        if (ot != null) {
            val reg = DatosDemo.registro(otId)
            if (!ot.checkIn.isNullOrBlank() && reg.checkInTexto.isBlank()) {
                reg.checkInTexto = ot.checkIn
                reg.ubicacionAutorizada = true
            } else if ((ot.estado == EstadoOt.EN_EJECUCION || ot.estado == EstadoOt.CERRADA) && reg.checkInTexto.isBlank()) {
                reg.checkInTexto = ot.checkIn ?: "Check-in previo registrado"
                reg.ubicacionAutorizada = true
            }
            if (!ot.checkOut.isNullOrBlank() && reg.checkOutTexto.isBlank()) {
                reg.checkOutTexto = ot.checkOut
            }
        }
    }

    fun registro(): RegistroEjecucion = DatosDemo.registro(otId)

    fun refrescarOt() {
        _uiState.update { it.copy(ot = repositorio.ordenPorId(otId)) }
    }

    /** Vuelve a pedir la OT a la API (si hay sesión real) y actualiza la pantalla. */
    private suspend fun recargarOt() {
        if (repositorio.usaApi()) repositorio.refrescarOrden(otId)
        refrescarOt()
    }

    fun setPaso(paso: Int) = _uiState.update { it.copy(paso = paso) }

    fun validarPasoActual(reg: RegistroEjecucion, paso: Int): String? {
        return when (paso) {
            0 -> if (reg.checkInTexto.isBlank()) "Debes realizar el check-in (llegada) para continuar." else null
            1 -> if (reg.diagnostico.isBlank()) "El diagnóstico es obligatorio para continuar." else null
            2 -> when {
                reg.actividades.isEmpty() -> "Agrega al menos una actividad realizada."
                reg.materiales.isEmpty() -> "Agrega al menos un material utilizado."
                reg.fotosAntes.isEmpty() -> "Agrega al menos una foto de 'Antes'."
                reg.fotosDespues.isEmpty() -> "Agrega al menos una foto de 'Después'."
                else -> null
            }
            else -> null
        }
    }

    fun avanzarPaso(reg: RegistroEjecucion) {
        val actual = _uiState.value.paso
        val error = validarPasoActual(reg, actual)
        if (error != null) {
            _uiState.update { it.copy(mensaje = error) }
        } else if (actual < 3) {
            _uiState.update { it.copy(paso = actual + 1) }
        }
    }

    fun retrocederPaso() {
        val actual = _uiState.value.paso
        if (actual > 0) {
            _uiState.update { it.copy(paso = actual - 1) }
        }
    }

    fun intentarCambiarPaso(reg: RegistroEjecucion, nuevoPaso: Int) {
        val actual = _uiState.value.paso
        if (nuevoPaso <= actual) {
            _uiState.update { it.copy(paso = nuevoPaso) }
            return
        }
        for (p in 0 until nuevoPaso) {
            val error = validarPasoActual(reg, p)
            if (error != null) {
                _uiState.update { it.copy(mensaje = error) }
                return
            }
        }
        _uiState.update { it.copy(paso = nuevoPaso) }
    }

    fun consumirMensaje() = _uiState.update { it.copy(mensaje = null) }

    /**
     * Envía un cambio a la API. Si sale bien ejecuta [alExito]; si falla muestra
     * el motivo y NO marca nada como guardado.
     */
    private fun enviarAApi(
        prefijoError: String,
        accion: suspend () -> Result<Unit>,
        alExito: suspend () -> Unit
    ) {
        if (_uiState.value.enviando) return
        _uiState.update { it.copy(enviando = true) }
        viewModelScope.launch {
            val resultado = accion()
            if (resultado.isSuccess) {
                alExito()
                _uiState.update { it.copy(enviando = false) }
            } else {
                val detalle = resultado.exceptionOrNull()?.message ?: "error desconocido"
                _uiState.update { it.copy(enviando = false, mensaje = "$prefijoError: $detalle") }
            }
        }
    }

    /** HU-17: check-in. */
    fun guardarCheckIn(reg: RegistroEjecucion) {
        if (!repositorio.usaApi()) {
            reg.checkInMillis = System.currentTimeMillis()
            reg.checkInTexto = DatosDemo.ahoraTexto()
            DatosDemo.registrarCambioLocal()
            DatosDemo.marcarEnEjecucion(otId)
            refrescarOt()
            return
        }
        enviarAApi(
            prefijoError = "No se pudo registrar el check-in",
            accion = { repositorio.marcarCheckIn(otId, reg.ubicacionAutorizada) },
            alExito = {
                reg.checkInMillis = System.currentTimeMillis()
                reg.checkInTexto = DatosDemo.ahoraTexto()
                recargarOt()
            }
        )
    }

    /** HU-18: check-out y tiempo de atención. */
    fun guardarCheckOut(reg: RegistroEjecucion) {
        if (!repositorio.usaApi()) {
            reg.checkOutMillis = System.currentTimeMillis()
            reg.checkOutTexto = DatosDemo.ahoraTexto()
            DatosDemo.registrarCambioLocal()
            return
        }
        enviarAApi(
            prefijoError = "No se pudo registrar el check-out",
            accion = { repositorio.marcarCheckOut(otId) },
            alExito = {
                reg.checkOutMillis = System.currentTimeMillis()
                reg.checkOutTexto = DatosDemo.ahoraTexto()
                recargarOt()
            }
        )
    }

    fun abrirImprevisto() = _uiState.update {
        it.copy(mostrarImprevisto = true, motivoImprevisto = "", errorImprevisto = false)
    }

    fun cerrarImprevisto() = _uiState.update {
        it.copy(mostrarImprevisto = false, motivoImprevisto = "", errorImprevisto = false)
    }

    fun onMotivoImprevistoChange(valor: String) = _uiState.update {
        it.copy(motivoImprevisto = valor, errorImprevisto = false)
    }

    /** HU-25: reportar un imprevisto (el motivo es obligatorio). */
    fun confirmarImprevisto() {
        val motivo = _uiState.value.motivoImprevisto.trim()
        if (motivo.isBlank()) {
            _uiState.update { it.copy(errorImprevisto = true) }
            return
        }
        if (!repositorio.usaApi()) {
            DatosDemo.reportarImprevisto(otId, motivo)
            _uiState.update { it.copy(mostrarImprevisto = false, navegarAtras = true) }
            return
        }
        enviarAApi(
            prefijoError = "No se pudo reportar el imprevisto",
            accion = { repositorio.reportarImprevisto(otId, motivo) },
            alExito = {
                _uiState.update { it.copy(mostrarImprevisto = false, navegarAtras = true) }
            }
        )
    }

    /**
     * HU-23/24: cerrar la OT con datos obligatorios.
     * Con sesión real: guarda el registro, sube las fotos y cierra en la API.
     */
    fun cerrarOt(reg: RegistroEjecucion) {
        val error = when {
            !reg.ubicacionAutorizada -> "Debes autorizar el uso de tu ubicación (paso 1)."
            reg.checkInTexto.isBlank() || reg.checkOutTexto.isBlank() -> "Debes registrar el check-in y el check-out (paso 1)."
            reg.diagnostico.isBlank() -> "El diagnóstico es obligatorio (paso 2)."
            reg.actividades.isEmpty() -> "Agrega al menos una actividad realizada (paso 3)."
            reg.materiales.isEmpty() -> "Agrega al menos un material utilizado (paso 3)."
            reg.fotosAntes.isEmpty() || reg.fotosDespues.isEmpty() -> "Debes agregar al menos una foto antes y una después (paso 3)."
            else -> null
        }
        if (error != null) {
            _uiState.update { it.copy(errorCierre = error) }
            return
        }

        if (!repositorio.usaApi()) {
            DatosDemo.cerrar(otId, reg)
            _uiState.update { it.copy(errorCierre = null, cerrarCompletado = true) }
            return
        }

        if (_uiState.value.enviando) return
        _uiState.update { it.copy(enviando = true, errorCierre = null) }
        viewModelScope.launch {
            val registro = repositorio.guardarRegistro(
                otId,
                reg.diagnostico.trim(),
                reg.actividades.toList(),
                reg.materiales.toList()
            )
            val fotos = if (registro.isSuccess) {
                repositorio.subirFotos(otId, reg.fotosAntes.toList(), reg.fotosDespues.toList())
            } else {
                registro
            }
            val cierre = if (fotos.isSuccess) repositorio.cerrarOt(otId) else fotos

            if (cierre.isSuccess) {
                repositorio.refrescarOrden(otId)
                _uiState.update {
                    it.copy(
                        ot = repositorio.ordenPorId(otId),
                        enviando = false,
                        errorCierre = null,
                        cerrarCompletado = true
                    )
                }
            } else {
                val detalle = cierre.exceptionOrNull()?.message ?: "error desconocido"
                val texto = "No se pudo cerrar la OT: $detalle"
                _uiState.update { it.copy(enviando = false, errorCierre = texto, mensaje = texto) }
            }
        }
    }

    fun consumirNavegacion() = _uiState.update {
        it.copy(navegarAtras = false, cerrarCompletado = false)
    }
}
