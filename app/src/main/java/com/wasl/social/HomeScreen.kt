package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private enum class HomePage { CHATS, CONTACTS, CALLS, SETTINGS, SEARCH, SAVED, CONVERSATION }

@Composable
fun WaslHomeScreen(onSignOut:()->Unit) {
 var page by remember { mutableStateOf(HomePage.CHATS) }
 var selectedUser by remember { mutableStateOf<WaslUser?>(null) }
 when(page) {
  HomePage.SEARCH -> UserSearchScreen(onBack={page=HomePage.CHATS},onOpenUser={selectedUser=it;page=HomePage.CONVERSATION})
  HomePage.SAVED -> SavedMessagesScreen(onBack={page=HomePage.CHATS})
  HomePage.CONVERSATION -> selectedUser?.let { DirectChatScreen(it,onBack={page=HomePage.SEARCH}) }
  HomePage.CONTACTS -> ContactsScreen(onBack={page=HomePage.CHATS},onSearch={page=HomePage.SEARCH})
  HomePage.CALLS -> CallsScreen(onBack={page=HomePage.CHATS})
  HomePage.SETTINGS -> SettingsScreen(onBack={page=HomePage.CHATS},onSignOut=onSignOut)
  HomePage.CHATS -> ChatsHome(onSearch={page=HomePage.SEARCH},onSaved={page=HomePage.SAVED},onContacts={page=HomePage.CONTACTS},onCalls={page=HomePage.CALLS},onSettings={page=HomePage.SETTINGS})
 }
}

@Composable
private fun ChatsHome(onSearch:()->Unit,onSaved:()->Unit,onContacts:()->Unit,onCalls:()->Unit,onSettings:()->Unit) {
 Column(Modifier.fillMaxSize().background(Color(0xFF101923))) {
  Row(Modifier.fillMaxWidth().padding(start=18.dp,end=18.dp,top=18.dp,bottom=12.dp),verticalAlignment=Alignment.CenterVertically) {
   Icon(Icons.Default.Menu,null,tint=Color(0xFFB8C7D8),modifier=Modifier.size(25.dp))
   Spacer(Modifier.width(14.dp))
   Text("WASL",color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
   IconButton(onClick=onSearch){Icon(Icons.Default.Search,null,tint=Color.White)}
   Icon(Icons.Default.DarkMode,null,tint=Color(0xFFB8C7D8))
  }
  Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF263647)).clickable(onClick=onSearch).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
   Icon(Icons.Default.Search,null,tint=Color(0xFF9FB3C8)); Spacer(Modifier.width(10.dp)); Text("ابحث عن رسائل أو أشخاص أو أسماء مستخدمين...",color=Color(0xFF9FB3C8),fontSize=13.sp)
  }
  Spacer(Modifier.height(18.dp))
  Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
   listOf("أنت","WASL","اكتشف").forEachIndexed { i,label ->
    Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.width(64.dp)) {
     Box(Modifier.size(56.dp).clip(CircleShape).background(if(i==1)Color(0xFF168DD1) else Color(0xFF31475D)),contentAlignment=Alignment.Center) {
      Text(if(i==1)"W" else if(i==0)"+" else "✦",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold)
     }
     Spacer(Modifier.height(5.dp)); Text(label,color=Color(0xFFD2DCE7),fontSize=11.sp)
    }
   }
  }
  Spacer(Modifier.height(18.dp))
  Row(Modifier.fillMaxWidth().background(Color(0xFF192635)).padding(horizontal=16.dp,vertical=12.dp),horizontalArrangement=Arrangement.SpaceBetween) {
   Text("كل المحادثات",color=Color(0xFF39A9F5),fontWeight=FontWeight.Bold)
   Text("الأشخاص",color=Color(0xFFB2C0CF),modifier=Modifier.clickable(onClick=onContacts))
   Text("المحفوظة",color=Color(0xFFB2C0CF),modifier=Modifier.clickable(onClick=onSaved))
  }
  LazyColumn(Modifier.weight(1f).padding(horizontal=14.dp),verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(top=14.dp,bottom=12.dp)) {
   item { OfficialWelcomeCard() }
   item {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(Color(0xFF1D2A39)).clickable(onClick=onSaved).padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
     Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF168DD1)),contentAlignment=Alignment.Center){Icon(Icons.Default.Bookmark,null,tint=Color.White)}
     Spacer(Modifier.width(12.dp))
     Column(Modifier.weight(1f)){Text("الرسائل المحفوظة",color=Color.White,fontWeight=FontWeight.Bold);Text("مساحتك الخاصة لحفظ الرسائل المهمة",color=Color(0xFF9FB0C2),fontSize=12.sp)}
     Icon(Icons.Default.PushPin,null,tint=Color(0xFF9FB0C2))
    }
   }
   item {
    Box(Modifier.fillMaxWidth().padding(top=18.dp),contentAlignment=Alignment.Center) {
     Text("ستظهر محادثاتك هنا عندما تبدأ التواصل مع الأشخاص.",color=Color(0xFF91A1B2),fontSize=13.sp)
    }
   }
  }
  Row(Modifier.fillMaxWidth().background(Color(0xFF172330)).padding(vertical=12.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically) {
   BottomItem(Icons.Default.ChatBubble,"المحادثات",true) {}
   BottomItem(Icons.Default.People,"الأشخاص",false,onContacts)
   BottomItem(Icons.Default.Call,"المكالمات",false,onCalls)
   BottomItem(Icons.Default.Settings,"الإعدادات",false,onSettings)
  }
 }
}

@Composable
private fun BottomItem(icon:androidx.compose.ui.graphics.vector.ImageVector,label:String,selected:Boolean,onClick:()->Unit) {
 Column(horizontalAlignment=Alignment.CenterHorizontally,modifier=Modifier.clickable(onClick=onClick).padding(horizontal=8.dp)) {
  Icon(icon,null,tint=if(selected)Color(0xFF35A9F5) else Color(0xFF8294A7),modifier=Modifier.size(23.dp))
  Spacer(Modifier.height(3.dp)); Text(label,color=if(selected)Color(0xFF35A9F5) else Color(0xFF8294A7),fontSize=10.sp)
 }
}
