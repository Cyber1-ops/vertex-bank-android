package com.vertexbank.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.vertexbank.app.di.ServiceLocator

class VertexBankApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        // Apply the saved Light / Dark / System theme before any Activity is shown.
        AppCompatDelegate.setDefaultNightMode(ServiceLocator.session.themeMode)
    }
}
