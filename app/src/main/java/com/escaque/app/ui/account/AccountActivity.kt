package com.escaque.app.ui.account

import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.escaque.api.dto.Nivel
import com.escaque.app.R
import com.escaque.app.databinding.ActivityAccountBinding
import com.escaque.app.ui.auth.WelcomeActivity
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.Labels
import com.escaque.app.ui.common.message
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class AccountActivity : BaseActivity() {

    private lateinit var binding: ActivityAccountBinding
    private val vm: AccountViewModel by viewModels { AccountViewModel.Factory }

    /** Rellena los campos con la cuenta y escucha al ViewModel. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAccountBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        val form = vm.state.value.form
        binding.inputUsername.setText(form.username)
        binding.inputEmail.setText(form.email)
        binding.levelGroup.check(buttonFor(form.level))

        listOf(binding.inputUsername, binding.inputEmail).forEach { it.doAfterTextChanged { sendForm() } }
        binding.levelGroup.addOnButtonCheckedListener { _, _, checked -> if (checked) sendForm() }
        listOf(binding.inputCurrent, binding.inputNew, binding.inputRepeat).forEach { it.doAfterTextChanged { sendPassword() } }

        binding.btnSaveData.setOnClickListener { vm.save() }
        binding.btnChangePassword.setOnClickListener { vm.changePassword() }
        binding.btnDelete.setOnClickListener { confirmDelete() }

        vm.state.collectWhileStarted { render(it) }
        vm.events.collectWhileStarted { onEvent(it) }
    }

    /** Envía al ViewModel el nombre, el correo y el nivel. */
    private fun sendForm() = vm.updateForm(
        AccountForm(binding.inputUsername.text.toString(), binding.inputEmail.text.toString(), levelFor(binding.levelGroup.checkedButtonId)),
    )

    /** Envía al ViewModel los campos de contraseña. */
    private fun sendPassword() = vm.updatePassword(
        PasswordForm(binding.inputCurrent.text.toString(), binding.inputNew.text.toString(), binding.inputRepeat.text.toString()),
    )

    /** Pinta los errores de cada campo y el estado de carga. */
    private fun render(s: AccountState) {
        val e = s.errors
        binding.layoutUsername.error = when {
            e.usernameTaken -> getString(R.string.error_username_taken)
            e.username -> getString(R.string.error_username_format)
            else -> null
        }
        binding.layoutEmail.error = e.emailTaken ?: e.email?.let { Labels.emailError(this, it) }

        val p = s.passwordErrors
        val show = s.showPasswordErrors
        binding.layoutCurrent.error = when {
            p.wrongCurrent -> getString(R.string.error_password_current)
            show && p.current -> getString(R.string.field_required)
            else -> null
        }
        binding.layoutNew.error = if (show) p.new?.let { Labels.passwordError(this, it) } else null
        binding.layoutRepeat.error = if (show && p.repeat) getString(R.string.error_repeat) else null
        if (!show && s.password == PasswordForm()) clearPasswordFields()

        binding.dataError.isVisible = s.error != null
        binding.dataError.text = s.error?.message(this)
        binding.progress.isVisible = s.working
        binding.btnSaveData.isEnabled = !s.working
        binding.btnChangePassword.isEnabled = !s.working
        binding.btnDelete.isEnabled = !s.working
    }

    /** Reacciona a los avisos de una sola vez del ViewModel. */
    private fun onEvent(e: AccountEvent) {
        when (e) {
            AccountEvent.Saved -> snack(binding.root, getString(R.string.account_saved))
            AccountEvent.PasswordChanged -> snack(binding.root, getString(R.string.account_password_changed))
            AccountEvent.Deleted -> {
                Toast.makeText(this, R.string.account_deleted, Toast.LENGTH_LONG).show()
                startActivity(clearTask(this, WelcomeActivity::class.java))
            }
        }
    }

    /** Vacía los campos de contraseña después de cambiarla. */
    private fun clearPasswordFields() {
        listOf(binding.inputCurrent, binding.inputNew, binding.inputRepeat).forEach { if (!it.text.isNullOrEmpty()) it.text?.clear() }
    }

    /** Pide confirmación antes de borrar la cuenta. */
    private fun confirmDelete() {
        MaterialAlertDialogBuilder(this)
            .setIcon(R.drawable.ic_warning)
            .setTitle(R.string.account_delete_confirm_title)
            .setMessage(getString(R.string.account_delete_confirm_text, vm.username))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ -> vm.delete() }
            .show()
    }

    /** Devuelve el botón que corresponde a un nivel. */
    private fun buttonFor(level: Nivel): Int = when (level) {
        Nivel.FACIL -> R.id.btnLevelEasy
        Nivel.MEDIA -> R.id.btnLevelMedium
        Nivel.DIFICIL -> R.id.btnLevelHard
    }

    /** Devuelve el nivel que corresponde a un botón. */
    private fun levelFor(buttonId: Int): Nivel = when (buttonId) {
        R.id.btnLevelEasy -> Nivel.FACIL
        R.id.btnLevelHard -> Nivel.DIFICIL
        else -> Nivel.MEDIA
    }
}
