package com.escaque.app.data

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import com.escaque.api.ApiResult
import com.escaque.api.EscaqueApi
import com.escaque.api.apiCall
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.ColeccionPuzzleDto
import com.escaque.api.dto.ImportarRequest
import com.escaque.api.dto.PuzzleImportadoDto
import com.escaque.api.map
import com.escaque.app.data.local.DevicePuzzle
import com.escaque.app.data.session.SessionStore
import com.escaque.chess.ExportPuzzle
import com.escaque.chess.PgnExport
import com.escaque.chess.PgnImport
import com.escaque.chess.PgnImportResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

data class PgnFile(val name: String, val text: String)

class PgnRepository(
    private val api: () -> EscaqueApi,
    private val session: SessionStore,
    private val collections: CollectionRepository,
    private val resolver: ContentResolver,
    private val exportDir: File,
) {
    /** Indica si la importación va al servidor (administrador) o al móvil (usuario). */
    fun importsToServer(): Boolean = session.isAdmin

    /** Lee un fichero elegido por el usuario. */
    suspend fun open(uri: Uri): PgnFile = withContext(Dispatchers.IO) {
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: error("No se puede abrir el fichero")
        require(bytes.size <= MAX_BYTES) { "El fichero ocupa más de 20 MB" }
        PgnFile(displayName(uri), decode(bytes))
    }

    /** Saca los puzzles de las partidas del fichero. */
    suspend fun read(file: PgnFile): PgnImportResult = withContext(Dispatchers.Default) { PgnImport.read(file.text) }

    /** Crea la colección: oficial en el servidor si es administrador, o en el móvil si es usuario. */
    suspend fun import(name: String, description: String?, fileName: String, result: PgnImportResult): ApiResult<Long> {
        val puzzles = result.puzzles.take(PgnImport.MAX_PUZZLES)
        val cleanName = name.trim()
        val cleanDescription = description?.trim()?.ifEmpty { null }
        val source = fileName.take(100)
        if (!importsToServer()) {
            return collections.saveOnDevice(cleanName, cleanDescription, source, puzzles.map { DevicePuzzle(it.fen, it.solution, it.rating) })
        }
        val request = ImportarRequest(
            nombre = cleanName,
            descripcion = cleanDescription,
            fuente = source,
            puzzles = puzzles.map { PuzzleImportadoDto(it.fen, it.solution, it.rating) },
        )
        return apiCall { api().importarColeccion(request) }.map { it.id }
    }

    /** Escribe la colección en un fichero .pgn para compartirlo. */
    suspend fun export(collection: ColeccionDto, items: List<ColeccionPuzzleDto>): File = withContext(Dispatchers.IO) {
        val text = PgnExport.write(items.map { ExportPuzzle(it.puzzle.fen, it.puzzle.solucion, "${collection.nombre} ${it.orden}") })
        exportDir.mkdirs()
        val safeName = collection.nombre.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifEmpty { "coleccion" }
        File(exportDir, "$safeName.pgn").apply { writeText(text) }
    }

    /** Nombre del fichero tal y como lo ve el usuario. */
    private fun displayName(uri: Uri): String {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let { return it }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "partidas.pgn"
    }

    /** Lee el texto en UTF-8 o, si no es válido, en Latin-1. */
    private fun decode(bytes: ByteArray): String = try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes))
            .toString()
    } catch (e: CharacterCodingException) {
        String(bytes, Charsets.ISO_8859_1)
    }

    private companion object {
        const val MAX_BYTES = 20 * 1024 * 1024
    }
}
