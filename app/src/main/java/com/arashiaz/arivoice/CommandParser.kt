package com.arashiaz.arivoice

/** Deliberately deterministic: no command is sent to an external AI or executed as shell code. */
sealed interface VoiceCommand {
    data class Search(val query: String) : VoiceCommand
    data class OpenApp(val name: String) : VoiceCommand
    data class Tap(val label: String) : VoiceCommand
    data class Type(val text: String) : VoiceCommand
    /** Only finds a product/profile; it never selects items, orders, or pays. */
    data class FindInApp(val app: String, val query: String, val purchaseIntent: Boolean = false) : VoiceCommand
    data class ProfileInApp(val app: String, val username: String?) : VoiceCommand
    data class Media(val action: MediaAction) : VoiceCommand
    data class MediaInApp(val app: String, val action: MediaAction) : VoiceCommand
    data class Download(val url: String) : VoiceCommand
    data object DownloadPrompt : VoiceCommand
    data class Scroll(val down: Boolean) : VoiceCommand
    data object Back : VoiceCommand
    data object Home : VoiceCommand
    data object Notifications : VoiceCommand
    // Device commands that need no screen reading. Calls and SMS always show the target first.
    data class Call(val target: String) : VoiceCommand
    data class Sms(val target: String, val body: String) : VoiceCommand
    data class SetAlarm(val hour: Int, val minute: Int) : VoiceCommand
    data class SetTimer(val seconds: Int) : VoiceCommand
    data class Flashlight(val on: Boolean) : VoiceCommand
    data class Volume(val action: VolumeAction) : VoiceCommand
    data class SettingsPanel(val panel: PanelKind) : VoiceCommand
    data object TellTime : VoiceCommand
    data object TellDate : VoiceCommand
    data object Battery : VoiceCommand
    data object TakePhoto : VoiceCommand
    // Global actions performed by the accessibility service.
    data object Screenshot : VoiceCommand
    data object LockScreen : VoiceCommand
    data object Recents : VoiceCommand
}

enum class MediaAction { PLAY, PAUSE, NEXT, PREVIOUS }
enum class VolumeAction { UP, DOWN, MUTE, UNMUTE }
enum class PanelKind { WIFI, BLUETOOTH, INTERNET, DISPLAY, LOCATION, SOUND }

object CommandParser {
    fun normalize(text: String): String = text.lowercase()
        .replace('ي', 'ی').replace('ك', 'ک').replace('ة', 'ه').replace('ى', 'ی').replace('ۀ', 'ه')
        .replace('أ', 'ا').replace('إ', 'ا')
        .replace(Regex("[\\u064b-\\u065f\\u0670]"), "")
        .replace('\u200c', ' ').replace(Regex("\\s+"), " ").trim()

    fun parse(input: String): VoiceCommand? {
        val s = normalize(input).trimEnd('؟', '?', '.', '،')
        if (s.isBlank()) return null
        DeviceCommandParser.parse(s, input)?.let { return it }
        if (s in listOf("موزیک پخش کن", "موزیک رو پخش کن", "موزیک پلی کن", "آهنگ پلی کن", "آهنگ پخش کن", "موسیقی پخش کن", "پخش موزیک", "play music", "play song")) return VoiceCommand.Media(MediaAction.PLAY)
        if (s in listOf("موزیک رو قطع کن", "موزیک را قطع کن", "آهنگ رو قطع کن", "موزیک مکث", "pause music", "pause song")) return VoiceCommand.Media(MediaAction.PAUSE)
        if (s in listOf("آهنگ بعدی", "موزیک بعدی", "برو آهنگ بعدی", "next song", "next track")) return VoiceCommand.Media(MediaAction.NEXT)
        if (s in listOf("آهنگ قبلی", "موزیک قبلی", "previous song", "previous track")) return VoiceCommand.Media(MediaAction.PREVIOUS)
        Regex("^(?:دانلود کن|دانلود|download)\\s+(https://\\S+)$", RegexOption.IGNORE_CASE).matchEntire(input.trim())?.let {
            return VoiceCommand.Download(it.groupValues[1].trimEnd('.', '،', '؛'))
        }
        if (s == "دانلود کن" || s == "دانلود" || s == "download" ||
            s.startsWith("دانلود کن ") || s.startsWith("download ")) return VoiceCommand.DownloadPrompt
        // STT often drops the conjunction in mixed Persian/English sentences:
        // "برو اینستاگرام جستجو ardalan" must NOT become an app named "اینستاگرام جستجو ardalan".
        val withoutIntro = listOf("برو داخل ", "برو تو ", "برو به ", "باز کن ", "برو ", "توی ", "در ", "open ")
            .firstOrNull { s.startsWith(it) }?.let { s.removePrefix(it) } ?: s
        // Do not split "هوا را جستجو کن" into app="هوا را" and query="کن".
        Regex("^(.+?) (?:جستجو کن|جستجو(?! کن$)|سرچ کن|سرچ(?! کن$)|search for|search) (.+)$")
            .matchEntire(withoutIntro)?.let { match ->
                return inAppSearch(match.groupValues[1], match.groupValues[2])
            }
        Regex("^(.+?) پروفایل(?: (.+?))? (?:را |رو )?باز کن$")
            .matchEntire(withoutIntro)?.let { match ->
                return value(cleanAppName(match.groupValues[1])) {
                    VoiceCommand.ProfileInApp(it, match.groupValues[2].ifBlank { null })
                }
            }
        // Multi-step requests must be interpreted before generic "open app" commands.
        val compound = Regex("^(?:برو (?:تو |داخل |به )?|باز کن |open )(.*?)(?: و | and )(.*)$")
            .matchEntire(s) ?: Regex("^(.+?) برو و (.+)$").matchEntire(s)
        if (compound != null) {
            val app = compound.groupValues[1].trim()
            val task = compound.groupValues[2].trim()
            if (app.isNotEmpty()) {
                Regex("^پروفایل(?:\\s+(.+?))?\\s*(?:را|رو)?\\s*باز کن$").matchEntire(task)?.let {
                    return VoiceCommand.ProfileInApp(app, it.groupValues[1].ifBlank { null })
                }
                if (task == "پروفایل باز کن") return VoiceCommand.ProfileInApp(app, null)
                Regex("^پروفایل (.+?) (?:را |رو )?(?:جستجو کن|سرچ کن|پیدا کن)$")
                    .matchEntire(task)?.let { return VoiceCommand.ProfileInApp(app, it.groupValues[1]) }
                val buy = Regex("^(.+?)\\s+(?:را|رو)?\\s*بخر$").matchEntire(task)
                if (buy != null) return value(buy.groupValues[1]) { VoiceCommand.FindInApp(app, it, true) }
                val find = Regex("^(.+?)\\s+(?:را|رو)?\\s*(?:پیدا کن|جستجو کن|سرچ کن)$").matchEntire(task)
                if (find != null) return inAppSearch(app, find.groupValues[1])
                for (prefix in listOf("جستجو کن ", "جستجو ", "سرچ کن ", "سرچ ", "search for ", "search ", "find ")) {
                    if (task.startsWith(prefix)) return inAppSearch(app, task.removePrefix(prefix))
                }
                if (task.startsWith("open profile ")) return value(task.removePrefix("open profile ")) { VoiceCommand.ProfileInApp(app, it) }
                if (task in listOf("موزیک پخش کن", "موزیک پلی کن", "آهنگ پخش کن", "آهنگ پلی کن", "play music")) return VoiceCommand.MediaInApp(app, MediaAction.PLAY)
                if (task in listOf("موزیک رو قطع کن", "موزیک را قطع کن", "pause music")) return VoiceCommand.MediaInApp(app, MediaAction.PAUSE)
            }
            // Never reinterpret an unrecognized two-step command as an app name.
            return null
        }
        if (s in listOf("برو عقب", "برگرد", "برگشت", "عقب", "back", "go back")) return VoiceCommand.Back
        if (s in listOf("برو خانه", "صفحه اصلی", "خانه", "home", "go home")) return VoiceCommand.Home
        if (s in listOf("اعلان ها", "اعلان ها را باز کن", "نوتیفیکیشن ها", "notifications", "show notifications")) return VoiceCommand.Notifications
        if (s in listOf("اسکرول پایین", "برو پایین", "پایین برو", "صفحه را پایین ببر", "scroll down")) return VoiceCommand.Scroll(true)
        if (s in listOf("اسکرول بالا", "برو بالا", "بالا برو", "صفحه را بالا ببر", "scroll up")) return VoiceCommand.Scroll(false)

        for (prefix in listOf("جستجو کن ", "جستجوی ", "جستجو برای ", "سرچ کن ", "سرچ ", "گوگل کن ", "تو گوگل ", "در گوگل ", "search for ", "search ", "google ")) {
            if (s.startsWith(prefix)) return value(s.removePrefix(prefix)) { VoiceCommand.Search(it) }
        }
        Regex("^(.+?) (?:را|رو) جستجو کن$").matchEntire(s)?.let {
            return value(it.groupValues[1]) { query -> VoiceCommand.Search(query) }
        }
        // "برو اینستاگرام" / "برو تو تلگرام" / "وارد بله شو": navigation words were handled above.
        Regex("^(?:وارد|برو داخل|برو تو|برو به|برو|بیا تو|go to) (.+?)(?: شو)?$").matchEntire(s)?.let {
            val name = it.groupValues[1].removeSuffix(" app").trim()
            if (name.split(' ').size <= 4) return value(name) { app -> VoiceCommand.OpenApp(app) }
        }
        for (prefix in listOf("باز کن ", "بازکن ", "برنامه ", "اپلیکیشن ", "اجرای ", "اجرا کن ", "open the ", "launch ", "open ", "start ")) {
            if (s.startsWith(prefix)) {
                val name = s.removePrefix(prefix).removeSuffix(" app").removeSuffix(" application")
                return value(name) { VoiceCommand.OpenApp(it) }
            }
        }
        Regex("^(.+?) (?:را |رو )?(?:باز کن|بازش کن|بیار|اجرا کن)$").matchEntire(s)?.let {
            return value(it.groupValues[1]) { name -> VoiceCommand.OpenApp(name) }
        }
        for (prefix in listOf("روی ", "کلیک روی ", "گزینه ", "tap on ", "click on ", "tap ", "click ", "press ")) {
            if (s.startsWith(prefix)) {
                val label = s.removePrefix(prefix).removeSuffix(" را بزن").removeSuffix(" رو بزن")
                    .removeSuffix(" بزن").removeSuffix(" کلیک کن")
                return value(label) { VoiceCommand.Tap(it) }
            }
        }
        // Keep the user's original casing and punctuation in dictated text.
        val original = input.trim().replace('\u200c', ' ').replace('ي', 'ی').replace('ك', 'ک')
        val typed = Regex("^(?:بنویس|تایپ کن|متن|type|write|enter)\\s+(.+)$", RegexOption.IGNORE_CASE)
            .matchEntire(original)?.groupValues?.get(1)
        if (typed != null) {
            val text = typed.replace(Regex("\\s+(?:را|رو) بنویس$"), "")
            return value(text) { VoiceCommand.Type(it) }
        }
        return null
    }

    private fun cleanAppName(app: String): String = app.trim().removeSuffix(" و").trim()

    private fun inAppSearch(app: String, query: String): VoiceCommand? {
        val name = cleanAppName(app)
        val text = query.trim().removeSuffix(" را").removeSuffix(" رو").trim()
        if (name.isBlank() || text.isBlank()) return null
        val profile = Regex("^(?:پروفایل|profile) (.+)$").matchEntire(text)?.groupValues?.get(1)
        return if (profile != null) VoiceCommand.ProfileInApp(name, profile)
               else VoiceCommand.FindInApp(name, text)
    }

    private inline fun <T> value(value: String, create: (String) -> T): T? =
        value.trim().takeIf { it.isNotEmpty() }?.let(create)
}
