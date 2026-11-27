package com.vertexbank.app.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.random.Random

/** Result type returned by repositories to ViewModels. */
sealed class Outcome<out T> {
    data class Success<T>(val data: T) : Outcome<T>()
    data class Error(val message: String) : Outcome<Nothing>()
}

/**
 * Wrapper for one-shot LiveData values (snackbar messages, navigation).
 * After rotation the observer re-subscribes but the event is not handled twice.
 */
class Event<out T>(private val content: T) {
    private var handled = false
    fun getIfNotHandled(): T? = if (handled) null else { handled = true; content }
    fun peek(): T = content
}

object Format {
    /** "AED 1,250.00" – currency code first, like bank statements. */
    fun money(amount: Double, currency: String): String {
        val nf = NumberFormat.getNumberInstance(Locale.US).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
        return "$currency ${nf.format(amount)}"
    }

    fun signedMoney(amount: Double, currency: String, incoming: Boolean): String =
        (if (incoming) "+" else "-") + money(amount, currency)

    fun date(millis: Long): String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    fun dateTime(millis: Long): String = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(millis))

    /** 123456789012 -> •••• 9012 */
    fun maskedAccount(number: String): String = "•••• " + number.takeLast(4)

    /** 1234567812345678 -> 1234 •••• •••• 5678 */
    fun maskedCard(number: String): String =
        if (number.length >= 8) number.take(4) + "  ••••  ••••  " + number.takeLast(4) else number

    fun cardNumberGroups(number: String): String = number.chunked(4).joinToString("  ")

    /** yyyy-MM-dd -> MM/yy */
    fun cardExpiry(date: String): String =
        if (date.length >= 7) date.substring(5, 7) + "/" + date.substring(2, 4) else date

    fun accountType(type: String): String =
        type.lowercase().split('_').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
}

object Generators {
    /** 12 random digits, same as the web app's generateAccountNumber(). */
    fun accountNumber(): String = (1..12).joinToString("") { Random.nextInt(10).toString() }
    fun cardNumber(): String = "4" + (1..15).joinToString("") { Random.nextInt(10).toString() }
    fun cvv(): String = (1..3).joinToString("") { Random.nextInt(10).toString() }
}

object Dates {
    /** [start, end) of the current month in epoch millis. */
    fun currentMonthRange(): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        return start to cal.timeInMillis
    }

    fun expiryInYears(years: Int): String {
        val cal = Calendar.getInstance().apply { add(Calendar.YEAR, years) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
}
