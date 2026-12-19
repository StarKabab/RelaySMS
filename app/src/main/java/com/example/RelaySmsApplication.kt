package com.example

import android.app.Application
import com.example.data.local.RelayDatabase
import com.example.data.preferences.SmtpCredentialStore
import com.example.data.repository.RelayRepository
import com.example.util.NotificationHelper

class RelaySmsApplication : Application() {

    lateinit var repository: RelayRepository
        private set

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.ensureChannel(this)
        val database = RelayDatabase.getInstance(this)
        val smtpStore = SmtpCredentialStore(this)
        repository = RelayRepository(
            context = this,
            ruleDao = database.ruleDao(),
            templateDao = database.templateDao(),
            recipientDao = database.recipientDao(),
            logDao = database.logDao(),
            smtpStore = smtpStore,
        )
    }
}
