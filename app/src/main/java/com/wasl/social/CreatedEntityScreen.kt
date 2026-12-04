package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun CreatedEntityScreen(entity: WaslCreatedEntity, onBack: () -> Unit) {
    val bg = Color(0xFF0F1B2A)
    Column(Modifier.fillMaxSize().background(bg)) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF16263A)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text(if (entity.kind == WaslEntityKind.CHANNEL) "القناة" else "المجموعة", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(28.dp))
            Box(Modifier.size(92.dp).clip(CircleShape).background(Color(0xFF2D5C82)), contentAlignment = Alignment.Center) {
                Text(entity.title.take(1), color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Text(entity.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            if (entity.username.isNotBlank()) Text("@${entity.username}", color = Color(0xFF4FA3E0), fontSize = 14.sp)
            Spacer(Modifier.height(14.dp))
            Text(entity.description.ifBlank { if (entity.kind == WaslEntityKind.CHANNEL) "قناتك جاهزة." else "مجموعتك جاهزة." }, color = Color(0xFF91A5B9), fontSize = 13.sp)
            Spacer(Modifier.height(22.dp))
            Text(if (entity.isPublic) "عام" else "خاص", color = Color.White, modifier = Modifier.background(Color(0xFF20364A), RoundedCornerShape(20.dp)).padding(horizontal = 18.dp, vertical = 8.dp))
            if (entity.inviteLink != null) {
                Spacer(Modifier.height(18.dp))
                Text("رابط الدعوة الثابت", color = Color.White, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().background(Color(0xFF16263A), RoundedCornerShape(12.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(entity.inviteLink, color = Color(0xFF4FA3E0), modifier = Modifier.weight(1f), fontSize = 12.sp)
                    Icon(Icons.Default.ContentCopy, null, tint = Color(0xFF91A5B9))
                }
            }
            Spacer(Modifier.height(24.dp))
            Text(if (entity.kind == WaslEntityKind.CHANNEL) "سيتم تطوير منشورات القناة وإدارتها لاحقاً." else "سيتم تطوير محادثات المجموعة وأعضائها لاحقاً.", color = Color(0xFF91A5B9), fontSize = 12.sp)
        }
    }
}
