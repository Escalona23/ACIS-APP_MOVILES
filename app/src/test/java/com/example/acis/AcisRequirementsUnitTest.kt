package com.example.acis

import com.example.acis.data.DatosDemo
import com.example.acis.data.EstadoOt
import com.example.acis.data.Perfil
import com.example.acis.data.Prioridad
import com.example.acis.data.minutosATexto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias basadas en las Historias de Usuario de la
 * Plantilla de Gestión de Requerimientos Scrum (ACIS).
 */
class AcisRequirementsUnitTest {

    @Test
    fun hu01_autenticacionPorPerfil_esCorrecta() {
        // HU-01: Iniciar sesión según perfil (Técnico, Planificador, Cliente)
        val perfilTecnico = DatosDemo.autenticar("tecnico@acis.cl", "1234")
        assertEquals(Perfil.TECNICO, perfilTecnico)

        val perfilPlanificador = DatosDemo.autenticar("planificador@acis.cl", "1234")
        assertEquals(Perfil.PLANIFICADOR, perfilPlanificador)

        val perfilCliente = DatosDemo.autenticar("cliente@acis.cl", "1234")
        assertEquals(Perfil.CLIENTE, perfilCliente)

        // Credenciales incorrectas deben retornar null
        val perfilInvalido = DatosDemo.autenticar("tecnico@acis.cl", "9999")
        assertNull(perfilInvalido)
    }

    @Test
    fun hu01_autenticacionTecnicosAdicionales_esCorrecta() {
        // HU-01: Autenticación y resolución de nombres para Javiera Rojas y Matías Soto como técnicos
        val perfilJaviera = DatosDemo.autenticar("jrojas@acis.cl", "1234")
        assertEquals(Perfil.TECNICO, perfilJaviera)
        assertEquals("Javiera Rojas", DatosDemo.obtenerNombreTecnico("jrojas@acis.cl"))

        val perfilMatias = DatosDemo.autenticar("msoto@acis.cl", "1234")
        assertEquals(Perfil.TECNICO, perfilMatias)
        assertEquals("Matías Soto", DatosDemo.obtenerNombreTecnico("msoto@acis.cl"))

        assertEquals("Carlos Muñoz", DatosDemo.obtenerNombreTecnico("tecnico@acis.cl"))
    }

    @Test
    fun hu02_registroYValidacionTecnicos_esCorrecta() {
        // HU-02: Registrar nuevos técnicos / verificar existencia por correo
        assertTrue(DatosDemo.existeCorreoTecnico("tecnico@acis.cl"))
        assertTrue(DatosDemo.existeCorreoTecnico("jrojas@acis.cl"))
        assertTrue(DatosDemo.existeCorreoTecnico("msoto@acis.cl"))
        assertTrue(DatosDemo.existeCorreoTecnico(" TECNICO@ACIS.CL "))
        assertFalse(DatosDemo.existeCorreoTecnico("inexistente@acis.cl"))
    }

    @Test
    fun hu06_hu08_creacionYAsignacionOt_esCorrecta() {
        // HU-06 / HU-08: Crear una OT y asignarla a un técnico
        val cliente = DatosDemo.clientes.first()
        val local = cliente.locales.first()
        val equipo = local.equipos.first()
        val dia = DatosDemo.dias.first()

        val nuevaOt = DatosDemo.crearOrden(
            cliente = cliente,
            local = local,
            equipo = equipo,
            tipo = "Preventiva",
            prioridad = Prioridad.ALTA,
            dia = dia,
            tecnico = "Javiera Rojas",
            descripcion = "Prueba unitaria de creación de OT"
        )

        assertNotNull(nuevaOt)
        assertEquals(EstadoOt.ASIGNADA, nuevaOt.estado)
        assertEquals("Javiera Rojas", nuevaOt.tecnico)
        assertEquals(Prioridad.ALTA, nuevaOt.prioridad)
    }

    @Test
    fun hu15_hu16_aceptarYRechazarOt_esCorrecta() {
        val cliente = DatosDemo.clientes.first()
        val local = cliente.locales.first()
        val equipo = local.equipos.first()
        val dia = DatosDemo.dias.first()

        val ot = DatosDemo.crearOrden(
            cliente = cliente,
            local = local,
            equipo = equipo,
            tipo = "Preventiva",
            prioridad = Prioridad.ALTA,
            dia = dia,
            tecnico = "Carlos Muñoz",
            descripcion = "Prueba Aceptar/Rechazar"
        )
        val idOt = ot.id
        DatosDemo.aceptar(idOt)
        val otAceptada = DatosDemo.ordenPorId(idOt)
        assertEquals(EstadoOt.ACEPTADA, otAceptada?.estado)

        // HU-16: Rechazar OT con motivo
        DatosDemo.rechazar(idOt, "Falta de repuestos específicos")
        val otRechazada = DatosDemo.ordenPorId(idOt)
        assertEquals(EstadoOt.PENDIENTE_ASIGNACION, otRechazada?.estado)
        assertNull(otRechazada?.tecnico)
        assertTrue(otRechazada?.observacion?.contains("Falta de repuestos") == true)
    }

    @Test
    fun hu23_reportarImprevisto_esCorrecta() {
        val cliente = DatosDemo.clientes.first()
        val local = cliente.locales.first()
        val equipo = local.equipos.first()
        val dia = DatosDemo.dias.first()

        val ot = DatosDemo.crearOrden(
            cliente = cliente,
            local = local,
            equipo = equipo,
            tipo = "Correctiva",
            prioridad = Prioridad.ALTA,
            dia = dia,
            tecnico = "Carlos Muñoz",
            descripcion = "Prueba Imprevisto"
        )
        val idOt = ot.id
        DatosDemo.reportarImprevisto(idOt, "Cliente ausente en el local")
        val otImprevisto = DatosDemo.ordenPorId(idOt)
        assertEquals(EstadoOt.PENDIENTE_IMPREVISTO, otImprevisto?.estado)
        assertTrue(otImprevisto?.observacion?.contains("Cliente ausente") == true)
    }

    @Test
    fun hu26_hu27_hu28_modoSinConexionYSincronizacion_esCorrecto() {
        // HU-26, HU-27, HU-28: Modo sin conexión y sincronización de cambios
        DatosDemo.cambiarConexion(true)
        assertTrue(DatosDemo.sinConexion)

        DatosDemo.registrarCambioLocal()
        DatosDemo.registrarCambioLocal()
        assertEquals(2, DatosDemo.pendientesSync)

        // Al recuperar la señal se sincroniza
        DatosDemo.cambiarConexion(false)
        assertFalse(DatosDemo.sinConexion)
        assertTrue(DatosDemo.mensajeSync.contains("2 registros"))
        assertEquals(0, DatosDemo.pendientesSync)
    }

    @Test
    fun hu36_hu38_evaluacionSla_esCorrecta() {
        // HU-36 / HU-38: Definir SLA y comparar tiempo real con SLA
        val cliente = DatosDemo.clientes.first() // SLA = 4 horas (240 min)
        val local = cliente.locales.first()
        val equipo = local.equipos.first()
        val dia = DatosDemo.dias.first()

        val ot = DatosDemo.crearOrden(
            cliente = cliente,
            local = local,
            equipo = equipo,
            tipo = "Correctiva",
            prioridad = Prioridad.MEDIA,
            dia = dia,
            tecnico = "Carlos Muñoz",
            descripcion = "Prueba SLA"
        )

        // Caso 1: Tiempo real menor al SLA (cumple)
        val otConTiempoValido = ot.copy(tiempoRealMin = 180) // 3 horas
        val cumple = DatosDemo.cumpleSla(otConTiempoValido)
        assertTrue(cumple == true)

        // Caso 2: Tiempo real mayor al SLA (incumple)
        val otConTiempoExcedido = ot.copy(tiempoRealMin = 300) // 5 horas
        val noCumple = DatosDemo.cumpleSla(otConTiempoExcedido)
        assertFalse(noCumple == true)
    }

    @Test
    fun formatoMinutosATexto_esCorrecto() {
        assertEquals("45 min", minutosATexto(45))
        assertEquals("1 h 15 min", minutosATexto(75))
        assertEquals("3 h 20 min", minutosATexto(200))
    }
}
