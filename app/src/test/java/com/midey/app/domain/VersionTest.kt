package com.midey.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VersionTest {
    @Test
    fun comparaPorNumerosYNoPorTexto() {
        assertTrue(isNewerVersion("v0.10.0", "0.9.2"))
        assertTrue(isNewerVersion("v1.0", "0.9.9"))
        assertTrue(isNewerVersion("0.2.1", "0.2"))
    }

    @Test
    fun laMismaVersionOUnaAnteriorNoEsNueva() {
        assertFalse(isNewerVersion("v0.2.0", "0.2.0"))
        assertFalse(isNewerVersion("v0.2", "0.2.0"))
        assertFalse(isNewerVersion("v0.1.9", "0.2.0"))
    }

    @Test
    fun ignoraEtiquetasQueNoSonVersiones() {
        assertFalse(isNewerVersion("prueba", "0.2.0"))
        assertFalse(isNewerVersion("v0.3.0-beta", "0.2.0"))
    }
}
