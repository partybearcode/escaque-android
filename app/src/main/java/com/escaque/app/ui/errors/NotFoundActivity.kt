package com.escaque.app.ui.errors

import android.content.Intent
import android.os.Bundle
import com.escaque.app.databinding.ActivityNotFoundBinding
import com.escaque.app.ui.base.BaseActivity
import com.escaque.app.ui.explore.ExploreActivity
import com.escaque.app.ui.home.HomeActivity

class NotFoundActivity : BaseActivity() {

    /** Muestra el aviso y los botones para volver a Inicio o Explorar. */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityNotFoundBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.setNavigationOnClickListener { finish() }
        binding.btnHome.setOnClickListener {
            startActivity(clearTask(this, HomeActivity::class.java))
        }
        binding.btnExplore.setOnClickListener {
            startActivity(Intent(this, ExploreActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
            finish()
        }
    }
}
