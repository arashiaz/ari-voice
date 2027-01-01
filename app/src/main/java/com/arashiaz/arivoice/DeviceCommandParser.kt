package com.arashiaz.arivoice

/**
 * Phrases for phone-level commands (calls, SMS, alarms, flashlight, ...).
 * Runs before the app/search grammar so "به علی زنگ بزن" never becomes an app name.
 * Every pattern is anchored: an unrecognised sentence returns null, never a guess.
 */
internal object DeviceCommandParser {
    private val callVerbs = "(?:زنگ بزن|زنگ بزنم|تماس بگیر|تماس بگیرم|بزنگ)"
    private val smsWords = "(?:پیامک|اس ام اس|اس‌ام‌اس|sms|پیام)"
    private val smsVerbs = "(?:بده|بفرست|بزن|ارسال کن)"

    fun parse(s: String, original: String): VoiceCommand? {
        // SMS first: "به علی پیام بده بهم زنگ بزن" is a message, not a call.
        sms(s, original)?.let { return it }
        call(s)?.let { return it }
        alarm(s)?.let { return it }
        timer(s)?.let { return it }
        simple(s)?.let { return it }
        return null
    }

    private fun clean(target: String): String = target.trim()
        .removeSuffix(" را").removeSuffix(" رو").removePrefix("شماره ").trim()

    private fun call(s: String): VoiceCommand? {
        val patterns = listOf(
            Regex("^(?:یه |یک )?(?:زنگ|تماس) (?:به|با) (.+?)(?: بزن| بگیر)?$"),
            Regex("^به (.+?) (?:یه |یک )?$callVerbs$"),
            Regex("^با (.+?) تماس بگیر$"),
            Regex("^$callVerbs (?:به|با) (.+)$"),
            Regex("^شماره (.+?) (?:را |رو )?بگیر$"),
            Regex("^(?:call|phone|dial|ring) (.+)$")
        )
        for (pattern in patterns) {
            val target = pattern.matchEntire(s)?.groupValues?.get(1)?.let(::clean) ?: continue
            if (target.isNotBlank() && target.split(' ').size <= 5) return VoiceCommand.Call(target)
        }
        return null
    }

    private fun sms(s: String, original: String): VoiceCommand? {
        val patterns = listOf(
            // به علی پیامک بده که دیر میام / به علی پیام بفرست دیر میام
            Regex("^به (.+?) (?:یه |یک )?$smsWords $smsVerbs(?: که| بگو)?(?: (.+))?$"),
            // پیامک بده به علی که دیر میام
            Regex("^(?:یه |یک )?$smsWords $smsVerbs به (.+?)(?: که| بگو) (.+)$"),
            Regex("^(?:یه |یک )?$smsWords $smsVerbs به (.+)$"),
            Regex("^(?:text|message|send (?:a )?(?:text|sms|message) to) (.+?)(?: saying |: | that )(.+)$"),
            Regex("^(?:text|message|send (?:a )?(?:text|sms|message) to) (.+)$")
        )
        for (pattern in patterns) {
            val m = pattern.matchEntire(s) ?: continue
            val target = clean(m.groupValues[1])
            if (target.isBlank() || target.split(' ').size > 5) continue
            val body = m.groupValues.getOrNull(2).orEmpty().trim()
            // Keep the user's own casing for the message text when it is English.
            val originalBody = if (body.isNotEmpty() && body.any { it in 'a'..'z' }) {
                val index = original.lowercase().lastIndexOf(body)
                if (index >= 0) original.substring(index, index + body.length) else body
            } else body
            return VoiceCommand.Sms(target, originalBody)
        }
        return null
    }

    private fun alarm(s: String): VoiceCommand? {
        val patterns = listOf(
            Regex("^(?:یه |یک )?(?:هشدار|آلارم|زنگ ساعت)(?: بذار| بزار| بگذار| تنظیم کن)?(?: برای)? (.+?)(?: بذار| بزار| بگذار| تنظیم کن)?$"),
            Regex("^(.+?) (?:بیدارم کن|بیدار کن|هشدار بده|آلارم بذار|هشدار بذار)$"),
            Regex("^(?:set (?:an |the )?alarm(?: for| at)?|wake me up at|wake me at|alarm(?: for| at)?) (.+)$")
        )
        for (pattern in patterns) {
            val time = pattern.matchEntire(s)?.groupValues?.get(1) ?: continue
            PersianNumbers.parseTime(time)?.let { return VoiceCommand.SetAlarm(it.hour, it.minute) }
        }
        return null
    }

    private fun timer(s: String): VoiceCommand? {
        val patterns = listOf(
            Regex("^(?:یه |یک )?تایمر(?: بذار| بزار| بگذار| تنظیم کن)?(?: برای)? (.+?)(?: بذار| بزار| بگذار| تنظیم کن)?$"),
            Regex("^(.+?) تایمر(?: بذار| بزار| بگذار| تنظیم کن)$"),
            Regex("^(?:set (?:a |the )?timer(?: for)?|timer(?: for)?|start (?:a )?timer(?: for)?) (.+)$")
        )
        for (pattern in patterns) {
            val duration = pattern.matchEntire(s)?.groupValues?.get(1) ?: continue
            PersianNumbers.parseDuration(duration)?.let { return VoiceCommand.SetTimer(it) }
        }
        return null
    }

    private fun simple(s: String): VoiceCommand? {
        val t = s.replace(" را ", " ").replace(" رو ", " ")
        return when {
            Regex("^(?:چراغ قوه|چراغ‌قوه|فلش|نور گوشی|flashlight|torch)(?: گوشی)? (?:روشن|روشن کن|on)$").matches(t) ||
                t in listOf("turn on flashlight", "turn on the flashlight", "turn the flashlight on") -> VoiceCommand.Flashlight(true)
            Regex("^(?:چراغ قوه|چراغ‌قوه|فلش|نور گوشی|flashlight|torch)(?: گوشی)? (?:خاموش|خاموش کن|off)$").matches(t) ||
                t in listOf("turn off flashlight", "turn off the flashlight", "turn the flashlight off") -> VoiceCommand.Flashlight(false)

            t in listOf("صدا زیاد کن", "صدا بلند کن", "صدا زیاد", "صدا بیشتر کن", "صدای گوشی زیاد کن", "volume up", "turn up the volume", "louder") -> VoiceCommand.Volume(VolumeAction.UP)
            t in listOf("صدا کم کن", "صدا کم", "صدا یواش کن", "صدای گوشی کم کن", "volume down", "turn down the volume", "quieter") -> VoiceCommand.Volume(VolumeAction.DOWN)
            t in listOf("بی صدا کن", "بیصدا کن", "گوشی بی صدا کن", "صدا قطع کن", "mute", "mute the phone") -> VoiceCommand.Volume(VolumeAction.MUTE)
            t in listOf("صدا وصل کن", "از بی صدا دربیار", "unmute") -> VoiceCommand.Volume(VolumeAction.UNMUTE)

            t in listOf("ساعت چنده", "ساعت چند است", "ساعت چند", "الان ساعت چنده", "what time is it", "what's the time", "whats the time", "time") -> VoiceCommand.TellTime
            t in listOf("امروز چندمه", "امروز چندم است", "تاریخ امروز", "تاریخ امروز چیه", "امروز چه روزیه", "امروز چه روزی است", "چندمه", "what's the date", "whats the date", "what day is it", "today's date") -> VoiceCommand.TellDate
            t in listOf("شارژ باتری", "باتری چقدره", "چقدر شارژ دارم", "شارژ گوشی چقدره", "شارژ چقدره", "باتری", "battery", "battery level", "how much battery") -> VoiceCommand.Battery

            t in listOf("اسکرین شات بگیر", "اسکرین شات", "از صفحه عکس بگیر", "عکس از صفحه بگیر", "screenshot", "take a screenshot", "take screenshot") -> VoiceCommand.Screenshot
            t in listOf("عکس بگیر", "یه عکس بگیر", "یک عکس بگیر", "take a photo", "take a picture", "take photo") -> VoiceCommand.TakePhoto
            t in listOf("قفل کن", "گوشی قفل کن", "صفحه قفل کن", "lock", "lock screen", "lock the phone") -> VoiceCommand.LockScreen
            t in listOf("برنامه های اخیر", "برنامه‌های اخیر", "اپ های اخیر", "recent apps", "recents") -> VoiceCommand.Recents

            panelRegex("(?:وای فای|وایفای|wifi|wi-fi|wi fi)").matches(t) -> VoiceCommand.SettingsPanel(PanelKind.WIFI)
            panelRegex("(?:بلوتوث|bluetooth)").matches(t) -> VoiceCommand.SettingsPanel(PanelKind.BLUETOOTH)
            panelRegex("(?:اینترنت|دیتا|اینترنت همراه|mobile data|internet)").matches(t) -> VoiceCommand.SettingsPanel(PanelKind.INTERNET)
            panelRegex("(?:نور صفحه|روشنایی|brightness|display)").matches(t) -> VoiceCommand.SettingsPanel(PanelKind.DISPLAY)
            panelRegex("(?:مکان یاب|موقعیت مکانی|لوکیشن|جی پی اس|gps|location)").matches(t) -> VoiceCommand.SettingsPanel(PanelKind.LOCATION)
            panelRegex("(?:تنظیمات صدا|sound settings)").matches(t) -> VoiceCommand.SettingsPanel(PanelKind.SOUND)
            else -> null
        }
    }

    /** Android 10+ cannot toggle radios for apps, so "turn on Wi-Fi" opens its quick panel. */
    private fun panelRegex(subject: String) = Regex(
        "^(?:(?:تنظیمات|پنل) )?$subject(?: (?:روشن کن|خاموش کن|روشن|خاموش|باز کن|وصل کن|قطع کن|settings|on|off))?$|" +
            "^(?:turn (?:on|off)|open|enable|disable) (?:the )?$subject(?: settings)?$"
    )
}
