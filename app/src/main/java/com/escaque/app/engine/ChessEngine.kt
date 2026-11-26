package com.escaque.app.engine

import android.app.Activity
import android.view.ViewGroup
import com.escaque.chess.EngineInfo
import kotlinx.coroutines.flow.Flow
import java.io.File

interface ChessEngine {
    val name: String

    /** Arranca el motor si aún no lo está. Lanza excepción si no se puede. */
    suspend fun start()

    /** Mejor jugada en UCI pensando [moveTimeMs]; [skill] 0..20 o null para fuerza máxima. */
    suspend fun bestMove(fen: String, moveTimeMs: Long, skill: Int? = null): String?

    /** Evalúa la posición durante [moveTimeMs] y devuelve la última línea de análisis. */
    suspend fun evaluate(fen: String, moveTimeMs: Long): EngineInfo?

    /** Análisis progresivo hasta [depth]; se detiene al cancelar el Flow. */
    fun analyze(fen: String, depth: Int = 22): Flow<EngineInfo>

    /** Libera el proceso o el WebView. */
    fun close()
}

object EngineFactory {
    /** Crea el motor nativo si existe o el de WebAssembly si no. */
    fun create(activity: Activity, host: ViewGroup): ChessEngine {
        val native = File(activity.applicationInfo.nativeLibraryDir, "libstockfish.so")
        return if (native.exists()) NativeStockfishEngine(native) else WebStockfishEngine(activity, host)
    }
}
