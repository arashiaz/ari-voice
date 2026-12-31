package com.arashiaz.arivoice

/**
 * Script-independent consonant skeleton, so "تلگرام", "Telegram" and the mixed
 * "اینستا gram" compare equal. Used only as a fallback after exact and alias matches.
 */
object PhoneticKey {
    private val persian = mapOf(
        'ب' to "b", 'پ' to "p", 'ت' to "t", 'ط' to "t", 'ث' to "s", 'س' to "s", 'ص' to "s",
        'ج' to "j", 'چ' to "C", 'ح' to "h", 'ه' to "h", 'خ' to "X", 'د' to "d", 'ذ' to "z",
        'ز' to "z", 'ض' to "z", 'ظ' to "z", 'ژ' to "Z", 'ر' to "r", 'ش' to "S", 'غ' to "G",
        'ق' to "G", 'ف' to "f", 'ک' to "k", 'گ' to "g", 'ل' to "l", 'م' to "m", 'ن' to "n",
        'و' to "v", 'ی' to "y"
    )

    fun of(text: String): String {
        val out = StringBuilder()
        for (word in CommandParser.normalize(text).split(' ').filter { it.isNotBlank() }) {
            val key = if (word.any { it in 'a'..'z' }) latin(word) else persianWord(word)
            out.append(key)
        }
        return collapse(out.toString())
    }

    private fun persianWord(word: String): String {
        val sb = StringBuilder()
        word.forEachIndexed { index, c ->
            val last = index == word.length - 1
            when {
                c == 'ا' || c == 'آ' || c == 'ع' || c == 'ء' || c == 'ئ' || c == 'أ' || c == 'ؤ' -> Unit
                // و and ی are vowels inside a word, consonants at its start.
                (c == 'و' || c == 'ی') && index > 0 -> Unit
                c == 'ه' && last && index > 0 -> Unit // silent final ه (e.g. بله)
                else -> persian[c]?.let { sb.append(it) } ?: if (c in 'a'..'z' || c in '0'..'9') sb.append(c) else Unit
            }
        }
        return sb.toString()
    }

    private fun latin(word: String): String {
        var w = word.filter { it in 'a'..'z' || it in '0'..'9' }
        w = w.replace("chr", "kr").replace("sch", "S").replace("sh", "S").replace("ch", "C")
            .replace("kh", "X").replace("gh", "G").replace("ph", "f").replace("th", "t")
            .replace("wh", "v").replace("ck", "k").replace("qu", "k")
            .replace(Regex("g(?=[iey])"), "j")
        val sb = StringBuilder()
        w.forEachIndexed { index, c ->
            when (c) {
                'a', 'e', 'i', 'o', 'u' -> Unit
                'y' -> if (index == 0) sb.append('y') else Unit
                'w' -> sb.append('v')
                'c', 'q' -> sb.append('k')
                'x' -> sb.append("ks")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }

    private fun collapse(key: String): String {
        val sb = StringBuilder()
        for (c in key) if (sb.isEmpty() || sb.last() != c) sb.append(c)
        return sb.toString()
    }

    fun distance(a: String, b: String): Int {
        val prev = IntArray(b.length + 1) { it }
        val cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
            }
            System.arraycopy(cur, 0, prev, 0, cur.size)
        }
        return prev[b.length]
    }

    /** 80 = same skeleton, 70 = one edit apart (long names only), 0 = no match. */
    fun score(spoken: String, label: String): Int {
        val a = of(spoken)
        val b = of(label)
        if (a.length < 2 || b.length < 2) return 0
        if (a == b) return 80
        if (minOf(a.length, b.length) >= 4 && distance(a, b) == 1) return 70
        return 0
    }
}
