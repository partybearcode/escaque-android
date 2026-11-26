package com.escaque.app

import android.content.Context
import com.escaque.api.ApiClient
import com.escaque.api.EscaqueApi
import com.escaque.app.data.AccountRepository
import com.escaque.app.data.AuthRepository
import com.escaque.app.data.CollectionRepository
import com.escaque.app.data.PgnRepository
import com.escaque.app.data.PuzzleRepository
import com.escaque.app.data.Settings
import com.escaque.app.data.local.DeviceCollectionStore
import com.escaque.app.data.local.JsonFileStore
import com.escaque.app.data.local.LocalPuzzleSource
import com.escaque.app.data.local.PuzzleStatusStore
import com.escaque.app.data.session.SessionStore
import com.escaque.app.media.SoundManager
import java.io.File

class AppContainer(context: Context) {

    val settings = Settings(context)
    val session = SessionStore(context)
    val sounds = SoundManager(context, settings)

    private val cache = JsonFileStore(File(context.filesDir, "cache"))
    private val localData = JsonFileStore(File(context.filesDir, "local"))
    private val statuses = PuzzleStatusStore(localData)
    private val deviceCollections = DeviceCollectionStore(localData)

    private var apiUrl: String? = null
    private var apiInstance: EscaqueApi? = null

    /** Cliente de la API; se vuelve a crear si cambia la dirección del servidor en Ajustes. */
    @Synchronized
    private fun api(): EscaqueApi {
        val url = settings.apiUrl
        val current = apiInstance
        if (current != null && url == apiUrl) return current
        apiUrl = url
        return ApiClient.create(url, { session.token }, { session.expire() }, log = BuildConfig.DEBUG).also { apiInstance = it }
    }

    val localPuzzles = LocalPuzzleSource(context.assets, localData)
    val auth = AuthRepository(::api, session, cache)
    val account = AccountRepository(::api, session, cache)
    val collections = CollectionRepository(::api, session, cache, deviceCollections, statuses)
    val puzzles = PuzzleRepository(::api, session, localData, statuses)
    val pgn = PgnRepository(::api, session, collections, context.contentResolver, File(context.cacheDir, "exportados"))
}
