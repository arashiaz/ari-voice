package com.arashiaz.arivoice

import org.junit.Assert.*
import org.junit.Test

class PhoneticKeyTest {
    @Test fun crossScriptNamesMatch() {
        assertEquals(PhoneticKey.of("Telegram"), PhoneticKey.of("تلگرام"))
        assertEquals(PhoneticKey.of("Instagram"), PhoneticKey.of("اینستاگرام"))
        assertEquals(PhoneticKey.of("YouTube"), PhoneticKey.of("یوتیوب"))
        assertEquals(PhoneticKey.of("WhatsApp"), PhoneticKey.of("واتساپ"))
        assertEquals(PhoneticKey.of("Spotify"), PhoneticKey.of("اسپاتیفای"))
        assertEquals(PhoneticKey.of("Digikala"), PhoneticKey.of("دیجی کالا"))
        assertEquals(PhoneticKey.of("Chrome"), PhoneticKey.of("کروم"))
    }

    @Test fun mixedLanguageSpeech() {
        assertEquals(PhoneticKey.of("Google Maps"), PhoneticKey.of("گوگل maps"))
        assertEquals(PhoneticKey.of("Instagram"), PhoneticKey.of("اینستا gram"))
        assertEquals(80, AppNameMatcher.score("اسنپ فود", "Snappfood"))
    }

    @Test fun noLooseGuesses() {
        assertEquals(0, PhoneticKey.score("گرام", "Instagram"))
        assertEquals(0, PhoneticKey.score("تلگرام", "Instagram"))
        assertEquals(0, AppNameMatcher.score("ایتا", "Telegram"))
    }

    @Test fun contacts() {
        assertEquals(100, ContactResolver.score("مامان", "مامان"))
        assertEquals(85, ContactResolver.score("علی", "علی رضایی"))
        assertEquals(80, ContactResolver.score("علی رضایی", "Ali Rezaei"))
        assertEquals("09121234567", ContactResolver.asPhoneNumber("۰۹۱۲ ۱۲۳ ۴۵۶۷"))
        assertNull(ContactResolver.asPhoneNumber("مامان"))
    }

    @Test fun confidentContactSkipsPointlessQuestions() {
        val c = { n: String, s: Int -> ContactResolver.Candidate(n, "0912", s) }
        assertEquals("Voice Mail", ContactResolver.confident(listOf(c("Voice Mail", 80)))?.name)
        assertEquals("khodam", ContactResolver.confident(listOf(c("khodam", 80), c("Khosro", 0 + 60)))?.name)
        assertNull(ContactResolver.confident(listOf(c("Ali Rezaei", 85), c("Ali Karimi", 85))))
        assertNull(ContactResolver.confident(listOf(c("Sara", 60))))
    }
}
