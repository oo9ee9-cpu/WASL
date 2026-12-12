package com.wasl.social

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

private data class WaslPost(val id:String,val uid:String,val name:String,val avatar:String?,val text:String,val media:String?,val likes:Int,val comments:Int,val liked:Boolean)
private val postBg=Color(0xFF0A101D)
private val postMuted=Color(0xFF929DB5)

@Composable
internal fun PostsScreen(onBack:()->Unit,onOpenProfile:(String)->Unit,onComment:(String)->Unit={},bottomBarPadding:androidx.compose.ui.unit.Dp=90.dp) {
 val ctx=LocalContext.current;val scope=rememberCoroutineScope()
 val uid=remember{ctx.getSharedPreferences("wasl_session",0).getString("user_id","").orEmpty()}
 var posts by remember{mutableStateOf<List<WaslPost>>(emptyList())};var loading by remember{mutableStateOf(true)}
 var error by remember{mutableStateOf<String?>(null)};var create by remember{mutableStateOf(false)}
 var menu by remember{mutableStateOf<WaslPost?>(null)};var report by remember{mutableStateOf<WaslPost?>(null)}
 fun refresh(){scope.launch{loading=true;try{posts=withContext(Dispatchers.IO){getPosts(ctx,uid)};error=null}catch(e:Exception){error=e.message}finally{loading=false}}}
 LaunchedEffect(Unit){refresh()}
 Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(postBg,Color(0xFF101A30)))).statusBarsPadding()){
  Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=Color.White,modifier=Modifier.clickable(onClick=onBack))
   Spacer(Modifier.width(14.dp));Text("المنشورات",color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Bold)
   Spacer(Modifier.weight(1f));Icon(Icons.Outlined.Notifications,null,tint=postMuted);Spacer(Modifier.width(18.dp));Icon(Icons.Outlined.Search,null,tint=postMuted)
  }
  Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),horizontalArrangement=Arrangement.spacedBy(7.dp)){
   listOf("الكل","فيديوهات","صور","قصاصات","اقتباسات").forEach{Text(it,color=Color.White,modifier=Modifier.clip(CircleShape).background(Color(0xFF242C4A)).clickable{}.padding(horizontal=12.dp,vertical=10.dp),fontSize=13.sp)}
  }
  if(loading)Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){CircularProgressIndicator()}
  else if(posts.isEmpty())Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){Column(horizontalAlignment=Alignment.CenterHorizontally){Text(error?: "لا توجد منشورات بعد",color=Color.White);TextButton(onClick=::refresh){Text("إعادة المحاولة")}}}
  else LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(12.dp,bottom=bottomBarPadding+80.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
   items(posts,key={it.id}){p->Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Color(0xFF202B46)).padding(14.dp)){
    Row(verticalAlignment=Alignment.CenterVertically){
     Box(Modifier.size(48.dp).clip(CircleShape).background(Color(0xFF465477)).clickable{onOpenProfile(p.uid)},contentAlignment=Alignment.Center){
      if(p.avatar!=null)AsyncImage(p.avatar,null,modifier=Modifier.fillMaxSize().clip(CircleShape))else Text(p.name.take(1),color=Color.White)
     }
     Spacer(Modifier.width(10.dp));Text(p.name,color=Color.White,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f).clickable{onOpenProfile(p.uid)})
     IconButton(onClick={menu=p}){Icon(Icons.Default.MoreVert,null,tint=postMuted)}
    }
    if(p.text.isNotBlank())Text(p.text,color=Color.White,fontSize=17.sp,modifier=Modifier.padding(vertical=10.dp))
    p.media?.let{AsyncImage(it,null,modifier=Modifier.fillMaxWidth().heightIn(max=260.dp).clip(RoundedCornerShape(15.dp)))}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
     Text((if(p.liked)"♥ " else "♡ ")+p.likes,color=Color(0xFFFF5575),modifier=Modifier.clickable{scope.launch{try{withContext(Dispatchers.IO){toggleLike(ctx,p,uid)};refresh()}catch(e:Exception){Toast.makeText(ctx,e.message,Toast.LENGTH_SHORT).show()}}})
     Text("تعليق "+p.comments,color=postMuted,modifier=Modifier.clickable{onComment(p.id)})
     Text("مشاركة",color=postMuted,modifier=Modifier.clickable{sharePost(ctx,p.id)})
    }
   }}
  }
 }
 Box(Modifier.fillMaxSize(),contentAlignment=Alignment.BottomEnd){FloatingActionButton(onClick={create=true},containerColor=Color(0xFF855BE8),modifier=Modifier.padding(end=20.dp,bottom=bottomBarPadding+12.dp)){Icon(Icons.Default.Add,null,tint=Color.White)}}
 if(create)NewPostDialog({create=false},{create=false;refresh()})
 menu?.let{p->AlertDialog(onDismissRequest={menu=null},title={Text("خيارات المنشور")},text={Column{
  TextButton(onClick={sharePost(ctx,p.id);menu=null}){Text("مشاركة")}
  TextButton(onClick={copyPost(ctx,p.id);menu=null}){Text("نسخ الرابط")}
  TextButton(onClick={menu=null;report=p}){Text("إبلاغ")}
 }},confirmButton={TextButton(onClick={menu=null}){Text("إغلاق")}})}
 report?.let { post ->
  AlertDialog(
   onDismissRequest = { report = null },
   title = { Text("الإبلاغ عن المنشور") },
   text = { Text("هل تريد الإبلاغ عن هذا المنشور؟") },
   confirmButton = {
    TextButton(onClick = {
     scope.launch {
      try {
       withContext(Dispatchers.IO) {
        apiPostWithSessionRefresh(
         ctx,
         "/rest/v1/post_reports",
         JSONObject().put("post_id", post.id).put("reporter_id", uid).put("reason", "other")
        )
       }
       Toast.makeText(ctx, "تم إرسال البلاغ", Toast.LENGTH_SHORT).show()
      } catch (e: Exception) {
       Toast.makeText(ctx, e.message ?: "تعذر إرسال البلاغ", Toast.LENGTH_SHORT).show()
      } finally {
       report = null
      }
     }
    }) { Text("إرسال") }
   },
   dismissButton = { TextButton(onClick = { report = null }) { Text("إلغاء") } }
  )
 }
}

@Composable
private fun NewPostDialog(onClose:()->Unit,onDone:()->Unit){
 val ctx=LocalContext.current;val scope=rememberCoroutineScope();val uid=remember{ctx.getSharedPreferences("wasl_session",0).getString("user_id","").orEmpty()}
 var text by remember{mutableStateOf("")};var uri by remember{mutableStateOf<Uri?>(null)};var busy by remember{mutableStateOf(false)};var error by remember{mutableStateOf<String?>(null)}
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()){uri=it}
 AlertDialog(onDismissRequest={if(!busy)onClose()},title={Text("إنشاء منشور")},text={Column{
  OutlinedTextField(text,{text=it},modifier=Modifier.fillMaxWidth(),minLines=4,placeholder={Text("اكتب منشورك هنا")})
  Row{TextButton(onClick={picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}){Text("إضافة صورة")}
   TextButton(onClick={picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))}){Text("إضافة فيديو")}}
  if(uri!=null)Text("تم اختيار ملف",color=Color(0xFF8A5CD6));error?.let{Text(it,color=MaterialTheme.colorScheme.error)}
 }},confirmButton={Button(enabled=!busy&&(text.isNotBlank()||uri!=null),onClick={scope.launch{busy=true;try{withContext(Dispatchers.IO){
  val media=uri?.let{uploadMedia(ctx,uid,it)};val arr=JSONArray();if(media!=null)arr.put(media)
  apiPostWithSessionRefresh(ctx,"/rest/v1/posts",JSONObject().put("user_id",uid).put("content",text.trim()).put("media_urls",arr).put("visibility","public"))
 };onDone()}catch(e:Exception){error=e.message}finally{busy=false}}}){if(busy)CircularProgressIndicator(Modifier.size(18.dp))else Text("نشر")}},dismissButton={TextButton(onClick=onClose,enabled=!busy){Text("إلغاء")}})
}

private fun getPosts(ctx:Context,uid:String):List<WaslPost>{
 val a=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/posts?select=id,user_id,content,media_urls&visibility=eq.public&order=created_at.desc&limit=80"))
 val userIds=(0 until a.length()).mapNotNull{a.optJSONObject(it)?.optString("user_id")}.distinct()
 val profiles=mutableMapOf<String,JSONObject>()
 if(userIds.isNotEmpty()){val b=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/profiles?select=id,full_name,avatar_url&id=in.("+userIds.joinToString(",")+")"));for(i in 0 until b.length())b.optJSONObject(i)?.let{profiles[it.optString("id")]=it}}
 val likes=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/post_likes?select=post_id,user_id"));val comments=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/post_comments?select=post_id"))
 val counts=mutableMapOf<String,Int>();val cc=mutableMapOf<String,Int>();val mine=mutableSetOf<String>()
 for(i in 0 until likes.length())likes.optJSONObject(i)?.let{val id=it.optString("post_id");counts[id]=(counts[id]?:0)+1;if(it.optString("user_id")==uid)mine.add(id)}
 for(i in 0 until comments.length())comments.optJSONObject(i)?.let{val id=it.optString("post_id");cc[id]=(cc[id]?:0)+1}
 return (0 until a.length()).mapNotNull{i->val r=a.optJSONObject(i)?:return@mapNotNull null;val id=r.optString("id");val user=r.optString("user_id");val p=profiles[user]?:JSONObject()
  WaslPost(id,user,p.optString("full_name").ifBlank{"مستخدم"},p.optString("avatar_url").takeIf{it.isNotBlank()},r.optString("content"),r.optJSONArray("media_urls")?.optString(0)?.takeIf{it.isNotBlank()&&it!="null"},counts[id]?:0,cc[id]?:0,id in mine)}
}
private fun toggleLike(ctx:Context,p:WaslPost,uid:String){if(p.liked)apiRequest(ctx,"/rest/v1/post_likes?post_id=eq."+p.id+"&user_id=eq."+uid,"DELETE")else apiPostWithSessionRefresh(ctx,"/rest/v1/post_likes",JSONObject().put("post_id",p.id).put("user_id",uid))}
private fun uploadMedia(ctx:Context,uid:String,uri:Uri):String{
 val mime=ctx.contentResolver.getType(uri)?:error("نوع الملف غير معروف");require(mime.startsWith("image/")||mime.startsWith("video/")){"اختر صورة أو فيديو"}
 val ext=if(mime=="image/png")"png" else if(mime=="image/webp")"webp" else if(mime.startsWith("video/"))"mp4" else "jpg"
 val bytes=ctx.contentResolver.openInputStream(uri)?.use{it.readBytes()}?:error("تعذر قراءة الملف");require(bytes.size<=100*1024*1024){"الحد الأقصى 100 ميغابايت"}
 val path=uid+"/"+UUID.randomUUID()+"."+ext;val c=URL(WASL_URL+"/storage/v1/object/post-media/"+path).openConnection() as HttpURLConnection
 try{c.requestMethod="POST";c.doOutput=true;c.connectTimeout=20000;c.readTimeout=60000;c.setRequestProperty("apikey",WASL_ANON);c.setRequestProperty("Authorization","Bearer "+ctx.getSharedPreferences("wasl_session",0).getString("access_token",""));c.setRequestProperty("Content-Type",mime);c.outputStream.use{it.write(bytes)};if(c.responseCode !in 200..299)error("فشل رفع الوسائط")}finally{c.disconnect()}
 return WASL_URL+"/storage/v1/object/public/post-media/"+path
}
private fun sharePost(ctx:Context,id:String){val i=android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,WASL_URL+"/post/"+id);ctx.startActivity(android.content.Intent.createChooser(i,"مشاركة"))}
private fun copyPost(ctx:Context,id:String){(ctx.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("WASL",WASL_URL+"/post/"+id));Toast.makeText(ctx,"تم نسخ الرابط",Toast.LENGTH_SHORT).show()}


@Composable
internal fun PublicUserProfileScreen(userId:String,onBack:()->Unit,onMessage:((WaslUser)->Unit)?=null) {
 val ctx=LocalContext.current
 var name by remember(userId){mutableStateOf("")}
 var username by remember(userId){mutableStateOf("")}
 var bio by remember(userId){mutableStateOf("")}
 var avatar by remember(userId){mutableStateOf<String?>(null)}
 var publicId by remember(userId){mutableStateOf("")}
 var verified by remember(userId){mutableStateOf(false)}
 var posts by remember(userId){mutableIntStateOf(0)}
 var followers by remember(userId){mutableIntStateOf(0)}
 var following by remember(userId){mutableIntStateOf(0)}
 var loading by remember(userId){mutableStateOf(true)}
 var error by remember(userId){mutableStateOf<String?>(null)}
 LaunchedEffect(userId) {
  try { withContext(Dispatchers.IO) {
   val rows=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/profiles?select=id,public_id,full_name,username,bio,avatar_url,is_verified,posts_count,followers_count,following_count&id=eq."+userId+"&limit=1"))
   val row=rows.optJSONObject(0)?:throw IllegalStateException("لم يتم العثور على المستخدم")
   name=row.optString("full_name");username=row.optString("username");bio=row.optString("bio")
   avatar=row.optString("avatar_url").takeIf{it.isNotBlank() && it!="null"}
   publicId=row.optString("public_id");verified=row.optBoolean("is_verified")
   posts=row.optInt("posts_count");followers=row.optInt("followers_count");following=row.optInt("following_count")
  }} catch(e:Exception){error=e.message} finally{loading=false}
 }
 Column(Modifier.fillMaxSize().background(Color(0xFF0D1724)).statusBarsPadding()) {
  Row(Modifier.fillMaxWidth().background(Color(0xFF1B2B3D)).padding(horizontal=8.dp,vertical=7.dp),verticalAlignment=Alignment.CenterVertically){
   Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=Color.White,modifier=Modifier.clickable(onClick=onBack))
   Spacer(Modifier.width(13.dp));Text("الملف الشخصي",color=Color.White,fontSize=20.sp,fontWeight=FontWeight.Bold)
  }
  when {
   loading -> Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=Color(0xFF35A9E8))}
   error!=null -> Column(Modifier.fillMaxSize(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){Text(error.orEmpty(),color=Color(0xFFFF9292));TextButton(onClick=onBack){Text("رجوع")}}
   else -> androidx.compose.foundation.lazy.LazyColumn(
    Modifier.fillMaxSize(),
    contentPadding=PaddingValues(horizontal=18.dp,vertical=20.dp),
    horizontalAlignment=Alignment.CenterHorizontally
   ){
    item {
     Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.verticalGradient(listOf(Color(0xFF243F5A),Color(0xFF1B2B3D)))).padding(horizontal=18.dp,vertical=25.dp),horizontalAlignment=Alignment.CenterHorizontally){
      Box(Modifier.size(126.dp).clip(CircleShape).background(Color(0xFF315675)),contentAlignment=Alignment.Center){
       if(avatar!=null)AsyncImage(avatar,null,modifier=Modifier.fillMaxSize().clip(CircleShape),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
       else Text(name.take(1).ifBlank{"?"},color=Color.White,fontSize=47.sp,fontWeight=FontWeight.Bold)
      }
      Spacer(Modifier.height(15.dp))
      Row(verticalAlignment=Alignment.CenterVertically){
       Text(name.ifBlank{username},color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Bold)
       if(verified){Spacer(Modifier.width(6.dp));Icon(Icons.Default.Verified,null,tint=Color(0xFF35A9E8),modifier=Modifier.size(22.dp))}
      }
      Text("@$username",color=Color(0xFF35A9E8),fontSize=15.sp)
      if(bio.isNotBlank())Text(bio,color=Color(0xFFD4DFEA),fontSize=14.sp,lineHeight=21.sp,modifier=Modifier.padding(top=13.dp))
      Spacer(Modifier.height(19.dp))
      Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
       Column(horizontalAlignment=Alignment.CenterHorizontally){Text(posts.toString(),color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp);Text("منشور",color=Color(0xFF9AAABD),fontSize=11.sp)}
       Column(horizontalAlignment=Alignment.CenterHorizontally){Text(followers.toString(),color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp);Text("متابع",color=Color(0xFF9AAABD),fontSize=11.sp)}
       Column(horizontalAlignment=Alignment.CenterHorizontally){Text(following.toString(),color=Color.White,fontWeight=FontWeight.Bold,fontSize=18.sp);Text("يتابع",color=Color(0xFF9AAABD),fontSize=11.sp)}
      }
     }
     Spacer(Modifier.height(16.dp))
     if(onMessage!=null)Button(onClick={onMessage(WaslUser(userId,username,name,avatar))},modifier=Modifier.fillMaxWidth().height(51.dp),shape=RoundedCornerShape(16.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF35A9E8))){
      Icon(Icons.Default.Chat,null);Spacer(Modifier.width(8.dp));Text("مراسلة",fontWeight=FontWeight.Bold)
     }
     Spacer(Modifier.height(18.dp))
     Text("المعلومات العامة",color=Color.White,fontWeight=FontWeight.Bold,fontSize=17.sp,modifier=Modifier.fillMaxWidth())
     Spacer(Modifier.height(8.dp))
     PublicProfileInfoCard("اسم المستخدم","@$username")
     PublicProfileInfoCard("الاسم","$name")
     PublicProfileInfoCard("معرّف الحساب",publicId.ifBlank{"غير متاح"})
     PublicProfileInfoCard("نوع الحساب",if(verified)"حساب موثّق" else "حساب شخصي")
     Text("تظهر المعلومات العامة فقط. لا يتم عرض البريد الإلكتروني أو تاريخ الميلاد الخاص أو أي بيانات تسجيل دخول.",color=Color(0xFF9AAABD),fontSize=11.sp,lineHeight=18.sp,modifier=Modifier.fillMaxWidth().padding(top=12.dp))
    }
   }
  }
 }
}

@Composable
private fun PublicProfileInfoCard(label:String,value:String){
 Column(Modifier.fillMaxWidth().padding(vertical=4.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF1B2B3D)).padding(14.dp)){
  Text(label,color=Color(0xFF9AAABD),fontSize=11.sp);Spacer(Modifier.height(4.dp));Text(value,color=Color.White,fontSize=14.sp)
 }
}
