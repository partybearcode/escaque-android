package com.escaque.app.data

import com.escaque.api.ApiError
import com.escaque.api.ApiResult
import com.escaque.api.EscaqueApi
import com.escaque.api.apiCall
import com.escaque.api.apiCallNoBody
import com.escaque.api.dto.AnadirPuzzleRequest
import com.escaque.api.dto.ColeccionDto
import com.escaque.api.dto.ColeccionPuzzleDto
import com.escaque.api.dto.ColeccionRequest
import com.escaque.api.dto.EditarPuzzleRequest
import com.escaque.api.dto.Nivel
import com.escaque.api.dto.Pagina
import com.escaque.api.dto.PuzzleDto
import com.escaque.app.data.local.DeviceCollection
import com.escaque.app.data.local.DeviceCollectionStore
import com.escaque.app.data.local.DevicePuzzle
import com.escaque.app.data.local.JsonFileStore
import com.escaque.app.data.local.PuzzleStatusStore
import com.escaque.app.data.session.SessionStore
import kotlinx.serialization.Serializable

data class Loaded<T>(val data: T, val offline: Boolean = false)

@Serializable
data class CollectionSnapshot(val request: ColeccionRequest, val items: List<ColeccionPuzzleDto>)

class CollectionRepository(
    private val api: () -> EscaqueApi,
    private val session: SessionStore,
    private val cache: JsonFileStore,
    private val device: DeviceCollectionStore,
    private val statuses: PuzzleStatusStore,
) {
    /** Busca colecciones públicas y guarda la primera página para verla sin conexión. */
    suspend fun explore(text: String?, theme: String?, difficulty: Nivel?, page: Int): ApiResult<Pagina<ColeccionDto>> {
        val r = apiCall { api().colecciones(text?.ifBlank { null }, theme, difficulty, page) }
        val unfiltered = page == 0 && text.isNullOrBlank() && theme == null && difficulty == null
        if (r is ApiResult.Ok && unfiltered) cache.write(EXPLORE, r.value.content)
        return r
    }

    /** Última página de Explorar guardada en el móvil. */
    fun cachedExplore(): List<ColeccionDto> = cache.read(EXPLORE, emptyList())

    /** Colecciones del usuario: las del servidor y las importadas en el móvil. */
    suspend fun mine(): ApiResult<Loaded<List<ColeccionDto>>> {
        val local = deviceCollections()
        return when (val r = apiCall { api().misColecciones() }) {
            is ApiResult.Ok -> {
                cache.write(MINE, r.value.content)
                ApiResult.Ok(Loaded(r.value.content + local))
            }
            is ApiResult.Fail -> offlineOr(r) {
                cache.read<List<ColeccionDto>?>(MINE, null)?.let { Loaded(it + local, offline = true) }
            }
        }
    }

    /** Una colección del servidor o del móvil. */
    suspend fun get(id: Long): ApiResult<Loaded<ColeccionDto>> {
        if (DeviceCollectionStore.isDeviceId(id)) {
            val c = userId()?.let { device.get(it, id) } ?: return ApiResult.Fail(ApiError.NotFound)
            return ApiResult.Ok(Loaded(c.toDto()))
        }
        return when (val r = apiCall { api().coleccion(id) }) {
            is ApiResult.Ok -> ApiResult.Ok(Loaded(r.value))
            is ApiResult.Fail -> offlineOr(r) { saved()[id]?.let { Loaded(it, offline = true) } }
        }
    }

    /** Puzzles de una colección en orden. */
    suspend fun puzzles(id: Long): ApiResult<Loaded<List<ColeccionPuzzleDto>>> {
        if (DeviceCollectionStore.isDeviceId(id)) return ApiResult.Ok(Loaded(devicePuzzles(id)))
        return when (val r = apiCall { api().puzzlesDeColeccion(id) }) {
            is ApiResult.Ok -> {
                cache.write(puzzlesFile(id), r.value)
                ApiResult.Ok(Loaded(r.value))
            }
            is ApiResult.Fail -> offlineOr(r) {
                cache.read<List<ColeccionPuzzleDto>?>(puzzlesFile(id), null)?.let { Loaded(it, offline = true) }
            }
        }
    }

    /** Guarda la colección para poder jugarla sin conexión. */
    fun remember(collection: ColeccionDto) {
        if (!DeviceCollectionStore.isDeviceId(collection.id)) cache.write(SAVED, saved() + (collection.id to collection))
    }

    /** Colecciones guardadas para jugar sin conexión. */
    fun saved(): Map<Long, ColeccionDto> = cache.read(SAVED, emptyMap())

    /** Crea una colección en el servidor. */
    suspend fun create(request: ColeccionRequest): ApiResult<ColeccionDto> = apiCall { api().crearColeccion(request) }

    /** Modifica una colección del servidor. */
    suspend fun update(id: Long, request: ColeccionRequest): ApiResult<ColeccionDto> =
        apiCall { api().editarColeccion(id, request) }

    /** Borra una colección y devuelve una copia para deshacer, o null si no se puede deshacer. */
    suspend fun delete(collection: ColeccionDto): ApiResult<CollectionSnapshot?> {
        if (DeviceCollectionStore.isDeviceId(collection.id)) {
            userId()?.let { device.delete(it, collection.id) }
            return ApiResult.Ok(null)
        }
        val snapshot = if (collection.importada) null else CollectionSnapshot(
            ColeccionRequest(collection.nombre, collection.descripcion, collection.imagenUrl, collection.publica),
            (puzzles(collection.id) as? ApiResult.Ok)?.value?.data.orEmpty(),
        )
        return when (val r = apiCallNoBody { api().borrarColeccion(collection.id) }) {
            is ApiResult.Ok -> {
                cache.delete(puzzlesFile(collection.id))
                cache.write(SAVED, saved() - collection.id)
                ApiResult.Ok(snapshot)
            }
            is ApiResult.Fail -> r
        }
    }

    /** Vuelve a crear una colección borrada con sus puzzles en el mismo orden. */
    suspend fun restore(snapshot: CollectionSnapshot): ApiResult<ColeccionDto> {
        val created = create(snapshot.request)
        if (created is ApiResult.Ok) {
            for (item in snapshot.items.sortedBy { it.orden }) {
                apiCall { api().anadirPuzzle(created.value.id, AnadirPuzzleRequest(item.puzzle.id, item.orden, item.nota)) }
            }
        }
        return created
    }

    /** Guarda en el móvil una colección importada de un PGN. */
    fun saveOnDevice(name: String, description: String?, source: String?, puzzles: List<DevicePuzzle>): ApiResult<Long> {
        val user = userId() ?: return ApiResult.Fail(ApiError.Unauthorized)
        return ApiResult.Ok(device.add(user, name, description, source, puzzles).id)
    }

    /** Añade un puzzle a una colección. */
    suspend fun addPuzzle(collectionId: Long, puzzleId: Long, note: String? = null): ApiResult<ColeccionPuzzleDto> =
        apiCall { api().anadirPuzzle(collectionId, AnadirPuzzleRequest(puzzleId, nota = note?.ifBlank { null })) }

    /** Cambia la posición y la nota de un puzzle en una colección. */
    suspend fun editPuzzle(collectionId: Long, puzzleId: Long, order: Int, note: String?): ApiResult<ColeccionPuzzleDto> =
        apiCall { api().editarPuzzle(collectionId, puzzleId, EditarPuzzleRequest(order, note?.ifBlank { null })) }

    /** Quita un puzzle de una colección. */
    suspend fun removePuzzle(collectionId: Long, puzzleId: Long): ApiResult<Unit> =
        apiCallNoBody { api().quitarPuzzle(collectionId, puzzleId) }

    /** Id del usuario con sesión. */
    private fun userId(): Long? = session.user?.id

    /** Colecciones importadas en el móvil convertidas al mismo formato que las del servidor. */
    private fun deviceCollections(): List<ColeccionDto> {
        val user = userId() ?: return emptyList()
        return device.all(user).map { it.toDto() }
    }

    /** Puzzles de una colección del móvil con ids negativos. */
    private fun devicePuzzles(id: Long): List<ColeccionPuzzleDto> = device.puzzles(id).mapIndexed { i, p ->
        val puzzleId = DeviceCollectionStore.puzzleId(id, i)
        ColeccionPuzzleDto(puzzleId, i + 1, puzzle = PuzzleDto(puzzleId, p.fen, p.solution, p.rating))
    }

    /** Convierte una colección del móvil al formato de la API. */
    private fun DeviceCollection.toDto(): ColeccionDto {
        val ids = (0 until size).map { DeviceCollectionStore.puzzleId(id, it) }
        return ColeccionDto(
            id = id,
            nombre = name,
            descripcion = description,
            publica = false,
            importada = true,
            autorId = userId(),
            numPuzzles = size,
            resueltos = statuses.solvedCount(ids),
            fenPortada = coverFen,
        )
    }

    /** Si falla la red y hay copia guardada, devuelve la copia en vez del error. */
    private inline fun <T> offlineOr(fail: ApiResult.Fail, fromCache: () -> Loaded<T>?): ApiResult<Loaded<T>> {
        if (fail.error == ApiError.Network) fromCache()?.let { return ApiResult.Ok(it) }
        return fail
    }

    private companion object {
        const val EXPLORE = "explorar.json"
        const val MINE = "mias.json"
        const val SAVED = "guardadas.json"

        /** Fichero de caché con los puzzles de una colección. */
        fun puzzlesFile(id: Long) = "coleccion_$id.json"
    }
}
