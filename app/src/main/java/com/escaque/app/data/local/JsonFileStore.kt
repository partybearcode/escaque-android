package com.escaque.app.data.local

import com.escaque.api.ApiClient
import kotlinx.serialization.KSerializer
import kotlinx.serialization.serializer
import java.io.File

class JsonFileStore(private val dir: File) {

    init {
        dir.mkdirs()
    }

    /** Lee un fichero JSON o devuelve el valor por defecto. */
    inline fun <reified T> read(name: String, default: T): T = read(name, serializer<T>()) ?: default

    /** Guarda un valor como fichero JSON. */
    inline fun <reified T> write(name: String, value: T) = write(name, serializer<T>(), value)

    /** Lee un fichero JSON con el serializador indicado. */
    fun <T> read(name: String, serializer: KSerializer<T>): T? = synchronized(this) {
        val file = File(dir, name)
        if (!file.exists()) return null
        runCatching { ApiClient.json.decodeFromString(serializer, file.readText()) }.getOrNull()
    }

    /** Escribe en un temporal y lo renombra para no dejar el fichero a medias. */
    fun <T> write(name: String, serializer: KSerializer<T>, value: T) = synchronized(this) {
        val tmp = File(dir, "$name.tmp")
        tmp.writeText(ApiClient.json.encodeToString(serializer, value))
        tmp.renameTo(File(dir, name))
    }

    /** Borra un fichero. */
    fun delete(name: String) = synchronized(this) { File(dir, name).delete() }

    /** Borra todos los ficheros. */
    fun clear() = synchronized(this) { dir.listFiles()?.forEach { it.delete() } }
}
