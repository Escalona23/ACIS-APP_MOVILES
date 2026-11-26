package com.example.acis.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.acis.data.DatosDemo
import com.example.acis.data.EstadoOt
import com.example.acis.data.OrdenTrabajo
import com.example.acis.data.remote.OpenMeteoClient
import com.example.acis.repository.AcisRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetalleOtUiState(
    val ot: OrdenTrabajo? = null,
    val mostrarRechazo: Boolean = false,
    val motivoRechazo: String = "",
    val errorMotivo: Boolean = false,
    val mensajeOk: String? = null,
    val navegarAtras: Boolean = false
)

class DetalleOtViewModel : ViewModel() {
    private val repositorio = AcisRepository()
    private val _uiState = MutableStateFlow(DetalleOtUiState())
    val uiState: StateFlow<DetalleOtUiState> = _uiState.asStateFlow()

    private var otId: String = ""
    private var enviando = false

    fun cargar(id: String) {
        otId = id
        val otBase = repositorio.ordenPorId(id)
        _uiState.update { it.copy(ot = otBase) }
        viewModelScope.launch {
            val climaReal = OpenMeteoClient.consultarClimaActual()
            _uiState.update { state ->
                state.ot?.let { ot ->
                    state.copy(ot = ot.copy(clima = climaReal))
                } ?: state
            }
        }
    }

    /** HU-15: con sesión real se guarda en la API; en modo demostración, local. */
    fun aceptar() {
        if (!repositorio.usaApi()) {
            DatosDemo.aceptar(otId)
            _uiState.update {
                it.copy(
                    ot = DatosDemo.ordenPorId(otId),
                    mensajeOk = "OT aceptada. Puedes iniciar la visita."
                )
            }
            return
        }
        if (enviando) return
        enviando = true
        viewModelScope.launch {
            val resultado = repositorio.aceptarOt(otId)
            val otActualizada = repositorio.refrescarOrden(otId) ?: repositorio.ordenPorId(otId)
            if (resultado.isSuccess || otActualizada?.estado == EstadoOt.ACEPTADA) {
                _uiState.update {
                    it.copy(
                        ot = otActualizada,
                        mensajeOk = "OT aceptada. Puedes iniciar la visita."
                    )
                }
            } else {
                val detalle = resultado.exceptionOrNull()?.message ?: "error desconocido"
                _uiState.update { it.copy(mensajeOk = "No se pudo aceptar la OT: $detalle", ot = otActualizada) }
            }
            enviando = false
        }
    }

    fun abrirRechazo() {
        _uiState.update { it.copy(mostrarRechazo = true, motivoRechazo = "", errorMotivo = false) }
    }

    fun cerrarRechazo() {
        _uiState.update { it.copy(mostrarRechazo = false, motivoRechazo = "", errorMotivo = false) }
    }

    fun onMotivoChange(valor: String) {
        _uiState.update { it.copy(motivoRechazo = valor, errorMotivo = false) }
    }

    /** HU-16: el motivo es obligatorio. */
    fun confirmarRechazo() {
        val motivo = _uiState.value.motivoRechazo.trim()
        if (motivo.isBlank()) {
            _uiState.update { it.copy(errorMotivo = true) }
            return
        }
        if (!repositorio.usaApi()) {
            DatosDemo.rechazar(otId, motivo)
            _uiState.update { it.copy(mostrarRechazo = false, navegarAtras = true) }
            return
        }
        if (enviando) return
        enviando = true
        viewModelScope.launch {
            val resultado = repositorio.rechazarOt(otId, motivo)
            if (resultado.isSuccess) {
                _uiState.update { it.copy(mostrarRechazo = false, navegarAtras = true) }
            } else {
                val detalle = resultado.exceptionOrNull()?.message ?: "error desconocido"
                _uiState.update {
                    it.copy(
                        mostrarRechazo = false,
                        mensajeOk = "No se pudo rechazar la OT: $detalle"
                    )
                }
            }
            enviando = false
        }
    }

    fun consumirMensaje() {
        _uiState.update { it.copy(mensajeOk = null) }
    }

    fun consumirNavegacion() {
        _uiState.update { it.copy(navegarAtras = false) }
    }
}
