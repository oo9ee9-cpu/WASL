package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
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
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

private data class SavedItem(val id:String,val title:String,val body:String,val date:String)

@Composable
fun SavedMessagesScreen(onBack:()->Unit) {
    val context= LocalContext.current
    var items by remember { mutableStateOf(emptyList<SavedItem>()) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        try {
            val raw=withContext(Dispatchers.IO) { apiRequest(context,"/rest/v1/saved_messages?select=id,title,body,created_at&order=created_at.desc") }
            val arr=JSONArray(raw)
            items=(0 until arr.length()).map { i -> arr.getJSONObject(i).let { SavedItem(it.optString("id"),it.optString("title"),it.optString("body"),it.optString("created_at")) } }
        } catch(e:Exception) { error=e.message }
        finally { loading=false }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF101923)).padding(18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack) { Icon(Icons.Default.ArrowBack,null,tint=Color.White) }
            Icon(Icons.Default.Bookmark,null,tint=Color(0xFF36A8F4))
            Spacer(Modifier.width(9.dp))
            Text("الرسائل المحفوظة",color=Color.White,fontSize=21.sp,fontWeight=FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        when {
            loading -> CircularProgressIndicator(color=Color(0xFF36A8F4))
            error!=null -> Text(error!!,color=Color(0xFFFF9A9A))
            items.isEmpty() -> Text("لا توجد رسائل محفوظة بعد.",color=Color.LightGray)
            else -> LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(items,key={it.id}) { item ->
                    Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF202D3C)),shape=RoundedCornerShape(14.dp)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text(item.title,color=Color.White,fontWeight=FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(item.body,color=Color(0xFFB9C8D8),fontSize=14.sp)
                        }
                    }
                }
            }
        }
    }
}
