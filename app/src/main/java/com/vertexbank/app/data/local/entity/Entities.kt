package com.vertexbank.app.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/*
 * Room entities. They mirror the MySQL tables of the Vertex Bank web app
 * (user, account, transaction, beneficiary, card, card_application) so the same
 * data can be cached from the web backend or created fully offline.
 *
 * Relations:
 *   User 1 -- * Account          (account.userId -> user.userId)
 *   User 1 -- * Beneficiary      (beneficiary.userId -> user.userId)
 *   Account 1 -- * Card          (card.accountId -> account.accountId)
 *   User/Account 1 -- * CardApplication
 *   Account 1 -- * Transaction   (from/to account ids, no FK so transfers to
 *                                 accounts of other customers can be cached)
 */

@Entity(
    tableName = "user",
    indices = [Index(value = ["email"], unique = true), Index(value = ["username"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val userId: Long = 0,
    val username: String,
    val email: String,
    val fullName: String,
    val phone: String? = null,
    val dob: String? = null,
    val nationality: String? = null,
    val passportNumber: String? = null,
    val idNumber: String? = null,
    val address: String? = null,
    val monthlyIncome: Double? = null,
    val role: String = "USER",
    val status: String = "ACTIVE",
    /** Only used in offline mode; the server never sends its password hash. */
    val passwordHash: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "account",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["userId"],
        childColumns = ["userId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("userId"), Index(value = ["accountNumber"], unique = true)]
)
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val accountId: Long = 0,
    val accountNumber: String,
    val userId: Long,
    val accountType: String,      // SAVINGS, CURRENT, FIXED_DEPOSIT
    val balance: Double,
    val currency: String,         // AED, USD, EUR, GBP
    val status: String = "ACTIVE",// ACTIVE, CLOSED
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transaction",
    indices = [Index("fromAccountId"), Index("toAccountId")]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val transactionId: Long = 0,
    val fromAccountId: Long?,
    val toAccountId: Long?,
    val amount: Double,
    val transactionType: String,  // TRANSFER, DEPOSIT
    val status: String = "COMPLETED",
    val description: String?,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "beneficiary",
    foreignKeys = [ForeignKey(
        entity = UserEntity::class,
        parentColumns = ["userId"],
        childColumns = ["userId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("userId")]
)
data class BeneficiaryEntity(
    @PrimaryKey(autoGenerate = true) val beneficiaryId: Long = 0,
    val userId: Long,
    val beneficiaryName: String,
    val accountNumber: String,
    val bankName: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "card",
    foreignKeys = [ForeignKey(
        entity = AccountEntity::class,
        parentColumns = ["accountId"],
        childColumns = ["accountId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("accountId")]
)
data class CardEntity(
    @PrimaryKey(autoGenerate = true) val cardId: Long = 0,
    val accountId: Long,
    val cardNumber: String,
    val cardType: String,         // DEBIT, CREDIT
    val expiryDate: String,       // yyyy-MM-dd
    val cvv: String,
    val status: String = "ACTIVE",// ACTIVE, BLOCKED, EXPIRED
    val issuedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "card_application",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["userId"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["accountId"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("userId"), Index("accountId")]
)
data class CardApplicationEntity(
    @PrimaryKey(autoGenerate = true) val applicationId: Long = 0,
    val userId: Long,
    val accountId: Long,
    val cardType: String,
    val status: String = "PENDING", // PENDING, APPROVED, REJECTED
    val appliedAt: Long = System.currentTimeMillis(),
    val processedAt: Long? = null
)

/** A card together with the account it belongs to (Account 1-* Card relation). */
data class CardWithAccount(
    @Embedded val card: CardEntity,
    @Relation(parentColumn = "accountId", entityColumn = "accountId")
    val account: AccountEntity
)
