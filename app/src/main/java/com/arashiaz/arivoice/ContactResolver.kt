package com.arashiaz.arivoice

import android.content.Context
import android.provider.ContactsContract

/** Finds phone numbers for a spoken name. Reads contacts only on the device; nothing is stored. */
object ContactResolver {
    data class Candidate(val name: String, val number: String, val score: Int)

    /** Spoken digits ("۰۹۱۲ ۱۲۳ ۴۵۶۷") become a dialable number; anything else is a name. */
    fun asPhoneNumber(target: String): String? {
        val digits = PersianNumbers.toLatinDigits(target).replace(Regex("[\\s\\-()]"), "")
        return digits.takeIf { Regex("^\\+?[0-9]{3,15}$").matches(it) }
    }

    fun score(spoken: String, contactName: String): Int {
        val a = CommandParser.normalize(spoken)
        val b = CommandParser.normalize(contactName)
        if (a.isBlank() || b.isBlank()) return 0
        if (a == b) return 100
        val words = b.split(' ')
        if (a.split(' ').all { it in words }) return 85
        return PhoneticKey.score(a, b)
    }

    fun find(context: Context, spoken: String): List<Candidate> {
        val best = mutableMapOf<String, Candidate>()
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER),
            null, null, null
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(0) ?: continue
                val number = cursor.getString(1) ?: continue
                val score = score(spoken, name)
                if (score == 0) continue
                val key = "$name|${number.filter { it.isDigit() }.takeLast(9)}"
                if ((best[key]?.score ?: -1) < score) best[key] = Candidate(name, number, score)
            }
        }
        return best.values.sortedWith(compareByDescending<Candidate> { it.score }.thenBy { it.name })
    }

    /**
     * The match to act on without asking: a single candidate that sounds right, or a top match that is
     * clearly better than the rest. Asking "which one?" with one option only annoys; a real tie still asks.
     */
    fun confident(candidates: List<Candidate>): Candidate? {
        unambiguous(candidates)?.let { return it }
        val top = candidates.firstOrNull() ?: return null
        val second = candidates.getOrNull(1)
        return when {
            second == null && top.score >= 70 -> top
            top.score >= 80 && second != null && top.score - second.score >= 15 -> top
            else -> null
        }
    }

    /** Only one exact match is safe to act on; everything else goes to a chooser. */
    fun unambiguous(candidates: List<Candidate>): Candidate? {
        val top = candidates.firstOrNull() ?: return null
        if (top.score < 100) return null
        return top.takeIf { candidates.count { it.score == 100 } == 1 }
    }
}
