package com.escaque.app.ui.settings

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.preference.EditTextPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragmentCompat
import com.escaque.app.EscaqueApp
import com.escaque.app.R
import com.escaque.app.data.Settings
import com.escaque.app.databinding.ActivitySettingsBinding
import com.escaque.app.ui.account.AccountActivity
import com.escaque.app.ui.auth.LoginActivity
import com.escaque.app.ui.auth.WelcomeActivity
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.message
import com.escaque.app.ui.help.HelpActivity
import com.escaque.app.ui.licenses.LicensesActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class SettingsActivity : BaseActivity() {

    private val vm: SettingsViewModel by viewModels { SettingsViewModel.Factory }

    /** Muestra la lista de ajustes y vuelve a la bienvenida al cerrar sesión. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.settingsContainer, SettingsFragment())
                .commit()
        }
        vm.loggedOut.collectWhileStarted { startActivity(clearTask(this, WelcomeActivity::class.java)) }
    }

    class SettingsFragment : PreferenceFragmentCompat() {

        private val vm: SettingsViewModel by activityViewModels { SettingsViewModel.Factory }

        /** Carga las preferencias y asigna las acciones de cada una. */
        override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
            setPreferencesFromResource(R.xml.preferences, rootKey)
            findPreference<Preference>(Settings.KEY_DARK_MODE)?.setOnPreferenceChangeListener { _, value ->
                EscaqueApp.applyDarkMode(value as Boolean)
                true
            }
            findPreference<Preference>(Settings.KEY_LARGE_TEXT)?.setOnPreferenceChangeListener { _, _ ->
                view?.post { activity?.recreate() }
                true
            }
            findPreference<EditTextPreference>(Settings.KEY_API_URL)?.setOnPreferenceChangeListener { _, _ ->
                view?.post { vm.refresh() }
                true
            }
            click("test_connection") { vm.testConnection() }
            click("help") { startActivity(Intent(requireContext(), HelpActivity::class.java)) }
            click("licenses") { startActivity(Intent(requireContext(), LicensesActivity::class.java)) }

            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) { vm.state.collect { render(it) } }
            }
        }

        /** Actualiza la cuenta al volver a la pantalla. */
        override fun onResume() {
            super.onResume()
            vm.refresh()
        }

        /** Pinta la cuenta, la dirección del servidor y la prueba de conexión. */
        private fun render(s: SettingsState) {
            findPreference<EditTextPreference>(Settings.KEY_API_URL)?.apply {
                summary = s.apiUrl
                setOnBindEditTextListener { it.hint = s.apiUrl }
            }
            findPreference<Preference>("test_connection")?.summary = when (val c = s.connection) {
                ConnectionStatus.Idle -> getString(R.string.pref_test_connection_summary)
                is ConnectionStatus.Testing -> getString(R.string.connection_testing, c.url)
                is ConnectionStatus.Ok -> getString(R.string.connection_ok, c.url, c.themes)
                is ConnectionStatus.Failed -> getString(R.string.connection_fail, c.url, c.error.message(requireContext()))
            }
            val account = findPreference<Preference>("account") ?: return
            val action = findPreference<Preference>("account_action") ?: return
            val user = s.user
            if (user != null) {
                account.title = getString(R.string.pref_account_user, user.nombreUsuario)
                account.summary = user.email
                account.setOnPreferenceClickListener { startActivity(Intent(requireContext(), AccountActivity::class.java)); true }
                action.setTitle(R.string.pref_logout)
                action.setOnPreferenceClickListener { confirmLogout(); true }
            } else {
                account.setTitle(R.string.pref_account_guest)
                account.summary = null
                account.onPreferenceClickListener = null
                action.setTitle(R.string.pref_login)
                action.setOnPreferenceClickListener { startActivity(Intent(requireContext(), LoginActivity::class.java)); true }
            }
        }

        /** Asigna una acción al tocar una preferencia. */
        private fun click(key: String, action: () -> Unit) {
            findPreference<Preference>(key)?.setOnPreferenceClickListener {
                action()
                true
            }
        }

        /** Pide confirmación antes de cerrar sesión. */
        private fun confirmLogout() {
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.profile_logout_confirm)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.pref_logout) { _, _ -> vm.logout() }
                .show()
        }
    }
}
