package com.vertexbank.app.data.local.dao

import androidx.lifecycle.LiveData
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.data.local.entity.CardApplicationEntity
import com.vertexbank.app.data.local.entity.CardEntity
import com.vertexbank.app.data.local.entity.CardWithAccount
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.data.local.entity.UserEntity

/*
 * DAOs: every write is a suspend function (runs off the main thread inside a coroutine),
 * every observable read returns LiveData (Room runs the query on a background thread).
 */

@Dao
interface UserDao {
    @Insert
    suspend fun insert(user: UserEntity): Long

    @Upsert
    suspend fun upsert(user: UserEntity)

    @Update
    suspend fun update(user: UserEntity)

    @Delete
    suspend fun delete(user: UserEntity)

    @Query("SELECT * FROM user WHERE userId = :id")
    suspend fun getById(id: Long): UserEntity?

    @Query("SELECT * FROM user WHERE userId = :id")
    fun observe(id: Long): LiveData<UserEntity?>

    @Query("SELECT * FROM user WHERE lower(email) = lower(:email) LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("SELECT * FROM user WHERE lower(username) = lower(:username) LIMIT 1")
    suspend fun findByUsername(username: String): UserEntity?

    @Query("SELECT COUNT(*) FROM user")
    suspend fun count(): Int
}

@Dao
interface AccountDao {
    @Insert
    suspend fun insert(account: AccountEntity): Long

    @Upsert
    suspend fun upsertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("SELECT * FROM account WHERE userId = :userId AND status = 'ACTIVE' ORDER BY createdAt")
    fun observeActive(userId: Long): LiveData<List<AccountEntity>>

    @Query("SELECT * FROM account WHERE userId = :userId AND status = 'ACTIVE' ORDER BY createdAt")
    suspend fun getActive(userId: Long): List<AccountEntity>

    @Query("SELECT * FROM account WHERE accountId = :id")
    fun observe(id: Long): LiveData<AccountEntity?>

    @Query("SELECT * FROM account WHERE accountId = :id")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT * FROM account WHERE accountNumber = :number LIMIT 1")
    suspend fun findByNumber(number: String): AccountEntity?

    @Query("SELECT COUNT(*) FROM account WHERE accountNumber = :number")
    suspend fun countByNumber(number: String): Int

    /** Atomic debit: only succeeds when the balance is sufficient (same rule as the web app). */
    @Query("UPDATE account SET balance = round(balance - :amount, 2) WHERE accountId = :id AND balance >= :amount")
    suspend fun debit(id: Long, amount: Double): Int

    @Query("UPDATE account SET balance = round(balance + :amount, 2) WHERE accountId = :id")
    suspend fun credit(id: Long, amount: Double): Int

    @Query("DELETE FROM account WHERE userId = :userId AND accountId NOT IN (:keepIds)")
    suspend fun deleteForUserExcept(userId: Long, keepIds: List<Long>)
}

@Dao
interface TransactionDao {
    @Insert
    suspend fun insert(tx: TransactionEntity): Long

    @Upsert
    suspend fun upsertAll(list: List<TransactionEntity>)

    @Query(
        """SELECT t.* FROM `transaction` t
           WHERE t.fromAccountId IN (SELECT accountId FROM account WHERE userId = :userId)
              OR t.toAccountId IN (SELECT accountId FROM account WHERE userId = :userId)
           ORDER BY t.timestamp DESC LIMIT :limit"""
    )
    fun observeForUser(userId: Long, limit: Int): LiveData<List<TransactionEntity>>

    /** Ids of every transaction of the user already stored on the phone (to detect new ones). */
    @Query(
        """SELECT transactionId FROM `transaction`
           WHERE fromAccountId IN (SELECT accountId FROM account WHERE userId = :userId)
              OR toAccountId IN (SELECT accountId FROM account WHERE userId = :userId)"""
    )
    suspend fun idsForUser(userId: Long): List<Long>

    /** Server mode: drop cached transactions the server no longer returns (keeps the phone identical). */
    @Query(
        """DELETE FROM `transaction`
           WHERE (fromAccountId IN (SELECT accountId FROM account WHERE userId = :userId)
               OR toAccountId IN (SELECT accountId FROM account WHERE userId = :userId))
             AND transactionId NOT IN (:keepIds)"""
    )
    suspend fun deleteForUserExcept(userId: Long, keepIds: List<Long>)

    @Query(
        """SELECT * FROM `transaction`
           WHERE fromAccountId = :accountId OR toAccountId = :accountId
           ORDER BY timestamp DESC"""
    )
    fun observeForAccount(accountId: Long): LiveData<List<TransactionEntity>>
}

@Dao
interface BeneficiaryDao {
    @Insert
    suspend fun insert(b: BeneficiaryEntity): Long

    @Upsert
    suspend fun upsertAll(list: List<BeneficiaryEntity>)

    @Update
    suspend fun update(b: BeneficiaryEntity)

    @Delete
    suspend fun delete(b: BeneficiaryEntity)

    @Query("SELECT * FROM beneficiary WHERE userId = :userId ORDER BY beneficiaryName COLLATE NOCASE")
    fun observeForUser(userId: Long): LiveData<List<BeneficiaryEntity>>

    @Query("SELECT * FROM beneficiary WHERE userId = :userId ORDER BY beneficiaryName COLLATE NOCASE")
    suspend fun getForUser(userId: Long): List<BeneficiaryEntity>

    @Query("SELECT * FROM beneficiary WHERE beneficiaryId = :id")
    suspend fun getById(id: Long): BeneficiaryEntity?

    @Query("SELECT COUNT(*) FROM beneficiary WHERE userId = :userId AND accountNumber = :accountNumber AND beneficiaryId != :excludeId")
    suspend fun countDuplicates(userId: Long, accountNumber: String, excludeId: Long): Int

    @Query("DELETE FROM beneficiary WHERE userId = :userId AND beneficiaryId NOT IN (:keepIds)")
    suspend fun deleteForUserExcept(userId: Long, keepIds: List<Long>)
}

@Dao
interface CardDao {
    @Insert
    suspend fun insert(card: CardEntity): Long

    @Upsert
    suspend fun upsertAll(list: List<CardEntity>)

    @Query("UPDATE card SET status = :status WHERE cardId = :cardId")
    suspend fun setStatus(cardId: Long, status: String)

    @Transaction
    @Query(
        """SELECT * FROM card WHERE accountId IN (SELECT accountId FROM account WHERE userId = :userId)
           AND status != 'EXPIRED' ORDER BY issuedAt DESC"""
    )
    fun observeForUser(userId: Long): LiveData<List<CardWithAccount>>

    @Query("SELECT COUNT(*) FROM card WHERE cardNumber = :number")
    suspend fun countByNumber(number: String): Int

    @Query("DELETE FROM card WHERE accountId IN (SELECT accountId FROM account WHERE userId = :userId) AND cardId NOT IN (:keepIds)")
    suspend fun deleteForUserExcept(userId: Long, keepIds: List<Long>)

    @Insert
    suspend fun insertApplication(app: CardApplicationEntity): Long

    @Upsert
    suspend fun upsertApplications(list: List<CardApplicationEntity>)

    @Update
    suspend fun updateApplication(app: CardApplicationEntity)

    @Delete
    suspend fun deleteApplication(app: CardApplicationEntity)

    @Query("SELECT * FROM card_application WHERE applicationId = :id")
    suspend fun getApplication(id: Long): CardApplicationEntity?

    @Query("SELECT * FROM card_application WHERE userId = :userId AND status = 'PENDING' ORDER BY appliedAt DESC")
    fun observePendingApplications(userId: Long): LiveData<List<CardApplicationEntity>>

    @Query("SELECT COUNT(*) FROM card_application WHERE userId = :userId AND accountId = :accountId AND cardType = :type AND status = 'PENDING'")
    suspend fun countPending(userId: Long, accountId: Long, type: String): Int

    @Query("DELETE FROM card_application WHERE userId = :userId AND applicationId NOT IN (:keepIds)")
    suspend fun deleteApplicationsForUserExcept(userId: Long, keepIds: List<Long>)
}
