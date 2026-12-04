package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val OptionsBackground = Color(0xFF16263A)
private val OptionsText = Color(0xFFF4F6F8)
private val OptionsMuted = Color(0xFF91A5B9)
private val OptionsAccent = Color(0xFF4FA3E0)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatMoreOptionsSheet(
    onDismiss: () -> Unit,
    onOpenProfile: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = OptionsBackground,
        contentColor = OptionsText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = OptionsMuted) }
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
        ) {
            Text(
                "خيارات المحادثة",
                color = OptionsText,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "هذه مساحة مستقلة لإضافة أدوات المحادثة وتطويرها لاحقاً.",
                color = OptionsMuted,
                fontSize = 13.sp
            )
            Spacer(Modifier.height(18.dp))
            ChatOptionRow(Icons.Default.Person, "عرض الملف الشخصي", "فتح صفحة معلومات هذا المستخدم", onOpenProfile)
            HorizontalDivider(color = Color(0x223F5265))
            ChatOptionRow(Icons.Default.Search, "البحث في المحادثة", "قريباً", null)
            HorizontalDivider(color = Color(0x223F5265))
            ChatOptionRow(Icons.Default.PhotoLibrary, "الوسائط والملفات", "قريباً", null)
            HorizontalDivider(color = Color(0x223F5265))
            ChatOptionRow(Icons.Default.Notifications, "إعدادات الإشعارات", "قريباً", null)
            HorizontalDivider(color = Color(0x223F5265))
            ChatOptionRow(Icons.Default.MoreHoriz, "أدوات إضافية", "سيتم تطويرها لاحقاً", null)
        }
    }
}

@Composable
private fun ChatOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?
) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = OptionsAccent, modifier = Modifier.size(25.dp))
        Spacer(Modifier.width(15.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = OptionsText, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = OptionsMuted, fontSize = 11.sp)
        }
        if (onClick == null) {
            Text("قريباً", color = OptionsMuted, fontSize = 10.sp)
        }
    }
}
