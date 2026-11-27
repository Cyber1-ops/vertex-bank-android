package com.vertexbank.app.data.local

import androidx.room.withTransaction
import com.vertexbank.app.data.local.entity.AccountEntity
import com.vertexbank.app.data.local.entity.BeneficiaryEntity
import com.vertexbank.app.data.local.entity.CardEntity
import com.vertexbank.app.data.local.entity.TransactionEntity
import com.vertexbank.app.data.local.entity.UserEntity
import com.vertexbank.app.util.Dates
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Fills the OFFLINE database with demo customers the first time it is opened, so the app
 * can be demonstrated without the web backend.
 *
 *   demo@vertexbank.com / Demo1234   (main demo customer)
 *   sara@vertexbank.com / Sara1234   (receives transfers)
 */
object DemoSeeder {
    const val DEMO_EMAIL = "demo@vertexbank.com"
    const val DEMO_PASSWORD = "Demo1234"

    private val mutex = Mutex()
    private const val DAY = 24L * 60 * 60 * 1000

    suspend fun seedIfEmpty(db: VertexDatabase) = mutex.withLock {
        if (db.userDao().count() > 0) return@withLock
        // Pre-computed PBKDF2 hashes of "Demo1234" and "Sara1234" (same format as PasswordHasher),
        // so the first launch does not spend seconds hashing.
        val demoHash = "PBKDF2WithHmacSHA256:10000:OCAJxRnbYkvIye6VGePjQg==:871ajYq2p1LK4HdEg/Xt+dHbEPE5NYhCqhpJioaq+hc="
        val saraHash = "PBKDF2WithHmacSHA256:10000:cifbATjPNXLRoTnZvT0TkA==:xjSDKcTFWaonwVfByNp0oRmEdvk/wbN2ZbfaO7MzLXE="
        val now = System.currentTimeMillis()

        db.withTransaction {
            val users = db.userDao()
            val accounts = db.accountDao()
            val tx = db.transactionDao()

            val demoId = users.insert(
                UserEntity(
                    username = "demo", email = DEMO_EMAIL, fullName = "Demo Customer",
                    phone = "+971501234567", dob = "1998-04-12", nationality = "UAE",
                    idNumber = "784-1998-1234567", address = "Ajman, United Arab Emirates",
                    monthlyIncome = 15000.0, passwordHash = demoHash, createdAt = now - 120 * DAY
                )
            )
            val saraId = users.insert(
                UserEntity(
                    username = "sara", email = "sara@vertexbank.com", fullName = "Sara Ali",
                    phone = "+971502223344", address = "Sharjah, United Arab Emirates",
                    passwordHash = saraHash, createdAt = now - 200 * DAY
                )
            )
            val omarId = users.insert(
                UserEntity(
                    username = "omar", email = "omar@vertexbank.com", fullName = "Omar Hassan",
                    phone = "+971503334455", passwordHash = saraHash, createdAt = now - 300 * DAY
                )
            )

            val current = accounts.insert(
                AccountEntity(accountNumber = "100200300401", userId = demoId, accountType = "CURRENT",
                    balance = 12450.75, currency = "AED", createdAt = now - 120 * DAY)
            )
            val savings = accounts.insert(
                AccountEntity(accountNumber = "100200300402", userId = demoId, accountType = "SAVINGS",
                    balance = 48200.00, currency = "AED", createdAt = now - 110 * DAY)
            )
            val usd = accounts.insert(
                AccountEntity(accountNumber = "100200300403", userId = demoId, accountType = "CURRENT",
                    balance = 3120.40, currency = "USD", createdAt = now - 60 * DAY)
            )
            val sara = accounts.insert(
                AccountEntity(accountNumber = "200300400501", userId = saraId, accountType = "CURRENT",
                    balance = 7800.00, currency = "AED", createdAt = now - 200 * DAY)
            )
            val omar = accounts.insert(
                AccountEntity(accountNumber = "300400500601", userId = omarId, accountType = "SAVINGS",
                    balance = 5100.00, currency = "AED", createdAt = now - 300 * DAY)
            )
            accounts.insert(
                AccountEntity(accountNumber = "300400500602", userId = omarId, accountType = "CURRENT",
                    balance = 950.00, currency = "USD", createdAt = now - 250 * DAY)
            )

            fun t(from: Long?, to: Long?, amount: Double, type: String, desc: String, daysAgo: Double) =
                TransactionEntity(fromAccountId = from, toAccountId = to, amount = amount,
                    transactionType = type, description = desc, timestamp = now - (daysAgo * DAY).toLong())

            listOf(
                t(null, current, 15000.0, "DEPOSIT", "Salary - Deposit via Card Payment", 34.0),
                t(current, sara, 450.0, "TRANSFER", "Dinner split", 30.0),
                t(current, savings, 3000.0, "TRANSFER", "Monthly savings", 29.0),
                t(omar, current, 1200.0, "TRANSFER", "Rent share", 21.0),
                t(null, usd, 500.0, "DEPOSIT", "Deposit via PayPal from demo@paypal.com", 14.0),
                t(current, omar, 275.5, "TRANSFER", "Football tickets", 6.0),
                t(null, current, 15000.0, "DEPOSIT", "Salary - Deposit via Card Payment", 3.0),
                t(current, sara, 120.0, "TRANSFER", "Coffee & books", 1.2),
                t(null, current, 800.0, "DEPOSIT", "Deposit via ATM at Ajman City Centre", 0.4)
            ).forEach { tx.insert(it) }

            db.beneficiaryDao().insert(BeneficiaryEntity(userId = demoId, beneficiaryName = "Sara Ali",
                accountNumber = "200300400501", bankName = "Vertex Bank", addedAt = now - 90 * DAY))
            db.beneficiaryDao().insert(BeneficiaryEntity(userId = demoId, beneficiaryName = "Omar Hassan",
                accountNumber = "300400500601", bankName = "Vertex Bank", addedAt = now - 80 * DAY))
            db.beneficiaryDao().insert(BeneficiaryEntity(userId = demoId, beneficiaryName = "Omar Hassan (USD)",
                accountNumber = "300400500602", bankName = "Vertex Bank", addedAt = now - 40 * DAY))

            db.cardDao().insert(CardEntity(accountId = current, cardNumber = "4532118899104471",
                cardType = "DEBIT", expiryDate = Dates.expiryInYears(3), cvv = "381", issuedAt = now - 100 * DAY))
            db.cardDao().insert(CardEntity(accountId = savings, cardNumber = "4916302255817730",
                cardType = "CREDIT", expiryDate = Dates.expiryInYears(2), cvv = "914", status = "BLOCKED",
                issuedAt = now - 70 * DAY))
        }
    }
}
