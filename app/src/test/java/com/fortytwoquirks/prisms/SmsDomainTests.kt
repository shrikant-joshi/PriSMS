package com.fortytwoquirks.prisms

import com.fortytwoquirks.prisms.domain.AvatarLabelHelper
import com.fortytwoquirks.prisms.domain.MessageLinkHelper
import com.fortytwoquirks.prisms.domain.NotificationKind
import com.fortytwoquirks.prisms.domain.OtpExtractor
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SimSelectionHelper
import com.fortytwoquirks.prisms.domain.SimSlotInfo
import com.fortytwoquirks.prisms.domain.SmartReminderParser
import com.fortytwoquirks.prisms.domain.SmsAddressHelper
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.SmsClassifier
import com.fortytwoquirks.prisms.domain.TransactionSummaryExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class SmsDomainTests {

    private val zone = ZoneId.of("Asia/Kolkata")
    private val refMillis = LocalDateTime.of(2026, 12, 23, 10, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    @Test
    fun otpExtractor_handlesCommonFormats() {
        assertEquals(
            "482913",
            OtpExtractor.extract("Your OTP for HDFC Bank NetBanking login is 482913. Do not share this OTP.")
        )
        assertEquals(
            "914205",
            OtpExtractor.extract("914205 is your verification code for Amazon.")
        )
        assertEquals(
            "773109",
            OtpExtractor.extract("G-773109 is your Google verification code.")
        )
        assertEquals(
            "582914",
            OtpExtractor.extract("Your one-time password (OTP) is 582-914. Valid for 5 minutes.")
        )
        assertEquals(
            "4421",
            OtpExtractor.extract("OTP: 4421 for UPI registration.")
        )
    }

    @Test
    fun otpExtractor_rejectsNonOtpMessages() {
        assertNull(OtpExtractor.extract("INR 12500.00 debited from A/C XX4321 on 23-12-26. Avl Bal: Rs. 48000."))
        assertNull(OtpExtractor.extract("Hey, meet me at 1830 near the metro gate!"))
        assertNull(OtpExtractor.extract("MEGA SALE! Flat 50% off with code SAVE50."))
    }

    @Test
    fun classifier_sortsPersonalTransactionsPromotionsAndBlocked() {
        val otp = SmsClassifier.classify(
            address = "VK-HDFCBK-S",
            body = "482913 is your OTP to complete your transaction. Never share it."
        )
        assertEquals(SmsCategory.TRANSACTIONS, otp.category)
        assertTrue(otp.isOtp)
        assertEquals("482913", otp.otpCode)

        val promo = SmsClassifier.classify(
            address = "AD-AMAZON-P",
            body = "MEGA SALE! Flat 60% off on electronics. Use code SAVE60. Shop now at https://amzn.in"
        )
        assertEquals(SmsCategory.PROMOTIONS, promo.category)
        assertFalse(promo.isOtp)

        val bankTxn = SmsClassifier.classify(
            address = "AD-ICICIB-T",
            body = "INR 2,450.00 debited from A/C XX9012 via UPI to Zomato. Avl Bal: INR 48,120.50."
        )
        assertEquals(SmsCategory.TRANSACTIONS, bankTxn.category)

        val personal = SmsClassifier.classify(
            address = "+91 98200 11223",
            body = "Are we still on for dinner tonight?",
            isKnownContact = true
        )
        assertEquals(SmsCategory.PERSONAL, personal.category)

        val blocked = SmsClassifier.classify(
            address = "AD-SPAM-P",
            body = "Win free jackpot prize now!",
            isBlocked = true
        )
        assertEquals(SmsCategory.BLOCKED, blocked.category)

        val override = SmsClassifier.classify(
            address = "AD-MYAPP-P",
            body = "Special offer just for you",
            manualOverride = SmsCategory.PERSONAL
        )
        assertEquals(SmsCategory.PERSONAL, override.category)
    }

    @Test
    fun smartReminderParser_extractsBillTravelMovieAndDelivery() {
        val bill = SmartReminderParser.parse(
            address = "JM-AIRTEL-S",
            body = "Your Airtel broadband bill of Rs. 1,178 is due on 05 Jan 2027. Pay before due date.",
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(bill)
        assertEquals(ReminderType.BILL, bill!!.type)
        assertEquals("₹1,178", bill.amountText)
        assertEquals(
            LocalDate.of(2027, 1, 5),
            java.time.Instant.ofEpochMilli(bill.dueAtMillis).atZone(zone).toLocalDate()
        )

        val train = SmartReminderParser.parse(
            address = "AX-IRCTCI-T",
            body = "PNR 4521897634 Train No 12952 confirmed for 29 Dec 2026 at 16:55 from MMCT to NDLS.",
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(train)
        assertEquals(ReminderType.TRAVEL, train!!.type)
        assertEquals("4521897634", train.referenceCode)
        assertEquals(
            LocalTime.of(16, 55),
            java.time.Instant.ofEpochMilli(train.dueAtMillis).atZone(zone).toLocalTime()
        )

        val movie = SmartReminderParser.parse(
            address = "BG-BMSHOW-S",
            body = "Movie ticket confirmed! BookMyShow showtime on 27 Dec at 07:30 PM, PVR Orion Mall.",
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(movie)
        assertEquals(ReminderType.MOVIE, movie!!.type)
        assertEquals(
            LocalTime.of(19, 30),
            java.time.Instant.ofEpochMilli(movie.dueAtMillis).atZone(zone).toLocalTime()
        )

        val delivery = SmartReminderParser.parse(
            address = "VM-AMAZON-S",
            body = "Your package is out for delivery today by 6 PM.",
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(delivery)
        assertEquals(ReminderType.DELIVERY, delivery!!.type)
    }

    @Test
    fun avatarLabelHelper_handlesShortCodesDltAndSpecialChars() {
        // Short codes & unsaved phone numbers -> "#"
        assertEquals("#", AvatarLabelHelper.compute("56161"))
        assertEquals("#", AvatarLabelHelper.compute("1909"))
        assertEquals("#", AvatarLabelHelper.compute("+91 98200 11223"))
        assertEquals("#", AvatarLabelHelper.compute("022-4567890"))

        // Indian DLT headers -> brand letters (not operator prefix)
        assertEquals("HD", AvatarLabelHelper.compute("VK-HDFCBK-S"))
        assertEquals("AM", AvatarLabelHelper.compute("AD-AMAZON-P"))
        assertEquals("IR", AvatarLabelHelper.compute("AX-IRCTCI-T"))

        // Contacts with leading special characters / emojis / punctuation
        assertEquals("R", AvatarLabelHelper.compute("~Rahul"))
        assertEquals("M", AvatarLabelHelper.compute("(Mom)"))
        assertEquals("A", AvatarLabelHelper.compute(".Alex"))
        assertEquals("S", AvatarLabelHelper.compute("★Support"))

        // Multi-word contacts & honorifics
        assertEquals("AS", AvatarLabelHelper.compute("Amit Sharma"))
        assertEquals("PN", AvatarLabelHelper.compute("Dr. Priya Nair"))
        assertEquals("?", AvatarLabelHelper.compute(""))
    }

    @Test
    fun signatureFormatter_appendsOnlyWhenEnabledAndAvoidsDuplicates() {
        val sig = com.fortytwoquirks.prisms.domain.SignatureFormatter
        assertEquals("Hello", sig.appendIfEnabled("Hello", enabled = false, signature = "— Shrikant"))
        assertEquals("Hello", sig.appendIfEnabled("Hello", enabled = true, signature = "   "))
        assertEquals("Hello\n— Shrikant", sig.appendIfEnabled("Hello", enabled = true, signature = "— Shrikant"))
        assertEquals("Hello\n— Shrikant", sig.appendIfEnabled("Hello\n— Shrikant", enabled = true, signature = "— Shrikant"))
        assertEquals("", sig.appendIfEnabled("   ", enabled = true, signature = "— Shrikant"))
    }

    @Test
    fun isPhoneNumberSender_excludesDltHeadersShortCodesAndTelemarketers() {
        assertTrue(SmsClassifier.isPhoneNumberSender("+91 98200 11223"))
        assertTrue(SmsClassifier.isPhoneNumberSender("9820011223"))
        assertTrue(SmsClassifier.isPhoneNumberSender("022-4567890"))
        assertFalse(SmsClassifier.isPhoneNumberSender("AD-HDFCBK-S"))
        assertFalse(SmsClassifier.isPhoneNumberSender("VM-AMAZON-P"))
        assertFalse(SmsClassifier.isPhoneNumberSender("HDFCBK"))
        assertFalse(SmsClassifier.isPhoneNumberSender("56161"))
        assertFalse(SmsClassifier.isPhoneNumberSender("1909"))
        assertFalse(SmsClassifier.isPhoneNumberSender("1409123456"))
        assertFalse(SmsClassifier.isPhoneNumberSender("+911409123456"))
        assertFalse(SmsClassifier.isPhoneNumberSender(""))
    }

    @Test
    fun transactionSummary_extractsOtpWithPurposeValidityAndPaymentInfo() {
        val loginOtp = TransactionSummaryExtractor.extract(
            address = "VK-HDFCBK-S",
            displayName = "VK-HDFCBK-S",
            body = "Your OTP for HDFC Bank NetBanking login is 482913. Do not share this OTP with anyone. Valid for 10 mins.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = "482913",
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(loginOtp)
        assertEquals(NotificationKind.OTP, loginOtp!!.kind)
        assertEquals("OTP", loginOtp.badgeLabel)
        assertEquals("HDFCBK", loginOtp.senderLabel)
        assertEquals("482 913", loginOtp.headline)
        assertEquals("Valid 10 min", loginOtp.headlineSuffix)
        assertTrue(loginOtp.isMonospaceHeadline)
        assertEquals("482913", loginOtp.primaryCopyValue)
        assertEquals("OTP", loginOtp.primaryCopyLabel)
        assertFalse(loginOtp.detailRows.any { it.first == "Expires" })
        assertFalse(loginOtp.subtitle.contains("Do not share", ignoreCase = true))

        val paymentOtp = TransactionSummaryExtractor.extract(
            address = "AD-HDFCBK-S",
            displayName = "AD-HDFCBK-S",
            body = "773109 is your OTP for transaction of INR 2,450.00 at Zomato on HDFC Card XX4321. Never share.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = "773109",
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(paymentOtp)
        assertEquals("773 109", paymentOtp!!.headline)
        assertTrue(paymentOtp.detailRows.any { it.first == "Amount" && it.second == "₹2,450.00" })
        assertTrue(paymentOtp.detailRows.any { it.first == "Merchant" && it.second == "Zomato" })
        assertTrue(paymentOtp.detailRows.any { it.first == "Card" && it.second.contains("4321") })
    }

    @Test
    fun transactionSummary_extractsDebitCreditRefundPaidAndCardSpent() {
        val debit = TransactionSummaryExtractor.extract(
            address = "AD-ICICIB-T",
            displayName = "AD-ICICIB-T",
            body = "INR 2,450.00 debited from A/C XX9012 via UPI to Zomato on 23-12-26. Avl Bal: INR 48,120.50. Not you? Call 18002586161.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(debit)
        assertEquals(NotificationKind.DEBIT, debit!!.kind)
        assertEquals("DEBIT", debit.badgeLabel)
        assertEquals("-₹2,450.00", debit.headline)
        assertNull(debit.headlineSuffix)
        assertTrue(debit.subtitle.contains("Zomato"))
        assertTrue(debit.subtitle.contains("UPI"))
        assertTrue(debit.detailRows.any { it.first == "Balance" && it.second == "₹48,120.50" })
        assertEquals("2450.00", debit.primaryCopyValue)
        assertEquals("Amount", debit.primaryCopyLabel)
        assertFalse(debit.fallbackText.contains("18002586161"))

        val creditCardSpent = TransactionSummaryExtractor.extract(
            address = "VK-HDFCBK-T",
            displayName = "VK-HDFCBK-T",
            body = "Your Credit Card XX4321 has been used for Rs. 1,299.00 at SWIGGY*ORDER on 25-12-26. Avl Lmt: Rs. 1,42,000.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(creditCardSpent)
        assertEquals(NotificationKind.DEBIT, creditCardSpent!!.kind)
        assertEquals("DEBIT", creditCardSpent.badgeLabel)
        assertEquals("-₹1,299.00", creditCardSpent.headline)
        assertNull(creditCardSpent.headlineSuffix)
        assertTrue(creditCardSpent.detailRows.any { it.first == "Limit" && it.second == "₹1,42,000" })

        val credit = TransactionSummaryExtractor.extract(
            address = "VK-HDFCBK-T",
            displayName = "VK-HDFCBK-T",
            body = "Alert: Your A/c XX1234 is credited with INR 85,000.00 on 25-Dec-26 by NEFT from ACME Corp. Avl Bal INR 1,12,450.00.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(credit)
        assertEquals(NotificationKind.CREDIT, credit!!.kind)
        assertEquals("CREDIT", credit.badgeLabel)
        assertEquals("+₹85,000.00", credit.headline)
        assertNull(credit.headlineSuffix)
        assertTrue(credit.detailRows.any { it.first == "From" && it.second.contains("ACME Corp") })
        assertTrue(credit.detailRows.any { it.first == "Balance" && it.second == "₹1,12,450.00" })

        val refund = TransactionSummaryExtractor.extract(
            address = "AD-HDFCBK-T",
            displayName = "AD-HDFCBK-T",
            body = "Rs. 549.00 refunded to your HDFC Card XX4321 by Amazon. Ref 123456.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(refund)
        assertEquals(NotificationKind.CREDIT, refund!!.kind)
        assertEquals("REFUND", refund.badgeLabel)
        assertEquals("+₹549.00", refund.headline)
        assertNull(refund.headlineSuffix)

        val billPaid = TransactionSummaryExtractor.extract(
            address = "AD-HDFCBK-T",
            displayName = "AD-HDFCBK-T",
            body = "Payment of Rs. 1,178 is received towards your Credit Card XX4321.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(billPaid)
        assertEquals("PAID", billPaid!!.badgeLabel)
        assertEquals("₹1,178", billPaid.headline)
    }

    @Test
    fun classifier_requiresCurrencyAmountForCreditAndDebitKeywords() {
        val casualCredit = SmsClassifier.classify(
            address = "+91 98200 11223",
            body = "Your photo has been credited to the event album."
        )
        assertEquals(SmsCategory.PERSONAL, casualCredit.category)

        val casualDebit = SmsClassifier.classify(
            address = "+91 98200 11223",
            body = "Please confirm your debit preference before Friday."
        )
        assertEquals(SmsCategory.PERSONAL, casualDebit.category)

        val realDebit = SmsClassifier.classify(
            address = "+91 98200 11223",
            body = "Rs. 500 debited for dinner split."
        )
        assertEquals(SmsCategory.PERSONAL, realDebit.category)

        val bankDebitNoAmount = SmsClassifier.classify(
            address = "9876543210",
            body = "Bonus credit points added to your profile!"
        )
        assertEquals(SmsCategory.PERSONAL, bankDebitNoAmount.category)

        val txnWithAmount = SmsClassifier.classify(
            address = "VK-NEWAPP-S",
            body = "Your wallet was credited with INR 250.00 today."
        )
        assertEquals(SmsCategory.TRANSACTIONS, txnWithAmount.category)

        val summaryNoAmount = TransactionSummaryExtractor.extract(
            address = "VK-NEWAPP-T",
            displayName = "NEWAPP",
            body = "Your credit preference has been updated successfully.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertTrue(summaryNoAmount == null || summaryNoAmount.kind == NotificationKind.TRANSACTION)
    }

    @Test
    fun transactionSummary_extractsBalancesAndMultipleCurrencies() {
        val bal1 = TransactionSummaryExtractor.extract(
            address = "AD-ICICIB-S",
            displayName = "AD-ICICIB-S",
            body = "Your A/c XX4321 balance as on 25-Dec-26 is Rs. 48,120.50. Download app to view statement.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(bal1)
        assertEquals(NotificationKind.BALANCE, bal1!!.kind)
        assertEquals("₹48,120.50", bal1.headline)
        assertTrue(bal1.subtitle.contains("••4321"))
        assertFalse(bal1.fallbackText.contains("Download app", ignoreCase = true))

        val bal2 = TransactionSummaryExtractor.extract(
            address = "VK-HDFCBK-S",
            displayName = "VK-HDFCBK-S",
            body = "Available balance in your HDFC Bank A/c XX1234 is INR 1,24,500.00.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(bal2)
        assertEquals(NotificationKind.BALANCE, bal2!!.kind)
        assertEquals("₹1,24,500.00", bal2.headline)

        val usdDebit = TransactionSummaryExtractor.extract(
            address = "CHASE",
            displayName = "CHASE",
            body = "USD 49.99 spent on Card XX1001 at Netflix.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(usdDebit)
        assertEquals("-$49.99", usdDebit!!.headline)
    }

    @Test
    fun transactionSummary_extractsBillsTravelMoviesDeliveryAndReminders() {
        val bill = TransactionSummaryExtractor.extract(
            address = "JM-AIRTEL-S",
            displayName = "JM-AIRTEL-S",
            body = "Your Airtel broadband bill of Rs. 1,178 is due on 05 Jan 2027. Pay before due date.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(bill)
        assertEquals(NotificationKind.BILL_DUE, bill!!.kind)
        assertEquals("₹1,178", bill.headline)
        assertTrue(bill.headlineSuffix!!.contains("05 Jan"))
        assertFalse(bill.headlineSuffix!!.contains("9:00"))

        val train = TransactionSummaryExtractor.extract(
            address = "AX-IRCTCI-T",
            displayName = "AX-IRCTCI-T",
            body = "PNR 4521897634 Train No 12952 confirmed for 29 Dec 2026 at 16:55 from MMCT to NDLS. Coach B4 Seat 22.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(train)
        assertEquals(NotificationKind.TRAVEL, train!!.kind)
        assertEquals("TRAIN", train.badgeLabel)
        assertEquals("MMCT → NDLS", train.headline)
        assertTrue(train.detailRows.any { it.first == "PNR" && it.second == "4521897634" })
        assertTrue(train.detailRows.any { it.first == "Seat" && it.second.contains("Coach B4") })
        assertEquals("4521897634", train.primaryCopyValue)
        assertEquals("PNR", train.primaryCopyLabel)
        assertNotNull(train.eventStartMillis)
        assertEquals("Train 12952: MMCT → NDLS", train.eventTitle)
        assertEquals("MMCT → NDLS", train.eventLocation)

        val movie = TransactionSummaryExtractor.extract(
            address = "BG-BMSHOW-S",
            displayName = "BG-BMSHOW-S",
            body = "Movie ticket confirmed! BookMyShow showtime on 27 Dec at 07:30 PM, PVR Orion Mall, Seat F12.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(movie)
        assertEquals(NotificationKind.MOVIE, movie!!.kind)
        assertEquals("PVR Orion Mall", movie.headline)
        assertTrue(movie.detailRows.any { it.first == "Seat" && it.second == "Seat F12" })

        val delivery = TransactionSummaryExtractor.extract(
            address = "VM-AMAZON-S",
            displayName = "VM-AMAZON-S",
            body = "Your package is out for delivery today by 6 PM.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNotNull(delivery)
        assertEquals(NotificationKind.DELIVERY, delivery!!.kind)
        assertEquals("Out for delivery", delivery.headline)

        val reminder = TransactionSummaryExtractor.fromReminder(
            title = "AIRTEL bill due (₹1,178)",
            details = "Your Airtel broadband bill of Rs. 1,178 is due on 05 Jan 2027.",
            type = ReminderType.BILL,
            dueAtMillis = refMillis + 86_400_000L,
            amountText = "₹1,178",
            referenceCode = null,
            sourceAddress = "JM-AIRTEL-S",
            zoneId = zone
        )
        assertEquals(NotificationKind.BILL_DUE, reminder.kind)
        assertEquals("BILL DUE", reminder.badgeLabel)
        assertEquals("₹1,178", reminder.headline)
        assertEquals("AIRTEL", reminder.senderLabel)
    }

    @Test
    fun transactionSummary_skipsPromotionsAndPersonalAndPreservesContacts() {
        val promo = TransactionSummaryExtractor.extract(
            address = "AD-SHOP-P",
            displayName = "AD-SHOP-P",
            body = "MEGA SALE! Win Rs. 5,000 cashback credited if you shop now at https://example.com",
            category = SmsCategory.PROMOTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNull(promo)

        val personal = TransactionSummaryExtractor.extract(
            address = "+91 98200 11223",
            displayName = "Rahul",
            body = "Hey, I sent you Rs. 500 earlier.",
            category = SmsCategory.PERSONAL,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )
        assertNull(personal)

        assertEquals("Rahul", TransactionSummaryExtractor.cleanSenderLabel("Rahul", "+91 98200 11223"))
        assertEquals("HDFCBK", TransactionSummaryExtractor.cleanSenderLabel("VK-HDFCBK-S", "VK-HDFCBK-S"))
    }

    @Test
    fun smsAddressHelper_matchesEquivalentPhoneNumbersAndHeaders() {
        assertTrue(SmsAddressHelper.sameRecipient("+91 98200 11223", "9820011223"))
        assertTrue(SmsAddressHelper.sameRecipient("09820011223", "98200-11223"))
        assertTrue(SmsAddressHelper.sameRecipient("(982) 001-1223", "+919820011223"))
        assertTrue(SmsAddressHelper.sameRecipient("VK-HDFCBK-S", "vk-hdfcbk-s"))
        assertFalse(SmsAddressHelper.sameRecipient("+91 98200 11223", "+91 98200 11224"))
        assertFalse(SmsAddressHelper.sameRecipient("", "9820011223"))
    }

    @Test
    fun smsAddressHelper_validatesAndSanitizesSendableRecipients() {
        assertTrue(SmsAddressHelper.isValidSendAddress("+91 98200 11223"))
        assertTrue(SmsAddressHelper.isValidSendAddress("(982) 001-1223"))
        assertTrue(SmsAddressHelper.isValidSendAddress("121"))
        assertTrue(SmsAddressHelper.isValidSendAddress("1909"))
        assertTrue(SmsAddressHelper.isValidSendAddress("56161"))

        assertFalse(SmsAddressHelper.isValidSendAddress(""))
        assertFalse(SmsAddressHelper.isValidSendAddress("   "))
        assertFalse(SmsAddressHelper.isValidSendAddress("Unknown"))
        assertFalse(SmsAddressHelper.isValidSendAddress("unknown"))
        assertFalse(SmsAddressHelper.isValidSendAddress("HDFCBK"))
        assertFalse(SmsAddressHelper.isValidSendAddress("AD-HDFCBK-S"))
        assertFalse(SmsAddressHelper.isValidSendAddress("abc"))
        assertFalse(SmsAddressHelper.isValidSendAddress("+1+23456"))
        assertFalse(SmsAddressHelper.isValidSendAddress("12"))
        assertFalse(SmsAddressHelper.isValidSendAddress("1234567890123456"))

        assertEquals("+919820011223", SmsAddressHelper.sanitizeForSend("+91 (982) 001-1223"))
        assertEquals("56161", SmsAddressHelper.sanitizeForSend(" 56161 "))
    }

    @Test
    fun smsAddressHelper_estimatesGsm7AndUnicodeSegments() {
        assertEquals(Triple(0, 160, 1), SmsAddressHelper.estimateSmsSegments(""))
        assertEquals(Triple(160, 160, 1), SmsAddressHelper.estimateSmsSegments("a".repeat(160)))
        assertEquals(Triple(161, 306, 2), SmsAddressHelper.estimateSmsSegments("a".repeat(161)))
        assertEquals(Triple(307, 459, 3), SmsAddressHelper.estimateSmsSegments("a".repeat(307)))

        assertEquals(Triple(70, 70, 1), SmsAddressHelper.estimateSmsSegments("नमस्ते".repeat(11) + "अआइई"))
        assertEquals(Triple(71, 134, 2), SmsAddressHelper.estimateSmsSegments("अ".repeat(71)))
    }

    @Test
    fun simSelectionHelper_prioritizesManualThenThreadHistoryThenDefaultThenSlot() {
        val sim1 = SimSlotInfo(subscriptionId = 10, slotIndex = 0, displayName = "SIM 1", carrierName = "Jio")
        val sim2 = SimSlotInfo(subscriptionId = 20, slotIndex = 1, displayName = "Work", carrierName = "Airtel")
        val sims = listOf(sim2, sim1)

        // 1. Manual override wins when active
        assertEquals(
            20,
            SimSelectionHelper.resolveSmartSubscriptionId(sims, listOf(10), defaultSmsSubId = 10, manualOverrideSubId = 20)
        )
        // 2. Inactive manual override falls back to latest active thread SIM
        assertEquals(
            10,
            SimSelectionHelper.resolveSmartSubscriptionId(sims, listOf(99, 10), defaultSmsSubId = 20, manualOverrideSubId = 88)
        )
        // 3. No active thread history falls back to default SMS SIM
        assertEquals(
            20,
            SimSelectionHelper.resolveSmartSubscriptionId(sims, listOf(99), defaultSmsSubId = 20)
        )
        // 4. No active default SMS SIM falls back to lowest slot index (sim1 = 10)
        assertEquals(
            10,
            SimSelectionHelper.resolveSmartSubscriptionId(sims, emptyList(), defaultSmsSubId = 99)
        )
        // 5. Empty SIM list returns null
        assertNull(SimSelectionHelper.resolveSmartSubscriptionId(emptyList(), listOf(10), defaultSmsSubId = 20))

        // Compact labels
        assertEquals("SIM 1 · Jio", SimSelectionHelper.shortLabel(sim1))
        assertEquals("SIM 2 · Airtel", SimSelectionHelper.shortLabel(sim2))
        assertEquals(
            "SIM 1",
            SimSelectionHelper.shortLabel(SimSlotInfo(1, 0, "SIM 1", "No Service"))
        )
    }

    @Test
    fun messageLinkHelper_detectsUrlsAndAvoidsFalsePositives() {
        val sample = "Track at https://amzn.in/d/abc123. Also visit www.prisms.app, or bit.ly/3xY! Pay Rs. 1,178 to Dr. Priya or mail hi@example.com."
        val links = MessageLinkHelper.findLinks(sample)
        assertEquals(3, links.size)
        assertEquals("https://amzn.in/d/abc123", links[0].url)
        assertEquals("https://amzn.in/d/abc123", sample.substring(links[0].start, links[0].end))
        assertEquals("https://www.prisms.app", links[1].url)
        assertEquals("www.prisms.app", sample.substring(links[1].start, links[1].end))
        assertEquals("https://bit.ly/3xY", links[2].url)
        assertEquals("bit.ly/3xY", sample.substring(links[2].start, links[2].end))

        assertTrue(MessageLinkHelper.findLinks("Amount Rs. 500.50 due on 28/12. Call Dr. Nair.").isEmpty())
    }

    @Test
    fun transactionSummary_phase2ExtractsRefShareCalendarOtpAndDial() {
        val debit = TransactionSummaryExtractor.extract(
            address = "AD-ICICIB-T",
            displayName = "AD-ICICIB-T",
            body = "INR 2,450.00 debited from A/C XX9012 via UPI to Zomato on 25-12-26. UPI Ref 436190823412. Avl Bal: INR 48,120.50.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )!!
        assertTrue(debit.detailRows.any { it.first == "UPI Ref" && it.second == "436190823412" })
        assertNotNull(debit.shareText)
        assertTrue(debit.shareText!!.contains("436190823412"))

        val credit = TransactionSummaryExtractor.extract(
            address = "VK-HDFCBK-T",
            displayName = "VK-HDFCBK-T",
            body = "Your A/c XX1234 is credited with INR 85,000.00 by NEFT from ACME Corp. UTR HDFCN26123456. Avl Bal INR 1,12,450.00.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )!!
        assertTrue(credit.detailRows.any { it.first == "UTR" && it.second == "HDFCN26123456" })
        assertNotNull(credit.shareText)

        val movie = TransactionSummaryExtractor.extract(
            address = "BG-BMSHOW-S",
            displayName = "BG-BMSHOW-S",
            body = "Movie ticket confirmed! BookMyShow showtime on 30 Dec at 07:30 PM, PVR Orion Mall, Seat F12.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )!!
        assertEquals(NotificationKind.MOVIE, movie.kind)
        assertNotNull(movie.eventStartMillis)
        assertEquals("PVR Orion Mall", movie.eventLocation)
        assertTrue(movie.shareText!!.contains("Seat F12"))

        val deliveryOtp = TransactionSummaryExtractor.extract(
            address = "VM-AMAZON-S",
            displayName = "VM-AMAZON-S",
            body = "Your Amazon package is out for delivery today by 6 PM. Share OTP 4821 with agent at 9820011223.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = "4821",
            referenceTimeMillis = refMillis,
            zoneId = zone
        )!!
        assertEquals(NotificationKind.DELIVERY, deliveryOtp.kind)
        assertEquals("4821", deliveryOtp.primaryCopyValue)
        assertEquals("OTP", deliveryOtp.primaryCopyLabel)
        assertEquals("9820011223", deliveryOtp.dialNumber)

        val appt = TransactionSummaryExtractor.extract(
            address = "VK-APOLLO-S",
            displayName = "VK-APOLLO-S",
            body = "Reminder: Appointment with Dr. Nair confirmed for 30 Dec at 11:00 AM. Call 080-45678901 to reschedule.",
            category = SmsCategory.TRANSACTIONS,
            otpCode = null,
            referenceTimeMillis = refMillis,
            zoneId = zone
        )!!
        assertEquals(NotificationKind.APPOINTMENT, appt.kind)
        assertNotNull(appt.eventStartMillis)
        assertEquals("08045678901", appt.dialNumber)
    }
}
