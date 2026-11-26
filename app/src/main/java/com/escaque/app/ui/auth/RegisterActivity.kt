package com.escaque.app.ui.auth

import android.os.Bundle
import android.widget.TextView
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.escaque.app.R
import com.escaque.app.databinding.ActivityRegisterBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.Labels
import com.escaque.app.ui.common.message
import com.escaque.app.ui.home.HomeActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputLayout

class RegisterActivity : BaseActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val vm: RegisterViewModel by viewModels { RegisterViewModel.Factory }

    /** Prepara el formulario con validación mientras se escribe. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        listOf(binding.inputUsername, binding.inputEmail, binding.inputPassword, binding.inputRepeat)
            .forEach { it.doAfterTextChanged { sendForm() } }
        binding.checkTerms.setOnCheckedChangeListener { _, _ -> sendForm() }
        binding.btnRegister.setOnClickListener { vm.submit() }

        vm.state.collectWhileStarted(::render)
        vm.created.collectWhileStarted(::showCreated)
    }

    /** Manda al ViewModel lo que hay escrito en el formulario. */
    private fun sendForm() = vm.update(
        RegisterForm(
            username = binding.inputUsername.text.toString(),
            email = binding.inputEmail.text.toString(),
            password = binding.inputPassword.text.toString(),
            repeat = binding.inputRepeat.text.toString(),
            terms = binding.checkTerms.isChecked,
        ),
    )

    /** Pinta cada campo con su error o su mensaje de correcto. */
    private fun render(s: RegisterState) {
        val e = s.errors
        val f = s.form
        val usernameError = when {
            e.usernameTaken -> getString(R.string.error_username_taken)
            e.username -> getString(R.string.error_username_format)
            else -> null
        }
        field(binding.layoutUsername, f.username.isNotEmpty() || s.showErrors, usernameError, getString(R.string.field_username_help))
        field(binding.layoutEmail, f.email.isNotEmpty() || s.showErrors, e.emailTaken ?: e.email?.let { Labels.emailError(this, it) }, getString(R.string.valid_email_ok))
        field(binding.layoutPassword, f.password.isNotEmpty() || s.showErrors, e.password?.let { Labels.passwordError(this, it) }, getString(R.string.valid_password_strong))
        field(binding.layoutRepeat, f.repeat.isNotEmpty() || s.showErrors, if (e.repeat) getString(R.string.error_repeat) else null, getString(R.string.valid_repeat_ok))
        binding.termsError.isVisible = s.showErrors && e.terms

        binding.alert.isVisible = s.showErrors && e.count > 0 || s.serverError != null
        binding.alertTitle.text = getString(R.string.register_errors_title, maxOf(e.count, 1))
        binding.alertText.text = s.serverError?.message(this) ?: getString(R.string.register_errors_detail)

        binding.btnRegister.isEnabled = !s.loading
        binding.btnRegister.alpha = if (s.canSubmit) 1f else 0.7f
        binding.progress.isVisible = s.loading
    }

    /** Pone el campo en rojo con su error o en verde con el texto de correcto. */
    private fun field(layout: TextInputLayout, touched: Boolean, error: String?, okText: String) {
        if (touched && error != null) {
            layout.error = error
            return
        }
        layout.error = null
        if (touched) {
            layout.helperText = okText
            layout.setHelperTextColor(ContextCompat.getColorStateList(this, R.color.success))
        }
    }

    /** Avisa de que la cuenta se ha creado y lleva al Inicio. */
    private fun showCreated(name: String) {
        val view = layoutInflater.inflate(R.layout.dialog_account_created, null)
        view.findViewById<TextView>(R.id.createdText).text = getString(R.string.register_done_text, name)
        MaterialAlertDialogBuilder(this)
            .setView(view)
            .setCancelable(false)
            .setPositiveButton(R.string.register_done_button) { _, _ -> startActivity(clearTask(this, HomeActivity::class.java)) }
            .show()
    }
}
