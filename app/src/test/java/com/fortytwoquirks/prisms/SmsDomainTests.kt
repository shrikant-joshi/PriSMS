package com.fortytwoquirks.prisms

import com.fortytwoquirks.prisms.domain.AvatarLabelHelper
import com.fortytwoquirks.prisms.domain.OtpExtractor
import com.fortytwoquirks.prisms.domain.ReminderType
import com.fortytwoquirks.prisms.domain.SmartReminderParser
import com.fortytwoquirks.prisms.domain.SmsCategory
import com.fortytwoquirks.prisms.domain.SmsClassifier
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
}
