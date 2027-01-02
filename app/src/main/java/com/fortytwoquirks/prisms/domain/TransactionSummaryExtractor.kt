package com.fortytwoquirks.prisms.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class NotificationKind {
    OTP,
    DEBIT,
    CREDIT,
    BALANCE,
    BILL_DUE,
    TRAVEL,
    MOVIE,
    APPOINTMENT,
    DELIVERY,
    REMINDER,
    TRANSACTION
}

/**
 * Structured, noise-free notification representation extracted 100% on device
 * from transactional SMS and reminders so notifications surface key facts first.
 */
data class SmartNotificationSummary(
    val kind: NotificationKind,
    val badgeLabel: String,
    val senderLabel: String,
    val headline: String,
    val headlineSuffix: String? = null,
    val subtitle: String,
    val detailRows: List<Pair<String, String>> = emptyList(),
    val fallbackTitle: String,
    val fallbackText: String,
    val isMonospaceHeadline: Boolean = false,
    val primaryCopyValue: String? = null,
    val primaryCopyLabel: String? = null,
    val eventStartMillis: Long? = null,
    val eventTitle: String? = null,
    val eventLocation: String? = null,
    val shareText: String? = null,
    val dialNumber: String? = null
)

object TransactionSummaryExtractor {

    private val dltHeaderRegex = Regex("^[A-Za-z]{2}-([A-Za-z0-9]{2,12})(?:-([PpSsTtGg]))?$")

    // Multi-currency amount matcher (captures currency token + numeric figure)
    private val currencyAmountRegex = Regex(
        pattern = "(₹|rs\\.?|inr|\\$|usd|€|eur|£|gbp)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )

    // Balance & available credit limit matchers (evaluated first so they don't collide with txn amount)
    private val balancePhraseRegex = Regex(
        pattern = "(?:avl\\.?\\s*bal(?:ance)?|available\\s+bal(?:ance)?|a/c\\s*bal(?:ance)?|acct\\s*bal(?:ance)?|clear\\s+bal(?:ance)?|current\\s+bal(?:ance)?|closing\\s+bal(?:ance)?|updated\\s+bal(?:ance)?|total\\s+bal(?:ance)?|bal(?:ance)?)(?:\\s+(?:is|as\\s+on|as\\s+of|on)\\s+(?:[0-3]?[0-9][\\s/-](?:[0-1]?[0-9]|[a-z]{3,9})(?:[\\s/-][0-9]{2,4})?\\s*)?(?:is|:|-)?)?(?:\\s*(?:is|:|-))?[^₹$€£0-9a-z]{0,12}(₹|rs\\.?|inr|\\$|usd|€|eur|£|gbp)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )
    private val balanceSentenceRegex = Regex(
        pattern = "(?:avl\\.?\\s*bal(?:ance)?|available\\s+bal(?:ance)?|current\\s+bal(?:ance)?|closing\\s+bal(?:ance)?|clear\\s+bal(?:ance)?|balance)\\s+(?:in|of|for)\\s+[^₹$€£\\n]{3,60}?\\bis\\s*:?\\s*(₹|rs\\.?|inr|\\$|usd|€|eur|£|gbp)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )

    private val availableLimitRegex = Regex(
        pattern = "(?:avl\\.?\\s*(?:cr\\.?\\s*)?(?:lmt|limit)|available\\s+(?:credit\\s+)?limit)[^₹$€£0-9a-z]{0,12}(₹|rs\\.?|inr|\\$|usd|€|eur|£|gbp)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)",
        option = RegexOption.IGNORE_CASE
    )

    private val balanceAsOnRegex = Regex(
        pattern = "\\b(?:as\\s+on|as\\s+of)\\s+([0-3]?[0-9][\\s/-](?:[0-1]?[0-9]|[a-z]{3,9})(?:[\\s/-][0-9]{2,4})?)",
        option = RegexOption.IGNORE_CASE
    )

    // Account & card masking extractors
    private val cardMaskRegex = Regex(
        pattern = "\\b((?:credit|debit|forex|prepaid)?\\s*card)\\s*(?:no\\.?|number|ending(?:\\s+with|\\s+in)?)?\\s*(?:xx+|x+|\\*+|-)?\\s*([0-9]{4})\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val accountMaskRegex = Regex(
        pattern = "\\b(?:a/c|ac|acct|account)\\s*(?:no\\.?|number|ending(?:\\s+with|\\s+in)?)?\\s*(?:xx+|x+|\\*+|-)?\\s*([0-9]{3,6})\\b",
        option = RegexOption.IGNORE_CASE
    )

    // Direction cues (careful not to confuse "Credit Card" with money credited)
    private val creditVerbRegex = Regex(
        pattern = "\\b(credited|deposited|salary\\s+credited|received\\s+(?:in|into)|has\\s+received|refund(?:ed)?|reversal|reversed|cashback\\s+credited|money\\s+received)\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val refundRegex = Regex("\\b(refund(?:ed)?|reversal|reversed)\\b", RegexOption.IGNORE_CASE)
    private val billPaymentReceiptRegex = Regex(
        pattern = "\\bpayment\\s+(?:of\\s+(?:₹|rs\\.?|inr|\\$|usd|€|eur|£|gbp)\\s*[0-9][0-9,]*(?:\\.[0-9]{1,2})?\\s+)?(?:is\\s+|has\\s+been\\s+)?received\\s+(?:towards|for|against)\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val debitVerbRegex = Regex(
        pattern = "\\b(debited|spent|withdrawn|deducted|charged|sent\\s+(?:rs|inr|₹|\\$|usd|€|eur|£|gbp)|purchase\\s+of|txn\\s+of|used\\s+for|paid|transferred|debited\\s+by|debit\\s+of|auto[- ]?debited)\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val billDueRegex = Regex(
        pattern = "\\b(due\\s+on|is\\s+due|bill\\s+due|pay\\s+by|pay\\s+before|payment\\s+due|last\\s+date)\\b",
        option = RegexOption.IGNORE_CASE
    )

    // Payment rail cues
    private val railPatterns = listOf(
        "UPI" to Regex("\\bupi\\b", RegexOption.IGNORE_CASE),
        "IMPS" to Regex("\\bimps\\b", RegexOption.IGNORE_CASE),
        "NEFT" to Regex("\\bneft\\b", RegexOption.IGNORE_CASE),
        "RTGS" to Regex("\\brtgs\\b", RegexOption.IGNORE_CASE),
        "ATM" to Regex("\\batm\\b", RegexOption.IGNORE_CASE),
        "AutoPay" to Regex("\\b(?:autopay|auto[- ]?pay|e-?mandate|nach|ecs)\\b", RegexOption.IGNORE_CASE),
        "EMI" to Regex("\\bemi\\b", RegexOption.IGNORE_CASE)
    )

    // Merchant / counterparty patterns
    private val debitMerchantPatterns = listOf(
        Regex("\\b(?:via\\s+upi\\s+to|upi\\s+to|paid\\s+to|sent\\s+to|transferred\\s+to|towards|to\\s+vpa)\\s+([^.,;\\n]{2,40})", RegexOption.IGNORE_CASE),
        Regex("\\b(?:at|merchant)\\s+([A-Za-z0-9@][A-Za-z0-9&._*'\\-/ ]{1,36})", RegexOption.IGNORE_CASE),
        Regex("\\bto\\s+([A-Za-z0-9@][A-Za-z0-9&._*'\\-/ ]{1,36})", RegexOption.IGNORE_CASE),
        Regex("\\binfo\\s*[:\\-]\\s*([^.,;\\n]{2,40})", RegexOption.IGNORE_CASE)
    )
    private val creditCounterpartyPatterns = listOf(
        Regex("\\b(?:by|via)\\s+(?:neft|imps|rtgs|upi)\\s+(?:from|by)\\s+([^.,;\\n]{2,40})", RegexOption.IGNORE_CASE),
        Regex("\\bfrom\\s+([^.,;\\n]{2,40})", RegexOption.IGNORE_CASE),
        Regex("\\bby\\s+([^.,;\\n]{2,40})", RegexOption.IGNORE_CASE),
        Regex("\\binfo\\s*[:\\-]\\s*([^.,;\\n]{2,40})", RegexOption.IGNORE_CASE)
    )
    private val counterpartyStopRegex = Regex(
        pattern = "\\s+(?:on\\s+\\d|on\\s+[a-z]{3}|avl\\b|avail\\b|available\\b|bal\\b|ref\\b|utr\\b|upi\\s*ref|txn\\b|if\\s+not|not\\s+you|call\\b|sms\\b|for\\s+any|via\\s+|using\\s+|with\\s+ref|ending\\b).*$",
        option = RegexOption.IGNORE_CASE
    )
    private val genericCounterparties = setOf(
        "your", "the", "a/c", "ac", "acct", "account", "card", "bank", "you", "this", "an", "a",
        "complete", "verify", "login", "netbanking", "upi", "imps", "neft", "rtgs"
    )

    // UPI / UTR / RRN reference code extractors
    private val upiRefRegex = Regex(
        pattern = "\\b(utr|upi\\s*ref(?:\\s*no\\.?)?|rrn|ref(?:\\s*no\\.?|\\s*id|#)?|txn\\s*(?:id|ref))\\s*[:\\-#]?\\s*([A-Za-z0-9]{6,22})\\b",
        option = RegexOption.IGNORE_CASE
    )

    // OTP metadata patterns
    private val otpValidityRegex = Regex(
        pattern = "\\b(?:valid(?:ity)?\\s+(?:for|is|:)?|expires?\\s+in|expiring\\s+in)\\s*([0-9]{1,3})\\s*(min(?:ute)?s?|mins|sec(?:ond)?s?|secs|hr(?:s|ours?)?)\\b",
        option = RegexOption.IGNORE_CASE
    )
    private val otpPurposePatterns = listOf(
        Regex("\\b(?:otp|one[- ]time\\s+(?:password|passcode)|verification\\s+code|security\\s+code|login\\s+code|passcode)\\s+(?:for|to)\\s+([^.,;\\n]{2,36}?)\\s*(?:is|:|-|=|\\.|\\bvalid\\b|\\bdo\\s+not\\b|\\bnever\\b|$)", RegexOption.IGNORE_CASE),
        Regex("\\b(?:is\\s+(?:your|the)\\s+(?:[\\w-]+\\s+){0,2}(?:otp|verification\\s+code|security\\s+code|login\\s+code|passcode))\\s+(?:for|to)\\s+([^.,;\\n]{2,36})", RegexOption.IGNORE_CASE)
    )

    // Travel, Movie, Delivery, Appointment extra extractors
    private val routeRegex = Regex("\\bfrom\\s+([A-Z]{3,4})\\s+to\\s+([A-Z]{3,4})\\b")
    private val flightRouteRegex = Regex("\\b([A-Z]{3})\\s*(?:to|->|→|-)\\s*([A-Z]{3})\\b")
    private val trainNoRegex = Regex("\\btrain\\s*(?:no\\.?|number|#)?\\s*([0-9]{4,5})\\b", RegexOption.IGNORE_CASE)
    private val flightNoRegex = Regex("\\b([A-Z0-9]{2}[-\\s]?[0-9]{2,4})\\b")
    private val coachSeatRegex = Regex("\\bcoach\\s+([A-Z0-9]+)[,\\s/]+(?:seat|berth)\\s+([A-Z0-9]+)\\b", RegexOption.IGNORE_CASE)
    private val seatOnlyRegex = Regex("\\bseat\\s*(?:no\\.?|#|:)?\\s*([A-Z][0-9]{1,3}|[0-9]{1,3}[A-Z]?)\\b", RegexOption.IGNORE_CASE)
    private val movieVenueRegex = Regex("(?:am|pm|[0-2][0-9]:[0-5][0-9])\\s*,\\s*([^.,\\n]{3,34})", RegexOption.IGNORE_CASE)
    private val deliveryEtaRegex = Regex("\\b((?:today|tomorrow)\\s+(?:by|before|between)\\s+[0-9]{1,2}(?::[0-5][0-9])?\\s*(?:am|pm)?|by\\s+[0-9]{1,2}(?::[0-5][0-9])?\\s*(?:am|pm))\\b", RegexOption.IGNORE_CASE)
    private val deliveryOtpRegex = Regex("\\b(?:otp|pin|code)\\s*(?:is|:|-)?\\s*([0-9]{4,8})\\b", RegexOption.IGNORE_CASE)
    private val billerBeforeBillRegex = Regex("\\byour\\s+([A-Za-z0-9& ]{2,28}?\\s+(?:broadband|electricity|power|gas|water|postpaid|mobile|credit\\s+card|wifi|dth|insurance|loan|emi))\\s+bill\\b", RegexOption.IGNORE_CASE)
    private val dialNumberRegex = Regex(
        pattern = "(?:\\+?91[\\s-]?)?([6-9][0-9]{9})\\b|\\b(1800[\\s-]?[0-9]{3}[\\s-]?[0-9]{4})\\b|\\b(0[1-9][0-9]{1,3}[\\s-][0-9]{6,8})\\b"
    )
    private val boilerplateTailRegex = Regex(
        pattern = "(?:\\s*\\.\\s*|\\s+)(?:not\\s+you\\?|if\\s+(?:not|this\\s+was\\s+not)|to\\s+report|to\\s+block|sms\\s+block|please\\s+call|call\\s+1800|for\\s+any\\s+quer|for\\s+assistance|download\\s+(?:the\\s+)?app|t&c\\s*apply|terms\\s+and\\s+conditions|do\\s+not\\s+share|never\\s+share|warm\\s+regards|https?://\\S+).*$",
        option = RegexOption.IGNORE_CASE
    )

    fun cleanSenderLabel(displayName: String, address: String): String {
        val cleanName = displayName.trim()
        val cleanAddr = address.trim()
        // Keep resolved contact names untouched
        if (cleanName.isNotEmpty() && cleanName != cleanAddr) return cleanName
        val match = dltHeaderRegex.matchEntire(cleanAddr)
        if (match != null) {
            return match.groupValues[1].uppercase(Locale.US)
        }
        return cleanName.ifBlank { cleanAddr.ifBlank { "SMS" } }
    }

    fun formatOtpForDisplay(rawOtp: String): String {
        val code = rawOtp.trim().replace(" ", "").replace("-", "")
        return when {
            code.length == 6 -> "${code.substring(0, 3)} ${code.substring(3, 6)}"
            code.length == 8 -> "${code.substring(0, 4)} ${code.substring(4, 8)}"
            else -> code
        }
    }

    fun extract(
        address: String,
        displayName: String,
        body: String,
        category: SmsCategory,
        otpCode: String?,
        parsedReminder: ParsedReminder? = null,
        referenceTimeMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault(),
        use24Hour: Boolean = false
    ): SmartNotificationSummary? {
        if (body.isBlank()) return null
        val sender = cleanSenderLabel(displayName, address)

        val effectiveReminder = parsedReminder ?: SmartReminderParser.parse(address, body, referenceTimeMillis, zoneId)
        val lower = body.lowercase(Locale.US)

        // 1. Delivery SMS containing a delivery OTP gets the richer DELIVERY card (Copy OTP + Call)
        if (!otpCode.isNullOrBlank()) {
            val isDeliveryOtp = effectiveReminder?.type == ReminderType.DELIVERY &&
                (lower.contains("delivery") || lower.contains("package") || lower.contains("courier") || lower.contains("shipment"))
            if (isDeliveryOtp && category != SmsCategory.PERSONAL && category != SmsCategory.PROMOTIONS && category != SmsCategory.BLOCKED) {
                return buildReminderBasedSummary(
                    sender = sender,
                    body = body,
                    reminder = effectiveReminder!!,
                    zoneId = zoneId,
                    use24Hour = use24Hour,
                    explicitOtp = otpCode
                )
            }
            return buildOtpSummary(sender, body, otpCode)
        }

        // Keep Personal chats and Promotional messages out of transactional card styling
        if (category == SmsCategory.PERSONAL || category == SmsCategory.PROMOTIONS || category == SmsCategory.BLOCKED) {
            return null
        }

        // 2. Actionable Bills, Travel, Movies, Deliveries, Appointments
        if (effectiveReminder != null) {
            val isBill = effectiveReminder.type == ReminderType.BILL && billDueRegex.containsMatchIn(body)
            if (isBill || effectiveReminder.type != ReminderType.BILL) {
                return buildReminderBasedSummary(
                    sender = sender,
                    body = body,
                    reminder = effectiveReminder,
                    zoneId = zoneId,
                    use24Hour = use24Hour
                )
            }
        }

        // 3. Financial alerts: Debit, Credit, Refund, Paid receipt, Standalone Balance
        val balanceMatch = balancePhraseRegex.find(body) ?: balanceSentenceRegex.find(body)
        val limitMatch = availableLimitRegex.find(body)
        val balanceRange = balanceMatch?.range
        val limitRange = limitMatch?.range

        val balanceAmount = balanceMatch?.let { formatCurrency(it.groupValues[1], it.groupValues[2]) }
        val limitAmount = limitMatch?.let { formatCurrency(it.groupValues[1], it.groupValues[2]) }

        val txnAmountMatch = currencyAmountRegex.findAll(body).firstOrNull { m ->
            val overlapsBalance = balanceRange != null && m.range.first >= balanceRange.first && m.range.last <= balanceRange.last
            val overlapsLimit = limitRange != null && m.range.first >= limitRange.first && m.range.last <= limitRange.last
            !overlapsBalance && !overlapsLimit
        }
        val txnAmount = txnAmountMatch?.let { formatCurrency(it.groupValues[1], it.groupValues[2]) }

        val accountInfo = extractAccountOrCard(body)
        val rail = detectRail(body)
        val refPair = extractUpiRef(body)

        val isBillPaid = billPaymentReceiptRegex.containsMatchIn(body)
        val isRefund = refundRegex.containsMatchIn(body)
        val isCredit = creditVerbRegex.containsMatchIn(body) && !isBillPaid
        val isDebit = debitVerbRegex.containsMatchIn(body)

        if (txnAmount != null && (isDebit || isCredit || isBillPaid)) {
            val kind = when {
                isCredit -> NotificationKind.CREDIT
                isBillPaid -> NotificationKind.TRANSACTION
                else -> NotificationKind.DEBIT
            }
            val badge = when {
                isRefund -> "REFUND"
                isCredit -> "CREDIT"
                isBillPaid -> "PAID"
                else -> "DEBIT"
            }
            val merchant = if (isCredit) {
                extractCounterparty(body, creditCounterpartyPatterns)
            } else {
                extractCounterparty(body, debitMerchantPatterns)
            }

            val displayHeadline = when (kind) {
                NotificationKind.DEBIT -> "-$txnAmount"
                NotificationKind.CREDIT -> "+$txnAmount"
                else -> txnAmount
            }
            val verbLabel = when {
                isRefund -> "refunded"
                isCredit -> "credited"
                isBillPaid -> "received"
                lower.contains("withdrawn") -> "withdrawn"
                lower.contains("spent") -> "spent"
                else -> "debited"
            }
            val suffix = when (kind) {
                NotificationKind.DEBIT -> if (lower.contains("withdrawn")) "ATM" else null
                NotificationKind.CREDIT -> null
                else -> verbLabel
            }

            val subtitleParts = buildList {
                merchant?.let { add(it) }
                rail?.let { add(it) }
                accountInfo?.let { add(it.second) }
            }
            val subtitle = subtitleParts.joinToString(" • ")
                .ifBlank { balanceAmount?.let { "Bal $it" } ?: limitAmount?.let { "Avail $it" } ?: sender }

            val detailRows = buildList {
                if (merchant != null) {
                    add((if (isCredit) "From" else "To") to merchant)
                }
                if (accountInfo != null || rail != null) {
                    val accText = listOfNotNull(accountInfo?.second, rail).joinToString(" • ")
                    add((accountInfo?.first ?: "Mode") to accText)
                }
                if (balanceAmount != null) {
                    add("Balance" to balanceAmount)
                } else if (limitAmount != null) {
                    add("Limit" to limitAmount)
                }
                if (refPair != null) {
                    add(refPair)
                }
            }

            val title = buildString {
                if (kind == NotificationKind.DEBIT || kind == NotificationKind.CREDIT) {
                    append(displayHeadline)
                } else {
                    append("$txnAmount $verbLabel")
                }
                if (merchant != null) append(" • $merchant")
            }
            val fallbackText = buildList {
                rail?.let { add(it) }
                accountInfo?.let { add(it.second) }
                if (balanceAmount != null) add("Bal $balanceAmount")
                else if (limitAmount != null) add("Avail $limitAmount")
                refPair?.let { add("${it.first} ${it.second}") }
            }.joinToString(" • ").ifBlank { stripBoilerplate(body) }

            val shareSummary = buildList {
                add("$txnAmount $verbLabel")
                merchant?.let { add((if (isCredit) "from " else "to ") + it) }
                rail?.let { add("via $it") }
                accountInfo?.let { add(it.second) }
                refPair?.let { add("${it.first}: ${it.second}") }
            }.joinToString(" • ")

            return SmartNotificationSummary(
                kind = kind,
                badgeLabel = badge,
                senderLabel = sender,
                headline = displayHeadline,
                headlineSuffix = suffix,
                subtitle = subtitle,
                detailRows = detailRows,
                fallbackTitle = title,
                fallbackText = fallbackText,
                primaryCopyValue = copyableAmount(txnAmount),
                primaryCopyLabel = "Amount",
                shareText = shareSummary
            )
        }

        // 4. Standalone Account Balance alert
        if (balanceAmount != null) {
            val asOf = balanceAsOnRegex.find(body)?.groupValues?.get(1)?.trim()
                ?.replace(Regex("\\s+"), " ")
            val subtitleParts = buildList {
                accountInfo?.let { add(it.second) }
                asOf?.let { add("as of $it") }
            }
            val subtitle = subtitleParts.joinToString(" • ").ifBlank { "Available balance" }
            val rows = buildList {
                accountInfo?.let { add(it.first to it.second) }
                asOf?.let { add("As of" to it) }
            }
            return SmartNotificationSummary(
                kind = NotificationKind.BALANCE,
                badgeLabel = "BALANCE",
                senderLabel = sender,
                headline = balanceAmount,
                headlineSuffix = "available",
                subtitle = subtitle,
                detailRows = rows,
                fallbackTitle = "Balance: $balanceAmount • $sender",
                fallbackText = subtitle,
                primaryCopyValue = copyableAmount(balanceAmount),
                primaryCopyLabel = "Balance"
            )
        }

        // 5. Fallback for other transactional SMS (trimmed of boilerplate tails)
        val cleaned = stripBoilerplate(body)
        if (cleaned.isBlank()) return null
        return SmartNotificationSummary(
            kind = NotificationKind.TRANSACTION,
            badgeLabel = "ALERT",
            senderLabel = sender,
            headline = sender,
            headlineSuffix = null,
            subtitle = cleaned,
            detailRows = listOf("Alert" to cleaned),
            fallbackTitle = sender,
            fallbackText = cleaned
        )
    }

    fun fromReminder(
        title: String,
        details: String,
        type: ReminderType,
        dueAtMillis: Long,
        amountText: String?,
        referenceCode: String?,
        sourceAddress: String?,
        zoneId: ZoneId = ZoneId.systemDefault(),
        use24Hour: Boolean = false
    ): SmartNotificationSummary {
        val sender = sourceAddress?.takeIf { it.isNotBlank() }?.let { cleanSenderLabel(it, it) } ?: "Reminder"
        val dueLabel = formatDueShort(dueAtMillis, zoneId, use24Hour)
        val kind = when (type) {
            ReminderType.BILL -> NotificationKind.BILL_DUE
            ReminderType.TRAVEL -> NotificationKind.TRAVEL
            ReminderType.MOVIE -> NotificationKind.MOVIE
            ReminderType.APPOINTMENT -> NotificationKind.APPOINTMENT
            ReminderType.DELIVERY -> NotificationKind.DELIVERY
            ReminderType.CUSTOM -> NotificationKind.REMINDER
        }
        val badge = when (type) {
            ReminderType.BILL -> "BILL DUE"
            ReminderType.TRAVEL -> when {
                details.lowercase(Locale.US).contains("flight") -> "FLIGHT"
                details.lowercase(Locale.US).contains("bus") -> "BUS"
                else -> "TRAIN"
            }
            ReminderType.MOVIE -> "MOVIE"
            ReminderType.APPOINTMENT -> "BOOKING"
            ReminderType.DELIVERY -> "DELIVERY"
            ReminderType.CUSTOM -> "REMINDER"
        }

        val route = extractRoute(details)
        val headline = when {
            type == ReminderType.BILL && !amountText.isNullOrBlank() -> amountText
            type == ReminderType.TRAVEL && route != null -> route
            else -> title.take(36)
        }
        val rows = buildList {
            if (dueLabel.isNotBlank()) add("Due" to dueLabel)
            if (!amountText.isNullOrBlank() && headline != amountText) add("Amount" to amountText)
            if (!referenceCode.isNullOrBlank()) {
                val refLabel = if (type == ReminderType.TRAVEL && details.lowercase(Locale.US).contains("pnr")) "PNR" else "Ref"
                add(refLabel to referenceCode)
            }
            val cleanedDetails = stripBoilerplate(details)
            if (cleanedDetails.isNotBlank() && type == ReminderType.CUSTOM) {
                add("Note" to cleanedDetails.take(72))
            }
        }
        val subtitle = buildList {
            if (headline != title) add(title.take(34))
            if (!referenceCode.isNullOrBlank() && type == ReminderType.TRAVEL) add("PNR $referenceCode")
            if (rows.isEmpty() && details.isNotBlank()) add(stripBoilerplate(details).take(48))
        }.joinToString(" • ").ifBlank { dueLabel }

        val reminderCopyVal = when {
            type == ReminderType.BILL && !amountText.isNullOrBlank() -> copyableAmount(amountText)
            type == ReminderType.TRAVEL && !referenceCode.isNullOrBlank() -> referenceCode
            else -> null
        }
        val reminderCopyLabel = when {
            type == ReminderType.BILL && !amountText.isNullOrBlank() -> "Amount"
            type == ReminderType.TRAVEL && !referenceCode.isNullOrBlank() -> "PNR"
            else -> null
        }

        return SmartNotificationSummary(
            kind = kind,
            badgeLabel = badge,
            senderLabel = sender,
            headline = headline,
            headlineSuffix = dueLabel.takeIf { it.isNotBlank() },
            subtitle = subtitle,
            detailRows = rows,
            fallbackTitle = "$badge: $headline",
            fallbackText = listOfNotNull(dueLabel.takeIf { it.isNotBlank() }, subtitle.takeIf { it.isNotBlank() }).joinToString(" • "),
            primaryCopyValue = reminderCopyVal,
            primaryCopyLabel = reminderCopyLabel,
            eventStartMillis = dueAtMillis.takeIf { it > 0L },
            eventTitle = title
        )
    }

    private fun buildOtpSummary(sender: String, body: String, otpCode: String): SmartNotificationSummary {
        val displayOtp = formatOtpForDisplay(otpCode)
        val validity = otpValidityRegex.find(body)?.let { m ->
            val num = m.groupValues[1]
            val unitRaw = m.groupValues[2].lowercase(Locale.US)
            val unit = when {
                unitRaw.startsWith("min") -> "min"
                unitRaw.startsWith("sec") -> "sec"
                unitRaw.startsWith("hr") || unitRaw.startsWith("hour") -> "hr"
                else -> unitRaw
            }
            "Valid $num $unit"
        }

        val purpose = otpPurposePatterns.firstNotNullOfOrNull { regex ->
            regex.find(body)?.groupValues?.get(1)
                ?.trim()
                ?.trimEnd('.', ',', ':', '-')
                ?.takeIf { it.length in 3..34 }
        }?.replace(Regex("\\s+"), " ")
            ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }

        // Payment OTPs often include amount + merchant + card
        val amt = currencyAmountRegex.find(body)?.let { formatCurrency(it.groupValues[1], it.groupValues[2]) }
        val merchant = if (amt != null) extractCounterparty(body, debitMerchantPatterns) else null
        val accountInfo = extractAccountOrCard(body)

        val subtitle = when {
            amt != null && merchant != null -> "$amt • $merchant"
            amt != null -> "Payment of $amt"
            purpose != null -> purpose
            else -> "$sender verification code"
        }

        val rows = buildList {
            if (amt != null) add("Amount" to amt)
            if (merchant != null) add("Merchant" to merchant)
            if (accountInfo != null) add(accountInfo.first to accountInfo.second)
            if (purpose != null && amt == null) add("For" to purpose)
        }

        val fallbackTitle = "OTP: $otpCode • $sender"
        val fallbackText = buildList {
            add(subtitle)
            validity?.let { add(it) }
        }.joinToString(" • ")

        return SmartNotificationSummary(
            kind = NotificationKind.OTP,
            badgeLabel = "OTP",
            senderLabel = sender,
            headline = displayOtp,
            headlineSuffix = validity,
            subtitle = subtitle,
            detailRows = rows,
            fallbackTitle = fallbackTitle,
            fallbackText = fallbackText,
            isMonospaceHeadline = true,
            primaryCopyValue = otpCode,
            primaryCopyLabel = "OTP"
        )
    }

    private fun buildReminderBasedSummary(
        sender: String,
        body: String,
        reminder: ParsedReminder,
        zoneId: ZoneId,
        use24Hour: Boolean,
        explicitOtp: String? = null
    ): SmartNotificationSummary {
        val lower = body.lowercase(Locale.US)
        val dueLabel = formatDueShort(reminder.dueAtMillis, zoneId, use24Hour)

        return when (reminder.type) {
            ReminderType.BILL -> {
                val biller = billerBeforeBillRegex.find(body)?.groupValues?.get(1)?.trim()
                    ?.replaceFirstChar { it.titlecase(Locale.US) }
                    ?: "$sender bill"
                val hasExplicitTime = Regex("\\b[0-2]?[0-9](?::[0-5][0-9]\\s*(?:am|pm)?|\\s*(?:am|pm))\\b", RegexOption.IGNORE_CASE)
                    .containsMatchIn(body)
                val billDueLabel = formatDueShort(reminder.dueAtMillis, zoneId, use24Hour, includeTime = hasExplicitTime)
                val headline = reminder.amountText ?: biller
                val suffix = if (reminder.amountText != null) "due $billDueLabel" else "due"
                val rows = buildList {
                    add("Biller" to biller)
                    reminder.amountText?.let { add("Amount" to it) }
                    add("Due" to billDueLabel)
                }
                SmartNotificationSummary(
                    kind = NotificationKind.BILL_DUE,
                    badgeLabel = "BILL DUE",
                    senderLabel = sender,
                    headline = headline,
                    headlineSuffix = suffix,
                    subtitle = "$biller • Due $billDueLabel",
                    detailRows = rows,
                    fallbackTitle = if (reminder.amountText != null) "Bill due: ${reminder.amountText} • $sender" else "Bill due • $sender",
                    fallbackText = "$biller • Due $billDueLabel",
                    primaryCopyValue = reminder.amountText?.let { copyableAmount(it) },
                    primaryCopyLabel = if (reminder.amountText != null) "Amount" else null,
                    eventStartMillis = reminder.dueAtMillis.takeIf { it > 0L },
                    eventTitle = reminder.title
                )
            }

            ReminderType.TRAVEL -> {
                val isFlight = lower.contains("flight")
                val isBus = lower.contains("bus")
                val badge = when {
                    isFlight -> "FLIGHT"
                    isBus -> "BUS"
                    else -> "TRAIN"
                }
                val route = extractRoute(body)
                val trainNo = trainNoRegex.find(body)?.groupValues?.get(1)
                val flightNo = if (isFlight) flightNoRegex.find(body)?.groupValues?.get(1) else null
                val coachSeat = coachSeatRegex.find(body)?.let { "Coach ${it.groupValues[1]}, Seat ${it.groupValues[2]}" }
                    ?: seatOnlyRegex.find(body)?.let { "Seat ${it.groupValues[1]}" }

                val headline = route ?: flightNo?.let { "Flight $it" } ?: trainNo?.let { "Train $it" } ?: reminder.title
                val subtitle = buildList {
                    reminder.referenceCode?.let { add("PNR $it") }
                    coachSeat?.let { add(it) }
                    if (isEmpty()) add(dueLabel)
                }.joinToString(" • ")

                val rows = buildList {
                    add("When" to dueLabel)
                    reminder.referenceCode?.let { add("PNR" to it) }
                    trainNo?.let { add("Train" to it) }
                    flightNo?.let { add("Flight" to it) }
                    coachSeat?.let { add("Seat" to it) }
                }

                val calTitle = buildString {
                    append(if (isFlight) "Flight" else if (isBus) "Bus" else "Train")
                    if (flightNo != null) append(" $flightNo")
                    else if (trainNo != null) append(" $trainNo")
                    if (route != null) append(": $route")
                }

                SmartNotificationSummary(
                    kind = NotificationKind.TRAVEL,
                    badgeLabel = badge,
                    senderLabel = sender,
                    headline = headline,
                    headlineSuffix = dueLabel,
                    subtitle = subtitle,
                    detailRows = rows,
                    fallbackTitle = "$badge: $headline • $dueLabel",
                    fallbackText = subtitle,
                    primaryCopyValue = reminder.referenceCode,
                    primaryCopyLabel = if (reminder.referenceCode != null) {
                        if (isFlight && !lower.contains("pnr")) "Flight #" else "PNR"
                    } else null,
                    eventStartMillis = reminder.dueAtMillis.takeIf { it > 0L },
                    eventTitle = calTitle,
                    eventLocation = route
                )
            }

            ReminderType.MOVIE -> {
                val venue = movieVenueRegex.find(body)?.groupValues?.get(1)?.trim()
                val seat = seatOnlyRegex.find(body)?.groupValues?.get(1)?.let { "Seat $it" }
                val headline = venue ?: "Movie ticket"
                val subtitle = listOfNotNull(seat, sender).joinToString(" • ")
                val rows = buildList {
                    add("Show" to dueLabel)
                    venue?.let { add("Venue" to it) }
                    seat?.let { add("Seat" to it) }
                }
                val share = buildList {
                    add("Movie: $headline")
                    if (dueLabel.isNotBlank()) add(dueLabel)
                    seat?.let { add(it) }
                }.joinToString(" • ")
                SmartNotificationSummary(
                    kind = NotificationKind.MOVIE,
                    badgeLabel = "MOVIE",
                    senderLabel = sender,
                    headline = headline,
                    headlineSuffix = dueLabel,
                    subtitle = subtitle,
                    detailRows = rows,
                    fallbackTitle = "Movie: $headline • $dueLabel",
                    fallbackText = subtitle,
                    eventStartMillis = reminder.dueAtMillis.takeIf { it > 0L },
                    eventTitle = "Movie at $headline",
                    eventLocation = venue,
                    shareText = share
                )
            }

            ReminderType.DELIVERY -> {
                val status = when {
                    lower.contains("out for delivery") -> "Out for delivery"
                    lower.contains("delivered") -> "Delivered"
                    lower.contains("dispatched") || lower.contains("shipped") -> "Shipped"
                    else -> "Arriving soon"
                }
                val eta = deliveryEtaRegex.find(body)?.groupValues?.get(1)
                    ?.replaceFirstChar { it.titlecase(Locale.US) }
                    ?: dueLabel
                val delOtp = explicitOtp?.takeIf { it.isNotBlank() }
                    ?: deliveryOtpRegex.find(body)?.groupValues?.get(1)
                val dial = extractDialNumber(body)
                val rows = buildList {
                    add("Status" to status)
                    add("ETA" to eta)
                    if (delOtp != null) add("OTP" to delOtp)
                    else add("From" to sender)
                }
                SmartNotificationSummary(
                    kind = NotificationKind.DELIVERY,
                    badgeLabel = "DELIVERY",
                    senderLabel = sender,
                    headline = status,
                    headlineSuffix = eta,
                    subtitle = listOfNotNull(sender, delOtp?.let { "OTP $it" } ?: eta).joinToString(" • "),
                    detailRows = rows,
                    fallbackTitle = "$status • $sender",
                    fallbackText = listOfNotNull(eta, delOtp?.let { "OTP $it" }).joinToString(" • "),
                    primaryCopyValue = delOtp,
                    primaryCopyLabel = if (delOtp != null) "OTP" else null,
                    dialNumber = dial
                )
            }

            ReminderType.APPOINTMENT, ReminderType.CUSTOM -> {
                val label = if (lower.contains("check-in") || lower.contains("hotel")) "Check-in" else "Appointment"
                val cleaned = stripBoilerplate(body)
                val dial = extractDialNumber(body)
                SmartNotificationSummary(
                    kind = NotificationKind.APPOINTMENT,
                    badgeLabel = if (label == "Check-in") "CHECK-IN" else "APPT",
                    senderLabel = sender,
                    headline = "$label • $sender",
                    headlineSuffix = dueLabel,
                    subtitle = cleaned.take(56),
                    detailRows = listOf("When" to dueLabel, "Details" to cleaned.take(64)),
                    fallbackTitle = "$label • $sender",
                    fallbackText = "$dueLabel • ${cleaned.take(60)}",
                    eventStartMillis = reminder.dueAtMillis.takeIf { it > 0L },
                    eventTitle = "$label • $sender",
                    dialNumber = dial
                )
            }
        }
    }

    private fun extractUpiRef(body: String): Pair<String, String>? {
        val match = upiRefRegex.find(body) ?: return null
        val rawLabel = match.groupValues[1].lowercase(Locale.US)
        val value = match.groupValues[2].trim()
        if (value.length < 6) return null
        val label = when {
            rawLabel.contains("utr") -> "UTR"
            rawLabel.contains("upi") -> "UPI Ref"
            rawLabel.contains("rrn") -> "RRN"
            else -> "Ref"
        }
        return label to value
    }

    private fun extractDialNumber(body: String): String? {
        val match = dialNumberRegex.find(body) ?: return null
        val raw = listOf(match.groupValues[1], match.groupValues[2], match.groupValues[3])
            .firstOrNull { it.isNotBlank() } ?: return null
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 && digits.first() in '6'..'9' -> digits
            digits.length >= 10 -> digits
            else -> null
        }
    }

    private fun extractRoute(text: String): String? {
        routeRegex.find(text)?.let { return "${it.groupValues[1]} → ${it.groupValues[2]}" }
        flightRouteRegex.find(text)?.let { m ->
            val from = m.groupValues[1]
            val to = m.groupValues[2]
            if (from != to && from !in setOf("SMS", "OTP", "PNR", "INR", "USD", "EUR", "GBP", "EMI", "ATM", "UPI", "PAY")) {
                return "$from → $to"
            }
        }
        return null
    }

    private fun extractAccountOrCard(body: String): Pair<String, String>? {
        cardMaskRegex.find(body)?.let { m ->
            val kind = m.groupValues[1].trim().replace(Regex("\\s+"), " ")
            val label = when {
                kind.contains("credit", ignoreCase = true) -> "Credit Card"
                kind.contains("debit", ignoreCase = true) -> "Debit Card"
                else -> "Card"
            }
            return "Card" to "$label ••${m.groupValues[2]}"
        }
        accountMaskRegex.find(body)?.let { m ->
            val digits = m.groupValues[1].takeLast(4)
            return "Account" to "A/C ••$digits"
        }
        return null
    }

    private fun detectRail(body: String): String? =
        railPatterns.firstOrNull { (_, regex) -> regex.containsMatchIn(body) }?.first

    private fun extractCounterparty(body: String, patterns: List<Regex>): String? {
        for (regex in patterns) {
            for (match in regex.findAll(body)) {
                val raw = match.groupValues.getOrNull(1) ?: continue
                val trimmed = raw
                    .replace(counterpartyStopRegex, "")
                    .replace(Regex("[*]+"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .trimEnd('.', ',', '-', '/', ':', ';')
                if (trimmed.length < 2) continue
                val firstWord = trimmed.substringBefore(' ').lowercase(Locale.US)
                if (firstWord in genericCounterparties) continue
                return if (trimmed.length > 26) trimmed.take(25).trimEnd() + "…" else trimmed
            }
        }
        return null
    }

    private fun formatCurrency(rawCurrency: String, rawNumber: String): String {
        val symbol = when (rawCurrency.lowercase(Locale.US).trimEnd('.')) {
            "rs", "inr", "₹" -> "₹"
            "usd", "$" -> "$"
            "eur", "€" -> "€"
            "gbp", "£" -> "£"
            else -> rawCurrency.trim()
        }
        return "$symbol${rawNumber.trim()}"
    }

    private fun formatDueShort(
        dueAtMillis: Long,
        zoneId: ZoneId,
        use24Hour: Boolean,
        includeTime: Boolean = true
    ): String {
        if (dueAtMillis <= 0L) return ""
        val dt = Instant.ofEpochMilli(dueAtMillis).atZone(zoneId)
        val today = LocalDate.now(zoneId)
        val datePart = when (dt.toLocalDate()) {
            today -> "Today"
            today.plusDays(1) -> "Tomorrow"
            else -> dt.format(DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault()))
        }
        if (!includeTime) return datePart
        val timePattern = if (use24Hour) "HH:mm" else "h:mm a"
        return "$datePart, ${dt.format(DateTimeFormatter.ofPattern(timePattern, Locale.getDefault()))}"
    }

    fun copyableAmount(formattedAmount: String): String =
        formattedAmount.replace(Regex("[₹$€£,\\s]"), "").trim()

    fun stripBoilerplate(body: String): String {
        val singleLine = body.replace(Regex("\\s+"), " ").trim()
        val cut = singleLine.replace(boilerplateTailRegex, "").trim().trimEnd('.', ',', ';', '-')
        return cut.ifBlank { singleLine.take(120) }
    }
}
