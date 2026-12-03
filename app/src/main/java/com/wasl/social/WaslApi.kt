package com.wasl.social

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal const val WASL_URL = "https://wvkyalwjjepquhvxfdka.supabase.co"
internal const val WASL_ANON = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6Ind2a3lhbHdqamVwcXVodnhmZGthIiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTYyMTg2MjIsImV4cCI6MjExMTc5NDYyMn0.vusmpBzScmapEMT2r1utu1qw1XaaQKcSkezYKjin4nc"

private fun readResponse(connection: HttpURLConnection): Pair<Int, String> {
    val code = connection.responseCode
    val stream = if (code in 200..299) connection.inputStream else connection.errorStream
    return code to (stream?.bufferedReader()?.use { it.readText() }.orEmpty())
}

private fun refreshWaslSession(context: Context): String {
    val prefs = context.getSharedPreferences("wasl_session", 0)
    val refreshToken = prefs.getString("refresh_token", null)
        ?.takeIf { it.isNotBlank() }
        ?: run {
            prefs.edit().clear().apply()
            throw IllegalStateException("انتهت جلسة الدخول. سجّل الدخول مجدداً.")
        }

    val connection = (URL("$WASL_URL/auth/v1/token?grant_type=refresh_token").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 12000
        readTimeout = 16000
        setRequestProperty("apikey", WASL_ANON)
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
        doOutput = true
    }

    try {
        connection.outputStream.use {
            it.write(JSONObject().put("refresh_token", refreshToken).toString().toByteArray(Charsets.UTF_8))
        }
        val (code, raw) = readResponse(connection)
        val result = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
        if (code !in 200..299 || result.optString("access_token").isBlank()) {
            prefs.edit().clear().apply()
            val reason = result.optString("msg")
                .ifBlank { result.optString("message") }
                .ifBlank { result.optString("error_description") }
                .ifBlank { "انتهت جلسة الدخول. سجّل الدخول مجدداً." }
            throw IllegalStateException(reason)
        }

        val editor = prefs.edit()
            .putString("access_token", result.getString("access_token"))
        result.optString("refresh_token").takeIf { it.isNotBlank() }?.let {
            editor.putString("refresh_token", it)
        }
        result.optJSONObject("user")?.optString("id")?.takeIf { it.isNotBlank() }?.let {
            editor.putString("user_id", it)
        }
        editor.apply()
        return result.getString("access_token")
    } finally {
        connection.disconnect()
    }
}

/**
 * Authenticated GET with one automatic Supabase refresh-and-retry when the
 * stored access token has expired or has been revoked.
 */
internal fun apiGetWithSessionRefresh(context: Context, path: String): String {
    val prefs = context.getSharedPreferences("wasl_session", 0)
    var accessToken = prefs.getString("access_token", null)
        ?.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("سجّل الدخول أولاً.")

    repeat(2) { attempt ->
        val connection = (URL(WASL_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 16000
            setRequestProperty("apikey", WASL_ANON)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
        }
        val (code, raw) = try {
            readResponse(connection)
        } finally {
            connection.disconnect()
        }

        if (code in 200..299) return raw
        if (code == 401 && attempt == 0) {
            accessToken = refreshWaslSession(context)
        } else {
            val detail = runCatching { JSONObject(raw) }.getOrNull()
            val message = detail?.optString("message").orEmpty()
                .ifBlank { detail?.optString("msg").orEmpty() }
                .ifBlank { detail?.optString("hint").orEmpty() }
                .ifBlank { "تعذر البحث في قاعدة البيانات ($code)." }
            throw IllegalStateException(message)
        }
    }
    throw IllegalStateException("تعذر إكمال البحث. حاول مرة أخرى.")
}

/** Authenticated POST to an Edge Function with automatic session refresh. */
internal fun apiPostWithSessionRefresh(context: Context, path: String, body: JSONObject): String {
    val prefs = context.getSharedPreferences("wasl_session", 0)
    var accessToken = prefs.getString("access_token", null)
        ?.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("سجّل الدخول أولاً.")

    repeat(2) { attempt ->
        val connection = (URL(WASL_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12000
            readTimeout = 16000
            setRequestProperty("apikey", WASL_ANON)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            doOutput = true
        }
        val (code, raw) = try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            readResponse(connection)
        } finally { connection.disconnect() }

        if (code in 200..299) return raw
        if (code == 401 && attempt == 0) {
            accessToken = refreshWaslSession(context)
        } else {
            val detail = runCatching { JSONObject(raw) }.getOrNull()
            val message = detail?.optString("error").orEmpty()
                .ifBlank { detail?.optString("message").orEmpty() }
                .ifBlank { detail?.optString("msg").orEmpty() }
                .ifBlank { "تعذر البحث في قاعدة البيانات ($code)." }
            throw IllegalStateException(message)
        }
    }
    throw IllegalStateException("تعذر إكمال البحث. حاول مرة أخرى.")
}

internal fun apiRequest(context: Context, path: String, method: String = "GET", body: JSONObject? = null): String {
    val prefs = context.getSharedPreferences("wasl_session", 0)
    val access = prefs.getString("access_token", null) ?: throw IllegalStateException("سجل الدخول أولاً.")
    val conn = (URL(WASL_URL + path).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 12000
        readTimeout = 16000
        setRequestProperty("apikey", WASL_ANON)
        setRequestProperty("Authorization", "Bearer $access")
        setRequestProperty("Accept", "application/json")
        if (body != null) {
            setRequestProperty("Content-Type", "application/json")
            doOutput = true
        }
    }
    try {
        if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val (code, raw) = readResponse(conn)
        if (code !in 200..299) {
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            throw IllegalStateException(obj?.optString("error")?.takeIf { it.isNotBlank() }
                ?: obj?.optString("message")?.takeIf { it.isNotBlank() } ?: "تعذر الاتصال بالخادم ($code).")
        }
        return raw
    } finally { conn.disconnect() }
}


/** Authenticated request with refresh-and-retry for profile, settings and storage operations. */
internal fun apiRequestWithSessionRefresh(context: Context, path: String, method: String = "GET", body: JSONObject? = null): String {
    val prefs = context.getSharedPreferences("wasl_session", 0)
    var accessToken = prefs.getString("access_token", null)?.takeIf { it.isNotBlank() }
        ?: throw IllegalStateException("انتهت جلسة الدخول. سجّل الدخول مجدداً.")
    repeat(2) { attempt ->
        val conn = (URL(WASL_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 25000
            setRequestProperty("apikey", WASL_ANON)
            setRequestProperty("Authorization", "Bearer $accessToken")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Prefer", "return=minimal")
            if (body != null) {
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }
        }
        val (status, raw) = try {
            if (body != null) conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            readResponse(conn)
        } finally { conn.disconnect() }
        if (status in 200..299) return raw
        if (status == 401 && attempt == 0) accessToken = refreshWaslSession(context)
        else {
            val detail = runCatching { JSONObject(raw) }.getOrNull()
            throw IllegalStateException(detail?.optString("message")?.takeIf { it.isNotBlank() }
                ?: detail?.optString("hint")?.takeIf { it.isNotBlank() }
                ?: detail?.optString("error")?.takeIf { it.isNotBlank() }
                ?: "تعذر تنفيذ الطلب ($status).")
        }
    }
    throw IllegalStateException("تعذر تنفيذ الطلب بعد تحديث الجلسة.")
}

data class WaslUser(val id: String, val username: String, val fullName: String, val avatarUrl: String?)

internal fun parseUsers(json: String): List<WaslUser> {
    val arr = JSONObject(json).optJSONArray("users") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        arr.optJSONObject(i)?.let { WaslUser(it.optString("id"), it.optString("username"), it.optString("full_name"), it.optString("avatar_url").takeIf(String::isNotBlank)) }
    }
}


internal fun uploadWaslAvatar(context: Context, uri: android.net.Uri, userId: String, mimeType: String): String {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        ?: throw IllegalStateException("تعذر قراءة الصورة المختارة.")
    if (bytes.size > 5 * 1024 * 1024) throw IllegalArgumentException("حجم الصورة يجب ألا يتجاوز 5 ميغابايت.")
    if (mimeType !in listOf("image/jpeg", "image/png", "image/webp")) {
        throw IllegalArgumentException("اختر صورة JPG أو PNG أو WebP.")
    }
    val extension = when (mimeType) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
    val path = "/storage/v1/object/wasl-avatars/$userId/avatar.$extension"
    val access = context.getSharedPreferences("wasl_session", 0).getString("access_token", null)
        ?: throw IllegalStateException("سجّل الدخول أولاً.")
    val connection = (URL(WASL_URL + path).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 25000
        setRequestProperty("apikey", WASL_ANON)
        setRequestProperty("Authorization", "Bearer $access")
        setRequestProperty("Content-Type", mimeType)
        setRequestProperty("x-upsert", "true")
        doOutput = true
    }
    try {
        connection.outputStream.use { it.write(bytes) }
        val (code, raw) = readResponse(connection)
        if (code !in 200..299) {
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            throw IllegalStateException(obj?.optString("message")?.takeIf { it.isNotBlank() }
                ?: obj?.optString("error")?.takeIf { it.isNotBlank() } ?: "تعذر رفع الصورة ($code).")
        }
    } finally { connection.disconnect() }
    return "$WASL_URL/storage/v1/object/public/wasl-avatars/$userId/avatar.$extension"
}
