package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OfficialWelcomeCard(onClick: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(Color(0xFF1C2A3A), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick).padding(15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(58.dp).background(Color(0xFF168DD1), CircleShape), contentAlignment = Alignment.Center) {
            Text("W", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        }
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("WASL Official", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.width(5.dp))
                Icon(Icons.Default.Verified, contentDescription = "حساب رسمي موثق", tint = Color(0xFF2196F3), modifier = Modifier.size(19.dp))
            }
            Text("مرحباً بك في وَصْل! يسعدنا انضمامك إلى مجتمعنا. ابحث عن أصدقائك وابدأ التواصل.", color = Color(0xFFB9C8D8), fontSize = 13.sp, lineHeight = 19.sp)
            Text("رسالة ترحيب رسمية • الآن", color = Color(0xFF6FAFE0), fontSize = 11.sp)
        }
    }
}
