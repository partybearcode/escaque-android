package com.escaque.app.data.local

import android.content.res.AssetManager
import com.escaque.chess.Goal
import com.escaque.chess.Puzzle
import com.escaque.chess.PuzzleKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.util.Calendar

@Serializable
data class PuzzleProgress(val status: PuzzleStatus, val stars: Int, val attempts: Int)

data class PuzzleFilter(
    val kind: PuzzleKind? = null,
    val goal: Goal? = null,
    val minDifficulty: Int = 1,
    val maxDifficulty: Int = 10,
    val onlyPending: Boolean = false,
)

class LocalPuzzleSource(
    private val assets: AssetManager,
    private val store: JsonFileStore,
) {
    private val mutex = Mutex()
    private var cache: List<Puzzle>? = null
    private var byId: Map<String, Puzzle> = emptyMap()

    private val _progress = MutableStateFlow(store.read(PROGRESS_FILE, emptyMap<String, PuzzleProgress>()))
    val progress: StateFlow<Map<String, PuzzleProgress>> = _progress.asStateFlow()

    var currentFilter: PuzzleFilter = PuzzleFilter()

    /** Lee una vez el PGN de finales incluido en la app. */
    suspend fun all(): List<Puzzle> = mutex.withLock {
        cache ?: withContext(Dispatchers.Default) {
            val text = assets.open(ASSET).bufferedReader().use { it.readText() }
            Puzzle.fromPgn(text)
        }.also { list ->
            cache = list
            byId = list.associateBy { it.id }
        }
    }

    /** Un final por su id. */
    suspend fun get(id: String): Puzzle? {
        all()
        return byId[id]
    }

    /** Estado de un final en este móvil. */
    fun status(id: String): PuzzleStatus = _progress.value[id]?.status ?: PuzzleStatus.NEW

    /** Cuántos finales están resueltos. */
    fun solvedCount(): Int = _progress.value.values.count { it.status == PuzzleStatus.SOLVED }

    /** Finales que cumplen el filtro. */
    suspend fun filtered(filter: PuzzleFilter): List<Puzzle> = all().filter { p ->
        (filter.kind == null || p.kind == filter.kind) &&
            (filter.goal == null || p.goal == filter.goal) &&
            p.difficulty in filter.minDifficulty..filter.maxDifficulty &&
            (!filter.onlyPending || status(p.id) != PuzzleStatus.SOLVED)
    }

    /** Siguiente final pendiente dentro del filtro actual. */
    suspend fun next(afterId: String?): Puzzle? {
        val list = filtered(currentFilter).ifEmpty { all() }
        val start = list.indexOfFirst { it.id == afterId } + 1
        val rotated = list.drop(start) + list.take(start)
        return rotated.firstOrNull { status(it.id) != PuzzleStatus.SOLVED } ?: rotated.firstOrNull()
    }

    /** Estudio del día, el mismo para todos en una fecha. */
    suspend fun daily(): Puzzle {
        val studies = all().filter { it.kind == PuzzleKind.STUDY }
        val c = Calendar.getInstance()
        val day = c.get(Calendar.YEAR) * 400 + c.get(Calendar.DAY_OF_YEAR)
        return studies[(day * 7919L % studies.size).toInt()]
    }

    /** Guarda el resultado de un intento en un final. */
    fun record(puzzleId: String, solved: Boolean, stars: Int) {
        _progress.update { map ->
            val old = map[puzzleId]
            val status = if (solved || old?.status == PuzzleStatus.SOLVED) PuzzleStatus.SOLVED else PuzzleStatus.FAILED
            map + (puzzleId to PuzzleProgress(status, maxOf(old?.stars ?: 0, stars), (old?.attempts ?: 0) + 1))
        }
        store.write(PROGRESS_FILE, _progress.value)
    }

    private companion object {
        const val ASSET = "puzzles/finales.pgn"
        const val PROGRESS_FILE = "progreso_finales.json"
    }
}
