package com.vertexbank.app.data.remote

import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.data.local.entity.CardApplicationEntity
import com.vertexbank.app.data.local.entity.CardEntity
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.data.local.entity.UserEntity

/* JSON objects returned by the backend (parsed by Moshi) and their mapping to Room entities. */

class BasicResponse(
    val ok: Boolean = false,
    val message: String? = null
)

class UserResponse(
    val ok: Boolean = false,
    val message: String? = null,
    val user: UserDto? = null
)

class SyncResponse(
    val ok: Boolean = false,
    val message: String? = null,
    val user: UserDto? = null,
    val accounts: List<AccountDto> = emptyList(),
    val transactions: List<TransactionDto> = emptyList(),
    val beneficiaries: List<BeneficiaryDto> = emptyList(),
    val cards: List<CardDto> = emptyList(),
    val applications: List<CardApplicationDto> = emptyList()
)

data class UserDto(
    val userId: Long,
    val username: String?,
    val email: String,
    val fullName: String?,
    val phone: String?,
    val dob: String?,
    val nationality: String?,
    val passportNumber: String?,
    val idNumber: String?,
    val address: String?,
    val monthlyIncome: Double?,
    val role: String?,
    val status: String?
) {
    fun toEntity() = UserEntity(
        userId = userId,
        username = username ?: email.substringBefore('@'),
        email = email,
        fullName = fullName ?: "",
        phone = phone, dob = dob, nationality = nationality,
        passportNumber = passportNumber, idNumber = idNumber, address = address,
        monthlyIncome = monthlyIncome,
        role = role ?: "USER", status = status ?: "ACTIVE"
    )
}

data class AccountDto(
    val accountId: Long,
    val accountNumber: String,
    val userId: Long,
    val accountType: String,
    val balance: Double,
    val currency: String,
    val status: String,
    val createdAt: Long?
) {
    fun toEntity() = AccountEntity(
        accountId, accountNumber, userId, accountType, balance, currency, status,
        createdAt ?: System.currentTimeMillis()
    )
}

data class TransactionDto(
    val transactionId: Long,
    val fromAccountId: Long?,
    val toAccountId: Long?,
    val amount: Double,
    val transactionType: String,
    val status: String?,
    val description: String?,
    val timestamp: Long?,
    /** Owner names of the two accounts (sent by /api/sync; used for notifications). */
    val fromName: String? = null,
    val toName: String? = null
) {
    fun toEntity() = TransactionEntity(
        transactionId, fromAccountId, toAccountId, amount, transactionType,
        status ?: "COMPLETED", description, timestamp ?: System.currentTimeMillis()
    )
}

data class BeneficiaryDto(
    val beneficiaryId: Long,
    val userId: Long,
    val beneficiaryName: String,
    val accountNumber: String,
    val bankName: String?,
    val addedAt: Long?
) {
    fun toEntity() = BeneficiaryEntity(
        beneficiaryId, userId, beneficiaryName, accountNumber, bankName ?: "Vertex Bank",
        addedAt ?: System.currentTimeMillis()
    )
}

data class CardDto(
    val cardId: Long,
    val accountId: Long,
    val cardNumber: String,
    val cardType: String,
    val expiryDate: String?,
    val cvv: String?,
    val status: String,
    val issuedAt: Long?
) {
    fun toEntity() = CardEntity(
        cardId, accountId, cardNumber, cardType, expiryDate ?: "", cvv ?: "***", status,
        issuedAt ?: System.currentTimeMillis()
    )
}

data class CardApplicationDto(
    val applicationId: Long,
    val userId: Long,
    val accountId: Long,
    val cardType: String,
    val status: String,
    val appliedAt: Long?,
    val processedAt: Long?
) {
    fun toEntity() = CardApplicationEntity(
        applicationId, userId, accountId, cardType, status,
        appliedAt ?: System.currentTimeMillis(), processedAt
    )
}
