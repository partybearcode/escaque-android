package com.escaque.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.view.isVisible
import com.escaque.api.ApiError
import com.escaque.app.R
import com.escaque.app.databinding.ActivityLoginBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.common.Labels
import com.escaque.app.ui.common.message
import com.escaque.app.ui.home.HomeActivity

class LoginActivity : BaseActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val vm: LoginViewModel by viewModels { LoginViewModel.Factory }

    /** Prepara el formulario y observa el estado del ViewModel. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }

        binding.btnLogin.setOnClickListener { submit() }
        binding.inputPassword.setOnEditorActionListener { _, action, _ ->
            (action == EditorInfo.IME_ACTION_DONE).also { if (it) submit() }
        }
        binding.linkRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
            finish()
        }

        vm.state.collectWhileStarted(::render)
        vm.loggedIn.collectWhileStarted { startActivity(clearTask(this, HomeActivity::class.java)) }
    }

    /** Envía los datos escritos al ViewModel. */
    private fun submit() {
        vm.login(
            binding.inputEmail.text.toString(),
            binding.inputPassword.text.toString(),
            binding.checkRemember.isChecked,
        )
    }

    /** Pinta el estado: carga, errores de los campos y aviso del servidor. */
    private fun render(s: LoginState) {
        binding.btnLogin.isEnabled = !s.loading
        binding.progress.isVisible = s.loading
        binding.layoutEmail.error = s.emailError?.let { Labels.emailError(this, it) }
        binding.layoutPassword.error = when {
            s.passwordEmpty -> getString(R.string.error_password_short)
            s.error == ApiError.Unauthorized -> getString(R.string.login_error_password)
            else -> null
        }
        binding.alert.isVisible = s.error != null
        binding.alertText.text = when (val e = s.error) {
            null -> ""
            ApiError.Unauthorized -> getString(R.string.login_error_credentials)
            else -> e.message(this)
        }
    }
}
