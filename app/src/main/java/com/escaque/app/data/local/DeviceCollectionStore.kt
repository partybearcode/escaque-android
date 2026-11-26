package com.escaque.app.data.local

import kotlinx.serialization.Serializable

@Serializable
data class DevicePuzzle(val fen: String, val solution: String, val rating: Int)

@Serializable
data class DeviceCollection(
    val id: Long,
    val name: String,
    val description: String? = null,
    val source: String? = null,
    val size: Int,
    val coverFen: String? = null,
)

class DeviceCollectionStore(private val store: JsonFileStore) {

    /** Colecciones importadas en este móvil por un usuario. */
    fun all(userId: Long): List<DeviceCollection> = store.read(indexFile(userId), emptyList())

    /** Una colección importada por su id. */
    fun get(userId: Long, id: Long): DeviceCollection? = all(userId).firstOrNull { it.id == id }

    /** Puzzles de una colección importada. */
    fun puzzles(id: Long): List<DevicePuzzle> = store.read(puzzlesFile(id), emptyList())

    /** Guarda una colección nueva con sus puzzles y devuelve su id. */
    fun add(userId: Long, name: String, description: String?, source: String?, puzzles: List<DevicePuzzle>): DeviceCollection {
        val current = all(userId)
        val id = store.read(LAST_ID_FILE, FIRST_ID + 1) - 1
        store.write(LAST_ID_FILE, id)
        val collection = DeviceCollection(id, name, description, source, puzzles.size, puzzles.firstOrNull()?.fen)
        store.write(puzzlesFile(id), puzzles)
        store.write(indexFile(userId), current + collection)
        return collection
    }

    /** Borra una colección importada y sus puzzles. */
    fun delete(userId: Long, id: Long) {
        store.write(indexFile(userId), all(userId).filterNot { it.id == id })
        store.delete(puzzlesFile(id))
    }

    /** Fichero con la lista de colecciones de un usuario. */
    private fun indexFile(userId: Long) = "importadas_$userId.json"

    /** Fichero con los puzzles de una colección. */
    private fun puzzlesFile(id: Long) = "importada_${-id}.json"

    companion object {
        const val FIRST_ID = -1000L
        private const val LAST_ID_FILE = "importadas_ultimo_id.json"

        /** Indica si un id es de una colección guardada en el móvil. */
        fun isDeviceId(id: Long): Boolean = id <= FIRST_ID

        /** Id negativo y único de un puzzle de una colección importada. */
        fun puzzleId(collectionId: Long, index: Int): Long = collectionId * 10_000 - index
    }
}
