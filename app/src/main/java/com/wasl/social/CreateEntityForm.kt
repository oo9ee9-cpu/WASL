package com.wasl.social

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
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
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

internal enum class WaslEntityKind { CHANNEL, GROUP }

internal data class WaslCreatedEntity(
    val id: String,
    val title: String,
    val username: String,
    val description: String,
    val avatarUrl: String?,
    val isPublic: Boolean,
    val inviteLink: String?,
    val kind: WaslEntityKind,
    val ownerId: String = ""
)

private val FormBg = Color(0xFF0F1B2A)
private val FormPanel = Color(0xFF16263A)
private val FormBlue = Color(0xFF4FA3E0)
private val FormMuted = Color(0xFF91A5B9)

@Composable
internal fun CreateEntityForm(kind: WaslEntityKind, onBack: () -> Unit, onCreated: (WaslCreatedEntity) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isChannel = kind == WaslEntityKind.CHANNEL
    var title by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(true) }
    var selectedImage by remember { mutableStateOf<Uri?>(null) }
    var creating by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { selectedImage = it }

    Column(Modifier.fillMaxSize().background(FormBg)) {
        Row(Modifier.fillMaxWidth().background(FormPanel).padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(if (isChannel) "إنشاء قناة" else "إنشاء مجموعة", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 18.dp)) {
            Text(if (isChannel) "قناة جديدة" else "مجموعة جديدة", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(18.dp))
            OutlinedButton(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(9.dp))
                Text(if (selectedImage != null) "تم اختيار صورة" else if (isChannel) "اختيار صورة القناة (اختياري)" else "اختيار صورة المجموعة (اختياري)")
            }
            Spacer(Modifier.height(18.dp))
            FormField(if (isChannel) "اسم القناة" else "اسم المجموعة", title, { title = it }, "اكتب الاسم")
            Spacer(Modifier.height(14.dp))
            Text("نوع ${if (isChannel) "القناة" else "المجموعة"}", color = Color.White, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VisibilityChoice("عام", isPublic, Modifier.weight(1f)) { isPublic = true }
                VisibilityChoice("خاص", !isPublic, Modifier.weight(1f)) { isPublic = false }
            }
            if (isPublic) {
                Spacer(Modifier.height(14.dp))
                FormField("اسم المستخدم", username, { username = it.lowercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } }, "مثال: news_wasl")
                Text("سيكون اسم المستخدم عاماً وفريداً.", color = FormMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
            } else {
                Spacer(Modifier.height(10.dp))
                Text("سننشئ رابط دعوة ثابتاً وخاصاً بعد إنشاء ${if (isChannel) "القناة" else "المجموعة"}.", color = FormMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(14.dp))
            FormField("النبذة (اختياري)", description, { description = it }, "اكتب نبذة قصيرة", minLines = 3)
            Spacer(Modifier.height(18.dp))
            if (error != null) Text(error!!, color = Color(0xFFFF9292), fontSize = 12.sp)
            Button(onClick = {
                if (title.isBlank()) { error = "يرجى إدخال الاسم."; return@Button }
                if (isPublic && username.isBlank()) { error = "يرجى إدخال اسم مستخدم عام."; return@Button }
                scope.launch {
                    creating = true; error = null
                    try {
                        val created = withContext(Dispatchers.IO) { createWaslEntity(context, kind, title.trim(), username.trim(), description.trim(), isPublic, selectedImage) }
                        onCreated(created)
                    } catch (e: Exception) { error = e.message ?: "تعذر إنشاء العنصر." }
                    finally { creating = false }
                }
            }, enabled = !creating, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = FormBlue)) {
                if (creating) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(21.dp))
                else Text(if (isChannel) "إنشاء القناة" else "إنشاء المجموعة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun FormField(label: String, value: String, onValueChange: (String) -> Unit, placeholder: String, minLines: Int = 1) {
    Column {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(7.dp))
        OutlinedTextField(value, onValueChange, modifier = Modifier.fillMaxWidth(), placeholder = { Text(placeholder, color = FormMuted) }, minLines = minLines, singleLine = minLines == 1, shape = RoundedCornerShape(13.dp), colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedBorderColor = FormBlue, unfocusedBorderColor = Color(0xFF3A5067), cursorColor = FormBlue))
    }
}

@Composable
private fun VisibilityChoice(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.height(48.dp).background(if (selected) Color(0xFF244563) else FormPanel, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        if (selected) { Icon(Icons.Default.CheckCircle, null, tint = FormBlue, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(label, color = Color.White, fontWeight = FontWeight.Medium)
    }
}

private fun createWaslEntity(context: Context, kind: WaslEntityKind, title: String, username: String, description: String, isPublic: Boolean, imageUri: Uri?): WaslCreatedEntity {
    val prefs = context.getSharedPreferences("wasl_session", 0)
    val ownerId = prefs.getString("user_id", null)?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("تعذر تحديد المستخدم الحالي. سجّل الدخول مجدداً.")
    val token = prefs.getString("access_token", null)?.takeIf { it.isNotBlank() } ?: throw IllegalStateException("سجّل الدخول أولاً.")
    val inviteCode = if (isPublic) null else UUID.randomUUID().toString().replace("-", "")
    val avatarUrl = imageUri?.let { uploadWaslAvatar(context, it, ownerId, token) }
    val body = JSONObject().put(if (kind == WaslEntityKind.CHANNEL) "title" else "name", title).put("owner_id", ownerId).put("description", description).put("is_public", isPublic).put("avatar_url", avatarUrl ?: JSONObject.NULL)
    if (isPublic) body.put("username", username) else body.put("invite_code", inviteCode)
    val table = if (kind == WaslEntityKind.CHANNEL) "wasl_channels" else "wasl_communities"
    val response = apiPostWithSessionRefresh(context, "/rest/v1/$table", body)
    val row = JSONArray(response).optJSONObject(0) ?: throw IllegalStateException("لم يرجع الخادم بيانات العنصر المنشأ.")
    val id = row.optString("id").takeIf { it.isNotBlank() } ?: throw IllegalStateException("لم يتم استلام معرّف العنصر.")
    val memberBody = JSONObject().put(if (kind == WaslEntityKind.CHANNEL) "channel_id" else "community_id", id).put("user_id", ownerId).put("role", "owner")
    val memberTable = if (kind == WaslEntityKind.CHANNEL) "wasl_channel_members" else "wasl_community_members"
    apiPostWithSessionRefresh(context, "/rest/v1/$memberTable", memberBody)
    val link = if (isPublic) null else "wasl://${if (kind == WaslEntityKind.CHANNEL) "channel" else "group"}/$inviteCode"
    return WaslCreatedEntity(id, title, username, description, avatarUrl, isPublic, link, kind, ownerId)
}

private fun uploadWaslAvatar(context: Context, uri: Uri, ownerId: String, accessToken: String): String {
    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
    if (mime !in listOf("image/jpeg", "image/png", "image/webp")) throw IllegalArgumentException("اختر صورة JPG أو PNG أو WEBP.")
    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw IllegalStateException("تعذر قراءة الصورة.")
    if (bytes.size > 5 * 1024 * 1024) throw IllegalArgumentException("حجم الصورة يجب ألا يتجاوز 5 ميغابايت.")
    val ext = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
    val path = "$ownerId/${UUID.randomUUID()}.$ext"
    val connection = (URL("$WASL_URL/storage/v1/object/wasl-entity-avatars/$path").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"; connectTimeout = 15000; readTimeout = 20000
        setRequestProperty("apikey", WASL_ANON); setRequestProperty("Authorization", "Bearer $accessToken")
        setRequestProperty("Content-Type", mime); setRequestProperty("x-upsert", "false"); doOutput = true
    }
    try {
        connection.outputStream.use { it.write(bytes) }
        val code = connection.responseCode
        if (code !in 200..299) { val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty(); throw IllegalStateException("تعذر رفع الصورة ($code): $detail") }
    } finally { connection.disconnect() }
    return "$WASL_URL/storage/v1/object/public/wasl-entity-avatars/$path"
}
