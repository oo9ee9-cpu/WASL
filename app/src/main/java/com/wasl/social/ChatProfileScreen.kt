package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ProfileBackground = Color(0xFF0F1B2A)
private val ProfilePanel = Color(0xFF16263A)
private val ProfileAccent = Color(0xFF4FA3E0)
private val ProfileMuted = Color(0xFF8FA3B8)

@Composable
fun ChatProfileScreen(
    user: WaslUser,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize().background(ProfileBackground)
    ) {
        Row(
            Modifier.fillMaxWidth().background(ProfilePanel).padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = Color.White)
            }
            Text("الملف الشخصي", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(42.dp))
            Box(
                Modifier.size(112.dp).clip(CircleShape).background(Color(0xFF3A5A7C)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    user.fullName.trim().take(1).ifBlank { user.username.take(1).ifBlank { "?" } },
                    color = Color.White,
                    fontSize = 42.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(18.dp))
            Text(
                user.fullName.ifBlank { user.username },
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(5.dp))
            Text("@${user.username}", color = ProfileAccent, fontSize = 15.sp)
            Spacer(Modifier.height(30.dp))
            ProfileDetail("اسم المستخدم", "@${user.username}")
            ProfileDetail("الاسم", user.fullName.ifBlank { "غير مضاف" })
            ProfileDetail("معرّف المستخدم", user.id)
            Spacer(Modifier.height(18.dp))
            Text(
                "هذه صفحة الملف الشخصي الأولية. يمكن إضافة الصورة والوصف والمنشورات والمتابعين وبقية الميزات لاحقاً.",
                color = ProfileMuted,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun ProfileDetail(label: String, value: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp)).background(ProfilePanel).padding(15.dp)
    ) {
        Text(label, color = ProfileMuted, fontSize = 11.sp)
        Spacer(Modifier.height(5.dp))
        Text(value, color = Color.White, fontSize = 14.sp)
    }
}
