package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

private val EntityProfileBg = Color(0xFF0D1724)
private val EntityProfileCard = Color(0xFF1B2B3D)
private val EntityProfileBlue = Color(0xFF35A9E8)
private val EntityProfileMuted = Color(0xFF9AAABD)

@Composable
internal fun PublicEntityProfileScreen(
    entity: WaslCreatedEntity,
    onBack: () -> Unit,
    onOpenContent: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myId = remember { context.getSharedPreferences("wasl_session", 0).getString("user_id", "").orEmpty() }
    val isChannel = entity.kind == WaslEntityKind.CHANNEL
    var count by remember(entity.id) { mutableIntStateOf(0) }
    var joined by remember(entity.id) { mutableStateOf(false) }
    var loading by remember(entity.id) { mutableStateOf(true) }
    var joining by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(entity.id) {
        try {
            val result = withContext(Dispatchers.IO) {
                val table = if (isChannel) "wasl_channel_members" else "wasl_community_members"
                val key = if (isChannel) "channel_id" else "community_id"
                val rows = JSONArray(apiGetWithSessionRefresh(context, "/rest/v1/$table?select=user_id&$key=eq.${entity.id}"))
                val mine = if (myId.isBlank()) false else (0 until rows.length()).any { rows.optJSONObject(it)?.optString("user_id") == myId }
                rows.length() to mine
            }
            count = result.first
            joined = result.second
        } catch (e: Exception) {
            error = e.message ?: "تعذر تحميل معلومات الحساب."
        } finally { loading = false }
    }

    fun joinEntity() {
        if (joining || joined || myId.isBlank()) return
        scope.launch {
            joining = true
            error = null
            try {
                withContext(Dispatchers.IO) {
                    val table = if (isChannel) "wasl_channel_members" else "wasl_community_members"
                    val key = if (isChannel) "channel_id" else "community_id"
                    apiPostWithSessionRefresh(context, "/rest/v1/$table",
                        JSONObject().put(key, entity.id).put("user_id", myId)
                            .put("role", if (isChannel) "subscriber" else "member"))
                }
                joined = true
                count += 1
            } catch (e: Exception) { error = e.message ?: "تعذر الانضمام." }
            finally { joining = false }
        }
    }

    val owner = entity.ownerId == myId && myId.isNotBlank()
    Column(Modifier.fillMaxSize().background(EntityProfileBg)) {
        Row(Modifier.fillMaxWidth().background(EntityProfileCard).padding(horizontal = 7.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(if (isChannel) "ملف القناة" else "ملف المجموعة", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.MoreVert, null, tint = EntityProfileMuted, modifier = Modifier.padding(end = 12.dp))
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF243D57), EntityProfileCard)))
                    .padding(vertical = 25.dp, horizontal = 18.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(122.dp).clip(CircleShape).background(Color(0xFF315675)), contentAlignment = Alignment.Center) {
                            if (!entity.avatarUrl.isNullOrBlank()) AsyncImage(entity.avatarUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            else Text(entity.title.take(1).uppercase(), color = Color.White, fontSize = 45.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(15.dp))
                        Text(entity.title, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        if (entity.username.isNotBlank()) Text("@${entity.username}", color = EntityProfileBlue, fontSize = 15.sp)
                        Spacer(Modifier.height(7.dp))
                        Surface(color = Color(0x332FA8E8), shape = RoundedCornerShape(20.dp)) {
                            Text(if (isChannel) "قناة على WASL" else "مجموعة على WASL", color = EntityProfileBlue, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                        }
                        Spacer(Modifier.height(19.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            ProfileStat(count.toString(), if (isChannel) "مشترك" else "عضو")
                            ProfileStat(if (entity.isPublic) "عام" else "خاص", "الخصوصية")
                            ProfileStat(if (owner) "أنت" else "WASL", "المالك")
                        }
                    }
                }
                Spacer(Modifier.height(17.dp))
                if (!owner) {
                    Button(onClick = ::joinEntity, enabled = !loading && !joining && !joined,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EntityProfileBlue, disabledContainerColor = Color(0xFF2A4055))) {
                        if (joining) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White)
                        else Text(if (joined) if (isChannel) "أنت مشترك" else "أنت عضو" else if (isChannel) "اشتراك في القناة" else "انضمام إلى المجموعة", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                } else {
                    OutlinedButton(onClick = onOpenContent, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Default.Settings, null); Spacer(Modifier.width(8.dp)); Text("فتح وإدارة")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = onOpenContent, modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF263C52))) {
                    Icon(if (isChannel) Icons.Default.Campaign else Icons.Default.Groups, null, tint = Color.White)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isChannel) "عرض منشورات القناة" else "فتح المجموعة", color = Color.White)
                }
                Spacer(Modifier.height(22.dp))
                Text("المعلومات العامة", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                PublicProfileInfo("الاسم", entity.title)
                if (entity.username.isNotBlank()) PublicProfileInfo("اسم المستخدم", "@${entity.username}")
                PublicProfileInfo("النوع", if (isChannel) "قناة" else "مجموعة")
                PublicProfileInfo("المعرّف", entity.id)
                PublicProfileInfo("الوصف", entity.description.ifBlank { "لم تتم إضافة نبذة بعد." })
                PublicProfileInfo("الرؤية", if (entity.isPublic) "متاحة للجميع" else "خاصة بالدعوة")
                error?.let { Text(it, color = Color(0xFFFF9292), fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp)) }
                Spacer(Modifier.height(16.dp))
                Text("يمكن تطوير هذا الملف لاحقاً بإضافة غلاف، روابط، إحصائيات، منشورات مثبتة، وأدوات إدارة خاصة بالمالك.",
                    color = EntityProfileMuted, fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun PublicCompanyProfileScreen(onBack: () -> Unit, onMessage: () -> Unit) {
    Column(Modifier.fillMaxSize().background(EntityProfileBg)) {
        Row(Modifier.fillMaxWidth().background(EntityProfileCard).padding(7.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("ملف حساب الشركة", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF17456A), EntityProfileCard))).padding(vertical = 28.dp),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.size(128.dp).clip(CircleShape).background(EntityProfileBlue), contentAlignment = Alignment.Center) {
                            Text("W", color = Color.White, fontSize = 66.sp, fontWeight = FontWeight.Black)
                        }
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("WASL", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(7.dp))
                            Icon(Icons.Default.Verified, null, tint = EntityProfileBlue, modifier = Modifier.size(24.dp))
                        }
                        Text("@WASL", color = EntityProfileBlue, fontSize = 16.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("الحساب الرسمي للشركة", color = EntityProfileMuted, fontSize = 13.sp)
                        Spacer(Modifier.height(20.dp))
                        ProfileStat("10000", "معرّف الحساب")
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(onClick = onMessage, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EntityProfileBlue)) {
                    Icon(Icons.Default.Chat, null); Spacer(Modifier.width(8.dp)); Text("مراسلة WASL Official", fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(22.dp))
                Text("نبذة الحساب", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                PublicProfileInfo("اسم الحساب", "WASL")
                PublicProfileInfo("اسم المستخدم", "@WASL")
                PublicProfileInfo("المعرّف", "10000")
                PublicProfileInfo("النوع", "حساب شركة رسمي موثّق")
                PublicProfileInfo("النبذة", "حساب مخصص للشعارات الأمنية، وشعارات تسجيل الدخول، وأخبار وتحديثات تطبيق WASL.")
                Spacer(Modifier.height(12.dp))
                Text("معلومات إضافية", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
                PublicProfileInfo("التحديثات", "إعلانات الإصدارات والميزات الجديدة.")
                PublicProfileInfo("الأمان", "تنبيهات تسجيل الدخول والنشاط الأمني المهم.")
                PublicProfileInfo("الدعم", "إرشادات وروابط المساعدة الرسمية.")
                PublicProfileInfo("الهوية", "شارة توثيق، ألوان وهوية بصرية رسمية، وروابط الشركة.")
            }
        }
    }
}

@Composable
private fun ProfileStat(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text(label, color = EntityProfileMuted, fontSize = 11.sp)
    }
}

@Composable
private fun PublicProfileInfo(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp))
        .background(EntityProfileCard).padding(horizontal = 15.dp, vertical = 12.dp)) {
        Text(label, color = EntityProfileMuted, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
    }
}
