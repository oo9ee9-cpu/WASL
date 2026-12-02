package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun UserSearchScreen(onBack: () -> Unit, onOpenUser: (WaslUser) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var users by remember { mutableStateOf(emptyList<WaslUser>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(query) {
        users = emptyList(); error = null
        val q = query.trim()
        if (q.length < 2) { loading = false; return@LaunchedEffect }
        delay(350)
        loading = true
        try {
            val result = withContext(Dispatchers.IO) {
                val access = context.getSharedPreferences("wasl_session", 0).getString("access_token", null)
                    ?: throw IllegalStateException("انتهت جلسة الدخول.")
                val conn = (URL("$WASL_URL/functions/v1/user-search").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 12000; readTimeout = 15000
                    setRequestProperty("apikey", WASL_ANON); setRequestProperty("Authorization", "Bearer $access")
                    setRequestProperty("Content-Type", "application/json"); doOutput = true
                }
                try {
                    conn.outputStream.use { it.write(JSONObject().put("query", q).toString().toByteArray()) }
                    val code = conn.responseCode
                    val text = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (code !in 200..299) throw IllegalStateException(JSONObject(text).optString("error", "تعذر البحث."))
                    parseUsers(text)
                } finally { conn.disconnect() }
            }
            users = result
        } catch (e: Exception) { error = e.message ?: "حدث خطأ في البحث." }
        finally { loading = false }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("البحث عن الأشخاص", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("اكتب اسم المستخدم أو جزءاً منه", color = Color.LightGray) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.LightGray) }, singleLine = true,
            shape = RoundedCornerShape(16.dp), colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF35A9F5), unfocusedBorderColor = Color(0xFF465568)))
        Spacer(Modifier.height(12.dp))
        when {
            query.trim().length < 2 -> Text("اكتب حرفين أو أكثر لعرض الحسابات المطابقة.", color = Color(0xFFAAB7C7))
            loading -> CircularProgressIndicator(color = Color(0xFF35A9F5), modifier = Modifier.align(Alignment.CenterHorizontally))
            error != null -> Text(error!!, color = Color(0xFFFF9292))
            users.isEmpty() -> Text("لا توجد حسابات مطابقة.", color = Color(0xFFAAB7C7))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(users, key = { it.id }) { user ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF202D3C))
                        .clickable { onOpenUser(user) }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Color(0xFF247FC1)), contentAlignment = Alignment.Center) {
                            Text(user.fullName.firstOrNull()?.uppercase() ?: user.username.firstOrNull()?.uppercase() ?: "?", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(user.fullName.ifBlank { user.username }, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("@${user.username}", color = Color(0xFF9EB2C8), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }
}
