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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import kotlinx.coroutines.withTimeoutOrNull
import androidx.work.*
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import java.util.Calendar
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
    val time: String,
    val pending: Boolean = false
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

@Composable
fun DirectChatScreen(
    user: WaslUser,
    onBack: () -> Unit,
    profileContent: (@Composable (onBack: () -> Unit) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val myId = remember {
        context.getSharedPreferences("wasl_session", 0).getString("user_id", "").orEmpty()
    }
    val localStore = remember(context) { WaslLocalStore(context) }
    val messages = remember(user.id) { mutableStateListOf<DirectMessage>() }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var online by remember { mutableStateOf(isWaslNetworkAvailable(context)) }
    var error by remember { mutableStateOf<String?>(null) }
    var showProfileScreen by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var scheduleMillis by remember { mutableLongStateOf(System.currentTimeMillis() + 60000L) }
    var scheduleBusy by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    suspend fun loadLocalMessages() {
        val loaded = withContext(Dispatchers.IO) {
            localStore.messages(myId, user.id).map { row ->
                DirectMessage(row.localId, row.senderId, row.content,
                    formatMessageTime(row.createdAt), row.status == "pending")
            }
        }
        if (loaded != messages.toList()) {
            messages.clear()
            messages.addAll(loaded)
        }
    }

    LaunchedEffect(user.id, myId) {
        withContext(Dispatchers.IO) { localStore.savePeer(myId, user) }
        loadLocalMessages()
        loading = messages.isEmpty() && isWaslNetworkAvailable(context)
        if (myId.isBlank()) {
            error = "انتهت جلسة الدخول. سجّل الدخول مجدداً."
            loading = false
            return@LaunchedEffect
        }
        try {
            if (isWaslNetworkAvailable(context)) {
                syncDirectConversation(context, myId, user.id)
            }
            if (localStore.pending(myId).isNotEmpty()) enqueueWaslOutbox(context)
            loadLocalMessages()
            error = null
        } catch (e: Exception) {
            if (messages.isEmpty()) error = e.message ?: "لا توجد رسائل محفوظة بعد."
        } finally {
            loading = false
        }
    }

    // Fetch only messages newer than the last locally saved server message.
    // The chat history itself is read from SQLite and is never downloaded again.
    LaunchedEffect(user.id, myId) {
        while (true) {
            delay(2200)
            online = isWaslNetworkAvailable(context)
            if (online) {
                runCatching { syncDirectConversation(context, myId, user.id) }
                if (localStore.pending(myId).isNotEmpty()) enqueueWaslOutbox(context)
            }
            runCatching { loadLocalMessages() }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        if (showProfileScreen) {
            if (profileContent != null) profileContent { showProfileScreen = false }
            else ChatProfileScreen(user = user, onBack = { showProfileScreen = false })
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

                if (!online) {
                    Row(
                        Modifier.fillMaxWidth().background(Color(0xFF25384B)).padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CloudOff, null, tint = Color(0xFFFFC66D), modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("أنت غير متصل — محادثاتك محفوظة، وستُرسل الرسائل تلقائياً عند عودة الإنترنت.", color = Color(0xFFFFD99B), fontSize = 11.sp)
                    }
                }
                if (error != null && messages.isEmpty()) {
                    Text(error!!, color = Color(0xFFFF9292), fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp))
                }

                ChatInputBar(
                    value = input,
                    onValueChange = { input = it },
                    onSend = {
                        val text = input.trim()
                        if (text.isNotEmpty() && !sending && myId.isNotBlank()) {
                            scope.launch {
                                sending = true
                                error = null
                                val localId = java.util.UUID.randomUUID().toString()
                                val createdAt = java.time.Instant.now().toString()
                                try {
                                    withContext(Dispatchers.IO) {
                                        localStore.saveMessage(myId, user.id, localId, null,
                                            myId, user.id, text, createdAt, "pending")
                                    }
                                    input = ""
                                    loadLocalMessages()
                                    enqueueWaslOutbox(context)
                                } catch (e: Exception) {
                                    error = e.message ?: "تعذر حفظ الرسالة على الجهاز."
                                } finally {
                                    sending = false
                                }
                            }
                        }
                    },
                    sending = sending,
                    onSchedule = { showScheduleDialog = true }
                )
            }
        }
        if (showScheduleDialog) {
            val selected = Calendar.getInstance().apply { timeInMillis = scheduleMillis }
            AlertDialog(
                onDismissRequest = { if (!scheduleBusy) showScheduleDialog = false },
                title = { Text("جدولة الرسالة") },
                text = { Column {
                    Text("اختر موعد إرسال الرسالة إلى @" + user.username, color = SubText)
                    OutlinedButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = scheduleMillis }
                        DatePickerDialog(context, { _, year, month, day ->
                            val next = Calendar.getInstance().apply { timeInMillis = scheduleMillis }
                            next.set(year, month, day); scheduleMillis = next.timeInMillis
                        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("اختيار التاريخ") }
                    OutlinedButton(onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = scheduleMillis }
                        TimePickerDialog(context, { _, hour, minute ->
                            val next = Calendar.getInstance().apply { timeInMillis = scheduleMillis }
                            next.set(Calendar.HOUR_OF_DAY, hour); next.set(Calendar.MINUTE, minute); next.set(Calendar.SECOND, 0)
                            scheduleMillis = next.timeInMillis
                        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
                    }, modifier = Modifier.fillMaxWidth()) { Text("اختيار الوقت") }
                    Text("الموعد: " + selected.time.toString(), color = SubText, fontSize = 12.sp)
                    Text("الرسالة: " + input, color = SubText, fontSize = 12.sp)
                } },
                confirmButton = {
                    TextButton(enabled = !scheduleBusy, onClick = {
                        val body = input.trim()
                        if (body.isBlank() || scheduleMillis <= System.currentTimeMillis()) {
                            error = "اكتب رسالة واختر موعداً في المستقبل."
                        } else {
                            scope.launch {
                                scheduleBusy = true
                                try {
                                    val id = java.util.UUID.randomUUID().toString()
                                    withContext(Dispatchers.IO) {
                                        apiRequestWithSessionRefresh(context, "/rest/v1/wasl_scheduled_messages", "POST",
                                            JSONObject().put("id", id).put("user_id", myId).put("recipient_id", user.id)
                                                .put("body", body).put("scheduled_for", java.time.Instant.ofEpochMilli(scheduleMillis).toString())
                                                .put("status", "pending"), "return=minimal")
                                    }
                                    val constraints = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
                                    val request = OneTimeWorkRequestBuilder<WaslScheduledDirectMessageWorker>()
                                        .setConstraints(constraints)
                                        .setInitialDelay((scheduleMillis - System.currentTimeMillis()).coerceAtLeast(0L), java.util.concurrent.TimeUnit.MILLISECONDS)
                                        .setInputData(workDataOf("scheduled_id" to id, "sender_id" to myId, "recipient_id" to user.id, "body" to body))
                                        .build()
                                    WorkManager.getInstance(context).enqueueUniqueWork("wasl-scheduled-" + id, ExistingWorkPolicy.REPLACE, request)
                                    input = ""; showScheduleDialog = false; error = null
                                } catch (e: Exception) { error = e.message ?: "تعذرت جدولة الرسالة." }
                                finally { scheduleBusy = false }
                            }
                        }
                    }) { Text(if (scheduleBusy) "جارٍ الحفظ..." else "تأكيد الجدولة") }
                },
                dismissButton = { TextButton(onClick = { showScheduleDialog = false }) { Text("إلغاء") } }
            )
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
                    if (message.pending) {
                        Icon(Icons.Default.Schedule, null, tint = Color(0xFFFFC66D), modifier = Modifier.size(13.dp))
                    } else {
                        Icon(Icons.Default.DoneAll, null, tint = Accent, modifier = Modifier.size(15.dp))
                    }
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
    sending: Boolean,
    onSchedule: () -> Unit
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
                modifier = Modifier.size(22.dp).pointerInput(value, sending) {
                    awaitEachGesture {
                        awaitFirstDown()
                        if (value.isBlank() || sending) return@awaitEachGesture
                        val released = withTimeoutOrNull(5000L) { waitForUpOrCancellation() }
                        if (released == null) onSchedule() else if (!released.pressed) onSend()
                    }
                }
            )
        }
        IconButton(onClick = {}) {
            Icon(Icons.Default.Videocam, null, tint = SubText)
        }
    }
}

internal class WaslScheduledDirectMessageWorker(context: android.content.Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val id = inputData.getString("scheduled_id").orEmpty()
        val sender = inputData.getString("sender_id").orEmpty()
        val recipient = inputData.getString("recipient_id").orEmpty()
        val body = inputData.getString("body").orEmpty()
        if (id.isBlank() || sender.isBlank() || recipient.isBlank() || body.isBlank()) return@withContext Result.failure()
        try {
            apiRequestWithSessionRefresh(applicationContext, "/rest/v1/messages?on_conflict=id", "POST",
                JSONObject().put("id", id).put("sender_id", sender).put("recipient_id", recipient).put("content", body), "resolution=ignore-duplicates,return=minimal")
            apiRequestWithSessionRefresh(applicationContext, "/rest/v1/wasl_scheduled_messages?id=eq." + id,
                "PATCH", JSONObject().put("status", "sent"), "return=minimal")
            Result.success()
        } catch (_: Exception) { Result.retry() }
    }
}
