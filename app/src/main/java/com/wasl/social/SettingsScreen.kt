package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder

@Composable
fun SettingsScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var factorId by remember { mutableStateOf<String?>(null) }
    var secret by remember { mutableStateOf<String?>(null) }
    var challengeId by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    suspend fun loadFactors() = withContext(Dispatchers.IO) {
        val result = JSONObject(apiRequest(context, "/auth/v1/factors"))
        val all = result.optJSONArray("all")
        factorId = (0 until (all?.length() ?: 0)).mapNotNull { i ->
            all?.optJSONObject(i)?.takeIf { it.optString("factor_type") == "totp" && it.optString("status") == "verified" }?.optString("id")
        }.firstOrNull()
    }

    LaunchedEffect(Unit) {
        runCatching { loadFactors() }.onFailure { message = it.message }
    }

    Column(
        Modifier.fillMaxSize().background(Color(0xFF101923)).verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("الإعدادات", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(30.dp))
        Text("إعدادات الحساب", color = Color.White, fontSize = 18.sp)
        Spacer(Modifier.height(26.dp))
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202D3C))) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text("التحقق بخطوتين", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    if (factorId != null) "التحقق بخطوتين مفعّل باستخدام تطبيق المصادقة."
                    else "أضف رمزاً مؤقتاً من تطبيق مثل Google Authenticator أو 1Password لحماية حسابك.",
                    color = Color(0xFFB6C2CF), fontSize = 13.sp
                )
                if (secret != null) {
                    Spacer(Modifier.height(12.dp))
                    Text("أضف هذا المفتاح يدوياً في تطبيق المصادقة:", color = Color.White, fontSize = 13.sp)
                    Text(secret!!, color = Color(0xFF59B9F5), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("بعد إضافته، أدخل الرمز المكوّن من 6 أرقام للتحقق.", color = Color.LightGray, fontSize = 12.sp)
                    OutlinedTextField(
                        value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) },
                        label = { Text("رمز التحقق") }, singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White)
                    )
                    Button(
                        enabled = code.length == 6 && !busy && factorId != null && challengeId != null,
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    withContext(Dispatchers.IO) {
                                        apiRequest(context, "/auth/v1/factors/${factorId}/verify", "POST",
                                            JSONObject().put("challenge_id", challengeId).put("code", code))
                                    }
                                    secret = null
                                    challengeId = null
                                    code = ""
                                    loadFactors()
                                    message = "تم تفعيل التحقق بخطوتين بنجاح."
                                } catch (e: Exception) { message = e.message ?: "تعذر التحقق من الرمز." }
                                finally { busy = false }
                            }
                        }
                    ) { Text("تأكيد وتفعيل") }
                } else if (factorId == null) {
                    Spacer(Modifier.height(12.dp))
                    Button(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    val enrolled = withContext(Dispatchers.IO) {
                                        JSONObject(apiRequest(context, "/auth/v1/factors", "POST",
                                            JSONObject().put("factor_type", "totp").put("friendly_name", "WASL Android")))
                                    }
                                    factorId = enrolled.optString("id").takeIf(String::isNotBlank)
                                        ?: throw IllegalStateException("لم يرجع الخادم معرّف عامل التحقق.")
                                    secret = enrolled.optJSONObject("totp")?.optString("secret")
                                        ?.takeIf(String::isNotBlank)
                                        ?: throw IllegalStateException("تعذر الحصول على مفتاح تطبيق المصادقة.")
                                    val challenge = withContext(Dispatchers.IO) {
                                        JSONObject(apiRequest(context, "/auth/v1/factors/${factorId}/challenge", "POST", JSONObject()))
                                    }
                                    challengeId = challenge.optString("id").takeIf(String::isNotBlank)
                                    if (challengeId == null) throw IllegalStateException("تعذر بدء خطوة التحقق.")
                                    message = "تم إنشاء مفتاح التحقق. أضفه إلى تطبيق المصادقة ثم أدخل الرمز."
                                } catch (e: Exception) {
                                    factorId = null; secret = null; challengeId = null
                                    message = e.message ?: "تعذر إعداد التحقق بخطوتين."
                                } finally { busy = false }
                            }
                        }
                    ) { Text(if (busy) "يرجى الانتظار..." else "إعداد التحقق بخطوتين") }
                } else {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            scope.launch {
                                busy = true
                                try {
                                    withContext(Dispatchers.IO) {
                                        apiRequest(context, "/auth/v1/factors/${URLEncoder.encode(factorId, "UTF-8")}", "DELETE")
                                    }
                                    factorId = null
                                    message = "تم إيقاف التحقق بخطوتين."
                                } catch (e: Exception) { message = e.message ?: "تعذر إيقاف التحقق." }
                                finally { busy = false }
                            }
                        }
                    ) { Text("إيقاف التحقق بخطوتين") }
                }
            }
        }
        message?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = if (it.contains("نجاح") || it.contains("تفعيل")) Color(0xFF75D69A) else Color(0xFFFFA0A0))
        }
        Spacer(Modifier.height(26.dp))
        OutlinedButton(onClick = onSignOut) { Text("تسجيل الخروج") }
    }
}
