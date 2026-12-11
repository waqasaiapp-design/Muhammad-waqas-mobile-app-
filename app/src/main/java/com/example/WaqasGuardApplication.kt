package com.example

import android.app.Application
import com.example.data.local.SecurityEventRepository
import com.example.data.local.WaqasGuardDatabase
import com.example.data.preferences.GuardPreferencesRepository
import com.example.security.KeystoreCryptoManager
import com.example.service.NotificationChannels
import com.example.worker.SecurityHealthWorker

class WaqasGuardApplication : Application() {

    val keystoreCryptoManager: KeystoreCryptoManager by lazy {
        KeystoreCryptoManager()
    }

    val database: WaqasGuardDatabase by lazy {
        WaqasGuardDatabase.getInstance(this)
    }

    val eventRepository: SecurityEventRepository by lazy {
        SecurityEventRepository(database.securityEventDao())
    }

    val preferencesRepository: GuardPreferencesRepository by lazy {
        GuardPreferencesRepository(this, keystoreCryptoManager)
    }

    override fun onCreate() {
        super.onCreate()
        runCatching { NotificationChannels.createAll(this) }
        runCatching { SecurityHealthWorker.schedule(this) }
    }
}
