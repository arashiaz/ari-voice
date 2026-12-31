package com.arashiaz.arivoice

import org.junit.Assert.*
import org.junit.Test

class DeviceCommandParserTest {
    private fun p(text: String) = CommandParser.parse(text)

    @Test fun calls() {
        assertEquals(VoiceCommand.Call("مامان"), p("به مامان زنگ بزن"))
        assertEquals(VoiceCommand.Call("علی رضایی"), p("زنگ بزن به علی رضایی"))
        assertEquals(VoiceCommand.Call("علی"), p("با علی تماس بگیر"))
        assertEquals(VoiceCommand.Call("بابا"), p("یه زنگ به بابا بزن"))
        assertEquals(VoiceCommand.Call("۰۹۱۲۱۲۳۴۵۶۷"), p("شماره ۰۹۱۲۱۲۳۴۵۶۷ رو بگیر"))
        assertEquals(VoiceCommand.Call("john"), p("Call John"))
    }

    @Test fun sms() {
        assertEquals(VoiceCommand.Sms("علی", "دیر میام"), p("به علی پیامک بده که دیر میام"))
        assertEquals(VoiceCommand.Sms("سارا", "رسیدم"), p("به سارا پیام بفرست رسیدم"))
        assertEquals(VoiceCommand.Sms("علی", ""), p("به علی پیامک بده"))
        assertEquals(VoiceCommand.Sms("علی", "بهم زنگ بزن"), p("به علی پیام بده بهم زنگ بزن"))
        assertEquals(VoiceCommand.Sms("john", "I'm Late"), p("Text John saying I'm Late"))
        // No recipient: never guessed.
        assertNull(p("پیام را ارسال کن"))
    }

    @Test fun alarmsAndTimers() {
        assertEquals(VoiceCommand.SetAlarm(6, 0), p("هشدار بذار برای ساعت ۶ صبح"))
        assertEquals(VoiceCommand.SetAlarm(7, 30), p("ساعت هفت و نیم بیدارم کن"))
        assertEquals(VoiceCommand.SetAlarm(21, 15), p("آلارم ساعت ۹ و ربع شب"))
        assertEquals(VoiceCommand.SetAlarm(18, 30), p("set an alarm for 6:30 pm"))
        assertEquals(VoiceCommand.SetTimer(600), p("تایمر ۱۰ دقیقه"))
        assertEquals(VoiceCommand.SetTimer(5400), p("تایمر بذار برای یک ساعت و نیم"))
        assertEquals(VoiceCommand.SetTimer(300), p("پنج دقیقه تایمر بذار"))
        assertEquals(VoiceCommand.SetTimer(90), p("set a timer for 1 minute and 30 seconds"))
    }

    @Test fun phoneControls() {
        assertEquals(VoiceCommand.Flashlight(true), p("چراغ قوه رو روشن کن"))
        assertEquals(VoiceCommand.Flashlight(false), p("چراغ‌قوه خاموش"))
        assertEquals(VoiceCommand.Flashlight(true), p("turn on the flashlight"))
        assertEquals(VoiceCommand.Volume(VolumeAction.UP), p("صدا رو زیاد کن"))
        assertEquals(VoiceCommand.Volume(VolumeAction.MUTE), p("گوشی رو بی‌صدا کن"))
        assertEquals(VoiceCommand.TellTime, p("ساعت چنده؟"))
        assertEquals(VoiceCommand.TellDate, p("امروز چندمه"))
        assertEquals(VoiceCommand.Battery, p("چقدر شارژ دارم"))
        assertEquals(VoiceCommand.SettingsPanel(PanelKind.WIFI), p("وای فای رو روشن کن"))
        assertEquals(VoiceCommand.SettingsPanel(PanelKind.BLUETOOTH), p("بلوتوث"))
        assertEquals(VoiceCommand.Screenshot, p("اسکرین‌شات بگیر"))
        assertEquals(VoiceCommand.TakePhoto, p("عکس بگیر"))
        assertEquals(VoiceCommand.LockScreen, p("گوشی رو قفل کن"))
    }

    @Test fun existingCommandsUnchanged() {
        assertEquals(VoiceCommand.OpenApp("تلگرام"), p("باز کن تلگرام"))
        assertEquals(VoiceCommand.Search("هوا"), p("هوا را جستجو کن"))
        assertEquals(VoiceCommand.Scroll(true), p("اسکرول پایین"))
    }

    @Test fun goToAppOpensIt() {
        assertEquals(VoiceCommand.OpenApp("اینستاگرام"), p("برو اینستاگرام"))
        assertEquals(VoiceCommand.OpenApp("تلگرام"), p("برو تو تلگرام"))
        assertEquals(VoiceCommand.OpenApp("بله"), p("وارد بله شو"))
        assertEquals(VoiceCommand.OpenApp("تلگرام"), p("تلگرام باز کن"))
        assertEquals(VoiceCommand.Back, p("برو عقب"))
        assertEquals(VoiceCommand.Scroll(false), p("برو بالا"))
    }
}
