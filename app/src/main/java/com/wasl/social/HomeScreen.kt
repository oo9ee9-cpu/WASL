package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private enum class HomePage { CHATS, CONTACTS, CALLS, SETTINGS, PROFILE, SEARCH, SAVED, CONVERSATION, OFFICIAL }

private val TgBackground = Color(0xFF1E2A36)
private val TgHeader = Color(0xFF202F3D)
private val TgSearch = Color(0xFF2B3948)
private val TgBlue = Color(0xFF35A9E8)
private val TgText = Color(0xFFF4F6F8)
private val TgMuted = Color(0xFF91A0AE)

private data class InboxConversation(
    val conversationId: String,
    val user: WaslUser,
    val preview: String,
    val timestamp: String
)

@Composable
fun WaslHomeScreen(onSignOut: () -> Unit) {
    var page by remember { mutableStateOf(HomePage.CHATS) }
    var selectedUser by remember { mutableStateOf<WaslUser?>(null) }
    fun showChats() { page = HomePage.CHATS }
    Column(Modifier.fillMaxSize().background(TgBackground).statusBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (page) {
                HomePage.SEARCH -> UserSearchScreen(onBack = ::showChats, onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION })
                HomePage.SAVED -> SavedMessagesScreen(onBack = ::showChats)
                HomePage.CONVERSATION -> selectedUser?.let { DirectChatScreen(it, onBack = ::showChats) }
                    ?: UserSearchScreen(onBack = ::showChats, onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION })
                HomePage.OFFICIAL -> OfficialChatScreen(onBack = ::showChats)
                HomePage.CONTACTS -> ContactsScreen(onBack = ::showChats, onSearch = { page = HomePage.SEARCH })
                HomePage.CALLS -> CallsScreen(onBack = ::showChats)
                HomePage.SETTINGS -> SettingsScreen(onBack = ::showChats, onSignOut = onSignOut)\n                HomePage.PROFILE -> ProfileScreen(onBack = ::showChats)
                HomePage.CHATS -> TelegramConversationList(
                    onSearch = { page = HomePage.SEARCH },
                    onSaved = { page = HomePage.SAVED },
                    onContacts = { page = HomePage.CONTACTS },
                    onOfficial = { page = HomePage.OFFICIAL },
                    onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION }
                )
            }
        }
        // The app's main tabs belong to the inbox/home screen, never inside a chat.
        if (page != HomePage.CONVERSATION) {
            TelegramNavigation(
                selected = when (page) {
                    HomePage.CONTACTS -> 1
                    HomePage.SETTINGS -> 2
                    HomePage.CALLS -> 3
                    else -> 0
                },
                onChats = ::showChats,
                onContacts = { page = HomePage.CONTACTS },
                onSettings = { page = HomePage.SETTINGS },
                onProfile = { page = HomePage.PROFILE }
            )
        }
    }
}

@Composable
private fun TelegramConversationList(
    onSearch: () -> Unit,
    onSaved: () -> Unit,
    onContacts: () -> Unit,
    onOfficial: () -> Unit,
    onOpenUser: (WaslUser) -> Unit
) {
    val context = LocalContext.current
    var conversations by remember { mutableStateOf(emptyList<InboxConversation>()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (isActive) {
            try {
                val raw = withContext(Dispatchers.IO) {
                    apiPostWithSessionRefresh(
                        context,
                        "/rest/v1/rpc/get_my_direct_conversations",
                        JSONObject()
                    )
                }
                val array = JSONArray(raw)
                conversations = (0 until array.length()).mapNotNull { index ->
                    array.optJSONObject(index)?.let { row ->
                        val id = row.optString("other_user_id")
                        if (id.isBlank()) null else InboxConversation(
                            row.optString("conversation_id"),
                            WaslUser(
                                id,
                                row.optString("username"),
                                row.optString("full_name"),
                                row.optString("avatar_url").takeIf { it.isNotBlank() }
                            ),
                            row.optString("last_message"),
                            row.optString("last_message_at")
                        )
                    }
                }
                error = null
            } catch (e: Exception) {
                error = e.message ?: "تعذر تحديث قائمة المحادثات."
            } finally {
                loading = false
            }
            delay(3000)
        }
    }

    Column(Modifier.fillMaxSize().background(TgBackground)) {
        Row(
            Modifier.fillMaxWidth().height(58.dp).background(TgHeader)
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(TgBlue), contentAlignment = Alignment.Center) {
                Text("W", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text("WASL", color = TgText, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text("المحادثات", color = TgMuted, fontSize = 11.sp)
            }
            IconButton(onClick = onSearch, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Default.Search, contentDescription = "بحث", tint = Color.White, modifier = Modifier.size(21.dp))
            }
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.MoreVert, contentDescription = "المزيد", tint = Color.White, modifier = Modifier.size(23.dp))
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(text = { Text("البحث عن الأشخاص") }, leadingIcon = { Icon(Icons.Default.PersonSearch, null) }, onClick = { menuExpanded = false; onSearch() })
                    DropdownMenuItem(text = { Text("الرسائل المحفوظة") }, leadingIcon = { Icon(Icons.Default.Bookmark, null) }, onClick = { menuExpanded = false; onSaved() })
                    DropdownMenuItem(text = { Text("جهات الاتصال") }, leadingIcon = { Icon(Icons.Default.People, null) }, onClick = { menuExpanded = false; onContacts() })
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 8.dp)
                .height(46.dp).clip(RoundedCornerShape(25.dp)).background(TgSearch)
                .clickable(onClick = onSearch).padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("البحث عن اسم مستخدم أو محادثة", color = TgMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.Search, contentDescription = null, tint = TgMuted, modifier = Modifier.size(21.dp))
        }

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
            // Real user conversations are listed first, above Saved Messages and WASL Official.
            items(conversations, key = { it.conversationId }) { conversation ->
                TelegramConversationRow(
                    title = conversation.user.fullName.ifBlank { conversation.user.username },
                    subtitle = conversation.preview.ifBlank { "@${conversation.user.username}" },
                    time = formatInboxTime(conversation.timestamp),
                    onClick = { onOpenUser(conversation.user) }
                )
                HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp)
            }
            if (loading && conversations.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = TgBlue) } }
            }
            if (error != null && conversations.isEmpty()) {
                item { Text(error!!, color = Color(0xFFFFA0A0), modifier = Modifier.padding(16.dp), fontSize = 12.sp) }
            }
            item {
                TelegramConversationRow(
                    title = "الرسائل المحفوظة",
                    subtitle = "مساحتك الخاصة لحفظ الرسائل والصور والملفات",
                    time = "",
                    saved = true,
                    onClick = onSaved
                )
            }
            item { HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp) }
            item {
                TelegramConversationRow(
                    title = "WASL Official",
                    subtitle = "مرحباً بك في وَصْل! تابع تحديثات التطبيق ورسائل الأمان.",
                    time = "الآن",
                    verified = true,
                    onClick = onOfficial
                )
            }
            if (conversations.isEmpty() && !loading) {
                item {
                    Box(Modifier.fillMaxWidth().padding(top = 25.dp), contentAlignment = Alignment.Center) {
                        Text("ابحث عن أي شخص باستخدام اسم المستخدم لبدء محادثة.", color = TgMuted, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun TelegramConversationRow(
    title: String,
    subtitle: String,
    time: String,
    saved: Boolean = false,
    verified: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(TgBlue), contentAlignment = Alignment.Center) {
            if (saved) Icon(Icons.Default.Bookmark, null, tint = Color.White, modifier = Modifier.size(28.dp))
            else Text(title.firstOrNull()?.uppercase() ?: "W", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = TgText, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                if (verified) {
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Default.Verified, null, tint = TgBlue, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.weight(1f))
                if (time.isNotBlank()) Text(time, color = TgMuted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = TgMuted, fontSize = 12.sp, maxLines = 2)
        }
    }
}

private fun formatInboxTime(value: String): String {
    return try {
        val instant = java.time.Instant.parse(value)
        java.time.format.DateTimeFormatter.ofPattern("HH:mm")
            .withZone(java.time.ZoneId.systemDefault()).format(instant)
    } catch (_: Exception) { "" }
}

@Composable
private fun TelegramNavigation(
    selected: Int,
    onChats: () -> Unit,
    onContacts: () -> Unit,
    onSettings: () -> Unit,
    onProfile: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(TgBackground).navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 4.dp).height(62.dp)
            .clip(RoundedCornerShape(28.dp)).background(Color(0xFF223242)).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelegramNavigationItem(Icons.Default.ChatBubble, "المحادثات", selected == 0, onChats)
        TelegramNavigationItem(Icons.Default.Person, "جهات الاتصال", selected == 1, onContacts)
        TelegramNavigationItem(Icons.Default.Settings, "الإعدادات", selected == 2, onSettings)
        TelegramNavigationItem(Icons.Default.AccountCircle, "الملف الشخصي", selected == 3, onProfile)
    }
}

@Composable
private fun RowScope.TelegramNavigationItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Column(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(23.dp))
            .background(if (selected) Color(0xFF29445B) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 1.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = if (selected) TgBlue else Color(0xFFAFBBC7), modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, color = if (selected) TgBlue else Color(0xFFD3DCE4), fontSize = 9.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}
