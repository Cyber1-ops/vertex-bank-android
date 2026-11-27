package com.vertexbank.app.ui.auth

import android.os.Bundle
import com.vertexbank.app.ui.common.enableVertexEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.vertexbank.app.databinding.ActivityAuthBinding

/**
 * Activity 2 – hosts the authentication navigation graph (LoginFragment <-> SignupFragment).
 */
class AuthActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableVertexEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(ActivityAuthBinding.inflate(layoutInflater).root)
    }
}
