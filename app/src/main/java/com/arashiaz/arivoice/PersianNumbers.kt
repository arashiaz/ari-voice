package com.arashiaz.arivoice

/**
 * Parses spoken Persian/English numbers, clock times and durations.
 * Pure Kotlin so it is fully covered by unit tests.
 */
object PersianNumbers {
    private val units = mapOf(
        "صفر" to 0, "یک" to 1, "یه" to 1, "دو" to 2, "سه" to 3, "چهار" to 4, "پنج" to 5,
        "شش" to 6, "شیش" to 6, "هفت" to 7, "هشت" to 8, "نه" to 9, "ده" to 10,
        "یازده" to 11, "دوازده" to 12, "سیزده" to 13, "چهارده" to 14, "پانزده" to 15, "پونزده" to 15,
        "شانزده" to 16, "شونزده" to 16, "هفده" to 17, "هیفده" to 17, "هجده" to 18, "هیجده" to 18,
        "نوزده" to 19, "zero" to 0, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10, "eleven" to 11,
        "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15, "sixteen" to 16,
        "seventeen" to 17, "eighteen" to 18, "nineteen" to 19, "a" to 1, "an" to 1
    )
    private val tens = mapOf(
        "بیست" to 20, "سی" to 30, "چهل" to 40, "پنجاه" to 50, "شصت" to 60, "هفتاد" to 70,
        "هشتاد" to 80, "نود" to 90, "twenty" to 20, "thirty" to 30, "forty" to 40, "fifty" to 50,
        "sixty" to 60, "seventy" to 70, "eighty" to 80, "ninety" to 90
    )
    private val hundreds = mapOf("صد" to 100, "یکصد" to 100, "hundred" to 100)

    /** Regex fragment matching one spoken number (digits or words). */
    val numberPattern: String by lazy {
        val words = (units.keys + tens.keys + hundreds.keys).sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) }
        "(?:[0-9]+|(?:$words)(?:(?: و | |-)(?:$words))*)"
    }

    /** An hour is one word or "بیست و یک..چهار", so "هفت و بیست" reads as 7:20, not 27. */
    private val hourPattern: String by lazy {
        val words = (units.keys + tens.keys).filter { it != "a" && it != "an" }
            .sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
        "(?:[0-9]{1,2}|بیست و (?:یک|یه|دو|سه|چهار)|$words)"
    }

    fun toLatinDigits(text: String): String = buildString(text.length) {
        for (c in text) append(when (c) {
            in '۰'..'۹' -> '0' + (c - '۰')
            in '٠'..'٩' -> '0' + (c - '٠')
            else -> c
        })
    }

    fun parseNumber(raw: String): Int? {
        val text = toLatinDigits(raw).trim().lowercase()
        if (text.isEmpty()) return null
        text.toIntOrNull()?.let { return it }
        val tokens = text.split(Regex("\\s+و\\s+|\\s+|-")).filter { it.isNotBlank() && it != "and" }
        if (tokens.isEmpty()) return null
        var total = 0
        var current = 0
        for (token in tokens) {
            when {
                token in hundreds -> current = (if (current == 0) 1 else current) * 100
                token in tens -> current += tens.getValue(token)
                token in units -> current += units.getValue(token)
                else -> return null
            }
        }
        total += current
        return total
    }

    data class ClockTime(val hour: Int, val minute: Int)

    /** "ساعت شش و نیم صبح", "۷:۱۵", "ten thirty pm", "یک ربع به هشت". */
    fun parseTime(raw: String): ClockTime? {
        var text = toLatinDigits(CommandParser.normalize(raw))
            .replace(Regex("^(?:ساعت|at|for)\\s+"), "").replace(" ساعت ", " ").trim()
        val period = when {
            Regex("(?:بعد از ظهر|بعدازظهر|عصر|\\bpm\\b|p\\.m\\.)").containsMatchIn(text) -> "pm"
            Regex("(?:شب|tonight|at night)").containsMatchIn(text) -> "night"
            Regex("ظهر|noon").containsMatchIn(text) -> "noon"
            Regex("(?:صبح|بامداد|\\bam\\b|a\\.m\\.|morning)").containsMatchIn(text) -> "am"
            else -> null
        }
        text = text.replace(Regex("بعد از ظهر|بعدازظهر|عصر|شب|ظهر|صبح|بامداد|\\bpm\\b|\\bam\\b|p\\.m\\.|a\\.m\\.|in the morning|morning|at night|tonight|noon|o'clock|o clock"), " ")
            .replace(Regex("\\s+"), " ").trim()
        var hour: Int
        var minute = 0
        val clock = Regex("^([0-9]{1,2})[:.٫]([0-9]{2})$").matchEntire(text)
        val quarterTo = Regex("^(?:یک |یه )?ربع (?:به|مونده به) ($numberPattern)$").matchEntire(text)
        when {
            clock != null -> {
                hour = clock.groupValues[1].toInt(); minute = clock.groupValues[2].toInt()
            }
            quarterTo != null -> {
                hour = (parseNumber(quarterTo.groupValues[1]) ?: return null) - 1
                if (hour < 0) hour = 23
                minute = 45
            }
            else -> {
                val m = Regex("^($hourPattern)(?: و (نیم|ربع|($numberPattern)(?: دقیقه)?))?(?: ($numberPattern))?$")
                    .matchEntire(text) ?: return null
                hour = parseNumber(m.groupValues[1]) ?: return null
                minute = when (m.groupValues[2]) {
                    "" -> m.groupValues[4].takeIf { it.isNotEmpty() }?.let { parseNumber(it) ?: return null } ?: 0
                    "نیم" -> 30
                    "ربع" -> 15
                    else -> parseNumber(m.groupValues[3]) ?: return null
                }
            }
        }
        // "ten thirty" style: a single spoken number like 1030 or "هفت سی" handled above.
        if (hour > 24 || minute > 59 || hour < 0 || minute < 0) return null
        hour = when (period) {
            "am" -> if (hour == 12) 0 else hour
            "pm" -> if (hour in 1..11) hour + 12 else hour
            "noon" -> if (hour in 1..5) hour + 12 else hour
            "night" -> when (hour) { 12 -> 0; in 6..11 -> hour + 12; else -> hour }
            else -> hour
        }
        if (hour == 24) hour = 0
        return ClockTime(hour, minute)
    }

    /** "ده دقیقه", "یک ساعت و نیم", "۳۰ ثانیه", "نیم ساعت", "5 minutes". Returns seconds. */
    fun parseDuration(raw: String): Int? {
        val text = toLatinDigits(CommandParser.normalize(raw)).replace(Regex("^(?:برای|for)\\s+"), "").trim()
        if (text in listOf("نیم ساعت", "half an hour", "half hour")) return 1800
        if (text in listOf("یک ربع", "یه ربع", "ربع ساعت", "quarter of an hour")) return 900
        val part = Regex("($numberPattern) (ساعت|hours?|دقیقه|minutes?|mins?|ثانیه|seconds?|secs?)(?: و نیم)?")
        var seconds = 0
        var consumed = text
        var found = false
        for (m in part.findAll(text)) {
            val n = parseNumber(m.groupValues[1]) ?: return null
            val unit = when {
                m.groupValues[2].startsWith("ساعت") || m.groupValues[2].startsWith("hour") -> 3600
                m.groupValues[2].startsWith("دقیقه") || m.groupValues[2].startsWith("min") -> 60
                else -> 1
            }
            seconds += n * unit
            if (m.value.endsWith(" و نیم")) seconds += unit / 2
            consumed = consumed.replace(m.value, "")
            found = true
        }
        if (!found) return null
        val rest = consumed.replace(Regex("(^|\\s)(?:و|and)(?=\\s|$)"), " ").trim()
        if (rest.isNotEmpty()) return null
        return seconds.takeIf { it in 1..86_400 }
    }
}
