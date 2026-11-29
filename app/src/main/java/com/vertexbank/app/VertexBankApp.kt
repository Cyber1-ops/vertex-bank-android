package com.vertexbank.app

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.vertexbank.app.di.ServiceLocator
import com.vertexbank.app.notifications.TransferNotifier

class VertexBankApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
        // Apply the saved Light / Dark / System theme before any Activity is shown.
        AppCompatDelegate.setDefaultNightMode(ServiceLocator.session.themeMode)
        TransferNotifier.createChannel(this)
    }
}
