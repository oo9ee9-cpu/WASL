package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun OfficialChatScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var official by remember { mutableStateOf<WaslUser?>(null) }
    var loading by remember { mutableStateOf(true) }
    var issue by remember { mutableStateOf<String?>(null) }
    var showCompanyProfile by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            official = withContext(Dispatchers.IO) {
                val access = context.getSharedPreferences("wasl_session", 0).getString("access_token", null)
                    ?: throw IllegalStateException("سجل الدخول أولاً.")
                val conn = (URL("$WASL_URL/functions/v1/user-search").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12000
                    readTimeout = 15000
                    setRequestProperty("apikey", WASL_ANON)
                    setRequestProperty("Authorization", "Bearer $access")
                    setRequestProperty("Content-Type", "application/json")
                    doOutput = true
                }
                try {
                    conn.outputStream.use { it.write(JSONObject().put("query", "wasl_official").toString().toByteArray()) }
                    val code = conn.responseCode
                    val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) throw IllegalStateException("تعذر تحميل الحساب الرسمي ($code).")
                    parseUsers(raw).firstOrNull { it.username.equals("wasl_official", true) }
                } finally { conn.disconnect() }
            }
        } catch (e: Exception) { issue = e.message ?: "تعذر الاتصال بالحساب الرسمي." }
        finally { loading = false }
    }

    val user = official
    if (user != null) {
        DirectChatScreen(user, onBack, profileContent = { profileBack ->
            PublicCompanyProfileScreen(onBack = profileBack, onMessage = profileBack)
        })
        return
    }

    if (showCompanyProfile) {
        PublicCompanyProfileScreen(onBack = { showCompanyProfile = false }, onMessage = { showCompanyProfile = false })
        return
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(18.dp)) {
        Row(Modifier.fillMaxWidth().clickable { showCompanyProfile = true }, verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Box(Modifier.size(42.dp).background(Color(0xFF168DD1), CircleShape), contentAlignment = Alignment.Center) {
                Text("W", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("WASL Official", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Default.Verified, null, tint = Color(0xFF2196F3), modifier = Modifier.size(18.dp))
                }
                Text("الحساب الرسمي • التحديثات والأمان", color = Color(0xFF9EB2C8), fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(24.dp))
        if (loading) {
            CircularProgressIndicator(color = Color(0xFF35A9F5), modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2B3A))) {
                Column(Modifier.fillMaxWidth().padding(17.dp)) {
                    Text("مرحباً بك في WASL", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("ستصلك هنا رسائل الشركة الرسمية، وإعلانات التحديثات، والتنبيهات المتعلقة بحماية حسابك.", color = Color(0xFFBDCAD8), fontSize = 14.sp, lineHeight = 21.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2B3A))) {
                Column(Modifier.fillMaxWidth().padding(17.dp)) {
                    Text("حساب الشركة الرسمي غير مهيأ للمراسلة بعد.", color = Color(0xFFFFC078), fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("لتحويل هذه الصفحة إلى محادثة خاصة حقيقية، يجب إنشاء مستخدم Supabase باسم wasl_official وتوثيقه، ثم ستُفتح المحادثة معه مباشرة.", color = Color(0xFFBDCAD8), fontSize = 13.sp, lineHeight = 20.sp)
                    issue?.let { Text(it, color = Color(0xFFFF9292), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                }
            }
        }
    }
}
