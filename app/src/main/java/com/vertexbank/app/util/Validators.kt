package com.vertexbank.app.util

import androidx.annotation.StringRes
import com.vertexbank.app.R

/**
 * Input validation rules. The regular expressions are the same ones used by the
 * Vertex Bank web app (Signup.validateUserInput) so both clients accept the same data.
 * Each function returns null when valid, otherwise the string resource of the error.
 */
object Validators {
    private val EMAIL = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME = Regex("^[A-Za-z0-9_]{3,20}$")
    private val PASSWORD = Regex("^(?=.*[A-Za-z])(?=.*\\d)[A-Za-z\\d@$!%*?&]{8,}$")
    private val FULL_NAME = Regex("^[A-Za-z ]{2,50}$")
    private val PHONE = Regex("^\\+?[0-9]{7,15}$")
    private val ACCOUNT_NUMBER = Regex("^[0-9]{8,20}$")
    private val ID_NUMBER = Regex("^[A-Za-z0-9-]{5,20}$")

    @StringRes fun email(v: String): Int? = when {
        v.isBlank() -> R.string.error_required
        !EMAIL.matches(v.trim()) -> R.string.error_email
        else -> null
    }

    @StringRes fun username(v: String): Int? = when {
        v.isBlank() -> R.string.error_required
        !USERNAME.matches(v.trim()) -> R.string.error_username
        else -> null
    }

    @StringRes fun password(v: String): Int? = when {
        v.isEmpty() -> R.string.error_required
        !PASSWORD.matches(v) -> R.string.error_password
        else -> null
    }

    @StringRes fun required(v: String): Int? = if (v.isBlank()) R.string.error_required else null

    @StringRes fun fullName(v: String): Int? = when {
        v.isBlank() -> R.string.error_required
        !FULL_NAME.matches(v.trim()) -> R.string.error_full_name
        else -> null
    }

    @StringRes fun phone(v: String): Int? = when {
        v.isBlank() -> R.string.error_required
        !PHONE.matches(v.trim().replace(" ", "")) -> R.string.error_phone
        else -> null
    }

    @StringRes fun accountNumber(v: String): Int? = when {
        v.isBlank() -> R.string.error_required
        !ACCOUNT_NUMBER.matches(v.trim()) -> R.string.error_account_number
        else -> null
    }

    @StringRes fun idNumber(v: String): Int? = when {
        v.isBlank() -> R.string.error_required
        !ID_NUMBER.matches(v.trim()) -> R.string.error_id_number
        else -> null
    }

    /** Positive amount with at most 2 decimals and a sane upper limit. */
    @StringRes fun amount(v: String, max: Double = 1_000_000.0): Int? {
        if (v.isBlank()) return R.string.error_required
        val value = v.trim().toDoubleOrNull() ?: return R.string.error_amount
        return when {
            value <= 0.0 -> R.string.error_amount_positive
            value > max -> R.string.error_amount_max
            !Regex("^\\d+(\\.\\d{1,2})?$").matches(v.trim()) -> R.string.error_amount_decimals
            else -> null
        }
    }

    /** Non-negative amount (initial deposit may be zero). */
    @StringRes fun optionalAmount(v: String): Int? {
        if (v.isBlank()) return null
        val value = v.trim().toDoubleOrNull() ?: return R.string.error_amount
        return when {
            value < 0.0 -> R.string.error_amount_positive
            value > 1_000_000.0 -> R.string.error_amount_max
            else -> null
        }
    }
}
