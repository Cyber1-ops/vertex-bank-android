package com.vertexbank.app.data.repository

import androidx.lifecycle.LiveData
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.local.entity.UserEntity
import com.vertexbank.app.util.Outcome
import com.vertexbank.app.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Profile (contact details) and password management. */
class UserRepository(
    private val db: VertexDatabase,
    private val session: SessionManager,
    private val remote: RemoteSync
) {
    private val userDao = db.userDao()

    fun observeUser(userId: Long): LiveData<UserEntity?> = userDao.observe(userId)

    suspend fun refresh(userId: Long): Outcome<Unit> =
        if (session.serverMode) remote.pull(userId) else Outcome.Success(Unit)

    suspend fun updateContact(
        userId: Long, fullName: String, email: String, phone: String, address: String
    ): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) {
                it.profile("contact", fullName = fullName, email = email, phone = phone, address = address)
            }
        }
        return withContext(Dispatchers.IO) {
            val user = userDao.getById(userId) ?: return@withContext Outcome.Error("User not found")
            val other = userDao.findByEmail(email)
            if (other != null && other.userId != userId) {
                return@withContext Outcome.Error("This email is already used by another customer")
            }
            userDao.update(user.copy(fullName = fullName, email = email, phone = phone, address = address))
            Outcome.Success("Profile updated")
        }
    }

    suspend fun changePassword(userId: Long, current: String, new: String): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) {
                it.profile("password", currentPassword = current, newPassword = new, confirmPassword = new)
            }
        }
        return withContext(Dispatchers.IO) {
            val user = userDao.getById(userId) ?: return@withContext Outcome.Error("User not found")
            val ok = withContext(Dispatchers.Default) { PasswordHasher.verify(current, user.passwordHash) }
            if (!ok) return@withContext Outcome.Error("Current password is incorrect")
            val hash = withContext(Dispatchers.Default) { PasswordHasher.hash(new) }
            userDao.update(user.copy(passwordHash = hash))
            Outcome.Success("Password changed")
        }
    }
}
