package com.vertexbank.app.ui.about

import android.os.Bundle
import com.vertexbank.app.ui.common.enableVertexEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.vertexbank.app.databinding.ActivityAboutBinding
import com.vertexbank.app.ui.common.applySystemBarInsets

/**
 * Activity 4 – "About" screen with the Problem–Solution summary required by the project.
 * Reached from the login screen and from the main area (navigation graph activity destination).
 */
class AboutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableVertexEdgeToEdge()
        super.onCreate(savedInstanceState)
        val binding = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.toolbar.applySystemBarInsets(top = true, bottom = false)
        binding.scroll.applySystemBarInsets(top = false, bottom = true)
        binding.toolbar.setNavigationOnClickListener { finish() }
    }
}
