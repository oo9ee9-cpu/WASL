package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val ChannelBgTop = Color(0xFF0B1622)
private val ChannelBgBottom = Color(0xFF13273A)
private val ChannelBar = Color(0xFF14212F)
private val ChannelBubble = Color(0xFF1E3347)
private val ChannelAccent = Color(0xFF4FB3F6)
private val ChannelMuted = Color(0xFF8FA6BA)

private data class LiveChannelPost(
    val id: String,
    val text: String,
    val createdAt: String,
    val views: Long
)

@Composable
internal fun ChannelPublicScreen(entity: WaslCreatedEntity, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("wasl_session", 0) }
    val userId = remember { prefs.getString("user_id", null).orEmpty() }
    var subscribers by remember(entity.id) { mutableIntStateOf(0) }
    var subscribed by remember(entity.id) { mutableStateOf(false) }
    var loading by remember(entity.id) { mutableStateOf(true) }
    var joining by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var posts by remember(entity.id) { mutableStateOf<List<LiveChannelPost>>(emptyList()) }
    var showProfile by remember(entity.id) { mutableStateOf(false) }

    if (showProfile) {
        PublicEntityProfileScreen(entity, onBack = { showProfile = false }, onOpenContent = { showProfile = false })
        return
    }

    fun refresh() {
        scope.launch {
            loading = true
            error = null
            try {
                val result = withContext(Dispatchers.IO) {
                    val members = JSONArray(apiGetWithSessionRefresh(
                        context, "/rest/v1/wasl_channel_members?select=user_id&channel_id=eq.${entity.id}"
                    ))
                    val mine = if (userId.isBlank()) false else JSONArray(apiGetWithSessionRefresh(
                        context, "/rest/v1/wasl_channel_members?select=user_id&channel_id=eq.${entity.id}&user_id=eq.$userId"
                    )).length() > 0
                    val postRows = JSONArray(apiGetWithSessionRefresh(
                        context, "/rest/v1/wasl_channel_posts?select=id,content,created_at,views_count&channel_id=eq.${entity.id}&published_at=not.is.null&order=created_at.asc"
                    ))
                    val parsed = (0 until postRows.length()).mapNotNull { i ->
                        postRows.optJSONObject(i)?.let { row ->
                            LiveChannelPost(row.optString("id"), row.optString("content"), row.optString("created_at"), row.optLong("views_count"))
                        }
                    }
                    Triple(members.length(), mine, parsed)
                }
                subscribers = result.first
                subscribed = result.second
                posts = result.third
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحميل بيانات القناة."
            } finally { loading = false }
        }
    }

    LaunchedEffect(entity.id) { refresh() }

    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(ChannelBgTop, ChannelBgBottom)))) {
        Row(
            Modifier.fillMaxWidth().shadow(6.dp).background(ChannelBar).clickable { showProfile = true }.padding(horizontal = 6.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
            }
            Box(Modifier.size(48.dp).clip(CircleShape).background(ChannelAccent), contentAlignment = Alignment.Center) {
                Text(entity.title.take(1), color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(entity.title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("$subscribers مشترك", color = ChannelMuted, fontSize = 12.sp)
            }
        }

        // لا يوجد شريط رسالة مثبتة أو محتوى تجريبي ثابت.
        when {
            loading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ChannelAccent)
            }
            error != null -> Box(Modifier.weight(1f).fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                Text(error!!, color = Color(0xFFFF9A9A))
            }
            posts.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("لا توجد منشورات في هذه القناة حالياً.", color = ChannelMuted, fontSize = 14.sp)
            }
            else -> LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(posts, key = { it.id }) { post ->
                    Column(
                        Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp)).background(ChannelBubble)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Text("المدير/الأدمن", color = ChannelAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text(post.text, color = Color.White, fontSize = 16.sp, lineHeight = 25.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Visibility, null, tint = ChannelMuted, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(post.views.toString(), color = ChannelMuted, fontSize = 12.sp)
                            Spacer(Modifier.width(9.dp))
                            Text(formatChannelPostTime(post.createdAt), color = ChannelMuted, fontSize = 12.sp)
                            Spacer(Modifier.weight(1f))
                            Icon(Icons.Default.DoneAll, null, tint = ChannelAccent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        if (entity.ownerId != userId) {
            Button(
                onClick = {
                    if (userId.isBlank() || joining || subscribed) return@Button
                    scope.launch {
                        joining = true
                        error = null
                        try {
                            withContext(Dispatchers.IO) {
                                apiPostWithSessionRefresh(
                                    context,
                                    "/rest/v1/wasl_channel_members",
                                    JSONObject().put("channel_id", entity.id).put("user_id", userId).put("role", "subscriber")
                                )
                            }
                            subscribed = true
                            subscribers += 1
                        } catch (e: Exception) {
                            error = e.message ?: "تعذر الاشتراك في القناة."
                        } finally { joining = false }
                    }
                },
                enabled = !joining && !subscribed && !loading,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ChannelAccent, disabledContainerColor = Color(0xFF29445B))
            ) {
                if (joining) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp))
                else Text(if (subscribed) "أنت مشترك في القناة" else "اشترك في القناة", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        } else {
            Box(Modifier.fillMaxWidth().background(ChannelBar).padding(17.dp), contentAlignment = Alignment.Center) {
                Text("هذه قناتك — عدد المشتركين: $subscribers", color = ChannelAccent, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun formatChannelPostTime(value: String): String {
    return runCatching {
        val input = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val date: Date = input.parse(value.substringBefore('.').removeSuffix("Z")) ?: return@runCatching value
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    }.getOrDefault(value)
}
