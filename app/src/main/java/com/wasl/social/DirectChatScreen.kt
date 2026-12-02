package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private data class ChatMessage(val id:String,val sender:String,val content:String)

@Composable
fun DirectChatScreen(user:WaslUser,onBack:()->Unit) {
 val context=LocalContext.current
 val scope= rememberCoroutineScope()
 val myId=context.getSharedPreferences("wasl_session",0).getString("user_id","").orEmpty()
 var messages by remember { mutableStateOf(emptyList<ChatMessage>()) }
 var draft by remember { mutableStateOf("") }
 var busy by remember { mutableStateOf(false) }
 var error by remember { mutableStateOf<String?>(null) }
 suspend fun refresh() {
  val raw=withContext(Dispatchers.IO) {
   val peer=URLEncoder.encode(user.id,"UTF-8")
   apiRequest(context,"/rest/v1/messages?select=id,sender_id,content&or=(and(sender_id.eq.$myId,recipient_id.eq.$peer),and(sender_id.eq.$peer,recipient_id.eq.$myId))&order=created_at.asc&limit=100")
  }
  val arr=JSONArray(raw)
  messages=(0 until arr.length()).map { i->arr.getJSONObject(i).let{ChatMessage(it.optString("id"),it.optString("sender_id"),it.optString("content"))} }
 }
 LaunchedEffect(user.id) { try { refresh() } catch(e:Exception){error=e.message} }
 Column(Modifier.fillMaxSize().background(Color(0xFF101923))) {
  Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
   IconButton(onClick=onBack){Icon(Icons.Default.ArrowBack,null,tint=Color.White)}
   Column { Text(user.fullName.ifBlank{user.username},color=Color.White,fontSize=18.sp); Text("@${user.username}",color=Color(0xFF9EB2C8),fontSize=12.sp) }
  }
  if(error!=null) Text(error!!,color=Color(0xFFFF9292),modifier=Modifier.padding(12.dp))
  LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
   items(messages,key={it.id}) { msg ->
    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(msg.sender==myId) Arrangement.End else Arrangement.Start) {
     Text(msg.content,color=Color.White,modifier=Modifier.widthIn(max=290.dp).background(if(msg.sender==myId) Color(0xFF176AA0) else Color(0xFF293849),RoundedCornerShape(15.dp)).padding(12.dp))
    }
   }
  }
  Row(Modifier.fillMaxWidth().padding(12.dp).background(Color(0xFF263548),RoundedCornerShape(24.dp)).padding(horizontal=14.dp, vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
   BasicTextField(value=draft,onValueChange={draft=it},modifier=Modifier.weight(1f),textStyle=TextStyle(color=Color.White,fontSize=15.sp),decorationBox={inner->Box{if(draft.isEmpty())Text("اكتب رسالة...",color=Color.LightGray);inner()}})
   IconButton(enabled=draft.isNotBlank()&&!busy,onClick={
    val text=draft.trim()
    scope.launch {
     busy=true;error=null
     try {
      withContext(Dispatchers.IO){apiRequest(context,"/rest/v1/messages","POST",JSONObject().put("sender_id",myId).put("recipient_id",user.id).put("content",text))}
      draft="";refresh()
     }catch(e:Exception){error=e.message}
     finally{busy=false}
    }
   }) { Icon(Icons.Default.Send,null,tint=Color(0xFF45B5F5)) }
  }
 }
}
