package com.wasl.social

import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private data class SG(val title:String,val sub:String,val icon:ImageVector,val keys:List<Triple<String,String,Boolean>>)
private val SGROUPS=listOf(
 SG("الخصوصية والأمان","حماية الحساب والظهور",Icons.Default.Security,listOf(Triple("قفل التطبيق","lock_enabled",false),Triple("منع لقطات الشاشة","screen_secure",false),Triple("إخفاء محتوى الإشعارات","hide_notif_content",false),Triple("إخفاء مؤشر الكتابة","hide_typing",false),Triple("إخفاء القراءة","hide_read_receipts",false),Triple("معاينة الروابط","link_preview",true))),
 SG("الحساب والأجهزة","الأجهزة النشطة وسجل الحساب",Icons.Default.ManageAccounts,listOf(Triple("مزامنة الإعدادات تلقائياً","settings_sync",true))),
 SG("المحادثات","الرسائل والترجمة",Icons.Default.Chat,listOf(Triple("الإرسال بزر Enter","enter_to_send",false),Triple("الترجمة","translate_enabled",false),Triple("تعديل الرسائل","edit_messages",true),Triple("الرسائل المجدولة","scheduled_enabled",false),Triple("الأرشفة التلقائية","auto_archive_keep_hidden",false))),
 SG("المنشورات","الخصوصية والتفاعل",Icons.Default.DynamicFeed,listOf(Triple("إخفاء أعداد الإعجابات","hide_like_counts",false),Triple("مراجعة الإشارات","tags_review",true),Triple("منع تنزيل الوسائط","block_media_download",false),Triple("أرشفة المنشورات","archive_old_posts",false))),
 SG("المظهر والتخصيص","الثيم والألوان والخطوط",Icons.Default.Palette,listOf(Triple("وضع AMOLED","amoled",false),Triple("الرسوم المتحركة","animations",true),Triple("راحة العين","eye_comfort",false),Triple("التباين العالي","high_contrast",false),Triple("وضع اليد الواحدة","one_handed",false))),
 SG("الإشعارات والأصوات","النغمات والاهتزاز",Icons.Default.Notifications,listOf(Triple("الإشعارات داخل التطبيق","in_app_banners",true),Triple("الأصوات","in_app_sounds",true),Triple("إشارات المجموعات فقط","groups_mentions_only",false),Triple("انضمام جهات الاتصال","notify_contact_joined",true))),
 SG("البيانات والتخزين","التحميل والجودة",Icons.Default.Storage,listOf(Triple("توفير البيانات","data_saver",false),Triple("الحفظ في المعرض","save_to_gallery",false),Triple("تشغيل الفيديو تلقائياً","video_autoplay",false),Triple("كتم الفيديو","video_muted",true))),
 SG("الوسائط والكاميرا","الصوت والتصوير",Icons.Default.PhotoCamera,listOf(Triple("رفع الهاتف لتشغيل الصوت","raise_to_speak",false),Triple("مستشعر القرب","proximity_sensor",true),Triple("شبكة الكاميرا","cam_grid",false),Triple("تقليل الضوضاء","noise_suppress",true))),
 SG("الشبكة والاتصال","المزامنة والعمل دون اتصال",Icons.Default.Wifi,listOf(Triple("مزامنة الخلفية","background_sync",true),Triple("طابور دون اتصال","offline_queue",true),Triple("DNS آمن","doh_on",false))),
 SG("إمكانية الوصول","سهولة القراءة والاستخدام",Icons.Default.Accessibility,listOf(Triple("تحسين قارئ الشاشة","screen_reader_opt",false),Triple("تأكيد إرسال الوسائط","confirm_media_send",true))),
 SG("الذكاء والمساعد","المساعدة والحالة",Icons.Default.AutoAwesome,listOf(Triple("تلخيص المحتوى","ai_summarize",false),Triple("اقتراح صياغة","ai_compose",false),Triple("وضع غير متاح","away_on",false),Triple("تذكير النوم","bedtime_on",false))),
 SG("المتقدم والمطورون","الأداء والميزات التجريبية",Icons.Default.Tune,listOf(Triple("الميزات التجريبية","labs_enabled",false),Triple("وضع الأجهزة الضعيفة","low_ram",false),Triple("المتصفح الداخلي","in_app_browser",true)))
)

@Composable fun SettingsScreen(onBack:()->Unit,onSignOut:()->Unit,onOpenSupport:()->Unit,onOpenTools:()->Unit = {}){
 val ctx=LocalContext.current
 val store=LocalSettings.current
 val settingsRevision by store.tick.collectAsState()
 val settingsSyncMutex=remember { Mutex() }
 var pendingSettingsSync by remember { mutableStateOf<Job?>(null) }
 val c=LocalAppColors.current
 val clipboard=LocalClipboardManager.current
 val scope=rememberCoroutineScope()
 var page by remember{mutableStateOf<SG?>(null)}
 var info by remember{mutableStateOf<String?>(null)}
 var busy by remember{mutableStateOf(false)}
 var devices by remember{mutableStateOf(listOf<JSONObject>())}
 var activity by remember{mutableStateOf(listOf<JSONObject>())}
 var blocked by remember{mutableStateOf(listOf<JSONObject>())}
 var features by remember{mutableStateOf(listOf<JSONObject>())}
 var config by remember{mutableStateOf<JSONObject?>(null)}
 var showAction by remember{mutableStateOf("")}
 var input by remember{mutableStateOf("")}
 var input2 by remember{mutableStateOf("")}
 var confirm by remember{mutableStateOf("")}
 var revision by remember{mutableIntStateOf(0)}
 fun runTask(task:suspend()->String){scope.launch{busy=true;info=try{task()}catch(e:Exception){e.message?: "حدث خطأ غير متوقع"};busy=false}}
 fun saveLocal(key:String,value:Any){
  // Apply the change to device storage first. A failed or unavailable cloud
  // request must never revert the switch the user just changed.
  store.put(key,value)
  val syncPrefs=ctx.getSharedPreferences("wasl_settings_sync",0)
  syncPrefs.edit().putBoolean("pending",true).apply()
  if(store.bool("settings_sync",true)){
   pendingSettingsSync?.cancel()
   pendingSettingsSync=scope.launch{
    delay(450)
    busy=true
    try{
     settingsSyncMutex.withLock{withContext(Dispatchers.IO){saveCloudSettings(ctx,store)}}
     syncPrefs.edit().putBoolean("pending",false).apply()
     info=null
    }catch(e:Exception){
     // Keep the local value and retry the cloud copy the next time settings opens
     // or when the user explicitly presses Save & Sync.
     info="تم حفظ الخيار على هذا الجهاز. تعذرت المزامنة الآن، وسيبقى الخيار محفوظاً محلياً حتى تتوفر الشبكة."
    }finally{busy=false}
   }
  }
 }
 LaunchedEffect(Unit){
  runCatching { withContext(Dispatchers.IO){registerCurrentDevice(ctx)} }
  runCatching { withContext(Dispatchers.IO){logAccountEvent(ctx,"opened_settings")} }
  val syncPrefs=ctx.getSharedPreferences("wasl_settings_sync",0)
  if(syncPrefs.getBoolean("pending",false)){
   if(store.bool("settings_sync",true)){
    runCatching { settingsSyncMutex.withLock{withContext(Dispatchers.IO){saveCloudSettings(ctx,store)}} }
     .onSuccess{syncPrefs.edit().putBoolean("pending",false).apply()}
     .onFailure{info="إعداداتك محفوظة على الجهاز، وستتم إعادة مزامنتها عند توفر الاتصال."}
   }
  }else{
   runCatching { withContext(Dispatchers.IO){loadCloudSettings(ctx,store)} }
    .onFailure{ /* Local preferences remain available if cloud is offline. */ }
  }
 }
 Column(Modifier.fillMaxSize().background(c.bg)){
  Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically){
   IconButton(onClick={if(page!=null)page=null else onBack()}){Icon(Icons.AutoMirrored.Filled.ArrowBack,null,tint=c.text)}
   Column(Modifier.weight(1f)){Text(page?.title?:"الإعدادات",color=c.text,fontSize=21.sp,fontWeight=FontWeight.Bold);Text(page?.sub?:"مركز التحكم في حسابك وتطبيقك",color=c.sub,fontSize=11.sp)}
   if(busy)CircularProgressIndicator(Modifier.size(22.dp),strokeWidth=2.dp)
  }
  if(page==null)Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(15.dp)){
   Card(colors=CardDefaults.cardColors(containerColor=c.card),shape=RoundedCornerShape(20.dp)){Column(Modifier.padding(18.dp)){Text("إعدادات الحساب",color=c.sub);Text("تحكّم كامل بتجربتك في WASL",color=c.text,fontSize=19.sp,fontWeight=FontWeight.Bold);Text("تُحفظ الإعدادات على الجهاز ويمكن مزامنتها مع حسابك.",color=c.sub,fontSize=12.sp)}}
   Spacer(Modifier.height(12.dp))
   Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(15.dp)).clickable{onOpenTools()}.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.GridView,null,tint=c.accent,modifier=Modifier.size(27.dp));Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text("مركز الأدوات",color=c.text,fontSize=15.sp,fontWeight=FontWeight.SemiBold);Text("جميع أدوات WASL في مكان واحد",color=c.sub,fontSize=11.sp)};Icon(Icons.Default.ChevronRight,null,tint=c.sub)}
   SGROUPS.forEach{g->Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(15.dp)).clickable{page=g}.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Icon(g.icon,null,tint=c.accent,modifier=Modifier.size(27.dp));Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text(g.title,color=c.text,fontSize=15.sp,fontWeight=FontWeight.SemiBold);Text(g.sub,color=c.sub,fontSize=11.sp)};Icon(Icons.Default.ChevronRight,null,tint=c.sub)}}
   listOf("الأجهزة النشطة" to "devices","سجل نشاط الحساب" to "activity","المستخدمون المحظورون" to "blocked","طلبات الميزات والتصويت" to "features","الدعم الفني" to "support","الإبلاغ عن خطأ" to "bug","إعدادات التطبيق والتحديثات" to "config","تصدير الإعدادات" to "export","طلب التوثيق" to "verify","مسح كل المحادثات" to "clear_chats","حذف الحساب نهائياً" to "delete_account","حول WASL" to "about").forEach{(label,id)->Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(13.dp)).clickable{if(id=="support")onOpenSupport() else {showAction=id;input="";input2="";if(id=="devices")runTask{devices=loadDevices(ctx);"تم تحديث قائمة الأجهزة."} else if(id=="activity")runTask{activity=loadActivity(ctx);"تم تحديث سجل النشاط."}}}.padding(15.dp),verticalAlignment=Alignment.CenterVertically){Text(label,color=if(id=="delete_account")c.danger else c.text,modifier=Modifier.weight(1f));Icon(Icons.Default.ChevronRight,null,tint=c.sub)}}
   OutlinedButton(onClick=onSignOut,modifier=Modifier.fillMaxWidth().padding(top=10.dp)){Text("تسجيل الخروج",color=c.accent)}
  }else Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal=15.dp)){
   page!!.keys.forEach{(label,key,def)->
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(13.dp)).padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
     Text(label,color=c.text,modifier=Modifier.weight(1f))
     Switch(checked=store.bool(key,def),onCheckedChange={v->saveLocal(key,v);if(key=="screen_secure")info=if(v)"سيُمنع تصوير الشاشة في واجهة التطبيق." else "تم السماح بتصوير الشاشة."})
    }
   }
   if(page!!.title=="المظهر والتخصيص"){
    PickSetting("المظهر",store.str(SK.THEME_MODE,"dark"),listOf("dark" to "داكن","light" to "فاتح","system" to "النظام")){saveLocal(SK.THEME_MODE,it)}
    PickSetting("اللون",store.str(SK.ACCENT,"#69B8EA"),listOf("#69B8EA" to "أزرق","#2ECC71" to "أخضر","#9B59F6" to "بنفسجي","#F44336" to "أحمر")){saveLocal(SK.ACCENT,it)}
    PickSetting("الخط",store.str(SK.FONT,"system"),listOf("system" to "افتراضي","cairo" to "Cairo","tajawal" to "Tajawal","ibmplex" to "IBM Plex Arabic")){saveLocal(SK.FONT,it)}
    PickSetting("اللغة",store.str(SK.LANGUAGE,"system"),listOf("system" to "لغة الجهاز","ar" to "العربية","en" to "English","tr" to "Türkçe")){saveLocal(SK.LANGUAGE,it)}
   }
   if(page!!.title=="الخصوصية والأمان"){
    PickSetting("آخر ظهور",store.str(SK.VIS_LAST_SEEN,"everyone"),listOf("everyone" to "الجميع","contacts" to "جهات الاتصال","nobody" to "لا أحد")){saveLocal(SK.VIS_LAST_SEEN,it)}
    PickSetting("من يضيفك للمجموعات",store.str(SK.WHO_ADD_GROUPS,"everyone"),listOf("everyone" to "الجميع","contacts" to "جهات الاتصال","nobody" to "لا أحد")){saveLocal(SK.WHO_ADD_GROUPS,it)}
    PickSetting("من يراسلك أولاً",store.str(SK.WHO_MESSAGE,"everyone"),listOf("everyone" to "الجميع","contacts" to "جهات الاتصال","nobody" to "لا أحد")){saveLocal(SK.WHO_MESSAGE,it)}
   }
   if(page!!.title=="المنشورات")PickSetting("خصوصية المنشور الافتراضية",store.str(SK.POST_PRIVACY,"public"),listOf("public" to "عام","followers" to "المتابعون","private" to "أنا فقط")){saveLocal(SK.POST_PRIVACY,it)}
   if(page!!.title=="المحادثات")PickSetting("الرسائل المختفية",store.str(SK.DISAPPEAR,"off"),listOf("off" to "إيقاف","1d" to "يوم","7d" to "أسبوع","30d" to "شهر")){saveLocal(SK.DISAPPEAR,it)}
   if(page!!.title=="البيانات والتخزين"){
    PickSetting("تحميل Wi-Fi",store.str(SK.DL_WIFI,"all"),listOf("all" to "الكل","images" to "الصور فقط","none" to "إيقاف")){saveLocal(SK.DL_WIFI,it)}
    PickSetting("تحميل بيانات الهاتف",store.str(SK.DL_MOBILE,"images"),listOf("all" to "الكل","images" to "الصور فقط","none" to "إيقاف")){saveLocal(SK.DL_MOBILE,it)}
   }
   Button(onClick={runTask{settingsSyncMutex.withLock{withContext(Dispatchers.IO){saveCloudSettings(ctx,store)}};ctx.getSharedPreferences("wasl_settings_sync",0).edit().putBoolean("pending",false).apply();"تم حفظ الإعدادات ومزامنتها مع حسابك."}},modifier=Modifier.fillMaxWidth().padding(top=15.dp)){Text("حفظ ومزامنة الإعدادات")}
  }
 }
 if(showAction.isNotBlank())AlertDialog(
  onDismissRequest={showAction=""},
  title={Text(when(showAction){"devices"->"الأجهزة النشطة";"activity"->"سجل نشاط الحساب";"blocked"->"المستخدمون المحظورون";"features"->"طلبات الميزات";"support"->"الدعم الفني";"bug"->"الإبلاغ عن خطأ";"config"->"إعدادات التطبيق";"export"->"تصدير الإعدادات";"verify"->"طلب توثيق الحساب";"clear_chats"->"مسح المحادثات";"delete_account"->"حذف الحساب";else->"حول WASL"})},
  text={
   when(showAction){
    "devices"->Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState())){Text("الأجهزة المسجلة على حسابك.",fontSize=12.sp,color=c.sub);if(devices.isEmpty())Text("لا توجد أجهزة مسجلة بعد. أعد فتح هذه الصفحة مع اتصال الإنترنت.",fontSize=12.sp,color=c.sub);devices.forEach{d->val revoked=!d.isNull("revoked_at");val isCurrent=d.optString("id")==deviceId(ctx);Row(Modifier.fillMaxWidth().padding(vertical=8.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Default.Devices,null,tint=c.accent);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(d.optString("device_name","جهاز غير معروف"),fontWeight=FontWeight.Bold,color=c.text);Text((if(isCurrent)"هذا الجهاز • " else "")+d.optString("platform","android")+" • "+d.optString("last_seen_at"),fontSize=10.sp,color=c.sub);Text(if(revoked)"تم إلغاء تسجيله" else "نشط",fontSize=11.sp,color=if(revoked)c.danger else c.accent)};if(!revoked&&!isCurrent)TextButton(onClick={val id=d.optString("id");runTask{revokeDevice(ctx,id);devices=loadDevices(ctx);"تم إلغاء تسجيل الجهاز."}}){Text("إلغاء")}};HorizontalDivider()}}
    "activity"->Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState())){if(activity.isEmpty())Text("لا يوجد نشاط مسجل.");activity.forEach{Text(it.optString("event")+" • "+it.optString("created_at"),fontSize=12.sp,color=c.text);HorizontalDivider()}}
    "blocked"->Column{BasicTextField(value=input,onValueChange={input=it},modifier=Modifier.fillMaxWidth().background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input.isEmpty())Text("معرّف المستخدم UUID",color=c.sub);inner()});TextButton(onClick={runTask{blockUser(ctx,input);blocked=loadBlocked(ctx);"تم حظر المستخدم."}}){Text("حظر المستخدم")};blocked.forEach{b->Row(verticalAlignment=Alignment.CenterVertically){Text(b.optString("blocked_id"),modifier=Modifier.weight(1f),fontSize=11.sp);TextButton(onClick={runTask{unblockUser(ctx,b.optString("blocked_id"));blocked=loadBlocked(ctx);"تم إلغاء الحظر."}}){Text("إلغاء")}}}}
    "features"->Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){BasicTextField(value=input,onValueChange={input=it},modifier=Modifier.fillMaxWidth().background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input.isEmpty())Text("عنوان اقتراح الميزة",color=c.sub);inner()});BasicTextField(value=input2,onValueChange={input2=it},modifier=Modifier.fillMaxWidth().padding(top=6.dp).background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input2.isEmpty())Text("التفاصيل (اختياري)",color=c.sub);inner()});TextButton(onClick={runTask{createFeature(ctx,input,input2);features=loadFeatures(ctx);"تم إرسال اقتراحك."}}){Text("إرسال اقتراح")};features.forEach{v->Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(v.optString("title"),fontWeight=FontWeight.Bold);Text(v.optString("details"),fontSize=11.sp,color=c.sub)};Text(v.optInt("votes_count").toString());TextButton(onClick={runTask{voteFeature(ctx,v.optString("id"));features=loadFeatures(ctx);"تم تسجيل تصويتك."}}){Text("صوّت")}}}}
    "bug"->Column{BasicTextField(value=input,onValueChange={input=it},modifier=Modifier.fillMaxWidth().background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input.isEmpty())Text(if(showAction=="bug")"وصف المشكلة" else "عنوان الطلب",color=c.sub);inner()});BasicTextField(value=input2,onValueChange={input2=it},modifier=Modifier.fillMaxWidth().padding(top=8.dp).background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input2.isEmpty())Text("اكتب التفاصيل...",color=c.sub);inner()})}
    "config"->Column{Text("آخر إصدار: "+(config?.optString("latest_version_name")?:"غير معروف"));Text(config?.optString("changelog")?:"لا توجد ملاحظات إصدار.");Text(config?.optString("download_url")?:"")}
    "export"->Text("نسخ جميع إعداداتك المحلية غير السرية إلى الحافظة بصيغة JSON.")
    "verify"->Column{BasicTextField(value=input,onValueChange={input=it},modifier=Modifier.fillMaxWidth().background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input.isEmpty())Text("الاسم الكامل",color=c.sub);inner()});BasicTextField(value=input2,onValueChange={input2=it},modifier=Modifier.fillMaxWidth().padding(top=8.dp).background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input2.isEmpty())Text("سبب طلب التوثيق",color=c.sub);inner()})}
    "clear_chats"->Text("سيتم حذف الرسائل التي تخص حسابك من جدول الرسائل نهائياً.")
    "delete_account"->Column{Text("هذا الإجراء نهائي ويحذف حسابك والبيانات المرتبطة به. اكتب DELETE للتأكيد.");BasicTextField(value=input,onValueChange={input=it},modifier=Modifier.fillMaxWidth().padding(top=8.dp).background(c.bg,RoundedCornerShape(8.dp)).padding(10.dp),decorationBox={inner->if(input.isEmpty())Text("DELETE",color=c.sub);inner()})}
    else->Text("WASL — تواصل ومشاركة.")
   }
  },
  confirmButton={TextButton(onClick={
   val action=showAction;showAction=""
   when(action){
    "devices"->runTask{devices=loadDevices(ctx);"تم تحديث قائمة الأجهزة."}
    "activity"->runTask{activity=loadActivity(ctx);"تم تحديث سجل النشاط."}
    "blocked"->{if(input.isBlank())runTask{blocked=loadBlocked(ctx);"تم تحميل قائمة الحظر."}}
    "features"->{if(input.isBlank())runTask{features=loadFeatures(ctx);"تم تحميل الاقتراحات."}}
    "bug"->runTask{submitBug(ctx,input2.ifBlank{input});"تم إرسال بلاغ الخطأ."}
    "config"->runTask{config=loadConfig(ctx);"تم تحديث معلومات التطبيق."}
    "export"->{clipboard.setText(AnnotatedString(store.exportJson().toString(2)));runTask{logAccountEvent(ctx,"settings_exported");"تم نسخ إعداداتك إلى الحافظة."}}
     "verify"->runTask{require(input.isNotBlank()&&input2.isNotBlank()){"أدخل الاسم وسبب التوثيق"};apiRequestWithSessionRefresh(ctx,"/rest/v1/verification_requests","POST",JSONObject().put("user_id",currentUserId(ctx)).put("full_name",input).put("reason",input2),"return=minimal");"تم إرسال طلب التوثيق للمراجعة."}
    "clear_chats"->runTask{apiRequestWithSessionRefresh(ctx,"/rest/v1/rpc/clear_my_chats","POST",JSONObject());"تم مسح المحادثات."}
    "delete_account"->{if(input=="DELETE")runTask{apiRequestWithSessionRefresh(ctx,"/rest/v1/rpc/delete_my_account","POST",JSONObject());withContext(Dispatchers.Main){onSignOut()};"تم حذف الحساب."}else info="اكتب DELETE لتأكيد حذف الحساب."}
   }
  }) { Text("تنفيذ") }},
  dismissButton={TextButton(onClick={showAction=""}){Text("إغلاق")}}
 )
 info?.let{AlertDialog(onDismissRequest={info=null},confirmButton={TextButton(onClick={info=null}){Text("حسناً")}},text={Text(it)})}
}

@Composable private fun PickSetting(title:String,current:String,options:List<Pair<String,String>>,onPick:(String)->Unit){val c=LocalAppColors.current;var open by remember{mutableStateOf(false)};Row(Modifier.fillMaxWidth().padding(vertical=4.dp).background(c.card,RoundedCornerShape(12.dp)).clickable{open=true}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Text(title,color=c.text,modifier=Modifier.weight(1f));Text(options.firstOrNull{it.first==current}?.second?:current,color=c.accent);Icon(Icons.Default.ExpandMore,null,tint=c.sub)};DropdownMenu(expanded=open,onDismissRequest={open=false}){options.forEach{(v,l)->DropdownMenuItem(text={Text(l)},onClick={open=false;onPick(v)})}}}

private fun currentUserId(ctx:Context)=ctx.getSharedPreferences("wasl_session",0).getString("user_id",null)?:error("سجّل الدخول أولاً")
private fun deviceId(ctx:Context):String{val p=ctx.getSharedPreferences("wasl_device",0);return p.getString("id",null)?:UUID.randomUUID().toString().also{p.edit().putString("id",it).apply()}}
private fun registerCurrentDevice(ctx:Context){val now=java.time.Instant.now().toString();val body=JSONObject().put("id",deviceId(ctx)).put("user_id",currentUserId(ctx)).put("device_name",Build.MANUFACTURER+" "+Build.MODEL).put("platform","android").put("last_seen_at",now).put("revoked_at",JSONObject.NULL);apiRequestWithSessionRefresh(ctx,"/rest/v1/wasl_device_sessions?on_conflict=id","POST",body,"resolution=merge-duplicates,return=minimal")}
private fun logAccountEvent(ctx:Context,event:String){apiRequestWithSessionRefresh(ctx,"/rest/v1/account_activity","POST",JSONObject().put("user_id",currentUserId(ctx)).put("event",event).put("device",Build.MODEL),"return=minimal")}
private fun loadCloudSettings(ctx:Context,store:SettingsStore){val uid=currentUserId(ctx);val a=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/user_settings?select=data&user_id=eq.$uid&limit=1"));if(a.length()>0){val data=a.optJSONObject(0)?.optJSONObject("data");if(data!=null)store.importJson(data)}}
private fun saveCloudSettings(ctx:Context,store:SettingsStore):String{val uid=currentUserId(ctx);val body=JSONObject().put("user_id",uid).put("data",store.exportJson()).put("updated_at",java.time.Instant.now().toString());apiRequestWithSessionRefresh(ctx,"/rest/v1/user_settings?on_conflict=user_id","POST",body,"resolution=merge-duplicates,return=minimal");return "تم حفظ الإعدادات ومزامنتها مع حسابك."}
private fun loadDevices(ctx:Context):List<JSONObject>{val uid=currentUserId(ctx);val a=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/wasl_device_sessions?select=id,device_name,platform,last_seen_at,revoked_at,created_at&user_id=eq.$uid&order=last_seen_at.desc"));return (0 until a.length()).mapNotNull{a.optJSONObject(it)}}
private fun revokeDevice(ctx:Context,id:String){apiRequestWithSessionRefresh(ctx,"/rest/v1/wasl_device_sessions?id=eq.${java.net.URLEncoder.encode(id,"UTF-8")}","PATCH",JSONObject().put("revoked_at",java.time.Instant.now().toString()),"return=minimal")}
private fun loadActivity(ctx:Context):List<JSONObject>{val uid=currentUserId(ctx);val a=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/account_activity?select=event,device,created_at&user_id=eq.$uid&order=created_at.desc&limit=60"));return (0 until a.length()).mapNotNull{a.optJSONObject(it)}}
private fun loadBlocked(ctx:Context):List<JSONObject>{val uid=currentUserId(ctx);val a=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/blocked_users?select=blocked_id,created_at&blocker_id=eq.$uid&order=created_at.desc"));return (0 until a.length()).mapNotNull{a.optJSONObject(it)}}
private fun blockUser(ctx:Context,id:String){require(id.matches(Regex("[0-9a-fA-F-]{36}"))){"أدخل UUID صحيحاً"};apiRequestWithSessionRefresh(ctx,"/rest/v1/blocked_users","POST",JSONObject().put("blocker_id",currentUserId(ctx)).put("blocked_id",id),"resolution=ignore-duplicates,return=minimal")}
private fun unblockUser(ctx:Context,id:String){apiRequestWithSessionRefresh(ctx,"/rest/v1/blocked_users?blocker_id=eq.${currentUserId(ctx)}&blocked_id=eq.$id","DELETE")}
private fun loadFeatures(ctx:Context):List<JSONObject>{val a=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/feature_requests?select=id,title,details,votes_count,created_at&order=votes_count.desc&limit=60"));return (0 until a.length()).mapNotNull{a.optJSONObject(it)}}
private fun createFeature(ctx:Context,title:String,details:String){require(title.isNotBlank()){"اكتب عنوان الاقتراح"};apiRequestWithSessionRefresh(ctx,"/rest/v1/feature_requests","POST",JSONObject().put("user_id",currentUserId(ctx)).put("title",title).put("details",details),"return=minimal")}
private fun voteFeature(ctx:Context,id:String){apiRequestWithSessionRefresh(ctx,"/rest/v1/feature_votes","POST",JSONObject().put("request_id",id).put("user_id",currentUserId(ctx)),"resolution=ignore-duplicates,return=minimal")}
private fun submitSupport(ctx:Context,subject:String,message:String){require(message.isNotBlank()){"اكتب تفاصيل طلب الدعم"};apiRequestWithSessionRefresh(ctx,"/rest/v1/support_tickets","POST",JSONObject().put("user_id",currentUserId(ctx)).put("subject",subject).put("message",message).put("device",Build.MODEL),"return=minimal")}
private fun submitBug(ctx:Context,description:String){require(description.isNotBlank()){"اكتب وصف المشكلة"};apiRequestWithSessionRefresh(ctx,"/rest/v1/bug_reports","POST",JSONObject().put("user_id",currentUserId(ctx)).put("description",description).put("device",Build.MODEL).put("app_version","1.2"),"return=minimal")}
private fun loadConfig(ctx:Context):JSONObject{val a=JSONArray(apiGetWithSessionRefresh(ctx,"/rest/v1/app_config?select=latest_version_code,latest_version_name,download_url,changelog,privacy_url,terms_url& id=eq.1".replace("& ","&")));return a.optJSONObject(0)?:JSONObject()}
