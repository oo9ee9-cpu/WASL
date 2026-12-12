package com.wasl.social

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class SupportTicket(val id:String,val number:Long,val createdAt:String,val status:String)
private data class SupportMessage(val id:String,val text:String,val role:String,val createdAt:String)

@Composable
fun SupportChatScreen(onBack:()->Unit) {
    val context=LocalContext.current
    val scope= rememberCoroutineScope()
    val bg=Color(0xFF101923)
    val card=Color(0xFF1E2A36)
    val accent=Color(0xFF35A9E8)
    var ticket by remember { mutableStateOf<SupportTicket?>(null) }
    var messages by remember { mutableStateOf<List<SupportMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var sentNotice by remember { mutableStateOf(false) }
    var noticeDate by remember { mutableStateOf("") }
    var showCompanyProfile by remember { mutableStateOf(false) }
    if (showCompanyProfile) { PublicCompanyProfileScreen(onBack = { showCompanyProfile = false }, onMessage = { showCompanyProfile = false }); return }
    val listState= androidx.compose.foundation.lazy.rememberLazyListState()

    fun refresh() {
        scope.launch {
            try {
                val result=withContext(Dispatchers.IO){ loadSupportConversation(context) }
                ticket=result.first
                messages=result.second
                error=null
            } catch(e:Exception) { error=e.message ?: "تعذر تحميل محادثة الدعم." }
            finally { loading=false }
        }
    }
    LaunchedEffect(Unit) {
        refresh()
        while(true) { delay(10000); if(!sending) refresh() }
    }
    LaunchedEffect(messages.size) {
        if(messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    Column(Modifier.fillMaxSize().background(bg)) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF202F3D)).statusBarsPadding().clickable { showCompanyProfile = true }.padding(horizontal=8.dp, vertical=10.dp),
            verticalAlignment=Alignment.CenterVertically
        ) {
            IconButton(onClick=onBack){ Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=Color.White) }
            Box(Modifier.size(42.dp).background(accent,CircleShape),contentAlignment=Alignment.Center){ Text("W",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("الدعم الفني",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.width(5.dp))
                    Icon(Icons.Default.Verified,null,tint=Color(0xFF2196F3),modifier=Modifier.size(18.dp))
                }
                Text("حساب موثّق",color=Color(0xFF9EB2C8),fontSize=12.sp)
            }
        }

        if(loading) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=accent)}
        else if(messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                Box(Modifier.size(76.dp).background(card,CircleShape),contentAlignment=Alignment.Center){Text("W",color=accent,fontSize=30.sp,fontWeight=FontWeight.Bold)}
                Spacer(Modifier.height(14.dp))
                Text("مرحباً بك في الدعم الفني",color=Color.White,fontSize=19.sp,fontWeight=FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("اكتب رسالتك وسيقوم فريق الدعم بمراجعتها والرد عليك هنا.",color=Color(0xFFB8C4D0),fontSize=14.sp,lineHeight=21.sp)
            }
        } else {
            LazyColumn(state=listState,modifier=Modifier.weight(1f).fillMaxWidth().padding(horizontal=12.dp),contentPadding=PaddingValues(vertical=14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
                item {
                    ticket?.let { t ->
                        Text("رقم التذكرة: #${t.number}  •  ${t.createdAt.take(16).replace('T',' ')}",color=Color(0xFF9EB2C8),fontSize=11.sp,modifier=Modifier.fillMaxWidth().padding(bottom=6.dp))
                    }
                }
                items(messages,key={it.id}) { msg ->
                    val fromSupport=msg.role=="support"
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=if(fromSupport)Arrangement.Start else Arrangement.End) {
                        Column(Modifier.widthIn(max=310.dp).background(if(fromSupport)card else Color(0xFF145D88),RoundedCornerShape(16.dp)).padding(horizontal=13.dp,vertical=9.dp)) {
                            if(fromSupport) Text("الدعم الفني ✓",color=Color(0xFF75C8FF),fontSize=11.sp,fontWeight=FontWeight.Bold)
                            Text(msg.text,color=Color.White,fontSize=14.sp,lineHeight=20.sp)
                            Text(msg.createdAt.take(16).replace('T',' '),color=Color(0xFFB8C4D0),fontSize=10.sp,modifier=Modifier.align(Alignment.End).padding(top=4.dp))
                        }
                    }
                }
            }
        }
        error?.let { Text(it,color=Color(0xFFFF8A8A),fontSize=12.sp,modifier=Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=4.dp)) }
        Row(Modifier.fillMaxWidth().background(Color(0xFF202F3D)).navigationBarsPadding().padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
            BasicTextField(
                value=draft,onValueChange={draft=it},
                modifier=Modifier.weight(1f).background(Color(0xFF2B3948),RoundedCornerShape(22.dp)).padding(horizontal=15.dp,vertical=13.dp),
                textStyle=androidx.compose.ui.text.TextStyle(color=Color.White,fontSize=14.sp),
                decorationBox={inner->if(draft.isBlank())Text("اكتب رسالتك للدعم الفني...",color=Color(0xFF9EB2C8),fontSize=14.sp);inner()}
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                enabled=draft.isNotBlank()&&!sending,
                onClick={
                    val text=draft.trim()
                    if(text.isNotEmpty()) scope.launch {
                        sending=true
                        try {
                            val created=withContext(Dispatchers.IO){sendSupportMessage(context,ticket,text)}
                            ticket=created
                            draft=""
                            val result=withContext(Dispatchers.IO){loadSupportConversation(context)}
                            ticket=result.first
                            messages=result.second
                            noticeDate=created.createdAt
                            sentNotice=true
                            error=null
                        } catch(e:Exception) { error=e.message ?: "تعذر إرسال الرسالة." }
                        finally { sending=false }
                    }
                },
                modifier=Modifier.size(46.dp).background(accent,CircleShape)
            ) {
                if(sending) CircularProgressIndicator(color=Color.White,modifier=Modifier.size(20.dp),strokeWidth=2.dp)
                else Icon(Icons.Default.Send,null,tint=Color.White)
            }
        }
    }

    if(sentNotice) AlertDialog(
        onDismissRequest={sentNotice=false},
        title={Text("تم إرسال رسالتك بنجاح")},
        text={
            Column {
                Text("تم إرسال رسالتك إلى الدعم الفني. سيراجع فريقنا رسالتك وسيتم الرد عليك، نرجو التحلي بالصبر.")
                Spacer(Modifier.height(12.dp))
                Text("رقم التذكرة: #${ticket?.number ?: "—"}",fontWeight=FontWeight.Bold)
                Text("تاريخ الطلب: ${noticeDate.take(16).replace('T',' ')}")
            }
        },
        confirmButton={TextButton(onClick={sentNotice=false}){Text("حسناً")}}
    )
}

private fun loadSupportConversation(context:Context):Pair<SupportTicket?,List<SupportMessage>> {
    val uid=context.getSharedPreferences("wasl_session",0).getString("user_id",null)
        ?: throw IllegalStateException("سجّل الدخول أولاً.")
    val rows=JSONArray(apiGetWithSessionRefresh(context,"/rest/v1/support_tickets?select=id,ticket_number,created_at,status&user_id=eq.$uid&order=created_at.desc&limit=1"))
    if(rows.length()==0) return null to emptyList()
    val row=rows.getJSONObject(0)
    val ticket=SupportTicket(row.getString("id"),row.optLong("ticket_number"),row.optString("created_at"),row.optString("status"))
    val arr=JSONArray(apiGetWithSessionRefresh(context,"/rest/v1/support_messages?select=id,message,sender_role,created_at&ticket_id=eq.${ticket.id}&order=created_at.asc"))
    val messages=(0 until arr.length()).mapNotNull { i ->
        arr.optJSONObject(i)?.let { SupportMessage(it.optString("id"),it.optString("message"),it.optString("sender_role"),it.optString("created_at")) }
    }
    return ticket to messages
}

private fun sendSupportMessage(context:Context,current:SupportTicket?,message:String):SupportTicket {
    val uid=context.getSharedPreferences("wasl_session",0).getString("user_id",null)
        ?: throw IllegalStateException("سجّل الدخول أولاً.")
    if(current==null) {
        val body=JSONObject().put("user_id",uid).put("subject","الدعم الفني").put("message",message).put("device",Build.MANUFACTURER+" "+Build.MODEL)
        val created=JSONArray(apiRequestWithSessionRefresh(context,"/rest/v1/support_tickets","POST",body,"return=representation"))
        if(created.length()==0) throw IllegalStateException("لم يتم إنشاء تذكرة الدعم.")
        val row=created.getJSONObject(0)
        val ticket=SupportTicket(row.getString("id"),row.optLong("ticket_number"),row.optString("created_at"),row.optString("status"))
        apiRequestWithSessionRefresh(context,"/rest/v1/support_messages","POST",JSONObject().put("ticket_id",ticket.id).put("user_id",uid).put("sender_role","user").put("message",message),"return=minimal")
        return ticket
    }
    apiRequestWithSessionRefresh(context,"/rest/v1/support_messages","POST",JSONObject().put("ticket_id",current.id).put("user_id",uid).put("sender_role","user").put("message",message),"return=minimal")
    return current
}
