package com.escaque.app.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.File
import kotlin.concurrent.thread

class NativeStockfishEngine(private val binary: File) : UciEngine() {

    override val name = "Stockfish (nativo)"

    private var process: Process? = null
    private var writer: BufferedWriter? = null

    /** Arranca el proceso de Stockfish y lee su salida. */
    override suspend fun launchEngine() = withContext(Dispatchers.IO) {
        val p = ProcessBuilder(binary.absolutePath).redirectErrorStream(true).start()
        process = p
        writer = p.outputStream.bufferedWriter()
        thread(name = "stockfish-out", isDaemon = true) {
            runCatching { p.inputStream.bufferedReader().forEachLine { onLine(it) } }
        }
        Unit
    }

    /** Envía una orden UCI al proceso. */
    @Synchronized
    override fun write(command: String) {
        runCatching {
            writer?.apply {
                write(command)
                newLine()
                flush()
            }
        }
    }

    /** Cierra el proceso. */
    override fun close() {
        write("quit")
        runCatching { writer?.close() }
        process?.destroy()
        process = null
    }
}
