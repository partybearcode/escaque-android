package com.escaque.app.data.local

import kotlinx.serialization.Serializable

@Serializable
enum class PuzzleStatus { NEW, SOLVED, FAILED }

class PuzzleStatusStore(private val store: JsonFileStore) {

    private var statuses: Map<Long, PuzzleStatus> = store.read(FILE, emptyMap())

    /** Estado de un puzzle en este móvil. */
    fun status(puzzleId: Long): PuzzleStatus = statuses[puzzleId] ?: PuzzleStatus.NEW

    /** Cuántos de los puzzles indicados están resueltos. */
    fun solvedCount(puzzleIds: List<Long>): Int = puzzleIds.count { status(it) == PuzzleStatus.SOLVED }

    /** Guarda el resultado de un intento; un puzzle resuelto ya no vuelve a fallado. */
    fun mark(puzzleId: Long, solved: Boolean) {
        val new = if (solved || status(puzzleId) == PuzzleStatus.SOLVED) PuzzleStatus.SOLVED else PuzzleStatus.FAILED
        statuses = statuses + (puzzleId to new)
        store.write(FILE, statuses)
    }

    private companion object {
        const val FILE = "estado_puzzles.json"
    }
}
