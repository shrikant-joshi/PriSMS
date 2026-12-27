package com.fortytwoquirks.prisms.domain

/**
 * Pure-JVM helpers for validating, normalizing, and matching SMS recipient addresses,
 * plus GSM-7 vs Unicode SMS segment estimation.
 */
object SmsAddressHelper {

    private val dltHeaderRegex = Regex("^[A-Za-z]{2}-[A-Za-z0-9]{2,12}(?:-[PpSsTtGg])?$")
    private val phonePunctRegex = Regex("[\\s()\\-.]")

    /**
     * Strips formatting punctuation while preserving letters for DLT/alphanumeric headers.
     */
    fun normalizeForKey(address: String): String =
        address.trim().lowercase().replace(phonePunctRegex, "")

    /**
     * Produces a canonical comparison key so "+91 98200 11223", "09820011223",
     * "(982) 001-1223", and "9820011223" match the same conversation history.
     */
    fun normalizeForMatch(address: String): String {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.any { it.isLetter() }) {
            return trimmed.uppercase().replace(phonePunctRegex, "")
        }
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        // Strip leading trunk zeros for comparison and use last 10 digits for standard phone numbers
        val noTrunkZero = digits.trimStart('0').ifEmpty { digits }
        return if (noTrunkZero.length >= 10) noTrunkZero.takeLast(10) else digits
    }

    /**
     * Returns true when two addresses represent the same sender/recipient.
     */
    fun sameRecipient(a: String, b: String): Boolean {
        val keyA = normalizeForMatch(a)
        val keyB = normalizeForMatch(b)
        if (keyA.isEmpty() || keyB.isEmpty()) return false
        return keyA == keyB
    }

    /**
     * Cleans a dialable recipient string before passing it to Android SmsManager.
     */
    fun sanitizeForSend(address: String): String {
        val trimmed = address.trim()
        val hasLeadingPlus = trimmed.startsWith("+")
        val digits = trimmed.filter { it.isDigit() }
        return if (hasLeadingPlus && digits.isNotEmpty()) "+$digits" else digits
    }

    /**
     * Returns true only for valid SMS-sendable destinations:
     * - Standard phone numbers (7–15 digits, optional leading '+')
     * - Carrier/service numeric short codes (3–6 digits, e.g., 121, 1909, 56161)
     * Rejects blank strings, "Unknown", Indian DLT headers, and alphanumeric sender IDs.
     */
    fun isValidSendAddress(address: String): Boolean {
        val trimmed = address.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.equals("unknown", ignoreCase = true)) return false
        if (dltHeaderRegex.matches(trimmed)) return false
        if (!trimmed.all { it.isDigit() || it == '+' || it == '-' || it == ' ' || it == '(' || it == ')' || it == '.' }) {
            return false
        }
        val plusCount = trimmed.count { it == '+' }
        if (plusCount > 1 || (plusCount == 1 && !trimmed.startsWith("+"))) return false
        val digits = trimmed.filter { it.isDigit() }
        return digits.length in 3..15
    }

    /**
     * Estimates (charCount, segmentCount) for SMS composer feedback.
     * Uses GSM-7 limits (160 single / 153 multipart) or UCS-2 limits (70 single / 67 multipart)
     * if non-ASCII characters (emojis, Indic scripts, etc.) are present.
     */
    fun estimateSmsSegments(body: String): Triple<Int, Int, Int> {
        val length = body.length
        if (length == 0) return Triple(0, 160, 1)
        val isUnicode = body.any { it.code > 127 }
        val singleLimit = if (isUnicode) 70 else 160
        val multiLimit = if (isUnicode) 67 else 153
        val segments = if (length <= singleLimit) 1 else (length + multiLimit - 1) / multiLimit
        val currentCap = if (segments == 1) singleLimit else segments * multiLimit
        return Triple(length, currentCap, segments)
    }
}
