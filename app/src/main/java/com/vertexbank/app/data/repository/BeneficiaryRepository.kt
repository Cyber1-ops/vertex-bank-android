package com.vertexbank.app.data.repository

import androidx.lifecycle.LiveData
import com.vertexbank.app.data.SessionManager
import com.vertexbank.app.data.local.VertexDatabase
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.util.Outcome
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Saved recipients: full CRUD. */
class BeneficiaryRepository(
    private val db: VertexDatabase,
    private val session: SessionManager,
    private val remote: RemoteSync
) {
    private val dao = db.beneficiaryDao()

    fun observeBeneficiaries(userId: Long): LiveData<List<BeneficiaryEntity>> = dao.observeForUser(userId)

    suspend fun getBeneficiary(id: Long): BeneficiaryEntity? = withContext(Dispatchers.IO) { dao.getById(id) }

    /** Creates (id == 0) or updates a beneficiary. */
    suspend fun save(userId: Long, id: Long, name: String, accountNumber: String, bankName: String): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) {
                if (id == 0L) it.beneficiaries("add", null, name, accountNumber, bankName)
                else it.beneficiaries("update", id, name, accountNumber, bankName)
            }
        }
        return withContext(Dispatchers.IO) {
            val own = db.accountDao().findByNumber(accountNumber)
            when {
                own != null && own.userId == userId ->
                    Outcome.Error("This is one of your own accounts. Use 'Own account' transfer instead.")
                dao.countDuplicates(userId, accountNumber, id) > 0 ->
                    Outcome.Error("A beneficiary with this account number already exists")
                id == 0L -> {
                    dao.insert(
                        BeneficiaryEntity(userId = userId, beneficiaryName = name, accountNumber = accountNumber, bankName = bankName)
                    )
                    Outcome.Success("Beneficiary added")
                }
                else -> {
                    val existing = dao.getById(id)
                    if (existing == null || existing.userId != userId) {
                        Outcome.Error("Beneficiary not found")
                    } else {
                        dao.update(existing.copy(beneficiaryName = name, accountNumber = accountNumber, bankName = bankName))
                        Outcome.Success("Beneficiary updated")
                    }
                }
            }
        }
    }

    suspend fun delete(userId: Long, beneficiary: BeneficiaryEntity): Outcome<String> {
        if (session.serverMode) {
            return remote.action(userId) { it.beneficiaries("delete", beneficiary.beneficiaryId) }
        }
        return withContext(Dispatchers.IO) {
            dao.delete(beneficiary)
            Outcome.Success("${beneficiary.beneficiaryName} removed")
        }
    }

    /** Used by the "Undo" action after deleting (offline mode). */
    suspend fun restore(userId: Long, beneficiary: BeneficiaryEntity): Outcome<String> =
        save(userId, 0, beneficiary.beneficiaryName, beneficiary.accountNumber, beneficiary.bankName)
}
