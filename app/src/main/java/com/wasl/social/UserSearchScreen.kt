package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private data class WaslSearchEntity(val entity: WaslCreatedEntity, val subtitle: String)

@Composable
internal fun UserSearchScreen(
    onBack: () -> Unit,
    onOpenUser: (WaslUser) -> Unit,
    onOpenEntity: (WaslCreatedEntity) -> Unit = {},
    onOpenBot: (WaslBot) -> Unit = {}
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var users by remember { mutableStateOf(emptyList<WaslUser>()) }
    var entities by remember { mutableStateOf(emptyList<WaslSearchEntity>()) }
    var bots by remember { mutableStateOf(emptyList<WaslBot>()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query) {
        users = emptyList()
        entities = emptyList()
        bots = emptyList()
        error = null
        val q = query.trim().removePrefix("@").trim()
        if (q.length < 2) { loading = false; return@LaunchedEffect }
        delay(300)
        loading = true
        try {
            val result = withContext(Dispatchers.IO) {
                val encoded = URLEncoder.encode(q, "UTF-8")
                val foundUsers = runCatching {
                    parseUsers(apiPostWithSessionRefresh(context, "/functions/v1/user-search", JSONObject().put("query", q)))
                }.getOrDefault(emptyList())

                val channelArray = JSONArray(apiGetWithSessionRefresh(
                    context, "/rest/v1/wasl_channels?select=id,owner_id,title,username,description,avatar_url,is_public,invite_code&is_public=eq.true&username=ilike.*$encoded*&limit=30"
                ))
                val foundChannels = (0 until channelArray.length()).mapNotNull { i -> channelArray.optJSONObject(i)?.let { row ->
                    WaslSearchEntity(
                        WaslCreatedEntity(row.optString("id"), row.optString("title"), row.optString("username"), row.optString("description"), row.optString("avatar_url").takeIf { it.isNotBlank() }, true, null, WaslEntityKind.CHANNEL, row.optString("owner_id")),
                        "قناة عامة"
                    )
                } }

                val groupArray = JSONArray(apiGetWithSessionRefresh(
                    context, "/rest/v1/wasl_communities?select=id,owner_id,name,username,description,avatar_url,is_public,invite_code&is_public=eq.true&username=ilike.*$encoded*&limit=30"
                ))
                val foundGroups = (0 until groupArray.length()).mapNotNull { i -> groupArray.optJSONObject(i)?.let { row ->
                    WaslSearchEntity(
                        WaslCreatedEntity(row.optString("id"), row.optString("name"), row.optString("username"), row.optString("description"), row.optString("avatar_url").takeIf { it.isNotBlank() }, true, null, WaslEntityKind.GROUP, row.optString("owner_id")),
                        "مجموعة عامة"
                    )
                } }
                val foundBots = runCatching { parseWaslBots(botRequest(context, "search", JSONObject().put("query", q)).toString()) }.getOrDefault(emptyList())
                Triple(foundUsers, foundChannels + foundGroups, foundBots)
            }
            users = result.first
            entities = result.second
            bots = result.third
        } catch (e: Exception) {
            error = e.message ?: "حدث خطأ أثناء البحث. حاول مرة أخرى."
        } finally { loading = false }
    }

    Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("البحث عن الأشخاص والقنوات والمجموعات", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it.take(40) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("اسم المستخدم للقناة أو المجموعة أو الشخص", color = Color.LightGray) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.LightGray) },
            singleLine = true, shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                focusedBorderColor = Color(0xFF35A9F5), unfocusedBorderColor = Color(0xFF465568)
            )
        )
        Spacer(Modifier.height(14.dp))
        when {
            query.trim().removePrefix("@").length < 2 -> Text("اكتب حرفين على الأقل للبحث.", color = Color(0xFFAAB7C7))
            loading -> CircularProgressIndicator(color = Color(0xFF35A9F5), modifier = Modifier.align(Alignment.CenterHorizontally))
            error != null -> Text(error!!, color = Color(0xFFFF9292))
            users.isEmpty() && entities.isEmpty() && bots.isEmpty() && !("waslbot".contains(query.trim().removePrefix("@"), true)) -> Text("لا توجد نتائج مطابقة.", color = Color(0xFFAAB7C7))
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val systemBotMatch = "waslbot".contains(query.trim().removePrefix("@"), true)
                if (systemBotMatch || bots.isNotEmpty()) item { Text("البوتات", color = Color(0xFF4FA3E0), fontWeight = FontWeight.Bold) }
                if (systemBotMatch) item { SearchResultRow("WASLBOT", "@WASLBOT • صانع البوتات • موثّق", onClick = { onOpenBot(WaslBot.SYSTEM) }) }
                items(bots, key = { "bot-" + it.id }) { bot ->
                    SearchResultRow(bot.name, "@${bot.username} • بوت" + if (bot.isVerified) " • موثّق" else "", avatarUrl = bot.avatarUrl, onClick = { onOpenBot(bot) })
                }
                if (users.isNotEmpty()) item { Text("الأشخاص", color = Color(0xFF4FA3E0), fontWeight = FontWeight.Bold) }
                items(users, key = { "user-" + it.id }) { user ->
                    SearchResultRow(user.fullName.ifBlank { user.username }, "@${user.username}", avatarUrl = user.avatarUrl, onClick = { onOpenUser(user) })
                }
                if (entities.isNotEmpty()) item { Text("القنوات والمجموعات", color = Color(0xFF4FA3E0), fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp)) }
                items(entities, key = { it.entity.kind.name + "-" + it.entity.id }) { item ->
                    SearchResultRow(item.entity.title, "@${item.entity.username} • ${item.subtitle}", onClick = { onOpenEntity(item.entity) })
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(title: String, subtitle: String, avatarUrl: String? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF202D3C)).clickable(onClick = onClick).padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF247FC1)), contentAlignment = Alignment.Center) {
            if (!avatarUrl.isNullOrBlank()) AsyncImage(model = avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Text(title.firstOrNull()?.uppercase() ?: "W", color = Color.White, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Color(0xFF9EB2C8), fontSize = 13.sp)
        }
        Text("فتح", color = Color(0xFF35A9F5), fontSize = 12.sp)
    }
}
