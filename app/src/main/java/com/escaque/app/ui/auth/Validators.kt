package com.escaque.app.ui.auth

object Validators {

    enum class EmailError { EMPTY, NO_DOMAIN, FORMAT }
    enum class PasswordError { SHORT, LONG, WEAK }

    const val NAME_MAX = 80
    const val DESCRIPTION_MAX = 500
    private val USERNAME = Regex("^[A-Za-z0-9_]{3,30}$")
    private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val URL = Regex("^https?://\\S+$")

    /** Comprueba que el nombre de usuario tenga de 3 a 30 letras, números o guion bajo. */
    fun username(value: String): Boolean = USERNAME.matches(value.trim())

    /** Devuelve el error del correo o null si es válido. */
    fun email(value: String): EmailError? {
        val v = value.trim()
        return when {
            v.isEmpty() -> EmailError.EMPTY
            EMAIL.matches(v) -> null
            v.contains('@') && !v.substringAfter('@').contains('.') -> EmailError.NO_DOMAIN
            else -> EmailError.FORMAT
        }
    }

    /** Devuelve el error de la contraseña (de 8 a 72 caracteres con letra y número) o null. */
    fun password(value: String): PasswordError? = when {
        value.length < 8 -> PasswordError.SHORT
        value.length > 72 -> PasswordError.LONG
        value.none { it.isLetter() } || value.none { it.isDigit() } -> PasswordError.WEAK
        else -> null
    }

    /** Comprueba que el nombre de una colección tenga de 3 a 80 caracteres. */
    fun collectionName(value: String): Boolean = value.trim().length in 3..NAME_MAX

    /** Comprueba que la descripción no pase de 500 caracteres. */
    fun description(value: String): Boolean = value.trim().length <= DESCRIPTION_MAX

    /** Comprueba que la portada esté vacía o sea una URL http o https. */
    fun coverUrl(value: String): Boolean = value.isBlank() || URL.matches(value.trim())
}
