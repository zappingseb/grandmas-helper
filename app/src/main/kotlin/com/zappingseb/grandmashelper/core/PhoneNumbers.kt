package com.zappingseb.grandmashelper.core

object PhoneNumbers {
    const val DEFAULT_COUNTRY_CODE = "49"

    /** Keeps a leading plus and the digits: "+49 151 123-456" -> "+49151123456". */
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        val digits = trimmed.filter { it in '0'..'9' }
        return if (trimmed.startsWith("+")) "+$digits" else digits
    }

    /** Digits of the country code setting: "+49", "0049" and "49" all give "49". */
    fun countryCodeDigits(setting: String): String {
        val digits = setting.filter { it in '0'..'9' }.trimStart('0')
        return digits.ifEmpty { DEFAULT_COUNTRY_CODE }
    }

    /**
     * The international number without plus, as wa.me links need it.
     * National numbers (leading 0) get the default country code.
     * Returns `null` when there are no usable digits.
     */
    fun toWhatsAppDigits(raw: String, defaultCountryCode: String = DEFAULT_COUNTRY_CODE): String? {
        val normalized = normalize(raw)
        val digits = normalized.removePrefix("+")
        if (digits.isEmpty()) return null
        val result = when {
            normalized.startsWith("+") -> digits
            digits.startsWith("00") -> digits.drop(2)
            digits.startsWith("0") -> countryCodeDigits(defaultCountryCode) + digits.drop(1)
            else -> digits
        }
        return result.ifEmpty { null }
    }

    /** True when both numbers mean the same line (compares the international form). */
    fun sameNumber(a: String, b: String, defaultCountryCode: String = DEFAULT_COUNTRY_CODE): Boolean {
        val x = toWhatsAppDigits(a, defaultCountryCode) ?: return false
        return x == toWhatsAppDigits(b, defaultCountryCode)
    }
}
