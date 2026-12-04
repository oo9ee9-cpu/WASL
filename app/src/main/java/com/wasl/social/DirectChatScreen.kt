package com.wasl.social

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------- الألوان ----------
private val BgColor = Color(0xFF0F1B2A)
private val TopBarColor = Color(0xFF16263A)
private val IncomingBubble = Color(0xFF1F3147)
private val OutgoingBubble = Color(0xFF2B5278)
private val Accent = Color(0xFF4FA3E0)
private val SubText = Color(0xFF8FA3B8)
private val OnlineGreen = Color(0xFF3DDC84)

// ---------- نموذج الرسائل ----------
private data class DirectMessage(
    val id: String,
    val senderId: String,
    val text: String,
    val time: String
)

private fun formatMessageTime(value: String): String {
    if (value.isBlank()) return ""
    return try {
        val instant = java.time.Instant.parse(value)
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date.from(instant))
    } catch (_: Exception) {
        try {
            val parsed = java.time.OffsetDateTime.parse(value)
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date.from(parsed.toInstant()))
        } catch (_: Exception) { "" }
    }
}

// ---------- الشاشة الرئيسية ----------
@Composable
fun DirectChatScreen(
    user: WaslUser,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myId = remember {
        context.getSharedPreferences("wasl_session", 0).getString("user_id", "").orEmpty()
    }
    val messages = remember(user.id) { mutableStateListOf<DirectMessage>() }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showProfileScreen by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    suspend fun refreshMessages() {
        if (myId.isBlank()) {
            error = "انتهت جلسة الدخول. سجّل الدخول مجدداً."
            return
        }
        val peer = URLEncoder.encode(user.id, "UTF-8")
        val mine = URLEncoder.encode(myId, "UTF-8")
        val filter = "or=(and(sender_id.eq.$mine,recipient_id.eq.$peer),and(sender_id.eq.$peer,recipient_id.eq.$mine))"
        val raw = withContext(Dispatchers.IO) {
            apiGetWithSessionRefresh(
                context,
                "/rest/v1/messages?select=id,sender_id,recipient_id,content,created_at&$filter&order=created_at.asc&limit=200"
            )
        }
        val array = JSONArray(raw)
        val loaded = (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let { row ->
                DirectMessage(
                    id = row.optString("id"),
                    senderId = row.optString("sender_id"),
                    text = row.optString("content"),
                    time = formatMessageTime(row.optString("created_at"))
                )
            }
        }
        messages.clear()
        messages.addAll(loaded)
    }

    LaunchedEffect(user.id) {
        loading = true
        error = null
        try {
            refreshMessages()
        } catch (e: Exception) {
            error = e.message ?: "تعذر تحميل الرسائل."
        } finally {
            loading = false
        }
    }

    // تحديث دوري للمحادثة حتى تظهر الرسائل الجديدة دون تغيير ملفات أخرى.
    LaunchedEffect(user.id) {
        while (true) {
            delay(6000)
            try {
                refreshMessages()
                error = null
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحديث المحادثة."
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        if (showProfileScreen) {
            ChatProfileScreen(user = user, onBack = { showProfileScreen = false })
        } else {
        Column(
            Modifier.fillMaxSize().background(BgColor)
                .statusBarsPadding().navigationBarsPadding().imePadding()
        ) {
            ChatTopBar(
                name = user.fullName.ifBlank { user.username },
                username = user.username,
                onBack = onBack,
                onCall = {},
                onVideoCall = {},
                onMore = { showMoreMenu = true },
                onOpenProfile = { showProfileScreen = true }
            )

            when {
                loading && messages.isEmpty() -> Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = Accent) }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item { DateChip("Messages") }
                    items(messages, key = { it.id }) { message ->
                        MessageRow(message, isMine = message.senderId == myId)
                    }
                }
            }

            if (error != null) {
                Text(
                    error!!,
                    color = Color(0xFFFF9292),
                    fontSize = 12.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }

            ChatInputBar(
                value = input,
                onValueChange = { input = it },
                onSend = {
                    val text = input.trim()
                    if (text.isNotEmpty() && !sending) {
                        scope.launch {
                            sending = true
                            error = null
                            try {
                                withContext(Dispatchers.IO) {
                                    apiPostWithSessionRefresh(
                                        context,
                                        "/rest/v1/messages",
                                        JSONObject()
                                            .put("sender_id", myId)
                                            .put("recipient_id", user.id)
                                            .put("content", text)
                                    )
                                }
                                input = ""
                                refreshMessages()
                            } catch (e: Exception) {
                                error = e.message ?: "تعذر إرسال الرسالة."
                            } finally {
                                sending = false
                            }
                        }
                    }
                },
                sending = sending
            )
        }
        }
        if (showMoreMenu) {
            ChatMoreOptionsSheet(
                onDismiss = { showMoreMenu = false },
                onOpenProfile = {
                    showMoreMenu = false
                    showProfileScreen = true
                }
            )
        }
    }
}

// ---------- الشريط العلوي ----------
@Composable
private fun ChatTopBar(
    name: String,
    username: String,
    onBack: () -> Unit,
    onCall: () -> Unit,
    onVideoCall: () -> Unit,
    onMore: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(TopBarColor)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = SubText)
        }
        Box(Modifier.size(48.dp).clickable(onClick = onOpenProfile)) {
            Box(
                Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF3A5A7C)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    name.take(1).ifBlank { "?" },
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Box(
                Modifier.size(13.dp).align(Alignment.BottomEnd)
                    .clip(CircleShape).background(TopBarColor).padding(2.dp)
                    .clip(CircleShape).background(OnlineGreen)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).clickable(onClick = onOpenProfile)) {
            Text(name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("@$username", color = Accent, fontSize = 13.sp)
        }
        IconButton(onClick = onCall) { Icon(Icons.Default.Call, null, tint = SubText) }
        IconButton(onClick = onVideoCall) { Icon(Icons.Default.Videocam, null, tint = SubText) }
        IconButton(onClick = onMore) { Icon(Icons.Default.MoreVert, null, tint = SubText) }
    }
}

@Composable
private fun DateChip(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text,
            color = SubText,
            fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(50))
                .background(IncomingBubble.copy(alpha = 0.8f))
                .padding(horizontal = 14.dp, vertical = 4.dp)
        )
    }
}

// ---------- صف الرسالة ----------
@Composable
private fun MessageRow(message: DirectMessage, isMine: Boolean) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start
    ) {
        val shape = if (isMine)
            RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp)
        else
            RoundedCornerShape(16.dp, 16.dp, 16.dp, 4.dp)

        Column(
            Modifier.widthIn(max = 290.dp).clip(shape)
                .background(if (isMine) OutgoingBubble else IncomingBubble)
                .padding(10.dp)
        ) {
            Text(message.text, color = Color.White, fontSize = 16.sp, lineHeight = 22.sp)
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(message.time, color = SubText, fontSize = 11.sp)
                if (isMine) {
                    Spacer(Modifier.width(3.dp))
                    Icon(Icons.Default.DoneAll, null, tint = Accent, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

// ---------- شريط الإدخال ----------
@Composable
private fun ChatInputBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    sending: Boolean
) {
    Row(
        Modifier.fillMaxWidth().background(TopBarColor)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = {}) {
            Icon(Icons.Default.AttachFile, null, tint = SubText)
        }
        IconButton(onClick = {}) {
            Icon(Icons.Default.EmojiEmotions, null, tint = SubText)
        }
        Row(
            Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(50))
                .background(BgColor).padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                if (value.isEmpty()) Text("Message...", color = SubText, fontSize = 16.sp)
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = 16.sp),
                    cursorBrush = SolidColor(Accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Icon(
                if (value.isBlank()) Icons.Default.Mic else Icons.Default.Send,
                null,
                tint = if (value.isBlank()) SubText else Accent,
                modifier = Modifier.size(22.dp).clickable(enabled = value.isNotBlank() && !sending) { onSend() }
            )
        }
        IconButton(onClick = {}) {
            Icon(Icons.Default.Videocam, null, tint = SubText)
        }
    }
}
