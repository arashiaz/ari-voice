package com.arashiaz.arivoice

import org.junit.Assert.*
import org.junit.Test

class PersianNumbersTest {
    @Test fun numbers() {
        assertEquals(25, PersianNumbers.parseNumber("بیست و پنج"))
        assertEquals(12, PersianNumbers.parseNumber("۱۲"))
        assertEquals(45, PersianNumbers.parseNumber("forty five"))
        assertNull(PersianNumbers.parseNumber("سلام"))
    }

    @Test fun times() {
        assertEquals(PersianNumbers.ClockTime(7, 20), PersianNumbers.parseTime("هفت و بیست"))
        assertEquals(PersianNumbers.ClockTime(7, 45), PersianNumbers.parseTime("یک ربع به هشت"))
        assertEquals(PersianNumbers.ClockTime(13, 0), PersianNumbers.parseTime("ساعت ۱ ظهر"))
        assertEquals(PersianNumbers.ClockTime(0, 0), PersianNumbers.parseTime("۱۲ شب"))
        assertEquals(PersianNumbers.ClockTime(16, 0), PersianNumbers.parseTime("چهار بعد از ظهر"))
        assertEquals(PersianNumbers.ClockTime(23, 0), PersianNumbers.parseTime("بیست و سه"))
        assertEquals(PersianNumbers.ClockTime(10, 30), PersianNumbers.parseTime("ten thirty am"))
        assertNull(PersianNumbers.parseTime("فردا"))
    }

    @Test fun durations() {
        assertEquals(1800, PersianNumbers.parseDuration("نیم ساعت"))
        assertEquals(45, PersianNumbers.parseDuration("۴۵ ثانیه"))
        assertEquals(3900, PersianNumbers.parseDuration("یک ساعت و پنج دقیقه"))
        assertNull(PersianNumbers.parseDuration("کمی"))
    }

    @Test fun jalali() {
        assertEquals(JalaliDate.Date(1405, 10, 10), JalaliDate.fromGregorian(2026, 12, 31))
        assertEquals(JalaliDate.Date(1405, 1, 1), JalaliDate.fromGregorian(2026, 3, 21))
        assertEquals(JalaliDate.Date(1403, 12, 30), JalaliDate.fromGregorian(2025, 3, 20))
    }
}
