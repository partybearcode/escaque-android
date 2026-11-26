package com.escaque.app.ui.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidatorsTest {

    /** Comprueba la longitud y los caracteres del nombre de usuario. */
    @Test
    fun nombreDeUsuario() {
        assertTrue(Validators.username("raul_93"))
        assertFalse(Validators.username("ra"))
        assertFalse(Validators.username("raúl"))
        assertFalse(Validators.username("con espacio"))
        assertTrue(Validators.username("a".repeat(30)))
        assertFalse(Validators.username("a".repeat(31)))
    }

    /** Comprueba los tres errores posibles del correo. */
    @Test
    fun correo() {
        assertNull(Validators.email("raul@escaque.es"))
        assertEquals(Validators.EmailError.EMPTY, Validators.email("  "))
        assertEquals(Validators.EmailError.NO_DOMAIN, Validators.email("raul@gmail"))
        assertEquals(Validators.EmailError.FORMAT, Validators.email("raul.gmail.com"))
    }

    /** Comprueba la longitud y que la contraseña tenga letra y número. */
    @Test
    fun contrasena() {
        assertNull(Validators.password("Ajedrez2026"))
        assertEquals(Validators.PasswordError.SHORT, Validators.password("Aj2"))
        assertNull(Validators.password("ajedrez2026"))
        assertEquals(Validators.PasswordError.WEAK, Validators.password("Ajedrezzz"))
        assertEquals(Validators.PasswordError.WEAK, Validators.password("20262026"))
        assertEquals(Validators.PasswordError.LONG, Validators.password("A1" + "a".repeat(71)))
    }

    /** Comprueba el nombre y la portada de una colección. */
    @Test
    fun coleccion() {
        assertTrue(Validators.collectionName("Mates en 2"))
        assertFalse(Validators.collectionName("ab"))
        assertFalse(Validators.collectionName("x".repeat(81)))
        assertTrue(Validators.coverUrl(""))
        assertTrue(Validators.coverUrl("https://escaque.app/portada.png"))
        assertFalse(Validators.coverUrl("ftp://algo"))
    }
}
