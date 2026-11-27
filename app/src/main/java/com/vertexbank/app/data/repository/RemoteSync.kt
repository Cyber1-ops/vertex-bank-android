package com.vertexbank.app.data.repository

import androidx.room.withTransaction
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.remote.BasicResponse
import com.vertexbank.app.data.remote.VertexApi
import com.vertexbank.app.data.remote.safeApiCall
import com.vertexbank.app.util.Outcome

/**
 * Helper used by every repository in SERVER mode:
 *  1. send the request to the web backend,
 *  2. on success download a fresh snapshot (/api/sync) and store it in Room.
 * The UI only ever observes Room, so it refreshes automatically (single source of truth).
 */
class RemoteSync(
    private val db: VertexDatabase,
    private val apiProvider: () -> VertexApi
) {

    suspend fun <T> call(block: suspend (VertexApi) -> T): Outcome<T> =
        safeApiCall { block(apiProvider()) }

    /** Performs a write request and refreshes the cache. Returns the server's message. */
    suspend fun action(userId: Long, block: suspend (VertexApi) -> BasicResponse): Outcome<String> =
        when (val result = call(block)) {
            is Outcome.Error -> result
            is Outcome.Success -> {
                if (!result.data.ok) {
                    Outcome.Error(result.data.message ?: "Request was rejected by the server.")
                } else {
                    pull(userId) // refresh local cache; a failed refresh is not fatal
                    Outcome.Success(result.data.message ?: "Done")
                }
            }
        }

    /** Downloads everything the user owns and replaces the user's rows in Room in one transaction. */
    suspend fun pull(userId: Long): Outcome<Unit> {
        val result = call { it.sync() }
        if (result is Outcome.Error) return result
        val data = (result as Outcome.Success).data
        if (!data.ok || data.user == null) return Outcome.Error(data.message ?: "Sync failed")

        db.withTransaction {
            db.userDao().upsert(data.user.toEntity())

            val accounts = data.accounts.map { it.toEntity() }
            db.accountDao().upsertAll(accounts)
            db.accountDao().deleteForUserExcept(userId, accounts.map { it.accountId })

            val cards = data.cards.map { it.toEntity() }
            db.cardDao().upsertAll(cards)
            db.cardDao().deleteForUserExcept(userId, cards.map { it.cardId })

            val apps = data.applications.map { it.toEntity() }
            db.cardDao().upsertApplications(apps)
            db.cardDao().deleteApplicationsForUserExcept(userId, apps.map { it.applicationId })

            val beneficiaries = data.beneficiaries.map { it.toEntity() }
            db.beneficiaryDao().upsertAll(beneficiaries)
            db.beneficiaryDao().deleteForUserExcept(userId, beneficiaries.map { it.beneficiaryId })

            db.transactionDao().upsertAll(data.transactions.map { it.toEntity() })
        }
        return Outcome.Success(Unit)
    }
}
