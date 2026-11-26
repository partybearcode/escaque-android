package com.escaque.api.dto

import kotlinx.serialization.Serializable

@Serializable
enum class Nivel { FACIL, MEDIA, DIFICIL }

@Serializable
data class UsuarioDto(
    val id: Long,
    val nombreUsuario: String,
    val email: String,
    val rol: String = "JUGADOR",
    val rating: Int = 1200,
    val xp: Int = 0,
    val nivel: Int = 1,
    val rachaActual: Int = 0,
    val rachaMaxima: Int = 0,
    val avatarUrl: String? = null,
    val nivelPreferido: Nivel = Nivel.MEDIA,
) {
    val esAdmin: Boolean get() = rol == "ADMIN"
    val xpEnNivel: Int get() = xp % XP_POR_NIVEL

    companion object {
        const val XP_POR_NIVEL = 100
    }
}

@Serializable
data class LoginRequest(val email: String, val contrasena: String)

@Serializable
data class RegistroRequest(
    val nombreUsuario: String,
    val email: String,
    val contrasena: String,
    val nivelPreferido: Nivel? = null,
)

@Serializable
data class ActualizarUsuarioRequest(val nombreUsuario: String, val email: String, val nivelPreferido: Nivel)

@Serializable
data class CambiarContrasenaRequest(val contrasenaActual: String, val contrasenaNueva: String)

@Serializable
data class AuthResponse(val token: String, val usuario: UsuarioDto)

@Serializable
data class TemaDto(val id: Long, val codigo: String, val nombre: String, val descripcion: String? = null)

@Serializable
data class PuzzleDto(
    val id: Long,
    val fen: String,
    val solucion: String,
    val rating: Int,
    val fuente: String? = null,
    val temas: List<TemaDto> = emptyList(),
)

@Serializable
data class ColeccionDto(
    val id: Long,
    val nombre: String,
    val descripcion: String? = null,
    val imagenUrl: String? = null,
    val publica: Boolean = true,
    val oficial: Boolean = false,
    val importada: Boolean = false,
    val autorId: Long? = null,
    val autorNombre: String? = null,
    val numPuzzles: Int = 0,
    val resueltos: Int? = null,
    val fenPortada: String? = null,
    val ratingMedio: Int? = null,
    val dificultad: Nivel? = null,
    val temaPrincipal: String? = null,
    val actualizadaEn: String? = null,
)

@Serializable
data class ColeccionRequest(
    val nombre: String,
    val descripcion: String?,
    val imagenUrl: String?,
    val publica: Boolean,
)

@Serializable
data class PuzzleImportadoDto(val fen: String, val solucion: String, val rating: Int)

@Serializable
data class ImportarRequest(
    val nombre: String,
    val descripcion: String? = null,
    val fuente: String? = null,
    val puzzles: List<PuzzleImportadoDto>,
)

@Serializable
data class ColeccionPuzzleDto(
    val puzzleId: Long,
    val orden: Int,
    val nota: String? = null,
    val anadidoEn: String? = null,
    val puzzle: PuzzleDto,
)

@Serializable
data class AnadirPuzzleRequest(val puzzleId: Long, val orden: Int? = null, val nota: String? = null)

@Serializable
data class EditarPuzzleRequest(val orden: Int, val nota: String?)

@Serializable
data class IntentoRequest(
    val puzzleId: Long,
    val resuelto: Boolean,
    val fallos: Int,
    val pistas: Int,
    val segundos: Int,
)

@Serializable
data class LogroDto(
    val id: Long,
    val codigo: String,
    val nombre: String,
    val descripcion: String? = null,
    val tipo: String? = null,
    val umbral: Int? = null,
    val xpRecompensa: Int = 0,
    val conseguidoEn: String? = null,
)

@Serializable
data class IntentoResultadoDto(
    val resuelto: Boolean,
    val xpGanada: Int = 0,
    val ratingAntes: Int = 0,
    val ratingDespues: Int = 0,
    val rachaActual: Int = 0,
    val logrosNuevos: List<LogroDto> = emptyList(),
)

@Serializable
data class PuntoRatingDto(val fecha: String, val rating: Int)

@Serializable
data class EstadisticasDto(
    val rating: Int = 1200,
    val xp: Int = 0,
    val nivel: Int = 1,
    val rachaActual: Int = 0,
    val rachaMaxima: Int = 0,
    val intentos: Int = 0,
    val resueltos: Int = 0,
    val porcentajeAcierto: Int = 0,
    val historialRating: List<PuntoRatingDto> = emptyList(),
)

@Serializable
data class Pagina<T>(
    val content: List<T> = emptyList(),
    val number: Int = 0,
    val size: Int = 0,
    val totalElements: Long = 0,
    val totalPages: Int = 0,
) {
    val esUltima: Boolean get() = number + 1 >= totalPages
}

@Serializable
data class ProblemDto(
    val status: Int? = null,
    val title: String? = null,
    val detail: String? = null,
    val errores: Map<String, String> = emptyMap(),
)
