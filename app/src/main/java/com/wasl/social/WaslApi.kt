package com.wasl.social

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal const val WASL_URL = "https://wvkyalwjjepquhvxfdka.supabase.co"
internal const val WASL_ANON = "sb_publishable_VFpXWfhZlQgImmBCHZ581g_D-lNEwcp"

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
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) {
            val obj = runCatching { JSONObject(text) }.getOrNull()
            throw IllegalStateException(obj?.optString("error")?.takeIf { it.isNotBlank() }
                ?: obj?.optString("message")?.takeIf { it.isNotBlank() } ?: "تعذر الاتصال بالخادم ($code).")
        }
        return text
    } finally { conn.disconnect() }
}

internal data class WaslUser(val id: String, val username: String, val fullName: String, val avatarUrl: String?)

internal fun parseUsers(json: String): List<WaslUser> {
    val arr = JSONObject(json).optJSONArray("users") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { i ->
        arr.optJSONObject(i)?.let { WaslUser(it.optString("id"), it.optString("username"), it.optString("full_name"), it.optString("avatar_url").takeIf(String::isNotBlank)) }
    }
}
