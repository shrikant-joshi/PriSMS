package com.fortytwoquirks.prisms.domain

/**
 * Computes clean avatar initials for contacts, Indian DLT headers, short codes,
 * and names starting with special characters or emojis.
 */
object AvatarLabelHelper {

    // Matches Indian DLT sender headers like VK-HDFCBK-S, AD-AMAZON-P, AX-IRCTCI-T
    private val dltHeaderRegex = Regex("^[A-Za-z]{2}-([A-Za-z0-9]{2,12})(?:-[A-Za-z])?$")
    private val onlyDigitsOrPhonePunct = Regex("^[+()\\s\\-./*#0-9]+$")
    private val wordSplitRegex = Regex("[\\s_-]+")
    private val honorifics = setOf("dr", "mr", "mrs", "ms", "prof")

    fun compute(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return "?"

        // Indian DLT header: strip 2-char operator prefix & trailing category suffix
        dltHeaderRegex.matchEntire(trimmed)?.groupValues?.getOrNull(1)?.let { core ->
            val lettersOnly = core.filter { it.isLetter() }
            return if (lettersOnly.isNotEmpty()) {
                lettersOnly.take(2).uppercase()
            } else {
                "#"
            }
        }

        // Pure numeric short codes and unsaved phone numbers -> "#"
        if (onlyDigitsOrPhonePunct.matches(trimmed)) {
            return if (trimmed.any { it.isDigit() }) "#" else "?"
        }

        // Strip leading/trailing special characters per token and find letter-bearing words
        val letterWords = trimmed
            .split(wordSplitRegex)
            .map { token -> token.filter { it.isLetter() } }
            .filter { it.isNotEmpty() }

        if (letterWords.isEmpty()) {
            return if (trimmed.any { it.isDigit() }) "#" else "?"
        }

        // Skip common honorifics when there are multiple real words (e.g., "Dr. Priya Nair" -> "PN")
        val meaningful = if (letterWords.size >= 3 && letterWords.first().lowercase() in honorifics) {
            letterWords.drop(1)
        } else if (letterWords.size == 2 && letterWords.first().lowercase() in honorifics) {
            listOf(letterWords.last())
        } else {
            letterWords
        }

        return when {
            meaningful.size >= 2 -> "${meaningful[0].first().uppercaseChar()}${meaningful[1].first().uppercaseChar()}"
            meaningful[0].length >= 2 -> meaningful[0].first().uppercaseChar().toString()
            else -> meaningful[0].uppercase()
        }
    }
}
