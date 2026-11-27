package com.vertexbank.app.ui.splash

import android.content.Intent
import android.os.Bundle
import com.vertexbank.app.ui.common.enableVertexEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.vertexbank.app.data.local.DemoSeeder
import com.vertexbank.app.databinding.ActivitySplashBinding
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.ui.auth.AuthActivity
import com.vertexbank.app.ui.main.MainActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Activity 1 – branded launch screen. Prepares the offline database, then routes the user. */
class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableVertexEdgeToEdge()
        super.onCreate(savedInstanceState)
        val binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        lifecycleScope.launch {
            val session = ServiceLocator.session
            // Coroutine: database work (and password hashing) never runs on the main thread.
            if (!session.serverMode) DemoSeeder.seedIfEmpty(ServiceLocator.database())
            delay(600)
            val next = if (session.isLoggedIn) MainActivity::class.java else AuthActivity::class.java
            startActivity(Intent(this@SplashActivity, next))
            finish()
        }
    }
}
