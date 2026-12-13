package com.wasl.social

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class WaslTool(val name: String, val description: String, val category: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val waslToolNames = listOf(
"تثبيت المحادثات","أرشفة المحادثات","قفل المحادثة","كتم المحادثة","جدولة الرسائل","الحذف التلقائي","تعديل الرسائل","الرد المباشر","إعادة التوجيه","ترجمة المحادثة","البحث داخل المحادثة","البحث حسب التاريخ","حفظ الرسائل","تثبيت رسالة","تحديد عدة رسائل","تصدير المحادثة","خلفية المحادثة","مجلدات المحادثات","إخفاء معاينة الرسائل","المحادثة السرية",
"تنسيق النص","تحويل النص إلى صوت","تحويل الصوت إلى نص","رسالة صوتية","تسريع الصوت","إبطاء الصوت","قص التسجيل الصوتي","تحسين جودة الصوت","إزالة ضوضاء الصوت","إرسال ملفات كبيرة","ضغط الصور","ضغط الفيديو","معاينة الملفات","مشاركة الموقع","مشاركة جهة اتصال","بطاقة شخصية","استطلاع المحادثة","رسائل متحركة","ملصقات مخصصة","ردود سريعة",
"محرر الصور","قص الصور","تدوير الصور","إزالة الخلفية","إضافة نص للصورة","إضافة ملصقات للصورة","فلاتر الصور","السطوع","التباين","التشبع","تحسين وضوح الصور","طمس أجزاء الصورة","إطار الصورة","دمج صورتين","صورة مجمعة","قص الفيديو","دمج الفيديو","إضافة موسيقى","ترجمة الفيديو","تحويل الفيديو إلى GIF",
"تعديل الملف الشخصي","تغيير صورة الحساب","صورة الغلاف","النبذة التعريفية","روابط خارجية","اسم المستخدم","حالة الاتصال","إخفاء الاتصال","شارة الحساب","بطاقة تعريف قابلة للمشاركة","المنشورات المثبتة","إخفاء المنشورات","أرشفة المنشورات","إحصائيات الحساب","إحصائيات المتابعين","نمو المتابعين","سجل تسجيل الدخول","إدارة الأجهزة","إدارة الجلسات","تنزيل بيانات الحساب",
"المصادقة الثنائية","التحقق بالبريد","التحقق بالهاتف","قفل التطبيق","قفل المحادثات","تنبيه تسجيل الدخول","سجل الأجهزة","تسجيل الخروج من الأجهزة","إدارة الجلسات","المستخدمون المحظورون","منع رسائل الغرباء","صلاحية إضافتك للمجموعات","التحكم بآخر ظهور","خصوصية صورة الحساب","خصوصية رقم الهاتف","إخفاء القراءة","إخفاء مؤشر الكتابة","حماية لقطات الشاشة","مراجعة الجلسات المشبوهة","استعادة الحساب",
"إنشاء قناة","إنشاء مجموعة","إضافة مشرفين","صلاحيات المشرفين","تثبيت منشور القناة","رابط دعوة","صلاحية رابط الدعوة","طلبات الانضمام","حظر أعضاء","كتم أعضاء","حذف رسائل الأعضاء","استطلاعات المجموعة","مسابقات المجموعة","إحصائيات القناة","إحصائيات المجموعة","جدولة منشورات القناة","منع الروابط","منع الملفات","تحذيرات الأعضاء","سجل نشاط المشرفين",
"مساعد WASL الذكي","تلخيص المحادثات","تلخيص الرسائل الطويلة","تصحيح الإملاء","إعادة صياغة الرسائل","ترجمة فورية","اقتراح الردود","إنشاء الصور بالذكاء الاصطناعي","تحليل الصور","استخراج النص من الصور","استخراج PDF","تلخيص PDF","ملصقات ذكية","صور رمزية ذكية","تحويل النص إلى صوت","تحويل الصوت إلى نص","مساعد كتابة المنشورات","بحث ذكي بالرسائل","تصنيف الرسائل","اكتشاف الرسائل المزعجة",
"إنشاء منشور","جدولة المنشورات","تعديل المنشورات","تثبيت المنشورات","حفظ المنشورات","مشاركة المنشورات","تعليق صوتي","تعليق بالصور","تعليق بالفيديو","الرد على التعليقات","الإعجاب بالمنشورات","التفاعل بالرموز","استطلاع المنشور","موقع المنشور","وسوم المنشورات","البحث عن المنشورات","الأكثر شعبية","الأحدث أولاً","إحصائيات التفاعل","خصوصية المنشورات",
"الرسائل المحفوظة","تخزين سحابي","مجلدات الملفات","البحث عن الملفات","تصنيف الصور","تصنيف الفيديو","تصنيف المستندات","رفع ملفات متعددة","تنزيل ملفات متعددة","معاينة PDF","معاينة Word","معاينة Excel","ملاحظات","حفظ الروابط","مشاركة الملفات","مساحة التخزين","حجم الملفات","حذف الملفات القديمة","استعادة الملفات","مزامنة الملفات",
"الآلة الحاسبة","المفكرة السريعة","قائمة المهام","التذكيرات","ساعة الإيقاف","المؤقت","تحويل العملات","تحويل الوحدات","مولد QR","قارئ QR","روابط مختصرة","ماسح المستندات","التقويم الشخصي","مشاركة الموقع المباشرة","الطقس","إدارة جهات الاتصال","إدارة الإشعارات","ألوان التطبيق","أيقونات التطبيق","تشخيص مشاكل التطبيق"
)

private val waslToolCategories = listOf("الكل","المحادثات","الرسائل","الوسائط","الحساب","الأمان","القنوات","الذكاء الاصطناعي","المنشورات","التخزين","أدوات إضافية")
private val waslToolCategoryForIndex: (Int) -> String = { i -> when(i/20){0->"المحادثات";1->"الرسائل";2->"الوسائط";3->"الحساب";4->"الأمان";5->"القنوات";6->"الذكاء الاصطناعي";7->"المنشورات";8->"التخزين";else->"أدوات إضافية"} }
private val waslToolIcons = listOf(Icons.Default.Chat,Icons.Default.Send,Icons.Default.Image,Icons.Default.Person,Icons.Default.Security,Icons.Default.Groups,Icons.Default.AutoAwesome,Icons.Default.DynamicFeed,Icons.Default.Folder,Icons.Default.Build)

@Composable
fun WaslToolsScreen(onBack: () -> Unit, onOpenSaved: () -> Unit, onOpenProfile: () -> Unit, onOpenSettings: () -> Unit, onOpenPosts: () -> Unit, onOpenCalls: () -> Unit, onOpenSearch: () -> Unit, onCreateChannel: () -> Unit, onCreateGroup: () -> Unit) {
    val tools = remember { waslToolNames.mapIndexed { i, name -> WaslTool(name, "أداة من مركز WASL. سيتم تفعيل الوظيفة وربطها بالخدمة المناسبة ضمن مراحل التطوير.", waslToolCategoryForIndex(i), waslToolIcons[i/20]) } }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("الكل") }
    var selected by remember { mutableStateOf<WaslTool?>(null) }
    val visible = tools.filter { (category == "الكل" || it.category == category) && (query.isBlank() || it.name.contains(query, true)) }
    fun isAvailable(name: String) = name in setOf("الرسائل المحفوظة", "تعديل الملف الشخصي", "إدارة الجلسات", "إدارة الأجهزة", "إدارة الإشعارات", "إنشاء منشور", "المكالمات", "البحث عن الأشخاص", "إنشاء قناة", "إنشاء مجموعة")
    fun openTool(name: String) {
        selected = null
        when (name) {
            "الرسائل المحفوظة" -> onOpenSaved()
            "تعديل الملف الشخصي" -> onOpenProfile()
            "إدارة الجلسات", "إدارة الأجهزة", "إدارة الإشعارات" -> onOpenSettings()
            "إنشاء منشور" -> onOpenPosts()
            "المكالمات" -> onOpenCalls()
            "البحث عن الأشخاص" -> onOpenSearch()
            "إنشاء قناة" -> onCreateChannel()
            "إنشاء مجموعة" -> onCreateGroup()
        }
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101A2C),Color(0xFF182B43),Color(0xFF111827))))) {
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp, vertical=14.dp), verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=onBack) { Icon(Icons.Default.ArrowBack, null, tint=Color.White) }
            Column(Modifier.weight(1f)) {
                Text("WASL TOOLS", color=Color.White, fontSize=21.sp, fontWeight=FontWeight.ExtraBold, letterSpacing=1.2.sp)
                Text("مركز الأدوات الذكي", color=Color(0xFF9FB4CB), fontSize=12.sp)
            }
            Surface(color=Color(0x2235B8F4), shape=RoundedCornerShape(14.dp)) {
                Text("${tools.size} أداة", color=Color(0xFF7DD3FC), modifier=Modifier.padding(horizontal=12.dp,vertical=8.dp), fontWeight=FontWeight.Bold, fontSize=12.sp)
            }
        }
        Column(Modifier.padding(horizontal=16.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF22354B)).padding(horizontal=14.dp,vertical=13.dp), verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Default.Search,null,tint=Color(0xFF8FAAC4))
                Spacer(Modifier.width(9.dp))
                BasicTextField(query,{query=it},modifier=Modifier.weight(1f),singleLine=true,textStyle=androidx.compose.ui.text.TextStyle(color=Color.White,fontSize=14.sp),decorationBox={inner->if(query.isEmpty())Text("ابحث عن أداة...",color=Color(0xFF8FAAC4));inner()})
                if(query.isNotEmpty()) IconButton(onClick={query=""},modifier=Modifier.size(24.dp)){Icon(Icons.Default.Close,null,tint=Color.LightGray)}
            }
            Spacer(Modifier.height(13.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                waslToolCategories.take(4).forEach { cat -> FilterChip(selected=category==cat,onClick={category=cat},label={Text(cat,fontSize=11.sp)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFF176B9B),selectedLabelColor=Color.White,containerColor=Color(0xFF24384D),labelColor=Color(0xFFB8C8D8))) }
            }
            Spacer(Modifier.height(7.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                waslToolCategories.drop(4).forEach { cat -> FilterChip(selected=category==cat,onClick={category=cat},label={Text(cat,fontSize=11.sp)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFF176B9B),selectedLabelColor=Color.White,containerColor=Color(0xFF24384D),labelColor=Color(0xFFB8C8D8))) }
            }
            Spacer(Modifier.height(12.dp))
            Text("اكتشف أدواتك",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Bold)
            Text("اختر الأداة لعرض وصفها وحالة تجهيزها.",color=Color(0xFF91A7BC),fontSize=11.sp)
            Spacer(Modifier.height(10.dp))
        }
        LazyVerticalGrid(columns=GridCells.Fixed(2),modifier=Modifier.weight(1f).padding(horizontal=13.dp),contentPadding=PaddingValues(bottom=18.dp),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            items(visible) { tool ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(Brush.linearGradient(listOf(Color(0xFF263D56),Color(0xFF1A2A40)))).clickable{ if (isAvailable(tool.name)) openTool(tool.name) else selected=tool }.padding(14.dp)) {
                    Box(Modifier.size(39.dp).clip(RoundedCornerShape(13.dp)).background(Color(0x2235B8F4)),contentAlignment=Alignment.Center){Icon(waslToolIcons[waslToolCategories.indexOf(tool.category).coerceIn(0,9)],null,tint=Color(0xFF67C9FF))}
                    Spacer(Modifier.height(10.dp))
                    Text(tool.name,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold,maxLines=2,minLines=2)
                    Text(tool.category,color=Color(0xFF9FB4CB),fontSize=10.sp)
                    Spacer(Modifier.height(8.dp))
                    Surface(color=if (isAvailable(tool.name)) Color(0x2234D399) else Color(0x22F6B84A),shape=RoundedCornerShape(8.dp)){Text(if (isAvailable(tool.name)) "متاح • افتح الآن" else "قيد التطوير",color=if (isAvailable(tool.name)) Color(0xFF86EFAC) else Color(0xFFFFD17A),fontSize=9.sp,modifier=Modifier.padding(horizontal=8.dp,vertical=4.dp))}
                }
            }
        }
    }
    selected?.let { tool ->
        AlertDialog(onDismissRequest={selected=null},containerColor=Color(0xFF1C2D43),title={Text(tool.name,color=Color.White,fontWeight=FontWeight.Bold)},text={Column{Text(tool.description,color=Color(0xFFB7C7D8));Spacer(Modifier.height(9.dp));Text(if (isAvailable(tool.name)) "الحالة: متاحة وتفتح القسم المرتبط داخل WASL" else "الحالة: لم تُربط بعد، ولن نعرضها كميزة عاملة",color=if (isAvailable(tool.name)) Color(0xFF86EFAC) else Color(0xFFFFD17A),fontSize=12.sp)}},confirmButton={TextButton(onClick={selected=null}){Text("حسناً",color=Color(0xFF67C9FF))}})
    }
}
