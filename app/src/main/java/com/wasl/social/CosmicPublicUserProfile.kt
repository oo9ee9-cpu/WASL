package com.wasl.social

import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val CosmicBg = Color(0xFF070B19)
private val CosmicPanel = Color(0xFF111B31)
private val CosmicText = Color(0xFFF4F7FF)
private val CosmicMuted = Color(0xFF9AA6C0)
private val CosmicCyan = Color(0xFF4DD0E1)
private val CosmicPurple = Color(0xFF9B7BFF)
private val CosmicGold = Color(0xFFE8B25C)

@Composable
internal fun CosmicPublicUserProfileScreen(
    userId: String,
    onBack: () -> Unit,
    onMessage: ((WaslUser) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val myId = remember { ctx.getSharedPreferences("wasl_session", 0).getString("user_id", "").orEmpty() }
    var name by remember(userId) { mutableStateOf("") }
    var username by remember(userId) { mutableStateOf("") }
    var bio by remember(userId) { mutableStateOf("") }
    var avatar by remember(userId) { mutableStateOf<String?>(null) }
    var publicId by remember(userId) { mutableStateOf("") }
    var verified by remember(userId) { mutableStateOf(false) }
    var posts by remember(userId) { mutableIntStateOf(0) }
    var followers by remember(userId) { mutableIntStateOf(0) }
    var followingCount by remember(userId) { mutableIntStateOf(0) }
    var isFollowing by remember(userId) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var loading by remember(userId) { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun refreshProfile() {
        withContext(Dispatchers.IO) {
            val rows = JSONArray(apiGetWithSessionRefresh(ctx,
                "/rest/v1/profiles?select=id,public_id,full_name,username,bio,avatar_url,is_verified,posts_count,followers_count,following_count&id=eq.$userId&limit=1"))
            val row = rows.optJSONObject(0) ?: error("لم يتم العثور على المستخدم")
            name = row.optString("full_name")
            username = row.optString("username")
            bio = row.optString("bio")
            avatar = row.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" }
            publicId = row.optString("public_id")
            verified = row.optBoolean("is_verified")
            posts = row.optInt("posts_count")
            // Read actual relationships so displayed counts never depend on stale profile counters.
            val followerRows = JSONArray(apiGetWithSessionRefresh(ctx,
                "/rest/v1/follows?select=follower_id&following_id=eq.$userId"))
            val followingRows = JSONArray(apiGetWithSessionRefresh(ctx,
                "/rest/v1/follows?select=following_id&follower_id=eq.$userId"))
            followers = followerRows.length()
            followingCount = followingRows.length()
            isFollowing = if (myId.isBlank() || myId == userId) false else {
                (0 until followerRows.length()).any { followerRows.optJSONObject(it)?.optString("follower_id") == myId }
            }
        }
    }

    LaunchedEffect(userId, myId) {
        try { refreshProfile() } catch (e: Exception) { error = e.message }
        finally { loading = false }
    }

    fun toggleFollow() {
        if (busy || myId.isBlank() || myId == userId) return
        val target = !isFollowing
        scope.launch {
            busy = true
            error = null
            try {
                withContext(Dispatchers.IO) {
                    if (target) {
                        apiPostWithSessionRefresh(ctx, "/rest/v1/follows",
                            JSONObject().put("follower_id", myId).put("following_id", userId))
                    } else {
                        apiRequest(ctx, "/rest/v1/follows?follower_id=eq.$myId&following_id=eq.$userId", "DELETE")
                    }
                }
                isFollowing = target
                // Read the server-maintained counters after the relationship write.
                refreshProfile()
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحديث المتابعة."
            } finally { busy = false }
        }
    }

    val followerAnim by animateIntAsState(followers, tween(500), label = "followers")
    val followingAnim by animateIntAsState(followingCount, tween(500), label = "following")
    Box(Modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(CosmicBg, Color(0xFF10142B), Color(0xFF080D1D)))
    )) {
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = CosmicCyan) }
        } else if (error != null && name.isBlank()) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(error.orEmpty(), color = Color(0xFFFF9292))
                TextButton(onClick = onBack) { Text("رجوع") }
            }
        } else {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(28.dp))
                    .background(Color(0x331D2B4B)).border(1.dp, Color(0x559B7BFF), RoundedCornerShape(28.dp))
                    .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = CosmicText,
                        modifier = Modifier.size(27.dp).clickable(onClick = onBack))
                    Spacer(Modifier.width(14.dp))
                    Text("الملف الشخصي", color = CosmicText, fontSize = 21.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Icon(Icons.Default.MoreHoriz, null, tint = CosmicMuted, modifier = Modifier.size(27.dp))
                }
                Spacer(Modifier.height(20.dp))
                Column(Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    Box(Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(top = 55.dp).clip(RoundedCornerShape(28.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFF202A4B), Color(0xFF121C35))))
                            .border(1.dp, Brush.linearGradient(listOf(Color(0x99E8B25C), Color(0x559B7BFF), Color(0x334DD0E1))), RoundedCornerShape(28.dp))
                            .padding(horizontal = 17.dp).padding(top = 72.dp, bottom = 19.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(name.ifBlank { username }, color = CosmicText, fontSize = 31.sp, fontWeight = FontWeight.Bold)
                                if (verified) { Spacer(Modifier.width(6.dp)); Icon(Icons.Default.Verified, null, tint = Color(0xFF4C9DFF), modifier = Modifier.size(23.dp)) }
                            }
                            Text("@$username", color = CosmicCyan, fontSize = 19.sp)
                            if (bio.isNotBlank()) Text(bio, color = CosmicMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                            Spacer(Modifier.height(20.dp))
                            if (myId.isNotBlank() && myId != userId) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Button(onClick = ::toggleFollow, enabled = !busy,
                                        modifier = Modifier.weight(1.2f).height(54.dp).shadow(10.dp, RoundedCornerShape(27.dp)),
                                        shape = RoundedCornerShape(27.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = if (isFollowing) Color(0xFF35405B) else Color(0xFF6854C8))) {
                                        if (busy) CircularProgressIndicator(Modifier.size(19.dp), color = Color.White, strokeWidth = 2.dp)
                                        else { Icon(Icons.Outlined.PersonAdd, null); Spacer(Modifier.width(7.dp)); Text(if (isFollowing) "إلغاء المتابعة" else "متابعة", fontWeight = FontWeight.Bold) }
                                    }
                                    if (onMessage != null) OutlinedButton(onClick = { onMessage(WaslUser(userId, username, name, avatar)) },
                                        modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(27.dp)) {
                                        Icon(Icons.Default.ChatBubble, null); Spacer(Modifier.width(6.dp)); Text("مراسلة", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                CosmicMiniStat(posts, "منشور")
                                CosmicMiniStat(followerAnim, "متابع")
                                CosmicMiniStat(followingAnim, "يتابع")
                            }
                        }
                        Box(Modifier.align(Alignment.TopCenter).size(132.dp).shadow(18.dp, CircleShape)
                            .background(Brush.radialGradient(listOf(Color(0x66E8B25C), Color(0x559B7BFF), Color.Transparent)), CircleShape)
                            .padding(7.dp).clip(CircleShape).background(Color(0xFF26355B))
                            .border(2.dp, Brush.linearGradient(listOf(CosmicGold, CosmicPurple, CosmicCyan)), CircleShape),
                            contentAlignment = Alignment.Center) {
                            if (avatar != null) AsyncImage(avatar, null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                            else Text(name.take(1).ifBlank { "?" }, color = CosmicText, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CosmicStatCard("منشور", posts, Icons.Outlined.Description, CosmicGold, Modifier.weight(1f))
                        CosmicStatCard("متابع", followerAnim, Icons.Outlined.Group, CosmicPurple, Modifier.weight(1f))
                        CosmicStatCard("يتابع", followingAnim, Icons.Outlined.PersonAdd, CosmicCyan, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("المعلومات العامة", color = CosmicText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    CosmicInfoCard("الاسم", name, Icons.Outlined.Person)
                    CosmicInfoCard("اسم المستخدم", "@$username", Icons.Outlined.PersonAdd)
                    CosmicInfoCard("نوع الحساب", if (verified) "حساب موثّق" else "حساب شخصي", Icons.Default.Verified)
                    CosmicInfoCard("معرّف الحساب", publicId.ifBlank { "غير متاح" }, Icons.Outlined.Badge)
                    error?.let { Text(it, color = Color(0xFFFF9292), fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
                }
            }
        }
    }
}

@Composable
private fun CosmicMiniStat(value: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value.toString(), color = CosmicText, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Text(label, color = CosmicMuted, fontSize = 12.sp)
    }
}

@Composable
private fun CosmicStatCard(label: String, value: Int, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, modifier: Modifier) {
    Column(modifier.height(105.dp).clip(RoundedCornerShape(20.dp))
        .background(Brush.verticalGradient(listOf(accent.copy(alpha = .17f), Color.White.copy(alpha = .025f))))
        .border(1.dp, accent.copy(alpha = .65f), RoundedCornerShape(20.dp)).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(21.dp))
        Text(value.toString(), color = CosmicText, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(label, color = CosmicMuted, fontSize = 12.sp)
    }
}

@Composable
private fun CosmicInfoCard(label: String, value: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(17.dp))
        .background(CosmicPanel).border(1.dp, Color(0x229B7BFF), RoundedCornerShape(17.dp)).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = CosmicCyan, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, color = CosmicMuted, fontSize = 12.sp)
            Text(value, color = CosmicText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
