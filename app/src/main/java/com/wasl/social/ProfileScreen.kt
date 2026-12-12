package com.wasl.social

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Verified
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
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private val ProfileBg = Color(0xFF1E2A36)
private val ProfileCard = Color(0xFF243647)
private val ProfileBlue = Color(0xFF35A9E8)
private val ProfileMuted = Color(0xFF91A0AE)

private data class ProfilePalette(
    val background: Color, val card: Color, val accent: Color,
    val muted: Color, val text: Color
)

private fun profilePalette(key: String): ProfilePalette = when (key) {
    "blue" -> ProfilePalette(Color(0xFF020617), Color(0xFF0B2A5B), Color(0xFF1E90FF), Color(0xFF9BBCE8), Color.White)
    "green" -> ProfilePalette(Color(0xFF010A04), Color(0xFF0B3D14), Color(0xFF39FF14), Color(0xFF9BC9A0), Color.White)
    "purple" -> ProfilePalette(Color(0xFF0A0014), Color(0xFF2A0F45), Color(0xFFB44CFF), Color(0xFFC5A6D9), Color.White)
    "red" -> ProfilePalette(Color(0xFF120000), Color(0xFF3A0808), Color(0xFFFF1E1E), Color(0xFFD9A0A0), Color.White)
    "gold" -> ProfilePalette(Color(0xFF0A0600), Color(0xFF3A2608), Color(0xFFFFC43D), Color(0xFFD7C49B), Color.White)
    else -> ProfilePalette(Color(0xFF1E2A36), Color(0xFF243647), Color(0xFF35A9E8), Color(0xFF91A0AE), Color.White)
}

private fun formatCount(n: Int): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000f)
    n >= 1_000 -> String.format("%.1fK", n / 1_000f)
    else -> n.toString()
}

private data class WaslProfileData(
    val id: String,
    val publicId: String,
    val fullName: String,
    val username: String,
    val bio: String,
    val avatarUrl: String?,
    val birthDate: String?,
    val birthPublic: Boolean,
    val theme: String,
    val verified: Boolean,
    val posts: Int,
    val followers: Int,
    val following: Int
)

@Composable
internal fun ProfileScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf<WaslProfileData?>(null) }
    var email by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var editing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var birthPublic by remember { mutableStateOf(false) }
    var theme by remember { mutableStateOf("sunset") }
    var avatarUri by remember { mutableStateOf<Uri?>(null) }
    var themeMenu by remember { mutableStateOf(false) }

    fun loadProfile() {
        scope.launch {
            loading = true
            error = null
            try {
                val result = withContext(Dispatchers.IO) {
                    val auth = JSONObject(apiGetWithSessionRefresh(context, "/auth/v1/user"))
                    val uid = auth.getString("id")
                    val rowText = apiGetWithSessionRefresh(context, "/rest/v1/profiles?select=id,public_id,username,full_name,bio,avatar_url,birth_date,birth_date_public,theme,is_verified,posts_count,followers_count,following_count&id=eq.$uid")
                    val rows = JSONArray(rowText)
                    if (rows.length() == 0) {
                        val meta = auth.optJSONObject("user_metadata") ?: JSONObject()
                        val fallbackName = meta.optString("full_name").ifBlank { auth.optString("email").substringBefore("@") }
                        val fallbackUsername = meta.optString("username").ifBlank { "user_" + uid.replace("-", "").take(8) }
                        apiPostWithSessionRefresh(context, "/rest/v1/profiles", JSONObject()
                            .put("id", uid).put("username", fallbackUsername).put("full_name", fallbackName))
                        val fresh = JSONArray(apiGetWithSessionRefresh(context, "/rest/v1/profiles?select=id,username,full_name,bio,avatar_url,birth_date,birth_date_public,theme,is_verified,posts_count,followers_count,following_count&id=eq.$uid"))
                        auth to fresh.optJSONObject(0)
                    } else auth to rows.getJSONObject(0)
                }
                val auth = result.first
                val row = result.second ?: error("لم يتم العثور على ملف الحساب.")
                email = auth.optString("email")
                val p = WaslProfileData(
                    row.optString("id"), row.optString("public_id"), row.optString("full_name"), row.optString("username"),
                    row.optString("bio"), row.optString("avatar_url").takeIf { it.isNotBlank() },
                    row.optString("birth_date").takeIf { it.isNotBlank() },
                    row.optBoolean("birth_date_public"), row.optString("theme").ifBlank { "sunset" },
                    row.optBoolean("is_verified"), row.optInt("posts_count"),
                    row.optInt("followers_count"), row.optInt("following_count")
                )
                profile = p
                name = p.fullName
                username = p.username
                bio = p.bio
                birthDate = p.birthDate.orEmpty()
                birthPublic = p.birthPublic
                theme = p.theme
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحميل الملف الشخصي."
            } finally { loading = false }
        }
    }

    LaunchedEffect(Unit) { loadProfile() }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        avatarUri = uri
        if (uri != null) editing = true
    }

    fun saveProfile() {
        val current = profile ?: return
        if (name.isBlank()) { error = "الاسم مطلوب"; return }
        if (!Regex("^[a-z0-9_]{3,20}$").matches(username)) { error = "اسم المستخدم يجب أن يكون من 3 إلى 20 حرفاً إنجليزياً أو رقماً أو _"; return }
        scope.launch {
            saving = true
            error = null
            try {
                val updatedAvatar = withContext(Dispatchers.IO) {
                    if (username != current.username) {
                        val encoded = URLEncoder.encode(username, "UTF-8")
                        val existing = JSONArray(apiGetWithSessionRefresh(context, "/rest/v1/profiles?select=id&username=eq.$encoded&id=neq.${current.id}&limit=1"))
                        if (existing.length() > 0) error("اسم المستخدم مستخدم بالفعل")
                    }
                    var avatar = current.avatarUrl
                    avatarUri?.let { avatar = uploadWaslAvatar(context, current.id, it) }
                    apiRequest(context, "/rest/v1/profiles?id=eq.${current.id}", "PATCH",
                        JSONObject().put("full_name", name.trim()).put("username", username)
                            .put("bio", bio.trim().ifBlank { JSONObject.NULL })
                            .put("birth_date", birthDate.trim().ifBlank { JSONObject.NULL })
                            .put("birth_date_public", birthPublic)
                            .put("theme", theme)
                            .put("avatar_url", avatar ?: JSONObject.NULL))
                    avatar
                }
                profile = current.copy(fullName = name.trim(), username = username, bio = bio.trim(),
                    avatarUrl = updatedAvatar, birthDate = birthDate.trim().ifBlank { null },
                    birthPublic = birthPublic, theme = theme)
                avatarUri = null
                editing = false
                Toast.makeText(context, "تم حفظ الملف الشخصي في Supabase", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                error = e.message ?: "تعذر حفظ التغييرات."
            } finally { saving = false }
        }
    }

    val palette = profilePalette(theme)

    Column(Modifier.fillMaxSize().background(palette.background)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("الملف الشخصي", color = palette.text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(onClick = { themeMenu = true }) { Icon(Icons.Default.Palette, null, tint = palette.accent) }
                DropdownMenu(expanded = themeMenu, onDismissRequest = { themeMenu = false }) {
                    listOf("sunset" to "الأصلي", "blue" to "أزرق ليلي", "green" to "أخضر", "purple" to "بنفسجي", "red" to "أحمر", "gold" to "ذهبي").forEach { (key, label) ->
                        DropdownMenuItem(text = { Text(label) }, onClick = {
                            themeMenu = false
                            profile?.let { p ->
                                scope.launch {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            apiRequest(context, "/rest/v1/profiles?id=eq.${p.id}", "PATCH", JSONObject().put("theme", key))
                                        }
                                        theme = key
                                        profile = p.copy(theme = key)
                                        Toast.makeText(context, "تم حفظ الثيم", Toast.LENGTH_SHORT).show()
                                    } catch (e: Exception) {
                                        Toast.makeText(context, e.message ?: "تعذر حفظ الثيم", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                        })
                    }
                }
            }
        }

        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = palette.accent) }
        } else if (profile == null) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(error ?: "تعذر تحميل الملف", color = Color.White)
                TextButton(onClick = ::loadProfile) { Text("إعادة المحاولة", color = palette.accent) }
            }
        } else if (editing) {
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(104.dp).clip(CircleShape).background(palette.card).clickable {
                    imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, contentAlignment = Alignment.Center) {
                    if (avatarUri != null) AsyncImage(model = avatarUri, contentDescription = null, modifier = Modifier.fillMaxSize())
                    else if (!profile!!.avatarUrl.isNullOrBlank()) AsyncImage(model = profile!!.avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Default.AddAPhoto, null, tint = palette.accent, modifier = Modifier.size(46.dp))
                }
                TextButton(onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) { Text("تغيير الصورة", color = palette.accent) }
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("الاسم") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(username, { username = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' }.take(20) }, label = { Text("اسم المستخدم") }, prefix = { Text("@") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(bio, { bio = it.take(150) }, label = { Text("النبذة") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(birthDate, { birthDate = it }, label = { Text("تاريخ الميلاد (YYYY-MM-DD)") }, modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("إظهار تاريخ الميلاد للآخرين", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = birthPublic, onCheckedChange = { birthPublic = it })
                }
            }
            Button(onClick = ::saveProfile, enabled = !saving, modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                if (saving) CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White)
                else Text("حفظ التغييرات")
            }
        } else {
            val p = profile!!
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(24.dp))
                Box(Modifier.size(124.dp).clip(CircleShape).background(palette.accent), contentAlignment = Alignment.Center) {
                    if (!p.avatarUrl.isNullOrBlank()) AsyncImage(model = p.avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize())
                    else Icon(Icons.Default.AccountCircle, null, tint = Color.White, modifier = Modifier.size(90.dp))
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(p.fullName.ifBlank { p.username }, color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                    if (p.verified) { Spacer(Modifier.width(5.dp)); Icon(Icons.Default.Verified, null, tint = palette.accent) }
                }
                Text("@${p.username}", color = palette.accent, fontSize = 16.sp)
                if (p.bio.isNotBlank()) Text(p.bio, color = Color(0xFFD3DCE4), modifier = Modifier.padding(top = 12.dp))
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileMetric("يتابع", p.following, Modifier.weight(1f), palette)
                    ProfileMetric("المتابعون", p.followers, Modifier.weight(1f), palette)
                    ProfileMetric("المنشورات", p.posts, Modifier.weight(1f), palette)
                }
                Spacer(Modifier.height(18.dp))
                ProfileInfo("البريد الإلكتروني", email, palette)
                ProfileInfo("اسم المستخدم", "@${p.username}", palette)
                ProfileInfo("معرّف الحساب", p.publicId, palette)
                ProfileInfo("تاريخ الميلاد", if (p.birthDate.isNullOrBlank()) "غير محدد" else if (p.birthPublic) p.birthDate else "خاص", palette)
                ProfileInfo("نبذة", p.bio.ifBlank { "غير مضافة" }, palette)
                error?.let { Text(it, color = Color(0xFFFF9AA7), modifier = Modifier.padding(8.dp)) }
                Spacer(Modifier.height(18.dp))
                Button(onClick = { editing = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Default.Edit, null); Spacer(Modifier.width(8.dp)); Text("تعديل الملف الشخصي")
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("تسجيل الخروج", color = Color(0xFFFF9AA7)) }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun ProfileMetric(label: String, count: Int, modifier: Modifier, palette: ProfilePalette) {
    Column(modifier.clip(RoundedCornerShape(15.dp)).background(palette.card).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatCount(count), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        Text(label, color = palette.muted, fontSize = 12.sp)
    }
}

@Composable
private fun ProfileInfo(label: String, value: String, palette: ProfilePalette) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp)).background(palette.card).padding(15.dp)) {
        Text(label, color = palette.muted, fontSize = 12.sp)
        Spacer(Modifier.height(5.dp))
        Text(value.ifBlank { "غير متوفر" }, color = Color.White, fontSize = 15.sp)
    }
}

private fun uploadWaslAvatar(context: Context, userId: String, uri: Uri): String {
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("تعذرت قراءة الصورة")
    require(bytes.size <= 5 * 1024 * 1024) { "حجم الصورة يجب ألا يتجاوز 5 ميغابايت" }
    val token = context.getSharedPreferences("wasl_session", 0).getString("access_token", null)
        ?: error("سجّل الدخول أولاً")
    val path = "$userId/avatar_${System.currentTimeMillis()}.jpg"
    val connection = (URL("$WASL_URL/storage/v1/object/avatars/$path").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 15000
        readTimeout = 20000
        doOutput = true
        setRequestProperty("apikey", WASL_ANON)
        setRequestProperty("Authorization", "Bearer $token")
        setRequestProperty("Content-Type", "image/jpeg")
        setRequestProperty("x-upsert", "true")
    }
    try {
        connection.outputStream.use { it.write(bytes) }
        val code = connection.responseCode
        if (code !in 200..299) {
            val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            error("تعذر رفع الصورة ($code): $detail")
        }
    } finally { connection.disconnect() }
    val publicUrl = "$WASL_URL/storage/v1/object/public/avatars/$path"
    apiRequestWithSessionRefresh(context, "/rest/v1/profile_photos", "POST",
        JSONObject().put("user_id", userId).put("url", publicUrl).put("path", path), "return=minimal")
    return publicUrl
}
