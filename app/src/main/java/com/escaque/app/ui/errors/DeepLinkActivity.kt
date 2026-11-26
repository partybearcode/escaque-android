package com.escaque.app.ui.errors

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.escaque.app.ui.collections.CollectionDetailActivity

class DeepLinkActivity : AppCompatActivity() {

    /** Abre la colección del enlace o la pantalla de no encontrado. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri = intent.data
        val id = if (uri?.host == "coleccion") uri.lastPathSegment?.toLongOrNull() else null
        startActivity(
            if (id != null && id > 0) CollectionDetailActivity.intent(this, id)
            else Intent(this, NotFoundActivity::class.java),
        )
        finish()
    }
}
