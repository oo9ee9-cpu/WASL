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

private val WaslBg = Color(0xFF101923)
private val WaslPanel = Color(0xFF1D2B3A)
private val WaslBlue = Color(0xFF27A8F2)
private val WaslMuted = Color(0xFF9BAFC2)
private val WaslAccent = Color(0xFFFF9B45)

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
                HomePage.CHATS -> ChatsHome(
                    onSearch = { page = HomePage.SEARCH },
                    onSaved = { page = HomePage.SAVED },
                    onContacts = { page = HomePage.CONTACTS },
                    onOfficial = { page = HomePage.OFFICIAL }
                )
            }
        }
        MainNavigationBar(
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
private fun ChatsHome(onSearch: () -> Unit, onSaved: () -> Unit, onContacts: () -> Unit, onOfficial: () -> Unit) {
    var selectedFilter by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(WaslBg)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 20.dp, top = 10.dp, bottom = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("WASL", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
            Box {
                var menuOpen by remember { mutableStateOf(false) }
                IconButton(onClick = { menuOpen = true }) { Icon(Icons.Default.MoreVert, "المزيد", tint = Color.White, modifier = Modifier.size(28.dp)) }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("البحث عن الأشخاص") }, leadingIcon = { Icon(Icons.Default.Search, null) }, onClick = { menuOpen = false; onSearch() })
                    DropdownMenuItem(text = { Text("الرسائل المحفوظة") }, leadingIcon = { Icon(Icons.Default.Bookmark, null) }, onClick = { menuOpen = false; onSaved() })
                    DropdownMenuItem(text = { Text("الأشخاص") }, leadingIcon = { Icon(Icons.Default.People, null) }, onClick = { menuOpen = false; onContacts() })
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF263747)).clickable(onClick = onSearch).padding(horizontal = 15.dp, vertical = 17.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("ابحث عن رسائل أو أشخاص أو أسماء مستخدمين...", color = WaslMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.Search, null, tint = WaslMuted, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(18.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), horizontalArrangement = Arrangement.End) {
            StoryBubble("+", "أنت", false) { }
            Spacer(Modifier.width(18.dp))
            StoryBubble("W", "WASL", true, onOfficial)
            Spacer(Modifier.width(18.dp))
            StoryBubble("✦", "اكتشف", false, onSearch)
        }
        Spacer(Modifier.height(19.dp))
        Row(Modifier.fillMaxWidth().background(Color(0xFF192838)).padding(horizontal = 18.dp, vertical = 15.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            FilterLabel("المحفوظة", selectedFilter == 2) { selectedFilter = 2; onSaved() }
            FilterLabel("الأشخاص", selectedFilter == 1) { selectedFilter = 1; onContacts() }
            FilterLabel("كل المحادثات", selectedFilter == 0) { selectedFilter = 0 }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(top = 13.dp, bottom = 14.dp)
        ) {
            item { OfficialWelcomeCard(onClick = onOfficial) }
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(WaslPanel)
                        .clickable(onClick = onSaved).padding(horizontal = 15.dp, vertical = 17.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.PushPin, null, tint = WaslMuted, modifier = Modifier.size(25.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                        Text("الرسائل المحفوظة", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("مساحتك الخاصة لحفظ الرسائل والصور والملفات", color = WaslMuted, fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    CircleIcon(Icons.Default.Bookmark)
                }
            }
            item {
                Box(Modifier.fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.Center) {
                    Text("ستظهر محادثاتك هنا عندما تبدأ التواصل مع الأشخاص.", color = WaslMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun StoryBubble(label: String, title: String, selected: Boolean, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(Modifier.size(78.dp).clip(CircleShape).background(if (selected) WaslBlue else Color(0xFF30465B)), contentAlignment = Alignment.Center) {
            Text(label, color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(7.dp))
        Text(title, color = Color(0xFFD1DCE7), fontSize = 13.sp)
    }
}

@Composable
private fun FilterLabel(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(text, color = if (selected) WaslBlue else WaslMuted, fontSize = 15.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        modifier = Modifier.clickable(onClick = onClick))
}

@Composable
private fun CircleIcon(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Box(Modifier.size(52.dp).clip(CircleShape).background(WaslBlue), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(27.dp))
    }
}

@Composable
private fun MainNavigationBar(selected: Int, onChats: () -> Unit, onContacts: () -> Unit, onCalls: () -> Unit, onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF192838)).navigationBarsPadding().padding(horizontal = 9.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        MainNavItem(Icons.Default.ChatBubble, "المحادثات", selected == 0, onChats)
        MainNavItem(Icons.Default.People, "الأشخاص", selected == 1, onContacts)
        MainNavItem(Icons.Default.Call, "المكالمات", selected == 2, onCalls)
        MainNavItem(Icons.Default.Settings, "الإعدادات", selected == 3, onSettings)
    }
}

@Composable
private fun MainNavItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).background(if (selected) Color(0x2635A9F5) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = if (selected) WaslAccent else Color(0xFF91A4B7), modifier = Modifier.size(25.dp))
        Spacer(Modifier.height(3.dp))
        Text(label, color = if (selected) WaslAccent else Color(0xFF91A4B7), fontSize = 10.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}
