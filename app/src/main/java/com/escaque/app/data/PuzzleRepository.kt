package com.escaque.app.data

import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.EscaqueApi
import com.escaque.api.apiCall
import com.escaque.api.dto.IntentoRequest
import com.escaque.api.dto.IntentoResultadoDto
import com.escaque.api.dto.Pagina
import com.escaque.api.dto.PuzzleDto
import com.escaque.api.dto.TemaDto
import com.escaque.app.data.local.JsonFileStore
import com.escaque.app.data.local.PuzzleStatus
import com.escaque.app.data.local.PuzzleStatusStore
import com.escaque.app.data.session.SessionStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface AttemptOutcome {
    data class Saved(val result: IntentoResultadoDto) : AttemptOutcome
    data object Queued : AttemptOutcome
    data object Rejected : AttemptOutcome
    data object NotSent : AttemptOutcome
}

class PuzzleRepository(
    private val api: () -> EscaqueApi,
    private val session: SessionStore,
    private val store: JsonFileStore,
    private val statuses: PuzzleStatusStore,
) {
    private val pendingLock = Mutex()
    private var themes: List<TemaDto>? = null

    /** Estado de un puzzle en este móvil. */
    fun status(puzzleId: Long): PuzzleStatus = statuses.status(puzzleId)

    /** Busca puzzles del servidor por tema y rating. */
    suspend fun search(theme: String?, ratingMin: Int?, ratingMax: Int?, page: Int): ApiResult<Pagina<PuzzleDto>> =
        apiCall { api().puzzles(theme, ratingMin, ratingMax, page) }

    /** Temas del servidor; si no hay conexión, los últimos guardados. */
    suspend fun themes(): List<TemaDto> {
        themes?.let { return it }
        return when (val r = apiCall { api().temas() }) {
            is ApiResult.Ok -> r.value.also {
                themes = it
                store.write(THEMES, it)
            }
            is ApiResult.Fail -> store.read(THEMES, emptyList())
        }
    }

    /** Comprueba si el servidor responde y devuelve cuántos temas tiene. */
    suspend fun ping(): ApiResult<Int> = when (val r = apiCall { api().temas() }) {
        is ApiResult.Ok -> ApiResult.Ok(r.value.size)
        is ApiResult.Fail -> r
    }

    /** Guarda el estado y envía el intento; si no hay red se queda en cola. */
    suspend fun submitAttempt(request: IntentoRequest): AttemptOutcome {
        statuses.mark(request.puzzleId, request.resuelto)
        if (!session.isLoggedIn || request.puzzleId < 0) return AttemptOutcome.NotSent
        return when (val r = apiCall { api().registrarIntento(request) }) {
            is ApiResult.Ok -> {
                flushPending()
                AttemptOutcome.Saved(r.value)
            }
            is ApiResult.Fail -> when (r.error) {
                ApiError.Network, is ApiError.Server -> {
                    pendingLock.withLock { store.write(PENDING, pending() + request) }
                    AttemptOutcome.Queued
                }
                else -> AttemptOutcome.Rejected
            }
        }
    }

    /** Reenvía los intentos que se quedaron en el móvil y devuelve cuántos se han enviado. */
    suspend fun flushPending(): Int = pendingLock.withLock {
        if (!session.isLoggedIn) return 0
        val queue = pending()
        if (queue.isEmpty()) return 0
        val left = mutableListOf<IntentoRequest>()
        var sent = 0
        for (req in queue) {
            when (val r = apiCall { api().registrarIntento(req) }) {
                is ApiResult.Ok -> sent++
                is ApiResult.Fail -> if (r.error == ApiError.Network || r.error is ApiError.Server) left += req
            }
        }
        store.write(PENDING, left.toList())
        sent
    }

    /** Intentos pendientes de enviar. */
    private fun pending(): List<IntentoRequest> = store.read(PENDING, emptyList())

    private companion object {
        const val PENDING = "intentos_pendientes.json"
        const val THEMES = "temas.json"
    }
}
