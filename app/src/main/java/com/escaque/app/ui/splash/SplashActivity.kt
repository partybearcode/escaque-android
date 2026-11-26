package com.escaque.app.ui.splash

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Animatable
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import com.escaque.app.databinding.ActivitySplashBinding
import com.escaque.app.ui.auth.WelcomeActivity
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.home.HomeActivity

@SuppressLint("CustomSplashScreen")
class SplashActivity : BaseActivity() {

    private val vm: SplashViewModel by viewModels { SplashViewModel.Factory }

    private val requestLocalNetwork = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.onPermissionHandled()
    }

    /** Anima el logotipo, pide el permiso de red local y espera a saber a qué pantalla ir. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        (binding.logo.drawable as? Animatable)?.start()
        binding.title.animate().alpha(1f).setStartDelay(500).setDuration(400).start()
        binding.tagline.animate().alpha(1f).setStartDelay(700).setDuration(400).start()

        if (savedInstanceState == null) askLocalNetwork()
        vm.destination.collectWhileStarted { it?.let(::open) }
    }

    /** Pide el permiso que Android 17 exige para llegar al servidor en la red local. */
    private fun askLocalNetwork() {
        val needed = Build.VERSION.SDK_INT >= 37 &&
            ContextCompat.checkSelfPermission(this, LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
        if (needed) requestLocalNetwork.launch(LOCAL_NETWORK) else vm.onPermissionHandled()
    }

    /** Abre la pantalla elegida y cierra esta. */
    private fun open(destination: SplashDestination) {
        val target = if (destination == SplashDestination.HOME) HomeActivity::class.java else WelcomeActivity::class.java
        startActivity(Intent(this, target))
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    private companion object {
        const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
    }
}
