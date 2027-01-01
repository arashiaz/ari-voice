package com.arashiaz.arivoice

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Explicit, foreground-only model download; runs on a worker thread. No hidden network fallback.
 * A dropped connection (common on mobile data or VPN) resumes from the bytes already saved
 * with an HTTP Range request instead of failing or starting over.
 */
object ModelDownload {
    private const val ATTEMPTS = 6

    fun download(url: String, destination: File, limit: Long, cancelled: () -> Boolean,
                 progress: (Int) -> Unit, expectedSha256: String? = null) {
        require(URL(url).protocol == "https")
        destination.parentFile?.mkdirs()
        destination.delete()
        var total = -1L
        var lastError: Exception? = null
        try {
            for (attempt in 1..ATTEMPTS) {
                if (cancelled()) error("دانلود لغو شد")
                try {
                    total = fetch(url, destination, limit, cancelled, progress)
                    lastError = null
                    break
                } catch (e: IOException) {
                    lastError = e
                    if (attempt < ATTEMPTS) Thread.sleep(1_500L * attempt)
                }
            }
            lastError?.let { throw IOException("اتصال اینترنت چند بار قطع شد؛ دوباره تلاش کنید (${it.message})", it) }
            require(destination.length() > 1_024) { "مدل ناقص دانلود شد" }
            if (total > 0) require(destination.length() == total) { "دانلود ناقص است" }
            if (expectedSha256 != null) {
                require(sha256(destination).equals(expectedSha256, ignoreCase = true)) {
                    "اثر انگشت فایل مدل تطابق ندارد؛ فایل خراب یا جایگزین شده است"
                }
            }
        } catch (e: Exception) {
            destination.delete()
            throw e
        }
    }

    /** One connection: follows HTTPS redirects, appends to any partial file. Returns the full size, or -1. */
    private fun fetch(url: String, destination: File, limit: Long, cancelled: () -> Boolean,
                      progress: (Int) -> Unit): Long {
        var current = URL(url)
        for (redirect in 0..5) {
            val offset = destination.length()
            val connection = (current.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 20_000
                readTimeout = 40_000
                setRequestProperty("User-Agent", "ARI-VOICE/1.0")
                if (offset > 0) setRequestProperty("Range", "bytes=$offset-")
            }
            try {
                val code = connection.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location") ?: error("نشانی انتقال مدل نامعتبر است")
                    current = URL(current, location)
                    require(current.protocol == "https") { "انتقال به اتصال غیرامن مجاز نیست" }
                    continue
                }
                val append = offset > 0 && code == 206
                if (offset > 0 && code == 200) destination.delete() // Server ignored Range: start over.
                require(code == 200 || code == 206) { "پاسخ سرور مدل: $code" }
                val start = if (append) offset else 0L
                val remaining = connection.contentLengthLong
                val total = if (remaining >= 0) start + remaining else -1L
                require(total < 0 || total <= limit) { "فایل بزرگ‌تر از حد مجاز است" }
                var written = start
                var lastPercent = -1
                connection.inputStream.use { input ->
                    FileOutputStream(destination, append).buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            if (cancelled()) error("دانلود لغو شد")
                            val read = input.read(buffer)
                            if (read < 0) break
                            written += read
                            require(written <= limit) { "فایل بزرگ‌تر از حد مجاز است" }
                            output.write(buffer, 0, read)
                            if (total > 0) {
                                val percent = (100L * written / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) { progress(percent); lastPercent = percent }
                            }
                        }
                    }
                }
                if (total > 0 && written < total) throw IOException("اتصال وسط دانلود قطع شد")
                return total
            } finally {
                connection.disconnect()
            }
        }
        error("تعداد انتقال‌های دانلود بیش از حد است")
    }

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
