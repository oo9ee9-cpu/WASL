package com.wasl.social

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private val ProfileBg = Color(0xFF101923)
private val ProfileCard = Color(0xFF202D3C)
private val ProfileBlue = Color(0xFF35A9E8)

@Composable
fun ProfileScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userId = remember { context.getSharedPreferences("wasl_session", 0).getString("user_id", "").orEmpty() }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var publicId by remember { mutableStateOf("") }
    var avatarUrl by remember { mutableStateOf("") }
    var selectedImage by remember { mutableStateOf<android.net.Uri?>(null) }
    var imageBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            selectedImage = uri
            imageBitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }

    LaunchedEffect(userId) {
        try {
            if (userId.isBlank()) throw IllegalStateException("تعذر تحديد الحساب الحالي.")
            val raw = withContext(Dispatchers.IO) {
                apiGetWithSessionRefresh(context, "/rest/v1/profiles?id=eq.$userId&select=full_name,username,bio,avatar_url,public_id")
            }
            val row = JSONArray(raw).optJSONObject(0) ?: throw IllegalStateException("لم يتم العثور على الملف الشخصي.")
            fullName = row.optString("full_name")
            username = row.optString("username")
            bio = row.optString("bio")
            avatarUrl = row.optString("avatar_url")
            publicId = row.optString("public_id")
        } catch (e: Exception) {
            message = e.message ?: "تعذر تحميل الملف الشخصي."
        } finally { loading = false }
    }

    Column(Modifier.fillMaxSize().background(ProfileBg).verticalScroll(rememberScrollState()).padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("الملف الشخصي", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        if (loading) {
            Box(Modifier.fillMaxWidth().padding(60.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ProfileBlue)
            }
        } else {
            Spacer(Modifier.height(22.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(Modifier.size(132.dp).clip(CircleShape).background(ProfileBlue), contentAlignment = Alignment.Center) {
                        if (imageBitmap != null) {
                            Image(imageBitmap!!.asImageBitmap(), contentDescription = "الصورة الشخصية", modifier = Modifier.fillMaxSize().clip(CircleShape))
                        } else {
                            Text(fullName.firstOrNull()?.toString() ?: "W", color = Color.White, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(Modifier.size(42.dp).clip(CircleShape).clickable { imagePicker.launch("image/*") }, color = ProfileBlue) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.CameraAlt, "تغيير الصورة", tint = Color.White) }
                    }
                }
            }
            Text("تغيير الصورة الشخصية", color = ProfileBlue, fontSize = 13.sp, modifier = Modifier.align(Alignment.CenterHorizontally).clickable { imagePicker.launch("image/*") }.padding(top = 10.dp))
            Spacer(Modifier.height(25.dp))

            Card(colors = CardDefaults.cardColors(containerColor = ProfileCard), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("معرّف WASL", color = Color(0xFF9EABB8), fontSize = 13.sp)
                    Spacer(Modifier.height(5.dp))
                    Text(publicId.ifBlank { "يتم إنشاء المعرّف..." }, color = ProfileBlue, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("معرّف ثابت وفريد لا يمكن تغييره", color = Color(0xFF9EABB8), fontSize = 11.sp)
                }
            }

            Spacer(Modifier.height(18.dp))
            ProfileInput("الاسم الشخصي", fullName, { fullName = it.take(60) })
            Spacer(Modifier.height(12.dp))
            ProfileInput("اسم المستخدم", username, { username = it.filter { c -> c.isLetterOrDigit() || c == '_' || c == '.' }.lowercase().take(24) }, prefix = "@")
            Text("من 3 إلى 24 حرفاً: أحرف إنجليزية وأرقام و _ و . ويجب أن يكون فريداً.", color = Color(0xFF9EABB8), fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp, start = 5.dp))
            Spacer(Modifier.height(12.dp))
            ProfileInput("النبذة الشخصية", bio, { bio = it.take(160) }, singleLine = false)
            Text("${bio.length}/160", color = Color(0xFF9EABB8), fontSize = 11.sp, modifier = Modifier.align(Alignment.End).padding(top = 4.dp))
            Spacer(Modifier.height(22.dp))

            Button(
                onClick = {
                    scope.launch {
                        saving = true
                        message = null
                        try {
                            if (fullName.isBlank()) throw IllegalArgumentException("أدخل اسمك الشخصي.")
                            if (!username.matches(Regex("^[a-z0-9_.]{3,24}$"))) throw IllegalArgumentException("اسم المستخدم يجب أن يكون من 3 إلى 24 حرفاً.")
                            val newAvatar = selectedImage?.let { uri ->
                                withContext(Dispatchers.IO) {
                                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                                    run { apiRequestWithSessionRefresh(context, "/auth/v1/user"); uploadWaslAvatar(context, uri, userId, mime) }
                                }
                            }
                            val body = JSONObject()
                                .put("full_name", fullName.trim())
                                .put("username", username.trim())
                                .put("bio", bio.trim())
                            if (newAvatar != null) body.put("avatar_url", newAvatar)
                            withContext(Dispatchers.IO) {
                                apiRequestWithSessionRefresh(context, "/rest/v1/profiles?id=eq.$userId", "PATCH", body)
                            }
                            if (newAvatar != null) avatarUrl = newAvatar
                            imageBitmap = null
                            selectedImage = null
                            message = "تم حفظ بيانات الملف الشخصي بنجاح."
                        } catch (e: Exception) {
                            message = e.message ?: "تعذر حفظ التغييرات."
                        } finally { saving = false }
                    }
                },
                enabled = !saving,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ProfileBlue),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                else {
                    Icon(Icons.Default.Edit, null)
                    Spacer(Modifier.width(8.dp))
                    Text("حفظ التغييرات", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
            }
            message?.let {
                Text(it, color = if (it.contains("نجاح")) Color(0xFF79D69A) else Color(0xFFFF9D9D), fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp))
            }
            Spacer(Modifier.height(35.dp))
        }
    }
}

@Composable
private fun ProfileInput(label: String, value: String, onValueChange: (String) -> Unit, prefix: String = "", singleLine: Boolean = true) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        leadingIcon = if (prefix.isNotEmpty()) ({ Text(prefix, color = ProfileBlue, fontWeight = FontWeight.Bold) }) else null,
        modifier = Modifier.fillMaxWidth(),
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            focusedBorderColor = ProfileBlue,
            unfocusedBorderColor = Color(0xFF536273),
            focusedLabelColor = ProfileBlue,
            unfocusedLabelColor = Color(0xFF9EABB8),
            cursorColor = ProfileBlue
        )
    )
}
