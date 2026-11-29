package com.vertexbank.app.data.repository

import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.DemoSeeder
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.local.entity.UserEntity
import com.vertexbank.app.util.Outcome
import com.vertexbank.app.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Login, sign-up and logout for both data sources (offline Room / Vertex web backend). */
class AuthRepository(
    private val db: VertexDatabase,
    private val session: SessionManager,
    private val remote: RemoteSync
) {
    private val userDao = db.userDao()

    suspend fun login(email: String, password: String): Outcome<Long> {
        val cleanEmail = email.trim()
        return if (session.serverMode) loginRemote(cleanEmail, password) else loginLocal(cleanEmail, password)
    }

    private suspend fun loginLocal(email: String, password: String): Outcome<Long> =
        withContext(Dispatchers.IO) {
            DemoSeeder.seedIfEmpty(db)
            val user = userDao.findByEmail(email)
            val passwordOk = user != null &&
                withContext(Dispatchers.Default) { PasswordHasher.verify(password, user.passwordHash) }
            when {
                user == null || !passwordOk -> Outcome.Error("Wrong Email or Password")
                user.status != "ACTIVE" -> Outcome.Error("Account is ${user.status.lowercase()}")
                user.role == "ADMIN" -> Outcome.Error("Admin accounts must use the web portal")
                else -> {
                    session.userId = user.userId
                    Outcome.Success(user.userId)
                }
            }
        }

    private suspend fun loginRemote(email: String, password: String): Outcome<Long> {
        session.cookies = emptySet()
        val result = remote.call { it.login(email, password) }
        if (result is Outcome.Error) return result
        val body = (result as Outcome.Success).data
        val user = body.user
        if (!body.ok || user == null) return Outcome.Error(body.message ?: "Wrong Email or Password")
        if (user.role == "ADMIN") return Outcome.Error("Admin accounts must use the web portal")

        withContext(Dispatchers.IO) { userDao.upsert(user.toEntity()) }
        remote.pull(user.userId, notify = false)
        session.userId = user.userId
        return Outcome.Success(user.userId)
    }

    suspend fun signup(
        username: String, email: String, fullName: String, password: String, phone: String
    ): Outcome<String> {
        if (session.serverMode) {
            val result = remote.call { it.signup(username.trim(), email.trim(), fullName.trim(), password, phone.trim()) }
            if (result is Outcome.Error) return result
            val body = (result as Outcome.Success).data
            return if (body.ok) Outcome.Success(body.message ?: "Account created! You can log in now.")
            else Outcome.Error(body.message ?: "Account creation failed. Please try again.")
        }

        return withContext(Dispatchers.IO) {
            when {
                userDao.findByEmail(email.trim()) != null -> Outcome.Error("This email is already registered")
                userDao.findByUsername(username.trim()) != null -> Outcome.Error("This username is taken")
                else -> {
                    val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(password) }
                    userDao.insert(
                        UserEntity(
                            username = username.trim(),
                            email = email.trim(),
                            fullName = fullName.trim(),
                            phone = phone.trim(),
                            passwordHash = hash
                        )
                    )
                    Outcome.Success("Account created! You can log in now.")
                }
            }
        }
    }

    suspend fun logout() {
        if (session.serverMode) remote.call { it.logout() } // best effort
        session.logout()
    }
}
