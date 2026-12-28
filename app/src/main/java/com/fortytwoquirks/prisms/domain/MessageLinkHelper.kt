package com.fortytwoquirks.prisms.domain

data class DetectedLink(
    val start: Int,
    val end: Int,
    val displayText: String,
    val url: String
)

/**
 * Pure-JVM URL detector for making links clickable directly inside SMS bubbles.
 * Matches explicit http(s)://, www., and common bare short/web domains while
 * avoiding false positives like "Rs. 1,178", "Dr. Priya", or "12.34".
 */
object MessageLinkHelper {

    private val urlRegex = Regex(
        pattern = """(?<![A-Za-z0-9@._/-])(?:https?://[^\s<>"]+|www\.[^\s<>"]+|(?:[A-Za-z0-9-]+\.)+(?:com|in|org|net|co|io|me|ly|be|app|gov|edu|info|biz|ai|xyz|link|page|shop|site|store|tv|us|uk)(?::\d{2,5})?(?:/[^\s<>"]*)?)""",
        option = RegexOption.IGNORE_CASE
    )

    private val trailingPunctChars = setOf('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'', '>')

    fun findLinks(text: String): List<DetectedLink> {
        if (text.isBlank()) return emptyList()
        val results = mutableListOf<DetectedLink>()
        for (match in urlRegex.findAll(text)) {
            var end = match.range.last + 1
            var raw = match.value
            // Trim trailing sentence punctuation without breaking balanced parentheses
            while (raw.isNotEmpty() && raw.last() in trailingPunctChars) {
                if (raw.last() == ')' && raw.count { it == '(' } >= raw.count { it == ')' }) {
                    break
                }
                raw = raw.dropLast(1)
                end--
            }
            if (raw.length < 4) continue
            // Skip plain emails (regex lookbehind handles @ right before, guard inside too)
            if (match.range.first > 0 && text[match.range.first - 1] == '@') continue
            // Avoid matching bare "word.com" followed immediately by '@'
            if (end < text.length && text[end] == '@') continue
            // Require bare domains without scheme/www to either have a path or a classic 2+ letter TLD
            val normalizedUrl = if (raw.startsWith("http://", ignoreCase = true) ||
                raw.startsWith("https://", ignoreCase = true)
            ) {
                raw
            } else {
                "https://$raw"
            }
            results += DetectedLink(
                start = match.range.first,
                end = end,
                displayText = raw,
                url = normalizedUrl
            )
        }
        return results
    }
}
