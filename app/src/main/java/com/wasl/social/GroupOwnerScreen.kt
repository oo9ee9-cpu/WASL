package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun GroupOwnerScreen(entity: WaslCreatedEntity, onBack: () -> Unit) {
    var showProfile by remember(entity.id) { mutableStateOf(false) }
    if (showProfile) { PublicEntityProfileScreen(entity, onBack = { showProfile = false }, onOpenContent = { showProfile = false }); return }
    Column(Modifier.fillMaxSize().background(Color(0xFF0F1B2A))) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF16263A)).clickable { showProfile = true }.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
            Text("إدارة المجموعة", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(26.dp))
            Box(Modifier.size(96.dp).clip(CircleShape).background(Color(0xFF2D5C82)), contentAlignment = Alignment.Center) {
                Text(entity.title.take(1), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Text(entity.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            if (entity.username.isNotBlank()) Text("@${entity.username}", color = Color(0xFF4FA3E0), fontSize = 14.sp)
            Spacer(Modifier.height(12.dp))
            Text(entity.description.ifBlank { "لا توجد نبذة لهذه المجموعة." }, color = Color(0xFF91A5B9), fontSize = 13.sp)
            Spacer(Modifier.height(22.dp))
            Text("لوحة مالك المجموعة", color = Color.White, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("هذه الواجهة مخصصة لمن أنشأ المجموعة. ستضاف أدوات الإدارة والأعضاء لاحقاً.", color = Color(0xFF91A5B9), fontSize = 12.sp)
        }
    }
}
