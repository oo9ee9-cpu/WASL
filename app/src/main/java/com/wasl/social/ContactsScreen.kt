package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun ContactsScreen(onBack:()->Unit,onSearch:()->Unit) {
 Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) { IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=Color.White)}; Text("الأشخاص",color=Color.White,fontSize=22.sp) }
  Spacer(Modifier.height(36.dp)); Text("اعثر على أصدقائك في WASL",color=Color.White,fontSize=20.sp)
  Spacer(Modifier.height(14.dp)); Text("ابحث باستخدام اسم المستخدم أو جزء منه.",color=Color.LightGray)
  Spacer(Modifier.height(22.dp)); Button(onClick=onSearch){Text("بحث عن مستخدم")}
 }
}
