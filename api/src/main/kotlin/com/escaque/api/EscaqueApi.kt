package com.escaque.api

import com.escaque.api.dto.ActualizarUsuarioRequest
import com.escaque.api.dto.AnadirPuzzleRequest
import com.escaque.api.dto.AuthResponse
import com.escaque.api.dto.CambiarContrasenaRequest
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.ColeccionPuzzleDto
import com.escaque.api.dto.ColeccionRequest
import com.escaque.api.dto.EditarPuzzleRequest
import com.escaque.api.dto.EstadisticasDto
import com.escaque.api.dto.ImportarRequest
import com.escaque.api.dto.IntentoRequest
import com.escaque.api.dto.IntentoResultadoDto
import com.escaque.api.dto.LoginRequest
import com.escaque.api.dto.LogroDto
import com.escaque.api.dto.Nivel
import com.escaque.api.dto.Pagina
import com.escaque.api.dto.PuzzleDto
import com.escaque.api.dto.RegistroRequest
import com.escaque.api.dto.TemaDto
import com.escaque.api.dto.UsuarioDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface EscaqueApi {

    /** Inicia sesión y devuelve el token. */
    @POST("auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    /** Crea una cuenta y devuelve el token. */
    @POST("auth/registro")
    suspend fun registro(@Body body: RegistroRequest): AuthResponse

    /** Datos del usuario con sesión. */
    @GET("usuarios/me")
    suspend fun yo(): UsuarioDto

    /** Cambia nombre, correo y nivel del usuario. */
    @PUT("usuarios/me")
    suspend fun actualizarYo(@Body body: ActualizarUsuarioRequest): UsuarioDto

    /** Cambia la contraseña del usuario. */
    @PUT("usuarios/me/contrasena")
    suspend fun cambiarContrasena(@Body body: CambiarContrasenaRequest): Response<Unit>

    /** Borra la cuenta y todos sus datos. */
    @DELETE("usuarios/me")
    suspend fun borrarYo(): Response<Unit>

    /** Estadísticas del usuario. */
    @GET("usuarios/me/estadisticas")
    suspend fun estadisticas(): EstadisticasDto

    /** Logros conseguidos por el usuario. */
    @GET("usuarios/me/logros")
    suspend fun logros(): List<LogroDto>

    /** Busca colecciones públicas con filtros. */
    @GET("colecciones")
    suspend fun colecciones(
        @Query("texto") texto: String? = null,
        @Query("tema") tema: String? = null,
        @Query("dificultad") dificultad: Nivel? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20,
    ): Pagina<ColeccionDto>

    /** Colecciones del usuario con sesión. */
    @GET("colecciones/mias")
    suspend fun misColecciones(@Query("page") page: Int = 0, @Query("size") size: Int = 50): Pagina<ColeccionDto>

    /** Una colección por su id. */
    @GET("colecciones/{id}")
    suspend fun coleccion(@Path("id") id: Long): ColeccionDto

    /** Crea una colección. */
    @POST("colecciones")
    suspend fun crearColeccion(@Body body: ColeccionRequest): ColeccionDto

    /** Crea una colección oficial con los puzzles de un PGN (solo administradores). */
    @POST("colecciones/importar")
    suspend fun importarColeccion(@Body body: ImportarRequest): ColeccionDto

    /** Modifica una colección. */
    @PUT("colecciones/{id}")
    suspend fun editarColeccion(@Path("id") id: Long, @Body body: ColeccionRequest): ColeccionDto

    /** Borra una colección. */
    @DELETE("colecciones/{id}")
    suspend fun borrarColeccion(@Path("id") id: Long): Response<Unit>

    /** Puzzles de una colección en orden. */
    @GET("colecciones/{id}/puzzles")
    suspend fun puzzlesDeColeccion(@Path("id") id: Long): List<ColeccionPuzzleDto>

    /** Añade un puzzle a una colección. */
    @POST("colecciones/{id}/puzzles")
    suspend fun anadirPuzzle(@Path("id") id: Long, @Body body: AnadirPuzzleRequest): ColeccionPuzzleDto

    /** Cambia la posición y la nota de un puzzle en una colección. */
    @PUT("colecciones/{id}/puzzles/{puzzleId}")
    suspend fun editarPuzzle(
        @Path("id") id: Long,
        @Path("puzzleId") puzzleId: Long,
        @Body body: EditarPuzzleRequest,
    ): ColeccionPuzzleDto

    /** Quita un puzzle de una colección. */
    @DELETE("colecciones/{id}/puzzles/{puzzleId}")
    suspend fun quitarPuzzle(@Path("id") id: Long, @Path("puzzleId") puzzleId: Long): Response<Unit>

    /** Busca puzzles por tema y rating. */
    @GET("puzzles")
    suspend fun puzzles(
        @Query("tema") tema: String? = null,
        @Query("ratingMin") ratingMin: Int? = null,
        @Query("ratingMax") ratingMax: Int? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 30,
    ): Pagina<PuzzleDto>

    /** Lista de temas. */
    @GET("temas")
    suspend fun temas(): List<TemaDto>

    /** Guarda un intento y devuelve el nuevo rating y la XP. */
    @POST("intentos")
    suspend fun registrarIntento(@Body body: IntentoRequest): IntentoResultadoDto
}
