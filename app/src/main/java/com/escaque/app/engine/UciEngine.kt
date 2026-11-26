package com.escaque.app.engine

import com.escaque.chess.EngineInfo
import com.escaque.chess.Position
import com.escaque.chess.UciParser
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

abstract class UciEngine : ChessEngine {

    private val lines = MutableSharedFlow<String>(extraBufferCapacity = 1024, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    private val mutex = Mutex()
    private var started = false
    private var currentSkill: Int? = -1

    /** Arranca el motor concreto. */
    protected abstract suspend fun launchEngine()
    /** Envía una orden UCI al motor. */
    protected abstract fun write(command: String)

    /** Recibe cada línea que escribe el motor. */
    protected fun onLine(line: String) {
        lines.tryEmit(line.trim())
    }

    /** Envía [command] y espera la primera línea que empiece por [token]. */
    protected suspend fun sendAndWait(command: String, token: String, timeoutMs: Long): String? = coroutineScope {
        val waiter = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(timeoutMs) { lines.first { it.startsWith(token) } }
        }
        write(command)
        waiter.await()
    }

    /** Espera una línea concreta sin enviar nada (lo usa el WebView al cargar). */
    protected suspend fun waitFor(token: String, timeoutMs: Long, trigger: () -> Unit): String? = coroutineScope {
        val waiter = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeoutOrNull(timeoutMs) { lines.first { it.startsWith(token) } }
        }
        trigger()
        waiter.await()
    }

    /** Arranca el motor si aún no lo está. */
    override suspend fun start() = mutex.withLock { ensureStarted() }

    /** Hace el saludo UCI y espera a que el motor esté listo. */
    private suspend fun ensureStarted() {
        if (started) return
        launchEngine()
        sendAndWait("uci", "uciok", 30_000) ?: error("Stockfish no responde")
        write("setoption name Hash value 16")
        sendAndWait("isready", "readyok", 30_000)
        started = true
    }

    /** Cambia el nivel de juego del motor. */
    private fun applySkill(skill: Int?) {
        if (skill == currentSkill) return
        write("setoption name Skill Level value ${skill ?: 20}")
        currentSkill = skill
    }

    /** Lanza una búsqueda y espera su bestmove, parándola si se cancela. */
    private suspend fun search(go: String, timeoutMs: Long, onEachLine: (String) -> Unit = {}): String? {
        var finished = false
        try {
            val result = coroutineScope {
                val waiter = async(start = CoroutineStart.UNDISPATCHED) {
                    withTimeoutOrNull(timeoutMs) {
                        lines.first { l ->
                            onEachLine(l)
                            l.startsWith("bestmove")
                        }
                    }
                }
                write(go)
                waiter.await()
            }
            finished = result != null
            return result
        } finally {
            if (!finished) withContext(NonCancellable) { sendAndWait("stop", "bestmove", 5_000) }
        }
    }

    /** Devuelve la mejor jugada con el nivel indicado. */
    override suspend fun bestMove(fen: String, moveTimeMs: Long, skill: Int?): String? = mutex.withLock {
        ensureStarted()
        applySkill(skill)
        write("position fen $fen")
        search("go movetime $moveTimeMs", moveTimeMs + 20_000)?.let { UciParser.parseBestMove(it) }
    }

    /** Devuelve la última evaluación tras pensar el tiempo indicado. */
    override suspend fun evaluate(fen: String, moveTimeMs: Long): EngineInfo? = mutex.withLock {
        ensureStarted()
        applySkill(null)
        val side = Position.fromFen(fen).sideToMove
        var last: EngineInfo? = null
        write("position fen $fen")
        search("go movetime $moveTimeMs", moveTimeMs + 20_000) { l ->
            UciParser.parseInfo(l, side)?.takeIf { it.multipv == 1 }?.let { last = it }
        }
        last
    }

    /** Emite evaluaciones cada vez más profundas hasta la profundidad indicada. */
    override fun analyze(fen: String, depth: Int): Flow<EngineInfo> = channelFlow {
        mutex.withLock {
            ensureStarted()
            applySkill(null)
            val side = Position.fromFen(fen).sideToMove
            write("position fen $fen")
            search("go depth $depth", 120_000) { l ->
                UciParser.parseInfo(l, side)?.takeIf { it.multipv == 1 }?.let { trySend(it) }
            }
        }
    }
}
