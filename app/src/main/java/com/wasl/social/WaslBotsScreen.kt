package com.wasl.social

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private val BotBg = Color(0xFF101923)
private val BotPanel = Color(0xFF1D2B3A)
private val BotBlue = Color(0xFF35A9E8)
private val BotMuted = Color(0xFF9EADBC)

internal data class WaslBot(
    val id: String,
    val name: String,
    val username: String,
    val description: String = "",
    val avatarUrl: String? = null,
    val publicLink: String? = null,
    val isVerified: Boolean = false,
    val enabled: Boolean = true,
    val tokenLast4: String? = null
) {
    companion object {
        fun from(row: JSONObject) = WaslBot(
            id = row.optString("id"),
            name = row.optString("name"),
            username = row.optString("username"),
            description = row.optString("description"),
            avatarUrl = row.optString("avatar_url").takeIf { it.isNotBlank() && it != "null" },
            publicLink = row.optString("public_link").takeIf { it.isNotBlank() && it != "null" },
            isVerified = row.optBoolean("is_verified", false),
            enabled = row.optBoolean("enabled", true),
            tokenLast4 = row.optString("token_last4").takeIf { it.isNotBlank() && it != "null" }
        )
        val SYSTEM = WaslBot(
            id = "wasl-system-botfather",
            name = "WASLBOT",
            username = "WASLBOT",
            description = "صانع وإدارة بوتات WASL",
            isVerified = true
        )
    }
}

internal fun parseWaslBots(raw: String): List<WaslBot> {
    val array = JSONObject(raw).optJSONArray("bots") ?: JSONArray()
    return (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let { WaslBot.from(it) } }
}

internal fun botRequest(context: Context, action: String, values: JSONObject = JSONObject()): JSONObject {
    val body = JSONObject(values.toString()).put("action", action)
    return JSONObject(apiPostWithSessionRefresh(context, "/functions/v1/wasl-bots", body))
}

private data class BotFatherMessage(
    val text: String,
    val fromUser: Boolean = false,
    val token: String? = null,
    val bot: WaslBot? = null,
    val bots: List<WaslBot> = emptyList()
)

@Composable
internal fun WaslBotFatherScreen(
    onBack: () -> Unit,
    onOpenBotChat: (WaslBot) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val userId = remember { context.getSharedPreferences("wasl_session", 0).getString("user_id", "").orEmpty() }
    val messages = remember { mutableStateListOf<BotFatherMessage>() }
    var historyRestored by remember { mutableStateOf(false) }
    LaunchedEffect(userId) {
        val key = "botfather_history_$userId"
        val raw = context.getSharedPreferences("wasl_botfather", 0).getString(key, null)
        if (!raw.isNullOrBlank()) runCatching {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val row = array.optJSONObject(i) ?: continue
                val bot = row.optJSONObject("bot")?.let { WaslBot.from(it) }
                val botsArray = row.optJSONArray("bots") ?: JSONArray()
                val botList = (0 until botsArray.length()).mapNotNull { j -> botsArray.optJSONObject(j)?.let { WaslBot.from(it) } }
                messages.add(BotFatherMessage(row.optString("text"), row.optBoolean("from_user"), null, bot, botList))
            }
        }
        historyRestored = true
    }
    LaunchedEffect(messages.size, historyRestored) {
        if (!historyRestored || userId.isBlank()) return@LaunchedEffect
        val array = JSONArray()
        messages.forEach { message ->
            val row = JSONObject().put("text", message.text).put("from_user", message.fromUser)
            message.bot?.let { row.put("bot", JSONObject().put("id",it.id).put("name",it.name).put("username",it.username)
                .put("description",it.description).put("avatar_url",it.avatarUrl).put("public_link",it.publicLink)
                .put("is_verified",it.isVerified).put("enabled",it.enabled)) }
            if (message.bots.isNotEmpty()) {
                val list = JSONArray()
                message.bots.forEach { bot -> list.put(JSONObject().put("id",bot.id).put("name",bot.name).put("username",bot.username)
                    .put("description",bot.description).put("avatar_url",bot.avatarUrl).put("public_link",bot.publicLink)
                    .put("is_verified",bot.isVerified).put("enabled",bot.enabled)) }
                row.put("bots", list)
            }
            // Bot tokens are deliberately never written to persistent chat history.
            array.put(row)
        }
        context.getSharedPreferences("wasl_botfather", 0).edit()
            .putString("botfather_history_$userId", array.toString()).apply()
    }
    var started by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var pendingBotId by remember { mutableStateOf<String?>(null) }
    var pendingPhotoBot by remember { mutableStateOf<WaslBot?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    suspend fun ownedBots(): List<WaslBot> = withContext(Dispatchers.IO) {
        parseWaslBots(botRequest(context, "list").toString())
    }
    suspend fun findOwned(username: String): WaslBot? =
        ownedBots().firstOrNull { it.username.equals(username.removePrefix("@"), true) }

    suspend fun updateBot(id: String, field: String, value: String): WaslBot {
        val key = when (field) {
            "name" -> "name"
            "username" -> "username"
            "description" -> "description"
            "link" -> "public_link"
            else -> field
        }
        val result = withContext(Dispatchers.IO) {
            botRequest(context, "update", JSONObject().put("bot_id", id).put(key, value))
        }
        return WaslBot.from(result.getJSONObject("bot"))
    }

    suspend fun uploadAvatar(bot: WaslBot, uri: Uri) {
        withContext(Dispatchers.IO) {
            apiGetWithSessionRefresh(context, "/auth/v1/user")
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("تعذر قراءة الصورة.")
            if (bytes.size > 5 * 1024 * 1024) throw IllegalStateException("حجم الصورة أكبر من 5 ميغابايت.")
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (mime !in listOf("image/jpeg", "image/png", "image/webp")) throw IllegalStateException("اختر صورة JPG أو PNG أو WEBP.")
            val ext = when (mime) { "image/png" -> "png"; "image/webp" -> "webp"; else -> "jpg" }
            val path = "$userId/${bot.id}-${System.currentTimeMillis()}.$ext"
            val token = context.getSharedPreferences("wasl_session", 0).getString("access_token", "").orEmpty()
            val connection = (URL("$WASL_URL/storage/v1/object/wasl-bot-avatars/$path").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 25000
                setRequestProperty("apikey", WASL_ANON)
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", mime)
                setRequestProperty("x-upsert", "true")
                doOutput = true
            }
            try {
                connection.outputStream.use { it.write(bytes) }
                val code = connection.responseCode
                val stream = if (code in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) throw IllegalStateException("فشل رفع الصورة ($code): $response")
            } finally { connection.disconnect() }
            val publicUrl = "$WASL_URL/storage/v1/object/public/wasl-bot-avatars/$path"
            botRequest(context, "update", JSONObject().put("bot_id", bot.id).put("avatar_url", publicUrl))
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val bot = pendingPhotoBot
        if (uri != null && bot != null) scope.launch {
            busy = true
            error = null
            try {
                uploadAvatar(bot, uri)
                messages.add(BotFatherMessage("تم تحديث صورة البوت @${bot.username} بنجاح."))
            } catch (e: Exception) { error = e.message ?: "تعذر تحديث الصورة." }
            finally { pendingPhotoBot = null; busy = false }
        }
    }

    suspend fun handleText(raw: String) {
        val text = raw.trim()
        if (text.isBlank()) return
        messages.add(BotFatherMessage(text, fromUser = true))
        error = null

        val pending = pendingAction
        if (pending != null) {
            when (pending) {
                "create_name" -> {
                    if (text.length > 100) { messages.add(BotFatherMessage("الاسم طويل. أرسل اسماً لا يتجاوز 100 حرف.")); return }
                    pendingBotId = text
                    pendingAction = "create_username"
                    messages.add(BotFatherMessage("ممتاز. الآن أرسل اسم المستخدم، ويجب أن ينتهي بكلمة bot. مثال: myhelperbot"))
                    return
                }
                "create_username" -> {
                    val name = pendingBotId.orEmpty()
                    val username = text.removePrefix("@").lowercase()
                    if (!Regex("^[a-z0-9_]{3,29}bot$").matches(username)) {
                        messages.add(BotFatherMessage("اسم المستخدم غير صالح. استخدم أحرفاً إنجليزية صغيرة أو أرقاماً أو _، ويجب أن ينتهي بـ bot."))
                        return
                    }
                    val result = withContext(Dispatchers.IO) {
                        botRequest(context, "create", JSONObject().put("name", name).put("username", username))
                    }
                    val bot = WaslBot.from(result.getJSONObject("bot"))
                    pendingAction = null; pendingBotId = null
                    messages.add(BotFatherMessage("تم إنشاء البوت بنجاح! هذا رمز الدخول الخاص به. انسخه واحفظه الآن؛ لن أستطيع إظهاره كاملاً مرة أخرى.", token = result.optString("token"), bot = bot))
                    return
                }
                "delete_username" -> {
                    val bot = findOwned(text.removePrefix("@"))
                    if (bot == null) { messages.add(BotFatherMessage("لم أجد بوتاً بهذا الاسم ضمن بوتاتك. أرسل اسم المستخدم مرة أخرى.")); return }
                    withContext(Dispatchers.IO) { botRequest(context, "delete", JSONObject().put("bot_id", bot.id)) }
                    pendingAction = null
                    messages.add(BotFatherMessage("تم حذف البوت @${bot.username} نهائياً."))
                    return
                }
                "select_name", "select_username", "select_description", "select_link", "select_photo" -> {
                    val bot = findOwned(text.removePrefix("@"))
                    if (bot == null) { messages.add(BotFatherMessage("لم أجد هذا البوت في حسابك. أرسل اسم المستخدم الصحيح.")); return }
                    when (pending) {
                        "select_photo" -> {
                            pendingAction = null; pendingPhotoBot = bot
                            messages.add(BotFatherMessage("اختر صورة البوت من جهازك."))
                            photoPicker.launch("image/*")
                        }
                        else -> {
                            pendingBotId = bot.id
                            pendingAction = pending.removePrefix("select_") + "_value"
                            val prompt = when (pending) {
                                "select_name" -> "أرسل الاسم الجديد للبوت."
                                "select_username" -> "أرسل اسم المستخدم الجديد المنتهي بـ bot."
                                "select_description" -> "أرسل النبذة الجديدة (حتى 300 حرف)."
                                else -> "أرسل الرابط الجديد ويجب أن يبدأ بـ https://"
                            }
                            messages.add(BotFatherMessage(prompt))
                        }
                    }
                    return
                }
                "name_value", "username_value", "description_value", "link_value" -> {
                    val id = pendingBotId ?: throw IllegalStateException("انتهت عملية التعديل.")
                    val field = pending.removeSuffix("_value")
                    val updated = updateBot(id, field, text)
                    pendingAction = null; pendingBotId = null
                    messages.add(BotFatherMessage("تم تحديث بيانات @${updated.username} بنجاح.", bot = updated))
                    return
                }
            }
        }

        val command = text.lowercase()
        when {
            command == "/start" || command == "/help" -> {
                messages.add(BotFatherMessage(
                    "أنا WASLBOT، صانع البوتات الرسمي والموثّق في WASL.\n\n" +
                    "/createbot — إنشاء بوت جديد (ويمكنك كتابة fehbot/)\n" +
                    "/mybots — عرض بوتاتك\n" +
                    "/deletebot @username — حذف بوت\n" +
                    "/setname @username — تغيير الاسم\n" +
                    "/setusername @username — تغيير اسم المستخدم\n" +
                    "/setdescription @username — تغيير النبذة\n" +
                    "/setphoto @username — تغيير الصورة\n" +
                    "/setlink @username — تغيير الرابط\n" +
                    "/token @username — إصدار رمز جديد وإبطال القديم\n\n" +
                    "أسماء المستخدمين يجب أن تنتهي بـ bot. رمز البوت سري؛ لا تشاركه مع أي شخص.\\n\\nواجهة المطورين: POST https://wvkyalwjjepquhvxfdka.supabase.co/functions/v1/wasl-bots\\nمع الرمز في Authorization: Bearer TOKEN. الأوامر المدعومة: getMe و getUpdates و sendMessage."
                ))
            }
            command == "/createbot" || command == "fehbot/" || command == "/newbot" -> {
                pendingAction = "create_name"
                messages.add(BotFatherMessage("حسناً، لننشئ بوتاً جديداً. أرسل اسم البوت الذي سيظهر للناس."))
            }
            command == "/mybots" -> {
                val bots = ownedBots()
                if (bots.isEmpty()) messages.add(BotFatherMessage("ليس لديك بوتات حتى الآن. اكتب /createbot للبدء."))
                else messages.add(BotFatherMessage("هذه قائمة البوتات التي أنشأتها. اضغط فتح للدخول إلى محادثة أي بوت.", bots = bots))
            }
            command.startsWith("/deletebot") -> {
                val username = text.split(Regex("\\s+")).getOrNull(1)
                if (username.isNullOrBlank()) {
                    pendingAction = "delete_username"
                    messages.add(BotFatherMessage("أرسل اسم المستخدم للبوت الذي تريد حذفه، مثال: @myhelperbot"))
                } else {
                    val bot = findOwned(username)
                    if (bot == null) messages.add(BotFatherMessage("لم أجد هذا البوت ضمن بوتاتك."))
                    else {
                        withContext(Dispatchers.IO) { botRequest(context, "delete", JSONObject().put("bot_id", bot.id)) }
                        messages.add(BotFatherMessage("تم حذف @${bot.username} نهائياً."))
                    }
                }
            }
            command.startsWith("/token") -> {
                val username = text.split(Regex("\\s+")).getOrNull(1)
                val bot = if (username.isNullOrBlank()) null else findOwned(username)
                if (bot == null) messages.add(BotFatherMessage("اكتب الأمر هكذا: /token @username"))
                else {
                    val result = withContext(Dispatchers.IO) { botRequest(context, "rotate_token", JSONObject().put("bot_id", bot.id)) }
                    messages.add(BotFatherMessage("تم إصدار رمز جديد للبوت @${bot.username}. الرمز السابق لم يعد يعمل. احفظ الجديد الآن.", token = result.optString("token"), bot = bot))
                }
            }
            command.startsWith("/setname") -> {
                val username = text.split(Regex("\\s+")).getOrNull(1)
                if (username.isNullOrBlank()) {
                    pendingAction = "select_name"
                    messages.add(BotFatherMessage("أرسل اسم المستخدم للبوت الذي تريد تغيير اسمه."))
                } else {
                    val bot = findOwned(username)
                    if (bot == null) messages.add(BotFatherMessage("لم أجد هذا البوت ضمن بوتاتك."))
                    else { pendingBotId = bot.id; pendingAction = "name_value"; messages.add(BotFatherMessage("أرسل الاسم الجديد للبوت @${bot.username}.")) }
                }
            }
            command.startsWith("/setusername") -> {
                val username = text.split(Regex("\\s+")).getOrNull(1)
                if (username.isNullOrBlank()) {
                    pendingAction = "select_username"
                    messages.add(BotFatherMessage("أرسل اسم المستخدم للبوت الذي تريد تغيير اسم مستخدمه."))
                } else {
                    val bot = findOwned(username)
                    if (bot == null) messages.add(BotFatherMessage("لم أجد هذا البوت ضمن بوتاتك."))
                    else { pendingBotId = bot.id; pendingAction = "username_value"; messages.add(BotFatherMessage("أرسل اسم المستخدم الجديد المنتهي بـ bot.")) }
                }
            }
            command.startsWith("/setdescription") -> {
                val username = text.split(Regex("\\s+")).getOrNull(1)
                if (username.isNullOrBlank()) {
                    pendingAction = "select_description"
                    messages.add(BotFatherMessage("أرسل اسم المستخدم للبوت الذي تريد تغيير نبذته."))
                } else {
                    val bot = findOwned(username)
                    if (bot == null) messages.add(BotFatherMessage("لم أجد هذا البوت ضمن بوتاتك."))
                    else { pendingBotId = bot.id; pendingAction = "description_value"; messages.add(BotFatherMessage("أرسل النبذة الجديدة حتى 300 حرف.")) }
                }
            }
            command.startsWith("/setlink") -> {
                val username = text.split(Regex("\\s+")).getOrNull(1)
                if (username.isNullOrBlank()) {
                    pendingAction = "select_link"
                    messages.add(BotFatherMessage("أرسل اسم المستخدم للبوت الذي تريد تغيير رابطه."))
                } else {
                    val bot = findOwned(username)
                    if (bot == null) messages.add(BotFatherMessage("لم أجد هذا البوت ضمن بوتاتك."))
                    else { pendingBotId = bot.id; pendingAction = "link_value"; messages.add(BotFatherMessage("أرسل الرابط الجديد ويجب أن يبدأ بـ https://")) }
                }
            }
            command.startsWith("/setphoto") -> {
                val username = text.split(Regex("\\s+")).getOrNull(1)
                if (username.isNullOrBlank()) {
                    pendingAction = "select_photo"
                    messages.add(BotFatherMessage("أرسل اسم المستخدم للبوت الذي تريد تغيير صورته."))
                } else {
                    val bot = findOwned(username)
                    if (bot == null) messages.add(BotFatherMessage("لم أجد هذا البوت ضمن بوتاتك."))
                    else { pendingPhotoBot = bot; messages.add(BotFatherMessage("اختر الصورة الجديدة للبوت @${bot.username}.")); photoPicker.launch("image/*") }
                }
            }
            else -> messages.add(BotFatherMessage("لم أفهم هذا الأمر. اكتب /help لعرض قائمة الأوامر."))
        }
    }

    Column(Modifier.fillMaxSize().background(BotBg).statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(62.dp).background(Color(0xFF202F3D)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Box(Modifier.size(42.dp).clip(CircleShape).background(BotBlue), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.SmartToy, null, tint = Color.White, modifier = Modifier.size(25.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("WASLBOT", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Default.Verified, null, tint = BotBlue, modifier = Modifier.size(17.dp))
                }
                Text("صانع البوتات • حساب موثّق", color = BotMuted, fontSize = 11.sp)
            }
            IconButton(onClick = { scope.launch { handleText("/help") ; started = true } }) {
                Icon(Icons.Default.Info, null, tint = Color.White)
            }
        }

        if (!started) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(22.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(94.dp).clip(CircleShape).background(BotPanel), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.SmartToy, null, tint = BotBlue, modifier = Modifier.size(54.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("WASLBOT", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Icon(Icons.Default.Verified, null, tint = BotBlue, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("مرحباً! أنا البوت الرسمي لإدارة وإنشاء بوتات WASL. اضغط بدء لعرض الأوامر.", color = BotMuted, fontSize = 14.sp)
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = {
                        started = true
                        scope.launch { handleText("/start") }
                    }, colors = ButtonDefaults.buttonColors(containerColor = BotBlue), shape = RoundedCornerShape(24.dp)) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text("بدء")
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items(messages) { item ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (item.fromUser) Arrangement.End else Arrangement.Start) {
                        Column(
                            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp))
                                .background(if (item.fromUser) Color(0xFF28527A) else BotPanel).padding(12.dp)
                        ) {
                            Text(item.text, color = Color.White, fontSize = 14.sp)
                            if (item.token != null) {
                                Spacer(Modifier.height(9.dp))
                                SelectionContainer { Text(item.token, color = Color(0xFFBDE6FF), fontSize = 12.sp) }
                                Text("رمز سري — لا تشاركه مع أحد", color = Color(0xFFFFC46B), fontSize = 11.sp)
                                TextButton(onClick = { clipboard.setText(AnnotatedString(item.token)) }) {
                                    Icon(Icons.Default.ContentCopy, null, tint = BotBlue)
                                    Spacer(Modifier.width(5.dp))
                                    Text("نسخ الرمز", color = BotBlue)
                                }
                            }
                            item.bot?.let { bot ->
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { onOpenBotChat(bot) }) {
                                    Icon(Icons.Default.OpenInNew, null)
                                    Spacer(Modifier.width(5.dp))
                                    Text("فتح @${bot.username}")
                                }
                            }
                            item.bots.forEach { bot ->
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 9.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF263B50)).padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    BotAvatar(bot, 38)
                                    Spacer(Modifier.width(8.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(bot.name, color = Color.White, fontWeight = FontWeight.SemiBold)
                                        Text("@${bot.username}", color = BotMuted, fontSize = 11.sp)
                                    }
                                    TextButton(onClick = { onOpenBotChat(bot) }) { Text("فتح", color = BotBlue) }
                                }
                            }
                        }
                    }
                }
                if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = BotBlue) }
            }
            Row(
                Modifier.fillMaxWidth().background(Color(0xFF1B2937)).padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BasicTextField(
                    value = input, onValueChange = { input = it },
                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Color(0xFF293B4E)).padding(horizontal = 15.dp, vertical = 13.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                    decorationBox = { inner -> Box { if (input.isEmpty()) Text("اكتب أمراً...", color = BotMuted, fontSize = 14.sp); inner() } }
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    enabled = !busy && input.isNotBlank(),
                    onClick = {
                        val value = input.trim(); input = ""
                        scope.launch {
                            busy = true
                            try { handleText(value) } catch (e: Exception) { error = e.message ?: "تعذر تنفيذ الأمر." }
                            finally { busy = false }
                        }
                    },
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(BotBlue)
                ) { Icon(Icons.Default.Send, null, tint = Color.White) }
            }
        }
        if (error != null) Text(error!!, color = Color(0xFFFF9292), fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(8.dp))
    }
}

@Composable
internal fun WaslBotChatScreen(bot: WaslBot, onBack: () -> Unit, onOpenProfile: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val messages = remember(bot.id) { mutableStateListOf<JSONObject>() }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    suspend fun refresh() {
        val result = withContext(Dispatchers.IO) {
            botRequest(context, "chat_history", JSONObject().put("bot_id", bot.id))
        }
        val array = result.optJSONArray("messages") ?: JSONArray()
        val loaded = (0 until array.length()).mapNotNull { array.optJSONObject(it) }
        messages.clear()
        messages.addAll(loaded)
    }

    LaunchedEffect(bot.id) {
        loading = true
        try { refresh() } catch (e: Exception) { error = e.message ?: "تعذر تحميل المحادثة." }
        finally { loading = false }
    }
    LaunchedEffect(bot.id) {
        while (true) {
            delay(4000)
            try { refresh(); error = null } catch (e: Exception) { error = e.message ?: "تعذر تحديث المحادثة." }
        }
    }
    LaunchedEffect(messages.size) { if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1) }

    Column(Modifier.fillMaxSize().background(BotBg).statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().height(60.dp).background(Color(0xFF202F3D)).clickable(onClick = onOpenProfile).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            BotAvatar(bot, 40)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(bot.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (bot.isVerified) { Spacer(Modifier.width(4.dp)); Icon(Icons.Default.Verified, null, tint = BotBlue, modifier = Modifier.size(16.dp)) }
                }
                Text("@${bot.username} • بوت", color = BotMuted, fontSize = 11.sp)
                if (bot.description.isNotBlank()) Text(bot.description, color = BotMuted, fontSize = 10.sp, maxLines = 1)
                bot.publicLink?.let { link ->
                    Text(link, color = BotBlue, fontSize = 10.sp, maxLines = 1,
                        modifier = Modifier.clickable { runCatching { uriHandler.openUri(link) } })
                }
            }
        }
        if (loading && messages.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = BotBlue) }
        } else {
            LazyColumn(state = listState, modifier = Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (messages.isEmpty()) item {
                    Text("بدأت محادثتك مع @${bot.username}. أرسل رسالة وسيستلمها البوت عبر واجهة WASL Bot API.", color = BotMuted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(18.dp))
                }
                items(messages, key = { it.optString("id") }) { row ->
                    val mine = row.optString("sender_type") == "user"
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Text(row.optString("body"), color = Color.White, fontSize = 14.sp,
                            modifier = Modifier.widthIn(max = 310.dp).clip(RoundedCornerShape(15.dp))
                                .background(if (mine) Color(0xFF28527A) else BotPanel).padding(12.dp))
                    }
                }
            }
        }
        if (error != null) Text(error!!, color = Color(0xFFFF9292), fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF1B2937)).padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = input, onValueChange = { input = it },
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Color(0xFF293B4E)).padding(horizontal = 15.dp, vertical = 13.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 14.sp),
                decorationBox = { inner -> Box { if (input.isEmpty()) Text("رسالة...", color = BotMuted, fontSize = 14.sp); inner() } }
            )
            Spacer(Modifier.width(8.dp))
            IconButton(enabled = !sending && input.isNotBlank(), onClick = {
                val text = input.trim(); input = ""
                scope.launch {
                    sending = true
                    try {
                        withContext(Dispatchers.IO) { botRequest(context, "chat_send", JSONObject().put("bot_id", bot.id).put("text", text)) }
                        refresh(); error = null
                    } catch (e: Exception) { error = e.message ?: "تعذر إرسال الرسالة." }
                    finally { sending = false }
                }
            }, modifier = Modifier.size(46.dp).clip(CircleShape).background(BotBlue)) {
                if (sending) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                else Icon(Icons.Default.Send, null, tint = Color.White)
            }
        }
    }
}

@Composable
private fun BotAvatar(bot: WaslBot, size: Int) {
    if (!bot.avatarUrl.isNullOrBlank()) {
        AsyncImage(model = bot.avatarUrl, contentDescription = null, modifier = Modifier.size(size.dp).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size.dp).clip(CircleShape).background(BotBlue), contentAlignment = Alignment.Center) {
            Text(bot.name.firstOrNull()?.uppercase() ?: "B", color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size / 2).sp)
        }
    }
}


@Composable
internal fun WaslBotPublicProfileScreen(
    bot: WaslBot,
    onBack: () -> Unit,
    onMessage: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.fillMaxSize().background(BotBg).statusBarsPadding().navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).background(Color(0xFF202F3D)).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("الملف العام", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(BotPanel).padding(vertical = 26.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BotAvatar(bot, 112)
                        Spacer(Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(bot.name, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            if (bot.isVerified) {
                                Spacer(Modifier.width(7.dp))
                                Icon(Icons.Default.Verified, null, tint = BotBlue, modifier = Modifier.size(22.dp))
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text("@${bot.username}", color = BotBlue, fontSize = 15.sp)
                        Text("بوت على WASL", color = BotMuted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(onClick = onMessage, modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BotBlue),
                    shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Default.Chat, null)
                    Spacer(Modifier.width(8.dp))
                    Text("بدء المحادثة")
                }
                Spacer(Modifier.height(22.dp))
                Text("معلومات عامة", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                PublicBotInfoRow("النوع", "بوت")
                PublicBotInfoRow("اسم المستخدم", "@${bot.username}")
                PublicBotInfoRow("حالة الحساب", if (bot.enabled) "نشط" else "غير متاح")
                PublicBotInfoRow("التوثيق", if (bot.isVerified) "حساب موثّق" else "غير موثّق")
                if (bot.description.isNotBlank()) PublicBotInfoRow("نبذة", bot.description)
                bot.publicLink?.let { link ->
                    PublicBotInfoRow("الرابط العام", link)
                    TextButton(onClick = { runCatching { uriHandler.openUri(link) } }) {
                        Icon(Icons.Default.OpenInNew, null, tint = BotBlue)
                        Spacer(Modifier.width(6.dp))
                        Text("فتح الرابط", color = BotBlue)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("تظهر هنا المعلومات العامة فقط. لا يتم عرض رمز البوت أو بيانات مالكه الخاصة.",
                    color = BotMuted, fontSize = 11.sp, lineHeight = 18.sp, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun PublicBotInfoRow(label: String, value: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(14.dp))
        .background(BotPanel).padding(horizontal = 15.dp, vertical = 12.dp)) {
        Text(label, color = BotMuted, fontSize = 11.sp)
        Spacer(Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 14.sp)
    }
}
