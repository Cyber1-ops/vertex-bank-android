package com.vertexbank.app.di

import android.content.Context
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.remote.ApiClient
import com.vertexbank.app.data.remote.VertexApi
import com.vertexbank.app.data.repository.AccountRepository
import com.vertexbank.app.data.repository.AuthRepository
import com.vertexbank.app.data.repository.BeneficiaryRepository
import com.vertexbank.app.data.repository.CardRepository
import com.vertexbank.app.data.repository.RemoteSync
import com.vertexbank.app.data.repository.TransactionRepository
import com.vertexbank.app.data.repository.UserRepository

/**
 * Manual dependency injection: one place that creates the database, the Retrofit service
 * and the repositories. ViewModels get their repositories from here (see AppViewModelFactory).
 */
object ServiceLocator {

    lateinit var appContext: Context
        private set
    lateinit var session: SessionManager
        private set

    @Volatile private var database: VertexDatabase? = null
    @Volatile private var api: VertexApi? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        session = SessionManager(appContext)
    }

    fun database(): VertexDatabase = database ?: synchronized(this) {
        database ?: VertexDatabase.build(
            appContext,
            if (session.serverMode) VertexDatabase.SERVER_DB else VertexDatabase.OFFLINE_DB
        ).also { database = it }
    }

    private fun api(): VertexApi = api ?: synchronized(this) {
        api ?: ApiClient.create(session).also { api = it }
    }

    /** Called when the user switches between offline and server mode or edits the server URL. */
    fun onDataSourceChanged() = synchronized(this) {
        database?.close()
        database = null
        api = null
    }

    private fun remote() = RemoteSync(database()) { api() }

    fun authRepository() = AuthRepository(database(), session, remote())
    fun userRepository() = UserRepository(database(), session, remote())
    fun accountRepository() = AccountRepository(database(), session, remote())
    fun transactionRepository() = TransactionRepository(database(), session, remote())
    fun beneficiaryRepository() = BeneficiaryRepository(database(), session, remote())
    fun cardRepository() = CardRepository(database(), session, remote())
}
