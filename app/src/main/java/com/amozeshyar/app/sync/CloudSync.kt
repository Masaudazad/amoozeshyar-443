package com.amozeshyar.app.sync

import android.util.Base64
import com.amozeshyar.app.data.Appointment
import com.google.gson.Gson
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class SyncEnvelope(
    val v: Int = 1,
    val kind: String = "appointment",
    val appointment: Appointment? = null
)

data class SyncResult(
    val appointments: List<Appointment>,
    val newestSeconds: Long
)

object CloudSync {
    private const val BASE = "https://ntfy.sh"
    private const val TOPIC_PREFIX = "amz443_"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    fun normalize(code: String): String = code.trim().uppercase()

    fun isValidCode(code: String): Boolean = normalize(code).length >= 6

    fun topic(code: String): String {
        return TOPIC_PREFIX + hex(sha256("topic|" + normalize(code))).take(24)
    }

    private fun key(code: String): SecretKeySpec {
        return SecretKeySpec(sha256("key|" + normalize(code)), "AES")
    }

    private fun sha256(text: String): ByteArray {
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
    }

    private fun hex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append("0123456789abcdef"[v ushr 4])
            sb.append("0123456789abcdef"[v and 0x0F])
        }
        return sb.toString()
    }

    private fun encrypt(plain: String, code: String): String {
        val iv = ByteArray(12)
        SecureRandom().nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(code), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val out = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(encrypted, 0, out, iv.size, encrypted.size)
        return Base64.encodeToString(out, Base64.NO_WRAP)
    }

    private fun decrypt(value: String, code: String): String? {
        return try {
            val raw = Base64.decode(value, Base64.NO_WRAP)
            if (raw.size <= 12) return null
            val iv = raw.copyOfRange(0, 12)
            val body = raw.copyOfRange(12, raw.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(code), GCMParameterSpec(128, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun publish(code: String, appointment: Appointment) = withContext(Dispatchers.IO) {
        if (!isValidCode(code)) throw IOException("کد اتصال معتبر نیست")
        val envelope = SyncEnvelope(kind = "appointment", appointment = appointment)
        val body = encrypt(gson.toJson(envelope), code)
        val request = Request.Builder()
            .url("$BASE/${topic(code)}")
            .post(body.toRequestBody("text/plain; charset=utf-8".toMediaType()))
            .header("Title", "Amoozeshyar-443")
            .header("Priority", "default")
            .header("Cache", "yes")
            .header("Tags", "calendar")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("ارسال پیام ناموفق بود (${response.code})")
            }
        }
    }

    suspend fun fetch(code: String, sinceSeconds: Long): SyncResult = withContext(Dispatchers.IO) {
        if (!isValidCode(code)) return@withContext SyncResult(emptyList(), sinceSeconds)
        val sinceParam = if (sinceSeconds <= 0L) "all" else (sinceSeconds - 2L).coerceAtLeast(0L).toString()
        val request = Request.Builder()
            .url("$BASE/${topic(code)}/json?poll=1&since=$sinceParam")
            .get()
            .build()
        val items = mutableListOf<Appointment>()
        var newest = sinceSeconds
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("دریافت پیام‌ها ناموفق بود (${response.code})")
            val text = response.body?.string() ?: ""
            text.lineSequence().forEach { line ->
                if (line.isNotBlank()) {
                    try {
                        val obj = JsonParser.parseString(line).asJsonObject
                        if (obj.get("event")?.asString == "message") {
                            val time = obj.get("time")?.asLong ?: 0L
                            val message = obj.get("message")?.asString ?: ""
                            val plain = decrypt(message, code)
                            if (plain != null) {
                                val env = gson.fromJson(plain, SyncEnvelope::class.java)
                                val appt = env?.appointment
                                if (env?.kind == "appointment" && appt != null && appt.id.isNotBlank()) {
                                    items.add(appt)
                                }
                            }
                            if (time > newest) newest = time
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }
        SyncResult(items, newest)
    }

    fun mergeInto(local: MutableList<Appointment>, incoming: List<Appointment>): Boolean {
        var changed = false
        for (item in incoming) {
            if (item.id.isBlank()) continue
            val index = local.indexOfFirst { it.id == item.id }
            if (index < 0) {
                if (!item.deleted) {
                    local.add(item)
                    changed = true
                }
            } else {
                val current = local[index]
                if (item.updatedAt > current.updatedAt) {
                    if (item.deleted) local.removeAt(index) else local[index] = item
                    changed = true
                }
            }
        }
        return changed
    }

    fun generateCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = SecureRandom()
        return (1..10).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }
}
