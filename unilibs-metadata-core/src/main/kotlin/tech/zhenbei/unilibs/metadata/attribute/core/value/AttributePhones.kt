package tech.zhenbei.unilibs.metadata.attribute.core.value

import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil

import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeMask

import java.util.Locale

/**
 * International telephone values; national input defaults to China, stored values are E.164.
 */
object AttributePhones {
    private val PHONES: PhoneNumberUtil = PhoneNumberUtil.getInstance()

    @JvmStatic
    fun normalize(input: String?): String {
        return normalize(input, "CN")
    }

    @JvmStatic
    fun normalize(input: String?, region: String?): String {
        if (input == null || input.isBlank()) throw IllegalArgumentException("Phone is required")
        var value = input.trim().replace('（', '(').replace('）', ')')
        if (!value.matches(Regex("[+0-9\\s()\\-]+"))) throw IllegalArgumentException("Invalid phone characters")
        value = value.replace(Regex("[\\s()-]"), "")
        if (value.startsWith("00")) value = "+" + value.substring(2)
        if (!value.startsWith("+") && value.matches(Regex("861[3-9][0-9]{9}"))) value = "+" + value
        try {
            val number = PHONES.parse(value, if (region == null || region.isBlank()) "CN" else region.uppercase(Locale.ROOT))
            if (number.hasExtension() || !PHONES.isValidNumber(number))
                throw IllegalArgumentException("Invalid phone number")
            return PHONES.format(number, PhoneNumberUtil.PhoneNumberFormat.E164)
        } catch (ex: NumberParseException) {
            throw IllegalArgumentException("Invalid phone number")
        }
    }

    @JvmStatic
    fun mask(normalized: String?): String? {
        return mask(normalized, AttributeMask(AttributeMask.Mode.HEAD_TAIL, 3, 4))
    }

    @JvmStatic
    fun mask(normalized: String?, policy: AttributeMask): String? {
        if (normalized == null) return null
        try {
            val number = PHONES.parse(normalized, "CN")
            val national = PHONES.getNationalSignificantNumber(number)
            return "+" + number.countryCode + " " + policy.apply(national)
        } catch (ex: NumberParseException) {
            return "****"
        }
    }
}
