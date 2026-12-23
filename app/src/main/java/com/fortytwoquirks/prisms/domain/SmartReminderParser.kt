package com.fortytwoquirks.prisms.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.Month
import java.time.ZoneId

object SmartReminderParser {

    private val amountRegex = Regex(
        pattern = "(?:rs\\.?|inr|₹)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )

    private val pnrRegex = Regex(
        pattern = "\\bpnr\\s*(?:no\\.?|number|:|-)?\\s*([A-Z0-9]{6,12})\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val flightCodeRegex = Regex(
        pattern = "\\b([A-Z0-9]{2}[-\\s]?[0-9]{3,4})\\b"
    )

    // Matches dd/MM/yyyy, dd-MM-yy, dd/MM
    private val numericDateRegex = Regex(
        pattern = "\\b([0-3]?[0-9])[/-]([0-1]?[0-9])(?:[/-]([0-9]{2,4}))?\\b"
    )

    // Matches "05 Jan", "5 January 2027", "12-Jan-27", "Jan 05"
    private val namedMonthDateFirstRegex = Regex(
        pattern = "\\b([0-3]?[0-9])(?:st|nd|rd|th)?[\\s-]+(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)(?:[\\s,-]+([0-9]{2,4}))?\\b",
        option = RegexOption.IGNORE_CASE
    )

    private val namedMonthFirstRegex = Regex(
        pattern = "\\b(jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|aug(?:ust)?|sep(?:t|tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)[\\s-]+([0-3]?[0-9])(?:st|nd|rd|th)?(?:[\\s,-]+([0-9]{2,4}))?\\b",
        option = RegexOption.IGNORE_CASE
    )

    // Matches "10:30 AM", "18:45", "7 pm"
    private val timeRegex = Regex(
        pattern = "\\b([0-2]?[0-9])(?::([0-5][0-9]))?\\s*(am|pm)?\\b",
        option = RegexOption.IGNORE_CASE
    )

    fun parse(
        address: String,
        body: String,
        referenceTimeMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): ParsedReminder? {
        if (body.isBlank()) return null
        val lower = body.lowercase()
        val now = Instant.ofEpochMilli(referenceTimeMillis).atZone(zoneId).toLocalDateTime()

        val type = detectType(lower) ?: return null

        val extractedDate = extractDate(lower, now.toLocalDate())
        val dueDate = when {
            extractedDate != null -> extractedDate
            lower.contains("tomorrow") -> now.toLocalDate().plusDays(1)
            lower.contains("today") && type in setOf(ReminderType.DELIVERY, ReminderType.MOVIE, ReminderType.APPOINTMENT, ReminderType.TRAVEL) -> now.toLocalDate()
            type == ReminderType.BILL && lower.contains("due") -> now.toLocalDate().plusDays(1)
            else -> return null
        }

        val extractedTime = extractTime(body) ?: defaultReminderTime(type)
        val reminderDateTime = LocalDateTime.of(dueDate, extractedTime)
        val dueAtMillis = reminderDateTime.atZone(zoneId).toInstant().toEpochMilli()

        val amountText = amountRegex.find(body)?.groupValues?.get(1)?.let { "₹$it" }
        val pnr = pnrRegex.find(body)?.groupValues?.get(1)
        val refCode = pnr ?: if (type == ReminderType.TRAVEL && lower.contains("flight")) {
            flightCodeRegex.find(body)?.groupValues?.get(1)
        } else {
            null
        }

        val senderLabel = cleanSenderLabel(address)
        val title = when (type) {
            ReminderType.BILL -> if (amountText != null) "$senderLabel bill due ($amountText)" else "$senderLabel bill due"
            ReminderType.TRAVEL -> when {
                lower.contains("flight") -> if (refCode != null) "Flight $refCode ($senderLabel)" else "Upcoming flight ($senderLabel)"
                lower.contains("train") || lower.contains("irctc") -> if (refCode != null) "Train journey • PNR $refCode" else "Upcoming train journey"
                else -> "Upcoming trip ($senderLabel)"
            }
            ReminderType.MOVIE -> "Movie / event ticket ($senderLabel)"
            ReminderType.APPOINTMENT -> if (lower.contains("check-in") || lower.contains("hotel")) "Hotel check-in ($senderLabel)" else "Appointment ($senderLabel)"
            ReminderType.DELIVERY -> "Delivery arriving ($senderLabel)"
            ReminderType.CUSTOM -> senderLabel
        }

        val snippet = body.replace("\n", " ").trim().take(160)
        return ParsedReminder(
            title = title,
            details = snippet,
            type = type,
            dueAtMillis = dueAtMillis,
            amountText = amountText,
            referenceCode = refCode
        )
    }

    private fun detectType(lower: String): ReminderType? {
        return when {
            (lower.contains("bill") || lower.contains("credit card") || lower.contains("electricity") || lower.contains("broadband") || lower.contains("recharge") || lower.contains("emi")) &&
                (lower.contains("due") || lower.contains("pay by") || lower.contains("pay before") || lower.contains("expir")) -> ReminderType.BILL

            lower.contains("pnr") || lower.contains("flight") || lower.contains("boarding") ||
                lower.contains("irctc") || lower.contains("train no") || lower.contains("bus ticket") -> ReminderType.TRAVEL

            lower.contains("bookmyshow") || lower.contains("movie") || lower.contains("showtime") ||
                lower.contains("seat") && lower.contains("ticket") -> ReminderType.MOVIE

            lower.contains("appointment") || lower.contains("check-in") || lower.contains("doctor") ||
                lower.contains("hotel") && lower.contains("booking") -> ReminderType.APPOINTMENT

            lower.contains("out for delivery") || lower.contains("arriving today") || lower.contains("arriving tomorrow") -> ReminderType.DELIVERY

            else -> null
        }
    }

    private fun extractDate(lower: String, today: LocalDate): LocalDate? {
        namedMonthDateFirstRegex.find(lower)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val month = parseMonth(match.groupValues[2]) ?: return@let
            val yearRaw = match.groupValues[3]
            val year = resolveYear(yearRaw, month, day, today)
            return safeDate(year, month, day)
        }

        namedMonthFirstRegex.find(lower)?.let { match ->
            val month = parseMonth(match.groupValues[1]) ?: return@let
            val day = match.groupValues[2].toIntOrNull() ?: return@let
            val yearRaw = match.groupValues[3]
            val year = resolveYear(yearRaw, month, day, today)
            return safeDate(year, month, day)
        }

        numericDateRegex.find(lower)?.let { match ->
            val day = match.groupValues[1].toIntOrNull() ?: return@let
            val monthInt = match.groupValues[2].toIntOrNull() ?: return@let
            if (monthInt !in 1..12 || day !in 1..31) return@let
            val month = Month.of(monthInt)
            val yearRaw = match.groupValues[3]
            val year = resolveYear(yearRaw, month, day, today)
            return safeDate(year, month, day)
        }

        return null
    }

    private fun extractTime(body: String): LocalTime? {
        val matches = timeRegex.findAll(body)
        for (m in matches) {
            val hourRaw = m.groupValues[1].toIntOrNull() ?: continue
            val minGroup = m.groupValues[2]
            val amPm = m.groupValues[3].lowercase()
            // Require either ":mm" or explicit "am/pm" so random numbers aren't parsed as time
            if (minGroup.isEmpty() && amPm.isEmpty()) continue
            val minute = if (minGroup.isEmpty()) 0 else minGroup.toIntOrNull() ?: continue
            if (minute !in 0..59) continue

            val hour = when {
                amPm == "pm" && hourRaw in 1..11 -> hourRaw + 12
                amPm == "am" && hourRaw == 12 -> 0
                amPm.isEmpty() && hourRaw in 0..23 -> hourRaw
                amPm.isNotEmpty() && hourRaw in 1..12 -> hourRaw
                else -> continue
            }
            return LocalTime.of(hour, minute)
        }
        return null
    }

    private fun defaultReminderTime(type: ReminderType): LocalTime = when (type) {
        ReminderType.BILL -> LocalTime.of(9, 0)
        ReminderType.TRAVEL -> LocalTime.of(7, 0)
        ReminderType.MOVIE -> LocalTime.of(12, 0)
        ReminderType.APPOINTMENT -> LocalTime.of(9, 0)
        ReminderType.DELIVERY -> LocalTime.of(9, 30)
        ReminderType.CUSTOM -> LocalTime.of(9, 0)
    }

    private fun resolveYear(raw: String, month: Month, day: Int, today: LocalDate): Int {
        if (raw.isNotBlank()) {
            val parsed = raw.toIntOrNull() ?: today.year
            return if (parsed < 100) 2000 + parsed else parsed
        }
        val candidate = safeDate(today.year, month, day) ?: return today.year
        return if (candidate.isBefore(today.minusDays(1))) today.year + 1 else today.year
    }

    private fun parseMonth(name: String): Month? = when (name.lowercase().take(3)) {
        "jan" -> Month.JANUARY
        "feb" -> Month.FEBRUARY
        "mar" -> Month.MARCH
        "apr" -> Month.APRIL
        "may" -> Month.MAY
        "jun" -> Month.JUNE
        "jul" -> Month.JULY
        "aug" -> Month.AUGUST
        "sep" -> Month.SEPTEMBER
        "oct" -> Month.OCTOBER
        "nov" -> Month.NOVEMBER
        "dec" -> Month.DECEMBER
        else -> null
    }

    private fun safeDate(year: Int, month: Month, day: Int): LocalDate? = try {
        LocalDate.of(year, month, day)
    } catch (_: Exception) {
        null
    }

    private fun cleanSenderLabel(address: String): String {
        val parts = address.trim().split("-")
        return when {
            parts.size >= 2 && parts[0].length == 2 -> parts[1]
            else -> address.trim().ifBlank { "SMS" }
        }
    }
}
