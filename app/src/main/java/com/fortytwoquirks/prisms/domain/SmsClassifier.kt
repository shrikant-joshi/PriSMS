package com.fortytwoquirks.prisms.domain

object SmsClassifier {

    // Indian DLT header examples: VM-HDFCBK, AD-AMAZON-P, JX-AIRTEL-S, BP-IRCTCI-T, CP-GOVTIN-G
    private val dltHeaderRegex = Regex("^[A-Za-z]{2}-([A-Za-z0-9]{2,12})(?:-([PpSsTtGg]))?$")
    private val shortAlphaHeaderRegex = Regex("^[A-Za-z0-9]{3,11}$")
    private val phoneNumberRegex = Regex("^\\+?[0-9\\s-]{7,15}$")

    private val promotionalKeywords = listOf(
        "off", "% off", "flat rs", "flat ₹", "discount", "sale", "offer",
        "limited period", "limited time", "coupon", "promo code", "use code",
        "cashback", "shop now", "buy now", "order now", "deal", "voucher",
        "exclusive", "pre-approved", "apply now", "instant loan", "free gift",
        "hurry", "unsubscribe", "stop to opt out", "reply stop", "mega sale",
        "special price", "win ", "jackpot", "congratulations", "claim now",
        "flat ", "upto ", "up to ", "save up to", "t&c apply", "t&c*"
    )

    private val transactionalKeywords = listOf(
        "debited", "credited", "withdrawn", "deposited", "transaction", "txn",
        "upi", "imps", "neft", "rtgs", "a/c", "acct", "account", "avl bal",
        "available balance", "current balance", "bill due", "due date", "bill of",
        "invoice", "payment received", "payment of", "paid", "recharge successful",
        "plan expired", "expiring soon", "pnr", "ticket", "boarding", "flight",
        "train", "irctc", "booking confirmed", "reservation", "appointment",
        "delivered", "out for delivery", "dispatched", "shipped", "order confirmed",
        "statement", "emi", "salary", "refund", "alert:", "mandate", "autopay"
    )

    private val promoSenderHints = listOf(
        "deals", "offers", "promo", "shop", "sale", "win", "bet", "rummy", "loan", "mkt"
    )

    private val transactionalSenderHints = listOf(
        "bank", "hdfc", "icici", "sbi", "axis", "kotak", "pnb", "bob", "indus",
        "idfc", "yesbk", "paytm", "phonepe", "gpay", "bhim", "irctc", "airtel",
        "jio", "viind", "bsnl", "amazon", "flipkt", "fkrt", "swiggy", "zomato",
        "uber", "ola", "bludrt", "dlvr", "fedex", "indigo", "airind", "makemt",
        "bms", "gov", "epfo", "incometax", "uidai", "digilkr", "licind", "hdfcl"
    )

    fun classify(
        address: String,
        body: String,
        timestampMillis: Long = System.currentTimeMillis(),
        isKnownContact: Boolean = false,
        isBlocked: Boolean = false,
        manualOverride: SmsCategory? = null
    ): ClassificationResult {
        val reasons = mutableListOf<String>()
        val otpCode = OtpExtractor.extract(body)
        val isOtp = otpCode != null
        val reminder = if (!isBlocked && !isOtp) {
            SmartReminderParser.parse(address, body, timestampMillis)
        } else {
            null
        }

        if (isBlocked) {
            return ClassificationResult(
                category = SmsCategory.BLOCKED,
                isOtp = isOtp,
                otpCode = otpCode,
                parsedReminder = null,
                reasons = listOf("Sender is blocked")
            )
        }

        if (manualOverride != null) {
            return ClassificationResult(
                category = manualOverride,
                isOtp = isOtp,
                otpCode = otpCode,
                parsedReminder = reminder,
                reasons = listOf("Manual category override")
            )
        }

        // Known contacts always belong to Personal unless manually reassigned
        if (isKnownContact) {
            return ClassificationResult(
                category = SmsCategory.PERSONAL,
                isOtp = isOtp,
                otpCode = otpCode,
                parsedReminder = reminder,
                reasons = listOf("Sender is in contacts")
            )
        }

        // OTP messages always surface in Transactions for clarity
        if (isOtp) {
            return ClassificationResult(
                category = SmsCategory.TRANSACTIONS,
                isOtp = true,
                otpCode = otpCode,
                parsedReminder = null,
                reasons = listOf("Contains OTP verification code")
            )
        }

        val normalizedAddress = address.trim()
        val lowerBody = body.lowercase()
        val lowerAddress = normalizedAddress.lowercase()

        var promoScore = 0
        var txnScore = 0

        // 1. Check Indian DLT sender header suffix (-P promo, -S/-T/-G service/txn/gov)
        val dltMatch = dltHeaderRegex.matchEntire(normalizedAddress)
        if (dltMatch != null) {
            val suffix = dltMatch.groupValues.getOrNull(2)?.uppercase()
            when (suffix) {
                "P" -> {
                    promoScore += 5
                    reasons += "DLT promotional suffix (-P)"
                }
                "T", "G" -> {
                    txnScore += 5
                    reasons += "DLT transactional/gov suffix (-$suffix)"
                }
                "S" -> {
                    txnScore += 2
                    reasons += "DLT service suffix (-S)"
                }
            }
        }

        val isAlphanumericSender = dltMatch != null ||
            (shortAlphaHeaderRegex.matches(normalizedAddress) && normalizedAddress.any { it.isLetter() })
        val isPhoneLike = phoneNumberRegex.matches(normalizedAddress)

        // 2. Sender name hints
        if (promoSenderHints.any { lowerAddress.contains(it) }) {
            promoScore += 2
            reasons += "Promotional sender header hint"
        }
        if (transactionalSenderHints.any { lowerAddress.contains(it) }) {
            txnScore += 3
            reasons += "Known service/bank sender hint"
        }

        // 3. Body keyword scoring
        val matchedPromo = promotionalKeywords.filter { lowerBody.contains(it) }
        val matchedTxn = transactionalKeywords.filter { lowerBody.contains(it) }

        promoScore += matchedPromo.size * 2
        txnScore += matchedTxn.size * 2

        if (matchedPromo.isNotEmpty()) {
            reasons += "Promo keywords: ${matchedPromo.take(3).joinToString()}"
        }
        if (matchedTxn.isNotEmpty()) {
            reasons += "Txn keywords: ${matchedTxn.take(3).joinToString()}"
        }

        // Strong URL + marketing cue pushes toward Promotions
        val hasUrl = lowerBody.contains("http://") || lowerBody.contains("https://") || lowerBody.contains("bit.ly")
        if (hasUrl && matchedPromo.isNotEmpty()) {
            promoScore += 2
        }

        // Parsed actionable reminder strongly signals Transactions
        if (reminder != null) {
            txnScore += 4
            reasons += "Actionable ${reminder.type.label.lowercase()} details found"
        }

        val category = when {
            isPhoneLike && promoScore < 4 && txnScore < 4 -> {
                reasons += "Phone number without bulk cues -> Personal"
                SmsCategory.PERSONAL
            }
            promoScore >= txnScore && promoScore >= 2 -> SmsCategory.PROMOTIONS
            txnScore >= 2 -> SmsCategory.TRANSACTIONS
            isAlphanumericSender -> SmsCategory.PROMOTIONS
            else -> SmsCategory.PERSONAL
        }

        return ClassificationResult(
            category = category,
            isOtp = false,
            otpCode = null,
            parsedReminder = reminder,
            reasons = reasons
        )
    }
}
