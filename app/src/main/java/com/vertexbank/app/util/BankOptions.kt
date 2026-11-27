package com.vertexbank.app.util

/** Options offered by the web app's forms (OpenAccount.jsp, cards.jsp, beneficiaries.jsp). */
object BankOptions {
    val ACCOUNT_TYPES = listOf("SAVINGS", "CURRENT", "FIXED_DEPOSIT")
    val CURRENCIES = listOf("AED", "USD", "EUR", "GBP")
    val CARD_TYPES = listOf("DEBIT", "CREDIT")
    val BANKS = listOf("Vertex Bank", "Emirates NBD", "ADCB", "First Abu Dhabi Bank", "Mashreq", "Dubai Islamic Bank")

    fun accountTypeLabels() = ACCOUNT_TYPES.map { Format.accountType(it) }
}
