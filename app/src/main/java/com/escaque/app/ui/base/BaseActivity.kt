package com.escaque.app.ui.base

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.PreferenceManager
import com.escaque.app.R
import com.escaque.app.data.Settings
import com.escaque.app.ui.collections.MyCollectionsActivity
import com.escaque.app.ui.explore.ExploreActivity
import com.escaque.app.ui.home.HomeActivity
import com.escaque.app.ui.profile.ProfileActivity
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

abstract class BaseActivity : AppCompatActivity() {

    /** Aplica el ajuste de texto grande antes de crear la pantalla. */
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(withTextScale(newBase))
    }

    /** Recoge un Flow del ViewModel solo mientras la pantalla está visible. */
    protected fun <T> Flow<T>.collectWhileStarted(action: suspend (T) -> Unit) {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { collect { action(it) } }
        }
    }

    /** Prepara la barra inferior marcando la pantalla actual. */
    protected fun setupBottomNav(nav: BottomNavigationView, selected: Int) {
        nav.selectedItemId = selected
        nav.setOnItemSelectedListener { item ->
            if (item.itemId != selected) openTopLevel(this, item.itemId)
            item.itemId == selected
        }
    }

    /** Muestra un aviso abajo, con una acción opcional. */
    protected fun snack(view: View, text: CharSequence, action: CharSequence? = null, onAction: (() -> Unit)? = null) {
        val bar = Snackbar.make(view, text, Snackbar.LENGTH_LONG)
        if (action != null && onAction != null) bar.setAction(action) { onAction() }
        bar.show()
    }

    companion object {
        private const val LARGE_TEXT_SCALE = 1.3f

        /** Devuelve un contexto con la letra un 30 % más grande si está activado en Ajustes. */
        fun withTextScale(base: Context): Context {
            val large = PreferenceManager.getDefaultSharedPreferences(base).getBoolean(Settings.KEY_LARGE_TEXT, false)
            if (!large) return base
            val config = Configuration(base.resources.configuration)
            config.fontScale = base.resources.configuration.fontScale * LARGE_TEXT_SCALE
            return base.createConfigurationContext(config)
        }

        /** Abre una de las cuatro pantallas principales sin apilar copias. */
        fun openTopLevel(from: Context, itemId: Int) {
            val target = when (itemId) {
                R.id.nav_home -> HomeActivity::class.java
                R.id.nav_explore -> ExploreActivity::class.java
                R.id.nav_collections -> MyCollectionsActivity::class.java
                R.id.nav_profile -> ProfileActivity::class.java
                else -> return
            }
            from.startActivity(Intent(from, target).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            (from as? AppCompatActivity)?.overridePendingTransition(0, 0)
        }

        /** Intent que abre una pantalla borrando las anteriores. */
        fun clearTask(context: Context, target: Class<*>): Intent =
            Intent(context, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
