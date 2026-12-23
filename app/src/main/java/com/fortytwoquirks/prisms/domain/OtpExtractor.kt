package com.fortytwoquirks.prisms.domain

object OtpExtractor {

    private val otpKeywords = listOf(
        "otp",
        "one time password",
        "one-time password",
        "one time passcode",
        "one-time passcode",
        "verification code",
        "verify code",
        "security code",
        "login code",
        "passcode",
        "auth code",
        "authentication code",
        "2fa",
        "pin is",
        "secret code",
        "confirmation code",
        "access code",
        "do not share",
        "never share",
        "valid for"
    )

    // Strong pattern: code immediately follows keyword (including "one-time password (OTP) is 582-914")
    private val codeAfterKeywordRegex = Regex(
        pattern = "(?:otp|one[- ]time\\s+(?:password|passcode)|verification\\s+code|verify\\s+code|security\\s+code|login\\s+code|auth(?:entication)?\\s+code|passcode|confirmation\\s+code|access\\s+code|code|pin)(?:\\s*\\([^)]{1,16}\\))?(?:\\s+(?:for|to)\\s+[\\w\\s]{1,24})?\\s*\\)?\\s*(?:is|:|-|=)\\s*([0-9]{4,8}|[0-9]{3}-[0-9]{3})\\b",
        option = RegexOption.IGNORE_CASE
    )

    // Strong pattern: code immediately precedes "is your OTP / verification code"
    private val codeBeforeKeywordRegex = Regex(
        pattern = "\\b(?:G-)?([0-9]{4,8}|[0-9]{3}-[0-9]{3})\\s+(?:is\\s+(?:your|the)\\s+(?:[\\w-]+\\s+){0,3}(?:otp|one[- ]time\\s+(?:password|passcode)|verification\\s+code|security\\s+code|login\\s+code|passcode|code))",
        option = RegexOption.IGNORE_CASE
    )

    // Medium pattern: "Use 123456 to verify / login"
    private val useCodeRegex = Regex(
        pattern = "\\b(?:use|enter)\\s+(?:otp\\s+|code\\s+)?([0-9]{4,8}|[0-9]{3}-[0-9]{3})\\b",
        option = RegexOption.IGNORE_CASE
    )

    // Google style: "G-123456"
    private val googleCodeRegex = Regex(
        pattern = "\\bG-([0-9]{6})\\b"
    )

    // Fallback numeric candidate (4-8 digits) when OTP keywords are clearly present
    private val standaloneDigitsRegex = Regex("\\b([0-9]{4,8})\\b")

    // Filter out obvious non-OTPs (years, currency amounts, account/order contexts)
    private val currencyPrefixRegex = Regex("(?:rs\\.?|inr|usd|eur|gbp|₹|\\$|€|£)\\s*$", RegexOption.IGNORE_CASE)
    private val accountPrefixRegex = Regex("(?:a/c|acct|account|card|ending|xx|xxxx|\\*{2,})\\s*$", RegexOption.IGNORE_CASE)
    private val dateContextRegex = Regex("(?:\\d{1,2}[/-]\\d{1,2}[/-])\\s*$")

    fun extract(body: String): String? {
        if (body.isBlank()) return null
        val lower = body.lowercase()
        val hasKeyword = otpKeywords.any { lower.contains(it) }
        if (!hasKeyword) return null

        googleCodeRegex.find(body)?.groupValues?.get(1)?.let { return it }

        codeAfterKeywordRegex.find(body)?.groupValues?.get(1)?.let { raw ->
            return normalizeCode(raw)
        }

        codeBeforeKeywordRegex.find(body)?.groupValues?.get(1)?.let { raw ->
            return normalizeCode(raw)
        }

        useCodeRegex.find(body)?.groupValues?.get(1)?.let { raw ->
            return normalizeCode(raw)
        }

        // Strict fallback only when message explicitly mentions OTP / verification code
        val explicitOtp = lower.contains("otp") ||
            lower.contains("verification code") ||
            lower.contains("one-time password") ||
            lower.contains("one time password")
        if (!explicitOtp) return null

        val candidates = standaloneDigitsRegex.findAll(body).mapNotNull { match ->
            val value = match.groupValues[1]
            val start = match.range.first
            val prefix = body.substring(maxOf(0, start - 16), start)
            val suffix = body.substring(match.range.last + 1, minOf(body.length, match.range.last + 10))
            if (isLikelyFalsePositive(value, prefix, suffix)) null else value
        }.toList()

        return candidates.firstOrNull { it.length in 5..6 } ?: candidates.firstOrNull()
    }

    private fun normalizeCode(raw: String): String = raw.replace("-", "").trim()

    private fun isLikelyFalsePositive(value: String, prefix: String, suffix: String): Boolean {
        if (currencyPrefixRegex.containsMatchIn(prefix)) return true
        if (accountPrefixRegex.containsMatchIn(prefix)) return true
        if (dateContextRegex.containsMatchIn(prefix)) return true
        // Avoid matching pure calendar years like 2024..2035 unless followed by nothing numeric
        if (value.length == 4 && value.toIntOrNull() in 2020..2035 && prefix.trimEnd().endsWith("-")) {
            return true
        }
        // Avoid matching percentages or time fragments
        if (suffix.startsWith(":") || suffix.startsWith("/")) return true
        // Avoid matching helpline / phone-like numbers starting with 1800
        if (value.length >= 8 && value.startsWith("1800")) return true
        return false
    }
}
