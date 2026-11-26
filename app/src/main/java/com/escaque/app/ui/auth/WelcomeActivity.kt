package com.escaque.app.ui.auth

import android.content.Intent
import android.os.Bundle
import androidx.activity.viewModels
import com.escaque.app.databinding.ActivityWelcomeBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.home.HomeActivity

class WelcomeActivity : BaseActivity() {

    private val vm: WelcomeViewModel by viewModels { WelcomeViewModel.Factory }

    /** Muestra las tres opciones: crear cuenta, iniciar sesión o entrar como invitado. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityWelcomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnCreate.setOnClickListener { startActivity(Intent(this, RegisterActivity::class.java)) }
        binding.btnLogin.setOnClickListener { startActivity(Intent(this, LoginActivity::class.java)) }
        binding.btnGuest.setOnClickListener { vm.continueAsGuest() }

        vm.guestReady.collectWhileStarted { startActivity(clearTask(this, HomeActivity::class.java)) }
    }
}
