package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class ChatMessage(
    val id: String,
    val sender: String,
    val content: String,
    val createdAt: String
)

private val ChatBg = Color(0xFF101923)
private val ChatHeader = Color(0xFF1B2A38)
private val IncomingBubble = Color(0xFF263747)
private val OutgoingBubble = Color(0xFF245B83)
private val ChatAccent = Color(0xFF45B5F5)

@Composable
fun DirectChatScreen(user: WaslUser, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = context.getSharedPreferences("wasl_session", 0)
    val myId = prefs.getString("user_id", "").orEmpty()
    var conversationId by remember(user.id) { mutableStateOf<String?>(null) }
    var messages by remember(user.id) { mutableStateOf(emptyList<ChatMessage>()) }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    suspend fun openConversation(): String = withContext(Dispatchers.IO) {
        if (myId.isBlank()) throw IllegalStateException("انتهت جلسة الدخول. سجّل الدخول مجدداً.")
        if (myId == user.id) throw IllegalStateException("لا يمكنك مراسلة حسابك الشخصي.")
        val raw = apiPostWithSessionRefresh(
            context,
            "/rest/v1/rpc/get_or_create_direct_conversation",
            JSONObject().put("p_other_user", user.id)
        )
        raw.trim().removeSurrounding("\"").takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("تعذر إنشاء المحادثة.")
    }

    suspend fun refreshMessages(id: String) {
        val encoded = URLEncoder.encode(id, "UTF-8")
        val raw = withContext(Dispatchers.IO) {
            apiGetWithSessionRefresh(
                context,
                "/rest/v1/chat_messages?select=id,sender_id,body,created_at&conversation_id=eq.$encoded&deleted_at=is.null&order=created_at.asc&limit=300"
            )
        }
        val array = JSONArray(raw)
        messages = (0 until array.length()).mapNotNull { index ->
            array.optJSONObject(index)?.let {
                ChatMessage(
                    it.optString("id"),
                    it.optString("sender_id"),
                    it.optString("body"),
                    it.optString("created_at")
                )
            }
        }
    }

    LaunchedEffect(user.id, myId) {
        try {
            loading = true
            error = null
            val id = openConversation()
            conversationId = id
            refreshMessages(id)
            loading = false
            while (isActive) {
                delay(2200)
                refreshMessages(id)
            }
        } catch (e: Exception) {
            loading = false
            error = e.message ?: "تعذر فتح المحادثة."
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    fun sendMessage() {
        val text = draft.trim()
        val targetConversation = conversationId ?: return
        if (text.isEmpty() || busy) return
        if (myId.isBlank() || myId == user.id) {
            error = "لا يمكنك إرسال رسالة إلى هذا الحساب."
            return
        }
        scope.launch {
            busy = true
            error = null
            try {
                withContext(Dispatchers.IO) {
                    apiPostWithSessionRefresh(
                        context,
                        "/rest/v1/chat_messages",
                        JSONObject()
                            .put("conversation_id", targetConversation)
                            .put("sender_id", myId)
                            .put("message_type", "text")
                            .put("body", text)
                    )
                }
                draft = ""
                refreshMessages(targetConversation)
            } catch (e: Exception) {
                error = e.message ?: "تعذر إرسال الرسالة. حاول مرة أخرى."
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(ChatBg)) {
        Row(
            Modifier.fillMaxWidth().height(66.dp).background(ChatHeader).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            }
            Box(
                Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF287FB7)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    user.fullName.firstOrNull()?.uppercase()
                        ?: user.username.firstOrNull()?.uppercase() ?: "?",
                    color = Color.White, fontSize = 19.sp
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(user.fullName.ifBlank { user.username }, color = Color.White, fontSize = 16.sp)
                Text("@${user.username}", color = Color(0xFF9CB3C8), fontSize = 12.sp)
            }
        }

        if (error != null) {
            Surface(color = Color(0xFF492B35), modifier = Modifier.fillMaxWidth()) {
                Text(error!!, color = Color(0xFFFFB5BD), modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp), fontSize = 13.sp)
            }
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = ChatAccent
                )
                messages.isEmpty() && error == null -> Column(
                    Modifier.align(Alignment.Center).padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        Modifier.size(64.dp).clip(CircleShape).background(ChatHeader),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            user.fullName.firstOrNull()?.uppercase()
                                ?: user.username.firstOrNull()?.uppercase() ?: "?",
                            color = ChatAccent, fontSize = 25.sp
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(user.fullName.ifBlank { user.username }, color = Color.White, fontSize = 17.sp)
                    Text("@${user.username}", color = Color(0xFF9CB3C8), fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("ابدأ المحادثة بإرسال أول رسالة.", color = Color(0xFFB4C1CD), fontSize = 13.sp)
                }
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        val mine = msg.sender == myId
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
                        ) {
                            Column(
                                Modifier.widthIn(max = 310.dp)
                                    .clip(
                                        RoundedCornerShape(
                                            topStart = 17.dp, topEnd = 17.dp,
                                            bottomStart = if (mine) 17.dp else 5.dp,
                                            bottomEnd = if (mine) 5.dp else 17.dp
                                        )
                                    )
                                    .background(if (mine) OutgoingBubble else IncomingBubble)
                                    .padding(start = 12.dp, end = 10.dp, top = 8.dp, bottom = 5.dp)
                            ) {
                                Text(msg.content, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp)
                                Text(
                                    formatChatTime(msg.createdAt),
                                    color = Color(0xFFB9C9D7),
                                    fontSize = 10.sp,
                                    modifier = Modifier.align(Alignment.End).padding(top = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().background(ChatBg).navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(28.dp)).background(Color(0xFF263548))
                .padding(start = 17.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f).padding(vertical = 11.dp),
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp, lineHeight = 22.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { sendMessage() }),
                decorationBox = { inner ->
                    Box {
                        if (draft.isEmpty()) Text("اكتب رسالة...", color = Color(0xFFB6C1CD), fontSize = 15.sp)
                        inner()
                    }
                }
            )
            IconButton(
                enabled = draft.isNotBlank() && !busy && conversationId != null,
                onClick = { sendMessage() }
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(21.dp),
                        color = ChatAccent,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(Icons.Default.Send, contentDescription = "إرسال", tint = ChatAccent)
                }
            }
        }
    }
}

private fun formatChatTime(value: String): String {
    return try {
        val input = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US)
        val date = input.parse(value.substringBefore('.').removeSuffix("Z"))
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(date ?: Date())
    } catch (_: Exception) {
        ""
    }
}
