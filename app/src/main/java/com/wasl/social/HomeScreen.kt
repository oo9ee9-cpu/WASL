package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class HomePage { CHATS, CONTACTS, CALLS, SETTINGS, SEARCH, SAVED, CONVERSATION, OFFICIAL }

private val WaslBg = Color(0xFF1D2935)
private val WaslHeader = Color(0xFF202F3D)
private val WaslRow = Color(0xFF1D2935)
private val WaslBlue = Color(0xFF35A9E8)
private val WaslMuted = Color(0xFF91A1B1)
private val WaslText = Color(0xFFF1F4F7)

@Composable
fun WaslHomeScreen(onSignOut: () -> Unit) {
    var page by remember { mutableStateOf(HomePage.CHATS) }
    var selectedUser by remember { mutableStateOf<WaslUser?>(null) }
    fun backToChats() { page = HomePage.CHATS }
    Column(Modifier.fillMaxSize().background(WaslBg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (page) {
                HomePage.SEARCH -> UserSearchScreen(onBack = ::backToChats, onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION })
                HomePage.SAVED -> SavedMessagesScreen(onBack = ::backToChats)
                HomePage.CONVERSATION -> selectedUser?.let { DirectChatScreen(it, onBack = { page = HomePage.SEARCH }) } ?: UserSearchScreen(onBack = ::backToChats, onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION })
                HomePage.OFFICIAL -> OfficialChatScreen(onBack = ::backToChats)
                HomePage.CONTACTS -> ContactsScreen(onBack = ::backToChats, onSearch = { page = HomePage.SEARCH })
                HomePage.CALLS -> CallsScreen(onBack = ::backToChats)
                HomePage.SETTINGS -> SettingsScreen(onBack = ::backToChats, onSignOut = onSignOut)
                HomePage.CHATS -> TelegramStyleChats(
                    onSearch = { page = HomePage.SEARCH },
                    onSaved = { page = HomePage.SAVED },
                    onContacts = { page = HomePage.CONTACTS },
                    onOfficial = { page = HomePage.OFFICIAL }
                )
            }
        }
        TelegramBottomBar(
            selected = when (page) {
                HomePage.CONTACTS -> 1
                HomePage.CALLS -> 2
                HomePage.SETTINGS -> 3
                else -> 0
            },
            onChats = ::backToChats,
            onContacts = { page = HomePage.CONTACTS },
            onCalls = { page = HomePage.CALLS },
            onSettings = { page = HomePage.SETTINGS }
        )
    }
}

@Composable
private fun TelegramStyleChats(onSearch: () -> Unit, onSaved: () -> Unit, onContacts: () -> Unit, onOfficial: () -> Unit) {
    var menuOpen by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(WaslBg)) {
        // Telegram-like compact conversation header
        Row(
            Modifier.fillMaxWidth().background(WaslHeader).padding(start = 17.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(48.dp).clip(CircleShape).background(WaslBlue), contentAlignment = Alignment.Center) {
                Text("W", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("يتم الاتصال...", color = WaslText, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("WASL", color = WaslMuted, fontSize = 12.sp)
            }
            IconButton(onClick = onSearch) {
                Icon(Icons.Default.Search, "بحث", tint = Color.White, modifier = Modifier.size(25.dp))
            }
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, "المزيد", tint = Color.White, modifier = Modifier.size(26.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("البحث عن الأشخاص") }, leadingIcon = { Icon(Icons.Default.PersonSearch, null) }, onClick = { menuOpen = false; onSearch() })
                DropdownMenuItem(text = { Text("الرسائل المحفوظة") }, leadingIcon = { Icon(Icons.Default.Bookmark, null) }, onClick = { menuOpen = false; onSaved() })
                DropdownMenuItem(text = { Text("الأشخاص") }, leadingIcon = { Icon(Icons.Default.People, null) }, onClick = { menuOpen = false; onContacts() })
            }
        }

        // Search field styled like Telegram
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)
                .clip(RoundedCornerShape(28.dp)).background(Color(0xFF2B3947))
                .clickable(onClick = onSearch).padding(horizontal = 17.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = WaslMuted, modifier = Modifier.size(23.dp))
            Spacer(Modifier.width(12.dp))
            Text("البحث في المحادثات", color = WaslMuted, fontSize = 15.sp)
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            item {
                // Archived chats entry (visual navigation affordance)
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onContacts).padding(horizontal = 17.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(54.dp).clip(CircleShape).background(Color(0xFF405568)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Archive, null, tint = Color.White, modifier = Modifier.size(27.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("المحادثات المؤرشفة", color = WaslText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Text("المحادثات التي تنقلها إلى الأرشيف", color = WaslMuted, fontSize = 13.sp, maxLines = 1)
                    }
                }
            }
            item { HorizontalDivider(color = Color(0x223E5060), thickness = 0.7.dp) }
            item {
                TelegramChatRow(
                    title = "الرسائل المحفوظة",
                    preview = "مساحتك الشخصية لحفظ الرسائل والصور والملفات",
                    time = "",
                    avatarText = "",
                    saved = true,
                    onClick = onSaved
                )
            }
            item { HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp) }
            item {
                TelegramChatRow(
                    title = "WASL Official",
                    preview = "مرحباً بك في وَصْل! تابع تحديثات التطبيق ورسائل الأمان.",
                    time = "الآن",
                    avatarText = "W",
                    verified = true,
                    onClick = onOfficial
                )
            }
            item { HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp) }
            item {
                Box(Modifier.fillMaxWidth().padding(top = 38.dp), contentAlignment = Alignment.Center) {
                    Text("ستظهر محادثاتك هنا عندما تبدأ التواصل مع الأشخاص.", color = WaslMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun TelegramChatRow(
    title: String,
    preview: String,
    time: String,
    avatarText: String,
    saved: Boolean = false,
    verified: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(58.dp).clip(CircleShape).background(WaslBlue), contentAlignment = Alignment.Center) {
            if (saved) Icon(Icons.Default.Bookmark, null, tint = Color.White, modifier = Modifier.size(29.dp))
            else Text(avatarText, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = WaslText, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (verified) {
                    Icon(Icons.Default.Verified, null, tint = WaslBlue, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(4.dp))
                }
                if (time.isNotBlank()) Text(time, color = WaslMuted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text(preview, color = WaslMuted, fontSize = 13.sp, maxLines = 1)
        }
    }
}

@Composable
private fun TelegramBottomBar(selected: Int, onChats: () -> Unit, onContacts: () -> Unit, onCalls: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(WaslBg).navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(34.dp)).background(Color(0xFF223242)).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelegramNavItem(Icons.Default.ChatBubble, "المحادثات", selected == 0, onChats)
        TelegramNavItem(Icons.Default.Person, "جهات الاتصال", selected == 1, onContacts)
        TelegramNavItem(Icons.Default.Settings, "الإعدادات", selected == 3, onSettings)
        TelegramNavItem(Icons.Default.Call, "المكالمات", selected == 2, onCalls)
    }
}

@Composable
private fun TelegramNavItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(0.25f).clip(RoundedCornerShape(25.dp))
            .background(if (selected) Color(0xFF29445B) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (selected) WaslBlue else Color(0xFFAFBBC7), modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (selected) WaslBlue else Color(0xFFD3DCE4), fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}
