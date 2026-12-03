package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val SettingsBg = Color(0xFF101923)
private val SettingsCard = Color(0xFF1E2A36)
private val SettingsBlue = Color(0xFF69B8EA)
private val SettingsMuted = Color(0xFF91A0AE)

private suspend fun securityRequest(path: String, method: String, body: JSONObject, accessToken: String? = null): JSONObject =
    withContext(Dispatchers.IO) {
        val connection = (URL(WASL_URL + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("apikey", WASL_ANON)
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            if (!accessToken.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $accessToken")
            doOutput = true
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }
            if (code !in 200..299) {
                val message = json.optString("msg").ifBlank { json.optString("message") }
                    .ifBlank { json.optString("error_description") }.ifBlank { "فشل الاتصال بالخادم ($code)." }
                throw IllegalStateException(message)
            }
            json
        } finally { connection.disconnect() }
    }

private enum class SettingsPage { ROOT, PRIVACY, TWO_STEP }

@Composable
fun SettingsScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    var page by remember { mutableStateOf(SettingsPage.ROOT) }
    when (page) {
        SettingsPage.ROOT -> SettingsRoot(
            onBack = onBack,
            onPrivacy = { page = SettingsPage.PRIVACY },
            onSignOut = onSignOut
        )
        SettingsPage.PRIVACY -> PrivacySecurityScreen(
            onBack = { page = SettingsPage.ROOT },
            onTwoStep = { page = SettingsPage.TWO_STEP }
        )
        SettingsPage.TWO_STEP -> TwoStepSetupScreen(onBack = { page = SettingsPage.PRIVACY })
    }
}

@Composable
private fun SettingsRoot(onBack: () -> Unit, onPrivacy: () -> Unit, onSignOut: () -> Unit) {
    Column(Modifier.fillMaxSize().background(SettingsBg).verticalScroll(rememberScrollState()).padding(20.dp)) {
        SettingsHeader("الإعدادات", onBack)
        Spacer(Modifier.height(28.dp))
        Text("إعدادات الحساب", color = Color.White, fontSize = 18.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(22.dp))
        SettingsRow("الخصوصية والأمان", "إدارة حماية حسابك وطرق التحقق", Icons.Default.Security, onPrivacy)
        Spacer(Modifier.height(14.dp))
        OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(14.dp)) {
            Text("تسجيل الخروج", color = SettingsBlue, fontSize = 16.sp)
        }
    }
}

@Composable
private fun PrivacySecurityScreen(onBack: () -> Unit, onTwoStep: () -> Unit) {
    Column(Modifier.fillMaxSize().background(SettingsBg).verticalScroll(rememberScrollState()).padding(20.dp)) {
        SettingsHeader("الخصوصية والأمان", onBack)
        Spacer(Modifier.height(26.dp))
        Text("الأمان", color = SettingsBlue, fontSize = 15.sp, modifier = Modifier.padding(start = 8.dp, bottom = 10.dp))
        SettingsRow("التحقق بخطوتين", "تأكيد البريد ثم إعداد كلمة مرور إضافية", Icons.Default.Security, onTwoStep)
        Spacer(Modifier.height(14.dp))
        Text("ستحتاج إلى تأكيد ملكية بريدك الإلكتروني قبل إعداد الحماية الإضافية.", color = SettingsMuted, fontSize = 13.sp, lineHeight = 21.sp)
    }
}

@Composable
private fun TwoStepSetupScreen(onBack: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("wasl_session", 0) }
    val accessToken = remember { prefs.getString("access_token", null).orEmpty() }
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var stage by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(SettingsBg).verticalScroll(rememberScrollState()).padding(20.dp)) {
        SettingsHeader("التحقق بخطوتين", onBack)
        Spacer(Modifier.height(22.dp))
        Text(
            when (stage) {
                0 -> "أدخل البريد الإلكتروني المرتبط بحسابك لإرسال رمز تحقق من 6 أرقام."
                1 -> "أدخل الرمز المكوّن من 6 أرقام الذي أرسلناه إلى بريدك."
                else -> "تم تأكيد البريد. أنشئ كلمة مرور إضافية للحماية."
            },
            color = SettingsMuted, fontSize = 14.sp, lineHeight = 22.sp
        )
        Spacer(Modifier.height(20.dp))
        when (stage) {
            0 -> {
                SecurityInput(email, { email = it }, "البريد الإلكتروني", KeyboardType.Email)
                Spacer(Modifier.height(14.dp))
                SecurityAction("تأكيد البريد", busy) {
                    if (!email.matches(Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$"))) {
                        message = "أدخل بريداً إلكترونياً صحيحاً."
                    } else if (accessToken.isBlank()) {
                        message = "انتهت جلسة الدخول. سجّل الدخول مجدداً."
                    } else scope.launch {
                        busy = true
                        message = try {
                            securityRequest("/auth/v1/otp", "POST", JSONObject().put("email", email.trim()).put("create_user", false), accessToken)
                            stage = 1
                            "تم إرسال رمز التحقق إلى بريدك الإلكتروني."
                        } catch (e: Exception) { e.message ?: "تعذر إرسال الرمز." }
                        finally { busy = false }
                    }
                }
            }
            1 -> {
                SecurityInput(code, { code = it.filter(Char::isDigit).take(6) }, "رمز التحقق (6 أرقام)", KeyboardType.Number)
                Spacer(Modifier.height(14.dp))
                SecurityAction("تحقق من الرمز", busy) {
                    if (code.length != 6) message = "أدخل رمزاً مكوناً من 6 أرقام."
                    else scope.launch {
                        busy = true
                        message = try {
                            val result = securityRequest("/auth/v1/verify", "POST",
                                JSONObject().put("type", "magiclink").put("email", email.trim()).put("token", code), accessToken)
                            result.optString("access_token").takeIf { it.isNotBlank() }?.let {
                                prefs.edit().putString("access_token", it)
                                    .putString("refresh_token", result.optString("refresh_token")).apply()
                            }
                            stage = 2
                            "تم التحقق من البريد بنجاح."
                        } catch (e: Exception) { e.message ?: "الرمز غير صحيح أو انتهت صلاحيته." }
                        finally { busy = false }
                    }
                }
            }
            else -> {
                SecurityInput(password, { password = it }, "كلمة مرور التحقق بخطوتين", KeyboardType.Password, true)
                Spacer(Modifier.height(12.dp))
                SecurityInput(confirm, { confirm = it }, "تأكيد كلمة المرور", KeyboardType.Password, true)
                Spacer(Modifier.height(14.dp))
                Text("تأكيد البريد اكتمل. حفظ كلمة المرور وتطبيقها على تسجيل الدخول يتطلب تخزيناً خادمياً آمناً وربط خطوة التحقق بتدفق تسجيل الدخول.", color = SettingsMuted, fontSize = 12.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(14.dp))
                Button(onClick = {
                    message = when {
                        password.length < 8 -> "اجعل كلمة المرور 8 أحرف على الأقل."
                        password != confirm -> "كلمتا المرور غير متطابقتين."
                        else -> "لم يتم تفعيل الحماية بعد: لم يُربط تخزين كلمة المرور الآمن بالخادم."
                    }
                }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = SettingsBlue)) {
                    Text("حفظ وتفعيل الحماية", color = Color(0xFF10202D), fontSize = 16.sp)
                }
            }
        }
        message?.let {
            Spacer(Modifier.height(18.dp))
            Text(it, color = if (it.contains("نجاح") || it.contains("إرسال")) SettingsBlue else Color(0xFFFF9AA7), fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}

@Composable
private fun SettingsHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "رجوع", tint = Color.White) }
        Spacer(Modifier.width(8.dp))
        Text(title, color = Color.White, fontSize = 21.sp)
    }
}

@Composable
private fun SettingsRow(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 76.dp).background(SettingsCard, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = SettingsMuted, modifier = Modifier.size(25.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 16.sp)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = SettingsMuted, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SecurityInput(value: String, onValueChange: (String) -> Unit, label: String, keyboard: KeyboardType, password: Boolean = false) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (password) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White, unfocusedTextColor = Color.White,
            focusedBorderColor = SettingsBlue, unfocusedBorderColor = SettingsMuted,
            focusedLabelColor = SettingsBlue, unfocusedLabelColor = SettingsMuted
        )
    )
}

@Composable
private fun SecurityAction(label: String, busy: Boolean, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !busy, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = SettingsBlue)) {
        Text(if (busy) "يرجى الانتظار..." else label, color = Color(0xFF10202D), fontSize = 16.sp)
    }
}
