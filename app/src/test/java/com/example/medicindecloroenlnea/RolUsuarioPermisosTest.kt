package com.example.medicindecloroenlnea

import com.example.medicindecloroenlnea.domain.model.RolUsuario
import com.example.medicindecloroenlnea.domain.model.puedeAdministrarPuntos
import com.example.medicindecloroenlnea.domain.model.puedeCerrarAlertas
import com.example.medicindecloroenlnea.domain.model.puedeGestionarAccionesCorrectivas
import com.example.medicindecloroenlnea.domain.model.puedeRegistrarMediciones
import com.example.medicindecloroenlnea.domain.model.esAdministrador
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RolUsuarioPermisosTest {
    @Test
    fun auditorPuedeConsultarPeroNoModificar() {
        assertFalse(RolUsuario.AUDITOR.puedeRegistrarMediciones())
        assertFalse(RolUsuario.AUDITOR.puedeGestionarAccionesCorrectivas())
        assertFalse(RolUsuario.AUDITOR.puedeCerrarAlertas())
        assertFalse(RolUsuario.AUDITOR.puedeAdministrarPuntos())
    }

    @Test
    fun operarioPuedeRegistrarMedicionesPeroNoGestionarAlertas() {
        assertTrue(RolUsuario.OPERARIO.puedeRegistrarMediciones())
        assertFalse(RolUsuario.OPERARIO.puedeGestionarAccionesCorrectivas())
        assertFalse(RolUsuario.OPERARIO.puedeCerrarAlertas())
        assertFalse(RolUsuario.OPERARIO.puedeAdministrarPuntos())
    }

    @Test
    fun supervisionYAdministracionGestionanAccionesYAlertas() {
        listOf(RolUsuario.SUPERVISOR, RolUsuario.JEFATURA, RolUsuario.ADMINISTRADOR).forEach { rol ->
            assertTrue(rol.puedeRegistrarMediciones())
            assertTrue(rol.puedeGestionarAccionesCorrectivas())
            assertTrue(rol.puedeCerrarAlertas())
        }
        assertFalse(RolUsuario.SUPERVISOR.puedeAdministrarPuntos())
        assertTrue(RolUsuario.JEFATURA.puedeAdministrarPuntos())
        assertTrue(RolUsuario.ADMINISTRADOR.puedeAdministrarPuntos())
    }

    @Test
    fun soloLosRolesAdministrativosSeIdentificanComoAdministradores() {
        assertTrue(RolUsuario.JEFATURA.esAdministrador())
        assertTrue(RolUsuario.ADMINISTRADOR.esAdministrador())
        assertTrue(RolUsuario.ADMINISTRADOR_PLATAFORMA.esAdministrador())
        assertFalse(RolUsuario.OPERARIO.esAdministrador())
        assertFalse(RolUsuario.SUPERVISOR.esAdministrador())
        assertFalse(RolUsuario.AUDITOR.esAdministrador())
    }
}
