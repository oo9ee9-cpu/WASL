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

@Composable fun CallsScreen(onBack:()->Unit) {
 Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=Color.White)};Text("المكالمات",color=Color.White,fontSize=22.sp)}
  Spacer(Modifier.height(60.dp)); Text("لا توجد مكالمات بعد",color=Color.LightGray,fontSize=16.sp)
 }
}
