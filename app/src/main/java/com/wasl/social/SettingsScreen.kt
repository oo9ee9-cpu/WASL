package com.wasl.social
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private data class SG(val title:String,val sub:String,val icon:ImageVector,val keys:List<Triple<String,String,Boolean>>)
private val SGROUPS=listOf(
 SG("الخصوصية والأمان","حماية الحساب والظهور",Icons.Default.Security,listOf(Triple("قفل التطبيق","lock_enabled",false),Triple("منع لقطات الشاشة","screen_secure",false),Triple("إخفاء محتوى الإشعارات","hide_notif_content",false),Triple("إخفاء آخر ظهور","vis_last_seen",false),Triple("إخفاء الاتصال","vis_online",false),Triple("إخفاء مؤشر الكتابة","hide_typing",false),Triple("إخفاء القراءة","hide_read_receipts",false),Triple("معاينة الروابط","link_preview",true))),
 SG("الحساب والأجهزة","الجلسات والنشاط",Icons.Default.ManageAccounts,listOf(Triple("مزامنة الإعدادات","settings_sync",true))),
 SG("المحادثات","الرسائل والترجمة",Icons.Default.Chat,listOf(Triple("الإرسال بزر Enter","enter_to_send",false),Triple("الترجمة","translate_enabled",false),Triple("تعديل الرسائل","edit_messages",true),Triple("الرسائل المجدولة","scheduled_enabled",false),Triple("الأرشفة التلقائية","auto_archive_keep_hidden",false))),
 SG("المنشورات","الخصوصية والتفاعل",Icons.Default.DynamicFeed,listOf(Triple("إخفاء أعداد الإعجابات","hide_like_counts",false),Triple("مراجعة الإشارات","tags_review",true),Triple("منع تنزيل الوسائط","block_media_download",false),Triple("أرشفة المنشورات","archive_old_posts",false))),
 SG("المظهر والتخصيص","الثيم والألوان والخطوط",Icons.Default.Palette,listOf(Triple("AMOLED","amoled",false),Triple("الرسوم المتحركة","animations",true),Triple("راحة العين","eye_comfort",false),Triple("التباين العالي","high_contrast",false),Triple("وضع اليد الواحدة","one_handed",false))),
 SG("الإشعارات والأصوات","النغمات والاهتزاز",Icons.Default.Notifications,listOf(Triple("الإشعارات داخل التطبيق","in_app_banners",true),Triple("الأصوات","in_app_sounds",true),Triple("إشارات المجموعات فقط","groups_mentions_only",false),Triple("انضمام جهات الاتصال","notify_contact_joined",true))),
 SG("البيانات والتخزين","التحميل والجودة",Icons.Default.Storage,listOf(Triple("توفير البيانات","data_saver",false),Triple("الحفظ في المعرض","save_to_gallery",false),Triple("تشغيل الفيديو تلقائياً","video_autoplay",false),Triple("كتم الفيديو","video_muted",true))),
 SG("الوسائط والكاميرا","الصوت والتصوير",Icons.Default.PhotoCamera,listOf(Triple("رفع الهاتف لتشغيل الصوت","raise_to_speak",false),Triple("مستشعر القرب","proximity_sensor",true),Triple("شبكة الكاميرا","cam_grid",false),Triple("تقليل الضوضاء","noise_suppress",true))),
 SG("الشبكة والاتصال","المزامنة والعمل دون اتصال",Icons.Default.Wifi,listOf(Triple("مزامنة الخلفية","background_sync",true),Triple("طابور دون اتصال","offline_queue",true),Triple("DNS آمن","doh_on",false))),
 SG("إمكانية الوصول","سهولة القراءة والاستخدام",Icons.Default.Accessibility,listOf(Triple("تحسين قارئ الشاشة","screen_reader_opt",false),Triple("تأكيد إرسال الوسائط","confirm_media_send",true))),
 SG("الذكاء والمساعد","المساعدة والحالة",Icons.Default.AutoAwesome,listOf(Triple("تلخيص المحتوى","ai_summarize",false),Triple("اقتراح صياغة","ai_compose",false),Triple("وضع غير متاح","away_on",false),Triple("تذكير النوم","bedtime_on",false))),
 SG("المتقدم والمطورون","الأداء والميزات التجريبية",Icons.Default.Tune,listOf(Triple("الميزات التجريبية","labs_enabled",false),Triple("وضع الأجهزة الضعيفة","low_ram",false),Triple("المتصفح الداخلي","in_app_browser",true)))
)
@Composable fun SettingsScreen(onBack:()->Unit,onSignOut:()->Unit){
 val ctx=LocalContext.current;val store= remember{SettingsStore(ctx)};val c=LocalAppColors.current;var page by remember{mutableStateOf<SG?>(null)};var info by remember{mutableStateOf<String?>(null)};val scope= rememberCoroutineScope()
 Column(Modifier.fillMaxSize().background(c.bg)){
  Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){IconButton(onClick={if(page!=null)page=null else onBack()}){Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=c.text)};Column(Modifier.weight(1f)){Text(page?.title?:"الإعدادات",color=c.text,fontSize=21.sp,fontWeight=FontWeight.Bold);Text(page?.sub?:"مركز التحكم في حسابك وتطبيقك",color=c.sub,fontSize=11.sp)}}
  if(page==null)Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(15.dp)){
   Card(colors=CardDefaults.cardColors(containerColor=c.card),shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(18.dp)){Text("إعدادات الحساب",color=c.sub);Text("تحكّم كامل بتجربتك في WASL",color=c.text,fontSize=19.sp,fontWeight=FontWeight.Bold);Text("الخصوصية والأمان والمحادثات والمنشورات والمظهر والبيانات والمزيد.",color=c.sub,fontSize=12.sp)}}
   Spacer(Modifier.height(12.dp))
   SGROUPS.forEach{g->Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(15.dp)).clickable{page=g}.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Icon(g.icon,null,tint=c.accent,modifier=Modifier.size(27.dp));Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text(g.title,color=c.text,fontSize=15.sp,fontWeight=FontWeight.SemiBold);Text(g.sub,color=c.sub,fontSize=11.sp)};Icon(Icons.Default.ChevronRight,null,tint=c.sub)}}
   listOf("الأجهزة النشطة","سجل نشاط الحساب","تصدير الإعدادات","الدعم الفني","حول WASL").forEach{Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(13.dp)).clickable{info=it}.padding(15.dp)){Text(it,color=c.text)}}
   OutlinedButton(onClick=onSignOut,modifier=Modifier.fillMaxWidth().padding(top=10.dp)){Text("تسجيل الخروج",color=c.accent)}
  }else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=15.dp)){
   page!!.keys.forEach{(label,key,def)->Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(13.dp)).padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){Text(label,color=c.text,modifier=Modifier.weight(1f));Switch(checked=store.bool(key,def),onCheckedChange={store.put(key,it);if(key=="settings_sync"&&it)scope.launch{info=syncPrefs(ctx,store)}})}}
   if(page!!.title=="المظهر والتخصيص"){
    PickSetting("المظهر",store.str(SK.THEME_MODE,"dark"),listOf("dark" to "داكن","light" to "فاتح","system" to "النظام")){store.put(SK.THEME_MODE,it)}
    PickSetting("اللون",store.str(SK.ACCENT,"#69B8EA"),listOf("#69B8EA" to "أزرق","#2ECC71" to "أخضر","#9B59F6" to "بنفسجي","#F44336" to "أحمر")){store.put(SK.ACCENT,it)}
    PickSetting("الخط",store.str(SK.FONT,"system"),listOf("system" to "افتراضي","cairo" to "Cairo","tajawal" to "Tajawal","ibmplex" to "IBM Plex Arabic")){store.put(SK.FONT,it)}
    PickSetting("اللغة",store.str(SK.LANGUAGE,"system"),listOf("system" to "لغة الجهاز","ar" to "العربية","en" to "English","tr" to "Türkçe")){store.put(SK.LANGUAGE,it)}
   }
   if(page!!.title=="الخصوصية والأمان")PickSetting("آخر ظهور",store.str(SK.VIS_LAST_SEEN,"everyone"),listOf("everyone" to "الجميع","contacts" to "جهات الاتصال","nobody" to "لا أحد")){store.put(SK.VIS_LAST_SEEN,it)}
   if(page!!.title=="المنشورات")PickSetting("خصوصية المنشور",store.str(SK.POST_PRIVACY,"public"),listOf("public" to "عام","followers" to "المتابعون","private" to "أنا فقط")){store.put(SK.POST_PRIVACY,it)}
   Button(onClick={scope.launch{info=syncPrefs(ctx,store)}},modifier=Modifier.fillMaxWidth().padding(top=15.dp)){Text("مزامنة الإعدادات الآن")}
  }
 }
 info?.let{AlertDialog(onDismissRequest={info=null},confirmButton={TextButton(onClick={info=null}){Text("حسناً")}},text={Text(it)})}
}
@Composable private fun PickSetting(title:String,current:String,options:List<Pair<String,String>>,onPick:(String)->Unit){val c=LocalAppColors.current;var open by remember{mutableStateOf(false)};Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(12.dp)).clickable{open=true}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Text(title,color=c.text,modifier=Modifier.weight(1f));Text(options.firstOrNull{it.first==current}?.second?:current,color=c.accent);Icon(Icons.Default.ExpandMore,null,tint=c.sub)};DropdownMenu(expanded=open,onDismissRequest={open=false}){options.forEach{(v,l)->DropdownMenuItem(text={Text(l)},onClick={open=false;onPick(v)})}}}
private suspend fun syncPrefs(ctx:Context,store:SettingsStore):String=withContext(Dispatchers.IO){try{val p=ctx.getSharedPreferences("wasl_session",0);val uid=p.getString("user_id",null)?:error("سجّل الدخول أولاً");val token=p.getString("access_token",null)?:error("انتهت جلسة الدخول");val con=(URL("$WASL_URL/rest/v1/user_settings").openConnection() as HttpURLConnection).apply{requestMethod="POST";setRequestProperty("apikey",WASL_ANON);setRequestProperty("Authorization","Bearer "+token);setRequestProperty("Content-Type","application/json");setRequestProperty("Prefer","resolution=merge-duplicates,return=minimal");doOutput=true};try{con.outputStream.use{it.write(JSONObject().put("user_id",uid).put("data",store.exportJson()).toString().toByteArray())};if(con.responseCode !in 200..299)error("فشلت المزامنة")}finally{con.disconnect()};"تمت مزامنة الإعدادات بنجاح"}catch(e:Exception){e.message?:"تعذرت المزامنة"}}
