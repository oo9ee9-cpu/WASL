package com.wasl.social

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// ---------- الألوان ----------
private val BgTop = Color(0xFF0B1622)
private val BgBottom = Color(0xFF13273A)
private val BarColor = Color(0xFF14212F)
private val BubbleColor = Color(0xFF1E3347)
private val Accent = Color(0xFF4FB3F6)
private val AccentDark = Color(0xFF2487D6)
private val SubText = Color(0xFF8FA6BA)
private val ChipBg = Color(0xFF2A4560)
private val ChipSelected = Color(0xFF2F7FC1)

// ---------- نماذج واجهة المنشورات ----------
private data class ChannelReactionUi(
    val emoji: String,
    val count: Int,
    val selected: Boolean = false
)

private data class ChannelPostUi(
    val id: Long,
    val text: String,
    val time: String,
    val views: Int,
    val reactions: List<ChannelReactionUi> = emptyList(),
    val authorLabel: String = "المدير/الأدمن"
)

private fun formatChannelCount(n: Int): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000f)
    n >= 1_000 -> String.format("%.1fK", n / 1_000f)
    else -> n.toString()
}

// يحافظ على نقطة الدخول الحالية المستخدمة من HomeScreen.
@Composable
internal fun ChannelPublicScreen(entity: WaslCreatedEntity, onBack: () -> Unit) {
    ChannelScreen(
        channelName = entity.title,
        initialSubscribers = 15210,
        onBack = onBack
    )
}

// ---------- الشاشة ----------
@Composable
private fun ChannelScreen(
    channelName: String,
    initialSubscribers: Int,
    onBack: () -> Unit,
    onSearch: () -> Unit = {},
    onMore: () -> Unit = {}
) {
    val posts = remember {
        mutableStateListOf(
            ChannelPostUi(
                1,
                "مرحباً بكم في قناتي 🌹\n\nاشتركوا يا شباب في قناتي، نقوم بتنزيل أفضل محتوى ممكن! 🎯🚀",
                "10:45 AM", 2400,
                listOf(
                    ChannelReactionUi("🔥", 312), ChannelReactionUi("❤️", 205),
                    ChannelReactionUi("👍", 148), ChannelReactionUi("🚀", 96)
                )
            ),
            ChannelPostUi(
                2,
                "تحديثات جديدة قادمة قريباً.. ابقوا على تواصل ⚡",
                "11:20 AM", 1800,
                listOf(ChannelReactionUi("👏", 120), ChannelReactionUi("🔥", 87))
            )
        )
    }
    var subscribers by remember { mutableIntStateOf(initialSubscribers) }
    var subscribed by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(listOf(BgTop, BgBottom)))
                val step = 46.dp.toPx()
                var y = step / 2
                var row = 0
                while (y < size.height) {
                    var x = if (row % 2 == 0) step / 2 else step
                    while (x < size.width) {
                        drawCircle(Color.White.copy(alpha = 0.035f), 2.dp.toPx(), Offset(x, y))
                        x += step
                    }
                    y += step
                    row++
                }
            }

            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                ChannelTopBar(channelName, subscribers, onBack, onSearch, onMore)
                PinnedBar()

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(posts, key = { it.id }) { post ->
                        AnimatedPost {
                            PostCard(post = post, onReact = { emoji ->
                                val idx = posts.indexOfFirst { it.id == post.id }
                                if (idx >= 0) {
                                    val updated = post.reactions.map {
                                        if (it.emoji == emoji) it.copy(
                                            selected = !it.selected,
                                            count = if (it.selected) it.count - 1 else it.count + 1
                                        ) else it
                                    }
                                    posts[idx] = post.copy(reactions = updated)
                                }
                            })
                        }
                    }
                }

                AnimatedContent(
                    targetState = subscribed,
                    transitionSpec = {
                        (fadeIn(tween(300)) + slideInVertically { it / 2 }) togetherWith
                            (fadeOut(tween(200)) + slideOutVertically { it / 2 })
                    },
                    label = "bottomBar"
                ) { isSub ->
                    if (!isSub) {
                        SubscribeButton(onClick = {
                            subscribed = true
                            subscribers += 1
                        })
                    } else {
                        MuteBar(muted = muted, onToggle = { muted = !muted })
                    }
                }
            }
        }
    }
}

// ---------- الشريط العلوي ----------
@Composable
private fun ChannelTopBar(
    name: String,
    subscribers: Int,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onMore: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().shadow(6.dp).background(BarColor)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
        }
        Box(
            Modifier.size(46.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Accent, AccentDark)))
                .border(1.5.dp, Color.White.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Text(name.take(1), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(4.dp))
                Icon(Icons.Default.Verified, null, tint = Accent, modifier = Modifier.size(17.dp))
            }
            AnimatedContent(targetState = subscribers, label = "subs") { n ->
                Text("%,d مشترك".format(n), color = SubText, fontSize = 13.sp)
            }
        }
        IconButton(onClick = onSearch) { Icon(Icons.Default.Search, null, tint = Color.White) }
        IconButton(onClick = onMore) { Icon(Icons.Default.MoreVert, null, tint = Color.White) }
    }
}

@Composable
private fun PinnedBar() {
    Row(
        Modifier.fillMaxWidth().background(BarColor.copy(alpha = 0.92f))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(3.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(Accent))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("رسالة مثبتة", color = Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("مرحباً بكم في قناتي 🌹", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, maxLines = 1)
        }
        Icon(Icons.Default.PushPin, null, tint = SubText, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun AnimatedPost(content: @Composable () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { delay(80); visible = true }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 5 } +
            scaleIn(tween(450), initialScale = 0.94f)
    ) { content() }
}

@Composable
private fun PostCard(post: ChannelPostUi, onReact: (String) -> Unit) {
    Column(
        Modifier.widthIn(max = 340.dp).shadow(3.dp, RoundedCornerShape(18.dp, 18.dp, 18.dp, 5.dp))
            .clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 5.dp))
            .background(BubbleColor).padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(post.authorLabel, color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(5.dp))
            Icon(Icons.Default.AdminPanelSettings, null, tint = Accent, modifier = Modifier.size(15.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(post.text, color = Color.White, fontSize = 16.sp, lineHeight = 25.sp)
        if (post.reactions.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                post.reactions.forEach { reaction ->
                    ReactionChip(reaction) { onReact(reaction.emoji) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Visibility, null, tint = SubText, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(formatChannelCount(post.views), color = SubText, fontSize = 12.sp)
            Spacer(Modifier.width(8.dp))
            Text(post.time, color = SubText, fontSize = 12.sp)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.DoneAll, null, tint = Accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Filled.Reply, null, tint = SubText,
                modifier = Modifier.size(20.dp).clickable { })
        }
    }
}

@Composable
private fun ReactionChip(reaction: ChannelReactionUi, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (reaction.selected) 1.08f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "chip"
    )
    Row(
        Modifier.scale(scale).clip(RoundedCornerShape(50))
            .background(if (reaction.selected) ChipSelected else ChipBg)
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(reaction.emoji, fontSize = 14.sp)
        Spacer(Modifier.width(5.dp))
        Text(reaction.count.toString(), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SubscribeButton(onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "press")
    val infinite = rememberInfiniteTransition(label = "pulse")
    val shimmer by infinite.animateFloat(
        initialValue = -1f, targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing)), label = "shimmer"
    )
    val bellRotation by infinite.animateFloat(
        initialValue = -14f, targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "bell"
    )
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp).scale(scale)
            .shadow(14.dp, RoundedCornerShape(30.dp), ambientColor = Accent, spotColor = Accent)
            .clip(RoundedCornerShape(30.dp)).background(Brush.horizontalGradient(listOf(AccentDark, Accent)))
            .drawWithContent {
                drawContent()
                val w = size.width
                val x = w * shimmer
                drawRect(brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                    start = Offset(x - w * 0.2f, 0f), end = Offset(x + w * 0.2f, size.height)
                ))
            }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .height(58.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.NotificationAdd, null, tint = Color.White,
                modifier = Modifier.size(26.dp).graphicsLayer { rotationZ = bellRotation })
            Spacer(Modifier.width(10.dp))
            Text("اشترك الآن", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MuteBar(muted: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(BarColor).clickable(onClick = onToggle)
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(if (muted) Icons.Default.NotificationsOff else Icons.Default.NotificationsActive, null, tint = Accent)
        Spacer(Modifier.width(10.dp))
        Text(if (muted) "تفعيل الإشعارات" else "كتم الإشعارات",
            color = Accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
