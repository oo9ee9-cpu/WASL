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

@Composable fun SettingsScreen(onBack:()->Unit,onSignOut:()->Unit) {
 Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=Color.White)};Text("الإعدادات",color=Color.White,fontSize=22.sp)}
  Spacer(Modifier.height(40.dp)); Text("إعدادات الحساب",color=Color.White,fontSize=18.sp)
  Spacer(Modifier.height(20.dp)); OutlinedButton(onClick=onSignOut){Text("تسجيل الخروج")}
 }
}
