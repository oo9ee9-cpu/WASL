package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun GroupPublicScreen(entity: WaslCreatedEntity, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userId = remember { context.getSharedPreferences("wasl_session", 0).getString("user_id", null).orEmpty() }
    var members by remember(entity.id) { mutableIntStateOf(0) }
    var joined by remember(entity.id) { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var joining by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showProfile by remember(entity.id) { mutableStateOf(false) }

    if (showProfile) {
        PublicEntityProfileScreen(entity, onBack = { showProfile = false }, onOpenContent = { showProfile = false })
        return
    }

    LaunchedEffect(entity.id) {
        try {
            val result = withContext(Dispatchers.IO) {
                val all = JSONArray(apiGetWithSessionRefresh(context, "/rest/v1/wasl_community_members?select=user_id&community_id=eq.${entity.id}"))
                val mine = if (userId.isBlank()) false else JSONArray(apiGetWithSessionRefresh(context, "/rest/v1/wasl_community_members?select=user_id&community_id=eq.${entity.id}&user_id=eq.$userId")).length() > 0
                all.length() to mine
            }
            members = result.first
            joined = result.second
        } catch (e: Exception) { error = e.message ?: "تعذر تحميل بيانات المجموعة." }
        finally { loading = false }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF0F1B2A))) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF16263A)).clickable { showProfile = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("المجموعة", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxWidth().weight(1f).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(26.dp))
            Box(Modifier.size(96.dp).clip(CircleShape).background(Color(0xFF2D5C82)), contentAlignment = Alignment.Center) {
                Text(entity.title.take(1), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Text(entity.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            if (entity.username.isNotBlank()) Text("@${entity.username}", color = Color(0xFF4FA3E0), fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Text(entity.description.ifBlank { "لا توجد نبذة لهذه المجموعة." }, color = Color(0xFF91A5B9), fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))
            Text("$members عضو", color = Color(0xFF91A5B9), fontSize = 13.sp)
            error?.let { Text(it, color = Color(0xFFFF9292), fontSize = 12.sp) }
        }
        if (entity.ownerId != userId) {
            Button(
                onClick = {
                    if (userId.isBlank() || joining || joined) return@Button
                    scope.launch {
                        joining = true
                        try {
                            withContext(Dispatchers.IO) {
                                apiPostWithSessionRefresh(context, "/rest/v1/wasl_community_members",
                                    JSONObject().put("community_id", entity.id).put("user_id", userId).put("role", "member"))
                            }
                            joined = true
                            members += 1
                        } catch (e: Exception) { error = e.message ?: "تعذر الانضمام إلى المجموعة." }
                        finally { joining = false }
                    }
                },
                enabled = !loading && !joining && !joined,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).height(54.dp),
                shape = RoundedCornerShape(26.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4FA3E0), disabledContainerColor = Color(0xFF29445B))
            ) {
                if (joining) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                else Text(if (joined) "أنت عضو في المجموعة" else "انضمام إلى المجموعة", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
