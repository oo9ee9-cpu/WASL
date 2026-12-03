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
import kotlinx.coroutines.withContext
import org.json.JSONObject

@Composable
fun UserSearchScreen(onBack: () -> Unit, onOpenUser: (WaslUser) -> Unit) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var users by remember { mutableStateOf(emptyList<WaslUser>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        users = emptyList()
        error = null
        val q = query.trim().removePrefix("@").trim()
        if (q.length < 2) {
            loading = false
            return@LaunchedEffect
        }
        delay(250)
        loading = true
        try {
            users = withContext(Dispatchers.IO) {
                val raw = apiPostWithSessionRefresh(
                    context, "/functions/v1/user-search", JSONObject().put("query", q)
                )
                parseUsers(raw)
            }
        } catch (e: Exception) {
            error = e.message ?: "حدث خطأ أثناء البحث. حاول مرة أخرى."
        } finally {
            loading = false
        }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            }
            Text("البحث عن الأشخاص", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it.take(40) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("اسم المستخدم أو جزء منه", color = Color.LightGray) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.LightGray) },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF35A9F5), unfocusedBorderColor = Color(0xFF465568)
            )
        )
        Spacer(Modifier.height(14.dp))
        when {
            query.trim().removePrefix("@").length < 2 ->
                Text("اكتب حرفين على الأقل من اسم المستخدم أو الاسم للبحث.", color = Color(0xFFAAB7C7))
            loading ->
                CircularProgressIndicator(color = Color(0xFF35A9F5), modifier = Modifier.align(Alignment.CenterHorizontally))
            error != null -> Text(error!!, color = Color(0xFFFF9292))
            users.isEmpty() -> Text("لا يوجد مستخدم بهذا الاسم.", color = Color(0xFFAAB7C7))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(users, key = { it.id }) { user ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF202D3C)).clickable { onOpenUser(user) }.padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF247FC1)), contentAlignment = Alignment.Center) {
                            Text(user.fullName.firstOrNull()?.uppercase() ?: user.username.firstOrNull()?.uppercase() ?: "?", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(user.fullName.ifBlank { user.username }, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("@${user.username}", color = Color(0xFF9EB2C8), fontSize = 13.sp)
                        }
                        Text("مراسلة", color = Color(0xFF35A9F5), fontSize = 12.sp)
                    }
                }
            }
        }
    }
}
