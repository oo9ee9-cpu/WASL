package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class HomePage { CHATS, CONTACTS, POSTS, CALLS, SETTINGS, PROFILE, SEARCH, SAVED, CONVERSATION, OFFICIAL, CREATE_CHANNEL, CREATE_GROUP, ENTITY_DETAIL, ENTITY_PROFILE, PUBLIC_PROFILE, COMPANY_PROFILE, SUPPORT, WASLBOT, BOT_CHAT, BOT_PROFILE, TOOLS }

private val TgBackground = Color(0xFF1E2A36)
private val TgHeader = Color(0xFF202F3D)
private val TgSearch = Color(0xFF2B3948)
private val TgBlue = Color(0xFF35A9E8)
private val TgText = Color(0xFFF4F6F8)
private val TgMuted = Color(0xFF91A0AE)

@Composable
fun WaslHomeScreen(onSignOut: () -> Unit) {
    var page by remember { mutableStateOf(HomePage.CHATS) }
    var selectedUser by remember { mutableStateOf<WaslUser?>(null) }
    var selectedProfileId by remember { mutableStateOf<String?>(null) }
    var createdEntity by remember { mutableStateOf<WaslCreatedEntity?>(null) }
    var selectedBot by remember { mutableStateOf<WaslBot?>(null) }
    fun showChats() { page = HomePage.CHATS }
    Column(Modifier.fillMaxSize().background(TgBackground).statusBarsPadding()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (page) {
                HomePage.SEARCH -> UserSearchScreen(onBack = ::showChats, onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION }, onOpenEntity = { createdEntity = it; page = HomePage.ENTITY_DETAIL }, onOpenBot = { bot -> if (bot.id == WaslBot.SYSTEM.id) page = HomePage.WASLBOT else { selectedBot = bot; page = HomePage.BOT_CHAT } })
                HomePage.SAVED -> SavedMessagesScreen(onBack = ::showChats)
                HomePage.TOOLS -> WaslToolsScreen(
                    onBack = ::showChats,
                    onOpenSaved = { page = HomePage.SAVED },
                    onOpenProfile = { page = HomePage.PROFILE },
                    onOpenSettings = { page = HomePage.SETTINGS },
                    onOpenPosts = { page = HomePage.POSTS },
                    onOpenCalls = { page = HomePage.CALLS },
                    onOpenSearch = { page = HomePage.SEARCH },
                    onCreateChannel = { page = HomePage.CREATE_CHANNEL },
                    onCreateGroup = { page = HomePage.CREATE_GROUP }
                )
                HomePage.CONVERSATION -> selectedUser?.let { DirectChatScreen(it, onBack = ::showChats) }
                    ?: UserSearchScreen(onBack = ::showChats, onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION }, onOpenEntity = { createdEntity = it; page = HomePage.ENTITY_DETAIL }, onOpenBot = { bot -> if (bot.id == WaslBot.SYSTEM.id) page = HomePage.WASLBOT else { selectedBot = bot; page = HomePage.BOT_CHAT } })
                HomePage.OFFICIAL -> OfficialChatScreen(onBack = ::showChats)
                HomePage.SUPPORT -> SupportChatScreen(onBack = ::showChats)
                HomePage.WASLBOT -> WaslBotFatherScreen(onBack = ::showChats, onOpenBotChat = { selectedBot = it; page = HomePage.BOT_CHAT })
                HomePage.BOT_PROFILE -> selectedBot?.let { WaslBotPublicProfileScreen(it, onBack = { page = HomePage.BOT_CHAT }, onMessage = { page = HomePage.BOT_CHAT }) } ?: showChats()
                HomePage.BOT_CHAT -> selectedBot?.let { WaslBotChatScreen(it, onBack = ::showChats, onOpenProfile = { page = HomePage.BOT_PROFILE }) } ?: showChats()
                HomePage.CREATE_CHANNEL -> CreateChannelScreen(onBack = ::showChats) { createdEntity = it; page = HomePage.ENTITY_PROFILE }
                HomePage.CREATE_GROUP -> CreateGroupScreen(onBack = ::showChats) { createdEntity = it; page = HomePage.ENTITY_PROFILE }
                HomePage.ENTITY_PROFILE -> createdEntity?.let { entity -> PublicEntityProfileScreen(entity, onBack = ::showChats, onOpenContent = { page = HomePage.ENTITY_DETAIL }) } ?: showChats()
                HomePage.COMPANY_PROFILE -> PublicCompanyProfileScreen(onBack = ::showChats, onMessage = { page = HomePage.OFFICIAL })
                HomePage.ENTITY_DETAIL -> createdEntity?.let { entity ->
                    val currentUserId = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("wasl_session", 0).getString("user_id", null)
                    when {
                        entity.ownerId.isNotBlank() && entity.ownerId == currentUserId && entity.kind == WaslEntityKind.CHANNEL -> ChannelOwnerScreen(entity, onBack = ::showChats)
                        entity.ownerId.isNotBlank() && entity.ownerId == currentUserId && entity.kind == WaslEntityKind.GROUP -> GroupOwnerScreen(entity, onBack = ::showChats)
                        entity.kind == WaslEntityKind.CHANNEL -> ChannelPublicScreen(entity, onBack = ::showChats)
                        else -> GroupPublicScreen(entity, onBack = ::showChats)
                    }
                } ?: showChats()
                HomePage.CONTACTS -> PostsScreen(onBack = ::showChats, onOpenProfile = { selectedUser = null; selectedProfileId = it; page = HomePage.PUBLIC_PROFILE }, onComment = { postId -> /* comments screen is a separate follow-up */ })
                HomePage.POSTS -> PostsScreen(onBack = ::showChats, onOpenProfile = { selectedUser = null; selectedProfileId = it; page = HomePage.PUBLIC_PROFILE })
                HomePage.PUBLIC_PROFILE -> selectedProfileId?.let { id -> PublicUserProfileScreen(userId = id, onBack = { if (selectedUser != null) page = HomePage.SEARCH else page = HomePage.CONTACTS }, onMessage = { user -> selectedUser = user; page = HomePage.CONVERSATION }) } ?: showChats()
                HomePage.CALLS -> CallsScreen(onBack = ::showChats)
                HomePage.SETTINGS -> SettingsScreen(onBack = ::showChats, onSignOut = onSignOut, onOpenSupport = { page = HomePage.SUPPORT }, onOpenTools = { page = HomePage.TOOLS })
                HomePage.PROFILE -> ProfileScreen(onBack = ::showChats, onSignOut = onSignOut)
                HomePage.CHATS -> TelegramConversationList(
                    onSearch = { page = HomePage.SEARCH },
                    onSaved = { page = HomePage.SAVED },
                    onContacts = { page = HomePage.CONTACTS },
                    onOfficial = { page = HomePage.OFFICIAL },
                    onCreateChannel = { page = HomePage.CREATE_CHANNEL },
                    onCreateGroup = { page = HomePage.CREATE_GROUP },
                    onOpenEntity = { createdEntity = it; page = HomePage.ENTITY_DETAIL },
                    onOpenCompanyProfile = { page = HomePage.COMPANY_PROFILE },
                    onOpenWaslBot = { page = HomePage.WASLBOT },
                    onOpenBot = { selectedBot = it; page = HomePage.BOT_CHAT },
                    onOpenUser = { selectedUser = it; page = HomePage.CONVERSATION }
                )
            }
        }
        // إخفاء شريط التنقل الرئيسي أثناء فتح محادثة فردية.
        if (page != HomePage.CONVERSATION && page != HomePage.ENTITY_DETAIL && page != HomePage.ENTITY_PROFILE && page != HomePage.PUBLIC_PROFILE && page != HomePage.COMPANY_PROFILE && page != HomePage.SUPPORT && page != HomePage.BOT_CHAT && page != HomePage.BOT_PROFILE && page != HomePage.WASLBOT) {
            TelegramNavigation(
                selected = when (page) {
                    HomePage.CONTACTS, HomePage.POSTS -> 1
                    HomePage.SETTINGS -> 2
                    HomePage.PROFILE -> 3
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
    onCreateChannel: () -> Unit,
    onCreateGroup: () -> Unit,
    onOpenEntity: (WaslCreatedEntity) -> Unit,
    onOpenWaslBot: () -> Unit,
    onOpenCompanyProfile: () -> Unit,
    onOpenBot: (WaslBot) -> Unit,
    onOpenUser: (WaslUser) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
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
                    DropdownMenuItem(text = { Text("حساب الشركة WASL") }, leadingIcon = { Icon(Icons.Default.Verified, null) }, onClick = { menuExpanded = false; onOpenCompanyProfile() })
                    DropdownMenuItem(text = { Text("WASLBOT • صانع البوتات") }, leadingIcon = { Icon(Icons.Default.SmartToy, null) }, onClick = { menuExpanded = false; onOpenWaslBot() })
                    DropdownMenuItem(text = { Text("الرسائل المحفوظة") }, leadingIcon = { Icon(Icons.Default.Bookmark, null) }, onClick = { menuExpanded = false; onSaved() })
                    DropdownMenuItem(text = { Text("جهات الاتصال") }, leadingIcon = { Icon(Icons.Default.People, null) }, onClick = { menuExpanded = false; onContacts() })
                    DropdownMenuItem(text = { Text("إنشاء قناة") }, leadingIcon = { Icon(Icons.Default.Campaign, null) }, onClick = { menuExpanded = false; onCreateChannel() })
                    DropdownMenuItem(text = { Text("إنشاء مجموعة") }, leadingIcon = { Icon(Icons.Default.GroupAdd, null) }, onClick = { menuExpanded = false; onCreateGroup() })
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 8.dp)
                .height(46.dp).clip(RoundedCornerShape(25.dp)).background(TgSearch)
                .clickable(onClick = onSearch).padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("البحث في المحادثات", color = TgMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.Search, contentDescription = null, tint = TgMuted, modifier = Modifier.size(21.dp))
        }
        val context = androidx.compose.ui.platform.LocalContext.current
        val currentUserId = remember { context.getSharedPreferences("wasl_session", 0).getString("user_id", "").orEmpty() }
        val offlineStore = remember(context) { WaslLocalStore(context) }
        var directPeers by remember { mutableStateOf(offlineStore.peers(currentUserId)) }
        val archivePrefs = remember(context, currentUserId) { context.getSharedPreferences("wasl_chat_archive_" + currentUserId, 0) }
        var archivedIds by remember(currentUserId) { mutableStateOf(archivePrefs.getStringSet("ids", emptySet())?.toSet() ?: emptySet()) }
        var showArchived by remember { mutableStateOf(false) }
        fun updateArchive(peerId: String, archived: Boolean) {
            archivedIds = if (archived) archivedIds + peerId else archivedIds - peerId
            archivePrefs.edit().putStringSet("ids", archivedIds.toSet()).apply()
        }

        LaunchedEffect(currentUserId) {
            directPeers = withContext(Dispatchers.IO) { offlineStore.peers(currentUserId) }
            if (currentUserId.isNotBlank()) {
                if (isWaslNetworkAvailable(context)) {
                    runCatching { directPeers = syncRecentDirectChats(context, currentUserId) }
                }
                if (offlineStore.pending(currentUserId).isNotEmpty()) enqueueWaslOutbox(context)
            }
        }
        // Sync only rows newer than the saved cursor; cached conversation rows stay visible.
        LaunchedEffect(currentUserId) {
            while (true) {
                kotlinx.coroutines.delay(2500)
                if (currentUserId.isNotBlank()) {
                    if (isWaslNetworkAvailable(context)) {
                        runCatching { directPeers = syncRecentDirectChats(context, currentUserId) }
                    }
                    if (offlineStore.pending(currentUserId).isNotEmpty()) enqueueWaslOutbox(context)
                }
            }
        }

        var ownedBots by remember(currentUserId) {
            val cached = runCatching {
                val raw = context.getSharedPreferences("wasl_bots_cache", 0).getString(currentUserId, null)
                if (raw.isNullOrBlank()) emptyList() else {
                    val array = org.json.JSONArray(raw)
                    (0 until array.length()).mapNotNull { i -> array.optJSONObject(i)?.let { WaslBot.from(it) } }
                }
            }.getOrDefault(emptyList())
            mutableStateOf(cached)
        }
        LaunchedEffect(currentUserId) {
            suspend fun loadBots() {
                if (currentUserId.isBlank() || !isWaslNetworkAvailable(context)) return
                runCatching { withContext(Dispatchers.IO) { parseWaslBots(botRequest(context, "list").toString()) } }
                    .onSuccess { loaded ->
                        ownedBots = loaded
                        val cache = org.json.JSONArray()
                        loaded.forEach { bot -> cache.put(org.json.JSONObject()
                            .put("id", bot.id).put("name", bot.name).put("username", bot.username)
                            .put("description", bot.description).put("avatar_url", bot.avatarUrl)
                            .put("public_link", bot.publicLink).put("is_verified", bot.isVerified)
                            .put("enabled", bot.enabled)) }
                        context.getSharedPreferences("wasl_bots_cache", 0).edit()
                            .putString(currentUserId, cache.toString()).apply()
                    }
            }
            loadBots()
            while (true) { kotlinx.coroutines.delay(7000); loadBots() }
        }

        var channelRows by remember { mutableStateOf<List<WaslCreatedEntity>>(emptyList()) }
        var groupRows by remember { mutableStateOf<List<WaslCreatedEntity>>(emptyList()) }
        LaunchedEffect(Unit) {
            try {
                val prefs = context.getSharedPreferences("wasl_session", 0)
                val userId = prefs.getString("user_id", null).orEmpty()
                if (userId.isBlank()) return@LaunchedEffect

                // اعرض فقط القنوات والمجموعات التي انضم إليها هذا الحساب أو يملكها.
                val channelMemberships = org.json.JSONArray(withContext(Dispatchers.IO) {
                    apiGetWithSessionRefresh(context, "/rest/v1/wasl_channel_members?select=channel_id&user_id=eq.$userId")
                })
                val channelIds = (0 until channelMemberships.length()).mapNotNull { channelMemberships.optJSONObject(it)?.optString("channel_id")?.takeIf(String::isNotBlank) }.distinct()
                if (channelIds.isNotEmpty()) {
                    val ids = channelIds.joinToString(",")
                    val rows = org.json.JSONArray(withContext(Dispatchers.IO) {
                        apiGetWithSessionRefresh(context, "/rest/v1/wasl_channels?select=id,owner_id,title,username,description,avatar_url,is_public,invite_code&id=in.($ids)&order=created_at.desc")
                    })
                    channelRows = (0 until rows.length()).mapNotNull { i -> rows.optJSONObject(i)?.let { row ->
                        WaslCreatedEntity(row.optString("id"), row.optString("title"), row.optString("username"), row.optString("description"), row.optString("avatar_url").takeIf { it.isNotBlank() }, row.optBoolean("is_public", true), row.optString("invite_code").takeIf { it.isNotBlank() }?.let { "wasl://channel/$it" }, WaslEntityKind.CHANNEL, row.optString("owner_id"))
                    } }
                } else channelRows = emptyList()

                val groupMemberships = org.json.JSONArray(withContext(Dispatchers.IO) {
                    apiGetWithSessionRefresh(context, "/rest/v1/wasl_community_members?select=community_id&user_id=eq.$userId")
                })
                val groupIds = (0 until groupMemberships.length()).mapNotNull { groupMemberships.optJSONObject(it)?.optString("community_id")?.takeIf(String::isNotBlank) }.distinct()
                if (groupIds.isNotEmpty()) {
                    val ids = groupIds.joinToString(",")
                    val rows = org.json.JSONArray(withContext(Dispatchers.IO) {
                        apiGetWithSessionRefresh(context, "/rest/v1/wasl_communities?select=id,owner_id,name,username,description,avatar_url,is_public,invite_code&id=in.($ids)&order=created_at.desc")
                    })
                    groupRows = (0 until rows.length()).mapNotNull { i -> rows.optJSONObject(i)?.let { row ->
                        WaslCreatedEntity(row.optString("id"), row.optString("name"), row.optString("username"), row.optString("description"), row.optString("avatar_url").takeIf { it.isNotBlank() }, row.optBoolean("is_public", true), row.optString("invite_code").takeIf { it.isNotBlank() }?.let { "wasl://group/$it" }, WaslEntityKind.GROUP, row.optString("owner_id"))
                    } }
                } else groupRows = emptyList()
            } catch (_: Exception) { channelRows = emptyList(); groupRows = emptyList() }
        }
        if (archivedIds.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().background(TgHeader).clickable { showArchived = !showArchived }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Archive, null, tint = TgBlue)
                Spacer(Modifier.width(10.dp))
                Text(if (showArchived) "العودة إلى المحادثات" else "المحادثات المؤرشفة", color = TgText, modifier = Modifier.weight(1f))
                Text(archivedIds.size.toString(), color = TgMuted)
            }
        }
        val visiblePeers = directPeers.filter { (it.id in archivedIds) == showArchived }
        LazyColumn(Modifier.fillMaxSize().pointerInput(showArchived) {
            var distance = 0f
            detectVerticalDragGestures(
                onVerticalDrag = { _, dragAmount ->
                    if (!showArchived && dragAmount > 0) {
                        distance += dragAmount
                        if (distance > 110f) { showArchived = true; distance = 0f }
                    } else if (dragAmount < 0) distance = 0f
                },
                onDragEnd = { distance = 0f },
                onDragCancel = { distance = 0f }
            )
        }, contentPadding = PaddingValues(bottom = 6.dp)) {
            items(visiblePeers, key = { "direct-" + it.id }) { peer ->
                Box(Modifier.fillMaxWidth().pointerInput(peer.id, showArchived) {
                    var drag = 0f
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { _, amount -> drag += amount },
                        onDragEnd = {
                            if (!showArchived && drag < -90f) updateArchive(peer.id, true)
                            if (showArchived && drag > 90f) updateArchive(peer.id, false)
                            drag = 0f
                        },
                        onDragCancel = { drag = 0f }
                    )
                }) {
                    TelegramConversationRow(
                        peer.fullName.ifBlank { peer.username },
                        peer.lastMessage.ifBlank { "@${peer.username}" },
                        peer.lastMessageAt.substringAfter('T').take(5),
                        onClick = { onOpenUser(peer.asUser()) }
                    )
                }
            }
            if (visiblePeers.isNotEmpty()) item {
                HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp)
            }
            items(channelRows, key = { "channel-" + it.id }) { entity ->
                TelegramConversationRow(entity.title, entity.description.ifBlank { "قناة" }, "", avatarUrl = entity.avatarUrl, avatarLetter = entity.title.take(1), onClick = { onOpenEntity(entity) })
            }
            items(groupRows, key = { "group-" + it.id }) { entity ->
                TelegramConversationRow(entity.title, entity.description.ifBlank { "مجموعة" }, "", avatarUrl = entity.avatarUrl, avatarLetter = entity.title.take(1), onClick = { onOpenEntity(entity) })
            }
            item {
                TelegramConversationRow("WASLBOT", "صانع البوتات الرسمي والموثّق في WASL", "", verified = true, onClick = onOpenWaslBot)
            }
            items(ownedBots, key = { "owned-bot-" + it.id }) { bot ->
                TelegramConversationRow(bot.name, "@${bot.username} • بوت", "", verified = bot.isVerified, avatarUrl = bot.avatarUrl, avatarLetter = bot.name.take(1), onClick = { onOpenBot(bot) })
            }
            item { HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp) }
            item {
                TelegramConversationRow("الرسائل المحفوظة", "مساحتك الخاصة لحفظ الرسائل والصور والملفات", "", saved = true, onClick = onSaved)
            }
            item { HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp) }
            item {
                TelegramConversationRow("WASL", "الحساب الرسمي للشركة • التحديثات والأمان", "الآن", verified = true, onClick = onOpenCompanyProfile)
            }
            item { HorizontalDivider(Modifier.padding(start = 82.dp), color = Color(0x223E5060), thickness = 0.7.dp) }
            item {
                Box(Modifier.fillMaxWidth().padding(top = 26.dp), contentAlignment = Alignment.Center) {
                    Text("ستظهر محادثاتك هنا عندما تبدأ التواصل مع الأشخاص.", color = TgMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun TelegramConversationRow(
    title: String, subtitle: String, time: String,
    saved: Boolean = false, verified: Boolean = false, avatarUrl: String? = null, avatarLetter: String? = null, onClick: () -> Unit
) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 15.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).clip(CircleShape).background(TgBlue), contentAlignment = Alignment.Center) {
            if (saved) Icon(Icons.Default.Bookmark, null, tint = Color.White, modifier = Modifier.size(28.dp))
            else if (!avatarUrl.isNullOrBlank()) AsyncImage(model = avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(avatarLetter?.takeIf { it.isNotBlank() } ?: "W", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = TgText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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

@Composable
private fun TelegramNavigation(selected: Int, onChats: () -> Unit, onContacts: () -> Unit, onSettings: () -> Unit, onProfile: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(TgBackground).navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 4.dp).height(62.dp)
            .clip(RoundedCornerShape(28.dp)).background(Color(0xFF223242)).padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelegramNavigationItem(Icons.Default.ChatBubble, "المحادثات", selected == 0, onChats)
        TelegramNavigationItem(Icons.Default.DynamicFeed, "المنشورات", selected == 1, onContacts)
        TelegramNavigationItem(Icons.Default.Settings, "الإعدادات", selected == 2, onSettings)
        TelegramNavigationItem(Icons.Default.AccountCircle, "الملف الشخصي", selected == 3, onProfile)
    }
}

@Composable
private fun RowScope.TelegramNavigationItem(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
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
