package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition

import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.temporal.ChronoField
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID

/**
 * Type validation and canonical encoding used by both writes and index queries.
 */
object AttributeValues {
    private val TIME: DateTimeFormatter = DateTimeFormatterBuilder()
        .appendPattern("uuuu-MM-dd'T'HH:mm:ss").appendFraction(ChronoField.NANO_OF_SECOND, 6, 6, true)
        .toFormatter()

    @JvmStatic
    fun normalize(definition: AttributeDefinition, raw: Any?): Any? {
        if (raw == null) {
            return null
        }
        return try {
            when (definition.type) {
                AttributeDefinition.Type.TEXT -> text(definition, raw)
                AttributeDefinition.Type.NUMBER -> number(definition, raw)
                AttributeDefinition.Type.BOOLEAN -> {
                    if (raw !is Boolean) {
                        throw IllegalArgumentException("Expected boolean")
                    }
                    raw
                }
                AttributeDefinition.Type.DATE -> LocalDate.parse(requireString(raw)).toString()
                AttributeDefinition.Type.DATETIME -> LocalDateTime.parse(requireString(raw)).truncatedTo(ChronoUnit.MICROS).format(TIME)
                AttributeDefinition.Type.ENUM -> {
                    var value = requireString(raw)
                    val codes = definition.codes
                    if (!codes!!.isEmpty() && !codes.contains(value)) {
                        throw IllegalArgumentException("Unknown enum code")
                    }
                    if (codes.isEmpty()) value = UUID.fromString(value).toString()
                    value
                }
                AttributeDefinition.Type.IDENTITY_REF -> UUID.fromString(requireString(raw)).toString()
                null -> throw NullPointerException()
            }
        } catch (ex: RuntimeException) {
            // Never include the supplied value in validation messages, even for parse failures.
            throw IllegalArgumentException("Invalid value for attribute " + definition.key)
        }
    }

    @JvmStatic
    fun canonical(normalized: Any?): String {
        return if (normalized is BigDecimal) normalized.toPlainString() else java.util.Objects.toString(normalized)
    }

    private fun number(definition: AttributeDefinition, raw: Any?): Any {
        if (raw !is Number || raw is Double && !raw.isFinite() || raw is Float && !raw.isFinite()) {
            throw IllegalArgumentException("Expected finite number")
        }
        var number = BigDecimal(raw.toString()).stripTrailingZeros()
        if (number.signum() == 0) {
            number = BigDecimal.ZERO
        }
        if (definition.precision > 0 && maxOf(0, number.precision() - number.scale()) > definition.precision - definition.scale
            || definition.scale >= 0 && maxOf(number.scale(), 0) > definition.scale
        ) {
            throw IllegalArgumentException("Number exceeds precision or scale")
        }
        return number
    }

    private fun text(definition: AttributeDefinition, raw: Any?): String {
        val text = requireString(raw)
        if (definition.maxLength > 0 && text.codePointCount(0, text.length) > definition.maxLength) {
            throw IllegalArgumentException("Text exceeds maximum length")
        }
        return when (definition.normalize) {
            "none" -> text
            "trim" -> text.trim()
            "phone_e164_v2" -> AttributePhones.normalize(text)
            "phone_e164_v1" -> {
                if (!text.matches(Regex("[+0-9\\s()（）-]+"))) {
                    throw IllegalArgumentException("Invalid phone characters")
                }
                var phone = text.replace(Regex("[\\s()（）-]"), "")
                if (phone.startsWith("00")) {
                    phone = "+" + phone.substring(2)
                } else if (phone.matches(Regex("1[3-9][0-9]{9}"))) {
                    phone = "+86" + phone
                } else if (phone.matches(Regex("861[3-9][0-9]{9}"))) {
                    phone = "+" + phone
                }
                if (!phone.matches(Regex("\\+?[0-9]{4,15}"))) {
                    throw IllegalArgumentException("Invalid phone length")
                }
                phone
            }
            "email_lower_v1" -> {
                val email = text.trim().lowercase(Locale.ROOT)
                if (!email.matches(Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+"))) {
                    throw IllegalArgumentException("Invalid email")
                }
                email
            }
            "document_upper_v1" -> text.replace(" ", "").uppercase(Locale.ROOT)
            else -> throw IllegalArgumentException("Unknown normalization policy")
        }
    }

    private fun requireString(raw: Any?): String {
        if (raw !is String) {
            throw IllegalArgumentException("Expected string")
        }
        return raw
    }
}
