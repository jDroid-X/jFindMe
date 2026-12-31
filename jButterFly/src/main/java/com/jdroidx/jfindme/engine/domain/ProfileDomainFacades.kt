package com.jdroidx.jfindme.engine.domain

import android.content.Context
import com.jdroidx.jfindme.utils.DeviceIdentityHelper

/**
 * 🏛️ ProfileDomainFacades: OOPS Domain Handlers for Screen 03 (ProfileActivity).
 * [Variables]: context, name, phone, gender, state, pincode
 * [Constants]: REGEX_PINCODE, REGEX_PHONE
 * [Dependencies]: Context, DeviceIdentityHelper
 * [Integration Points]: ProfileActivity.java, EnterpriseUnitTestSuite.kt
 */
object NameFormatValidator {
    fun isValid(name: String?): Boolean = !name.isNullOrBlank() && name.trim().length >= 2
}

object PhoneNumberUtil {
    fun isValidNumber(phone: String?): Boolean {
        if (phone.isNullOrBlank()) return false
        val digits = phone.filter { it.isDigit() }
        return digits.length in 10..15
    }
}

object GenderEnumMapper {
    fun toDisplayString(genderCode: String?): String = when (genderCode?.uppercase()) {
        "M", "MALE" -> "Male"
        "F", "FEMALE" -> "Female"
        "O", "OTHER" -> "Other"
        else -> "Prefer not to say"
    }
}

object GeographicLookupRepository {
    private val fallbackCities = mapOf(
        "Maharashtra" to listOf("Mumbai", "Pune", "Nagpur", "Nashik", "Aurangabad", "Thane"),
        "Delhi" to listOf("New Delhi", "North Delhi", "South Delhi", "West Delhi", "East Delhi"),
        "Karnataka" to listOf("Bengaluru", "Mysuru", "Hubballi", "Mangaluru", "Belagavi"),
        "Gujarat" to listOf("Ahmedabad", "Surat", "Vadodara", "Rajkot"),
        "Tamil Nadu" to listOf("Chennai", "Coimbatore", "Madurai", "Tiruchirappalli"),
        "California" to listOf("Los Angeles", "San Francisco", "San Diego", "San Jose", "Sacramento"),
        "Texas" to listOf("Houston", "Dallas", "Austin", "San Antonio", "Fort Worth"),
        "New York" to listOf("New York City", "Buffalo", "Rochester", "Yonkers", "Syracuse")
    )

    @JvmStatic
    fun getCitiesForState(context: Context, state: String): List<String> = fallbackCities[state] ?: emptyList()
}

object DateFormatHelper {
    @JvmStatic
    fun normalizeIsoDate(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(trimmed)) return trimmed
        if (Regex("\\d{2}/\\d{2}/\\d{4}").matches(trimmed)) {
            val parts = trimmed.split("/")
            return "${parts[2]}-${parts[1]}-${parts[0]}"
        }
        return trimmed
    }
}

object PincodeValidator {
    fun isValid(pincode: String?): Boolean {
        if (pincode.isNullOrBlank()) return false
        val digits = pincode.trim()
        return digits.length == 6 && digits.all { it.isDigit() }
    }
}

