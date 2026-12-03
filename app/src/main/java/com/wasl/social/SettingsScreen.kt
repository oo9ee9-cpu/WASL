package com.wasl.social

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder

private val SetBg = Color(0xFF101923)
private val SetCard = Color(0xFF202D3C)
private val SetBlue = Color(0xFF35A9E8)
private val SetMuted = Color(0xFF9EABB8)

private enum class SettingsPage(val title: String) {
    HOME("الإعدادات"), CHATS("إعدادات المحادثات"), PRIVACY("الخصوصية والأمان"),
    NOTIFICATIONS("الإشعارات"), DATA("البيانات والتخزين"), FOLDERS("مجلدات المحادثات"),
    DEVICES("الأجهزة"), POWER("توفير الطاقة"), LANGUAGE("اللغة")
}

@Composable
fun SettingsScreen(onBack: () -> Unit, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("wasl_preferences", 0) }
    var page by remember { mutableStateOf(SettingsPage.HOME) }
    var info by remember { mutableStateOf<String?>(null) }
    var factorId by remember { mutableStateOf<String?>(null) }
    var secret by remember { mutableStateOf<String?>(null) }
    var challengeId by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        info = if (granted) "تم السماح بإشعارات WASL." else "لم يتم منح إذن الإشعارات. يمكنك تفعيله من إعدادات النظام."
    }

    fun openSystemSettings(action: String) {
        runCatching {
            context.startActivity(Intent(action).apply { data = Uri.parse("package:${context.packageName}") })
        }.onFailure { info = "تعذر فتح إعداد النظام على هذا الجهاز." }
    }

    suspend fun loadFactors() = withContext(Dispatchers.IO) {
        val raw = apiRequestWithSessionRefresh(context, "/rest/v1/auth/factors?select=id,factor_type,status")
        val all = org.json.JSONArray(raw)
        factorId = (0 until all.length()).mapNotNull { i ->
            all.optJSONObject(i)?.takeIf { it.optString("factor_type") == "totp" && it.optString("status") == "verified" }?.optString("id")
        }.firstOrNull()
    }

    LaunchedEffect(page) {
        if (page == SettingsPage.PRIVACY) runCatching { loadFactors() }.onFailure { info = it.message }
    }

    Column(Modifier.fillMaxSize().background(SetBg).verticalScroll(rememberScrollState()).padding(18.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (page == SettingsPage.HOME) onBack() else page = SettingsPage.HOME }) {
                Icon(Icons.Default.ArrowBack, null, tint = Color.White)
            }
            Text(page.title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))

        when (page) {
            SettingsPage.HOME -> {
                Text("إعدادات الحساب والتطبيق", color = SetMuted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 12.dp))
                SettingRow(Icons.Default.Chat, "إعدادات المحادثات", "مظهر المحادثة ومعاينة الرسائل") { page = SettingsPage.CHATS }
                SettingRow(Icons.Default.Security, "الخصوصية والأمان", "التحقق بخطوتين وخيارات حماية الحساب") { page = SettingsPage.PRIVACY }
                SettingRow(Icons.Default.Notifications, "الإشعارات", "إذن الإشعارات وإعدادات تنبيهات التطبيق") { page = SettingsPage.NOTIFICATIONS }
                SettingRow(Icons.Default.Storage, "البيانات والتخزين", "مساحة التطبيق والملفات المؤقتة") { page = SettingsPage.DATA }
                SettingRow(Icons.Default.Folder, "مجلدات المحادثات", "إنشاء مجلدات محلية لتنظيم محادثاتك") { page = SettingsPage.FOLDERS }
                SettingRow(Icons.Default.Devices, "الأجهزة", "الجلسة الحالية وتسجيل الخروج من الأجهزة الأخرى") { page = SettingsPage.DEVICES }
                SettingRow(Icons.Default.BatterySaver, "توفير الطاقة", "تقليل نشاط التطبيق وفتح إعدادات البطارية") { page = SettingsPage.POWER }
                SettingRow(Icons.Default.Language, "اللغة", "اختيار لغة واجهة WASL") { page = SettingsPage.LANGUAGE }
                Spacer(Modifier.height(20.dp))
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("تسجيل الخروج") }
            }
            SettingsPage.CHATS -> {
                var textSize by remember { mutableFloatStateOf(prefs.getFloat("chat_text_size", 16f)) }
                var bubbleRadius by remember { mutableFloatStateOf(prefs.getFloat("chat_bubble_radius", 18f)) }
                var theme by remember { mutableIntStateOf(prefs.getInt("chat_theme", 0)) }
                var listStyle by remember { mutableIntStateOf(prefs.getInt("chat_list_style", 0)) }
                SectionTitle("حجم خط الرسائل")
                Card(colors = CardDefaults.cardColors(containerColor = SetCard), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("معاينة الرسالة: صباح الخير! ما الوقت الآن؟", color = Color.White, fontSize = textSize.sp)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Slider(value = textSize, onValueChange = { textSize = it; prefs.edit().putFloat("chat_text_size", it).apply() }, valueRange = 12f..24f, modifier = Modifier.weight(1f))
                            Text(textSize.toInt().toString(), color = SetBlue, modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }
                SectionTitle("مظهر المحادثة")
                Card(colors = CardDefaults.cardColors(containerColor = SetCard), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Box(Modifier.fillMaxWidth().height(150.dp).background(Color(0xFF182633), RoundedCornerShape(12.dp)).padding(12.dp)) {
                            Column(Modifier.align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("المطور", color = Color(0xFF76D5CB), fontSize = 12.sp)
                                Surface(color = Color(0xFF30424E), shape = RoundedCornerShape(14.dp)) { Text("صباح الخير!", color = Color.White, modifier = Modifier.padding(10.dp), fontSize = textSize.sp) }
                            }
                            Surface(Modifier.align(Alignment.BottomEnd), color = listOf(Color(0xFF367FE0), Color(0xFF238E9B), Color(0xFF6553D9), Color(0xFF3C6F92), Color(0xFF52606B))[theme], shape = RoundedCornerShape(16.dp)) {
                                Text("الوقت صباح هنا في دبي ✓✓", color = Color.White, modifier = Modifier.padding(10.dp), fontSize = textSize.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("استدارة فقاعات الرسائل", color = SetMuted)
                        Slider(value = bubbleRadius, onValueChange = { bubbleRadius = it; prefs.edit().putFloat("chat_bubble_radius", it).apply() }, valueRange = 8f..28f)
                    }
                }
                SectionTitle("لون النمط")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(Color(0xFF367FE0), Color(0xFF238E9B), Color(0xFF6553D9), Color(0xFF3C6F92), Color(0xFF52606B)).forEachIndexed { index, color ->
                        Box(Modifier.weight(1f).height(62.dp).background(color, RoundedCornerShape(12.dp)).clickable { theme = index; prefs.edit().putInt("chat_theme", index).apply() }, contentAlignment = Alignment.Center) {
                            if (theme == index) Icon(Icons.Default.CheckCircle, null, tint = Color.White)
                        }
                    }
                }
                PrefSwitch(prefs, "chat_day_mode", "التبديل للوضع النهاري", "تفعيل المظهر الفاتح للمحادثات عند تشغيله.", false)
                SectionTitle("عرض قائمة المحادثات")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("سطران اثنان", "ثلاثة أسطر").forEachIndexed { index, label ->
                        Card(Modifier.weight(1f).clickable { listStyle = index; prefs.edit().putInt("chat_list_style", index).apply() }, colors = CardDefaults.cardColors(containerColor = if (listStyle == index) Color(0xFF294B63) else SetCard)) {
                            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(if (index == 0) Icons.Default.ViewHeadline else Icons.Default.Reorder, null, tint = SetBlue, modifier = Modifier.size(32.dp))
                                Text(label, color = Color.White, fontSize = 12.sp)
                                if (listStyle == index) Icon(Icons.Default.RadioButtonChecked, null, tint = SetBlue)
                            }
                        }
                    }
                }
                SectionTitle("الرسائل والوسائط")
                PrefSwitch(prefs, "chat_preview", "معاينة نص الرسائل", "إظهار مقتطف الرسالة في قائمة المحادثات.", true)
                PrefSwitch(prefs, "chat_enter_send", "إرسال بمفتاح الإدخال", "تفضيل زر Enter للإرسال.", false)
                PrefSwitch(prefs, "chat_autoplay_gifs", "تشغيل الصور المتحركة تلقائياً", "تفضيل تشغيل GIF داخل المحادثة.", true)
                PrefSwitch(prefs, "chat_save_gallery", "حفظ الوسائط في المعرض", "حفظ الوسائط المستلمة تلقائياً غير مفعّل بعد.", false)
                PrefSwitch(prefs, "chat_vibrate", "الاهتزاز داخل المحادثات", "تفضيل الاهتزاز عند التفاعل.", true)
                Text("يتم حفظ المظهر والتفضيلات على هذا الجهاز. بعض الخيارات المرئية تحتاج ربطاً لاحقاً بمكوّن عرض الرسائل والوسائط.", color = SetMuted, fontSize = 12.sp)
            }
            SettingsPage.PRIVACY -> {
                PrefSwitch(prefs, "privacy_phone_discoverable", "السماح بالعثور عليّ برقم الهاتف", "تفضيل خصوصية محلي؛ لا يغيّر ظهور رقمك في الخادم حالياً.", false)
                PrefSwitch(prefs, "privacy_read_receipts", "إيصالات القراءة", "تفضيل محلي؛ تطبيق الإيصالات على الطرف الآخر يحتاج دعماً من نظام الرسائل.", true)
                PrefSwitch(prefs, "privacy_online_status", "إظهار حالة الاتصال", "تفضيل محلي لحالة الظهور.", true)
                Spacer(Modifier.height(12.dp))
                Card(colors = CardDefaults.cardColors(containerColor = SetCard), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("التحقق بخطوتين", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(if (factorId != null) "مفعّل باستخدام تطبيق المصادقة." else "أضف رمزاً مؤقتاً من تطبيق مصادقة لحماية الحساب.", color = SetMuted, fontSize = 13.sp)
                        if (secret != null) {
                            Spacer(Modifier.height(10.dp))
                            Text("المفتاح السري: ${secret}", color = SetBlue, fontWeight = FontWeight.Bold)
                            OutlinedTextField(value = code, onValueChange = { code = it.filter(Char::isDigit).take(6) }, label = { Text("رمز من 6 أرقام") }, singleLine = true)
                            Button(enabled = code.length == 6 && !busy && challengeId != null, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        withContext(Dispatchers.IO) { apiRequest(context, "/auth/v1/factors/$factorId/verify", "POST", JSONObject().put("challenge_id", challengeId).put("code", code)) }
                                        secret = null; challengeId = null; code = ""; loadFactors()
                                        info = "تم تفعيل التحقق بخطوتين."
                                    } catch (e: Exception) { info = e.message }
                                    finally { busy = false }
                                }
                            }) { Text("تأكيد الرمز") }
                        } else if (factorId == null) {
                            Button(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        val enrolled = withContext(Dispatchers.IO) { JSONObject(apiRequest(context, "/auth/v1/factors", "POST", JSONObject().put("factor_type", "totp").put("friendly_name", "WASL Android"))) }
                                        factorId = enrolled.optString("id")
                                        secret = enrolled.optJSONObject("totp")?.optString("secret")
                                        val challenge = withContext(Dispatchers.IO) { JSONObject(apiRequest(context, "/auth/v1/factors/$factorId/challenge", "POST", JSONObject())) }
                                        challengeId = challenge.optString("id")
                                        if (secret.isNullOrBlank() || challengeId.isNullOrBlank()) throw IllegalStateException("لم يكتمل إعداد تطبيق المصادقة.")
                                        info = "أضف المفتاح إلى تطبيق المصادقة ثم أدخل الرمز."
                                    } catch (e: Exception) { factorId = null; secret = null; info = e.message }
                                    finally { busy = false }
                                }
                            }) { Text("إعداد التحقق بخطوتين") }
                        } else {
                            OutlinedButton(enabled = !busy, onClick = {
                                scope.launch {
                                    busy = true
                                    try {
                                        withContext(Dispatchers.IO) { apiRequest(context, "/auth/v1/factors/${URLEncoder.encode(factorId, "UTF-8")}", "DELETE") }
                                        factorId = null; info = "تم إيقاف التحقق بخطوتين."
                                    } catch (e: Exception) { info = e.message }
                                    finally { busy = false }
                                }
                            }) { Text("إيقاف التحقق بخطوتين") }
                        }
                    }
                }
            }
            SettingsPage.NOTIFICATIONS -> {
                val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
                SettingRow(Icons.Default.NotificationsActive, "حالة الإشعارات", if (enabled) "إشعارات التطبيق مسموحة من النظام." else "إشعارات التطبيق محظورة من النظام.") { openSystemSettings(Settings.ACTION_APP_NOTIFICATION_SETTINGS) }
                if (Build.VERSION.SDK_INT >= 33) {
                    Button(onClick = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }, modifier = Modifier.fillMaxWidth()) { Text("طلب إذن الإشعارات") }
                }
                PrefSwitch(prefs, "notify_messages", "إشعارات الرسائل", "تفضيل تنبيهات الرسائل داخل التطبيق.", true)
                PrefSwitch(prefs, "notify_groups", "إشعارات المجموعات", "تفضيل تنبيهات المجموعات.", true)
                PrefSwitch(prefs, "notify_sound", "صوت الإشعار", "تفضيل الصوت للتنبيهات.", true)
                PrefSwitch(prefs, "notify_vibration", "اهتزاز الإشعار", "تفضيل الاهتزاز للتنبيهات.", true)
                Text("السماح من النظام شرط لوصول الإشعارات. مفاتيح التفضيل تحفظ اختياراتك، وربط قنوات الإشعار الفعلية سيتم عند تفعيل خدمة الإشعارات.", color = SetMuted, fontSize = 12.sp)
            }
            SettingsPage.DATA -> {
                val cacheSize = remember { mutableStateOf(formatBytes(folderBytes(context.cacheDir))) }
                SettingRow(Icons.Default.FolderOpen, "مساحة الملفات المؤقتة", cacheSize.value) {}
                Button(onClick = {
                    runCatching {
                        context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
                        cacheSize.value = formatBytes(folderBytes(context.cacheDir))
                        info = "تم مسح الملفات المؤقتة."
                    }.onFailure { info = "تعذر مسح الملفات المؤقتة." }
                }, modifier = Modifier.fillMaxWidth()) { Text("مسح ذاكرة التخزين المؤقت") }
                SettingRow(Icons.Default.Settings, "إدارة مساحة التطبيق", "فتح إعدادات تخزين WASL في Android") { openSystemSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }
                PrefSwitch(prefs, "data_auto_download_photos", "تنزيل الصور تلقائياً", "تفضيل التنزيل التلقائي؛ التنزيل الخلفي لم يُفعّل بعد.", false)
                PrefSwitch(prefs, "data_auto_download_video", "تنزيل الفيديو تلقائياً", "تفضيل التنزيل التلقائي؛ التنزيل الخلفي لم يُفعّل بعد.", false)
            }
            SettingsPage.FOLDERS -> {
                var folders by remember { mutableStateOf(prefs.getString("chat_folders", "عام")!!.split("|").filter { it.isNotBlank() }) }
                var newFolder by remember { mutableStateOf("") }
                OutlinedTextField(value = newFolder, onValueChange = { newFolder = it.take(24) }, label = { Text("اسم المجلد الجديد") }, modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    val name = newFolder.trim()
                    if (name.isNotBlank() && name !in folders && folders.size < 10) {
                        folders = folders + name
                        prefs.edit().putString("chat_folders", folders.joinToString("|")).apply()
                        newFolder = ""
                    } else info = "أدخل اسماً جديداً (الحد الأقصى 10 مجلدات)."
                }, modifier = Modifier.fillMaxWidth()) { Text("إنشاء مجلد") }
                folders.forEach { folder ->
                    SettingRow(Icons.Default.Folder, folder, "مجلد محفوظ على هذا الجهاز") {
                        folders = folders - folder
                        prefs.edit().putString("chat_folders", folders.joinToString("|")).apply()
                    }
                }
                Text("هذه المجلدات محفوظة محلياً حالياً؛ تصنيف المحادثات داخلها يتطلب ربط واجهة قائمة المحادثات.", color = SetMuted, fontSize = 12.sp)
            }
            SettingsPage.DEVICES -> {
                SettingRow(Icons.Default.PhoneAndroid, "هذا الجهاز", "الجلسة الحالية: ${Build.MODEL ?: "Android"}") {}
                Text("يمكنك إنهاء الجلسة الحالية أو تسجيل الخروج من جميع الجلسات المرتبطة بالحساب عبر Supabase.", color = SetMuted, fontSize = 13.sp)
                Button(onClick = {
                    scope.launch {
                        busy = true
                        try {
                            withContext(Dispatchers.IO) { apiRequest(context, "/auth/v1/logout?scope=global", "POST") }
                            context.getSharedPreferences("wasl_session", 0).edit().clear().apply()
                            onSignOut()
                        } catch (e: Exception) { info = e.message ?: "تعذر إنهاء الجلسات." }
                        finally { busy = false }
                    }
                }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("إنهاء جميع الجلسات") }
                OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) { Text("تسجيل الخروج من هذا الجهاز") }
            }
            SettingsPage.POWER -> {
                PrefSwitch(prefs, "power_reduce_animations", "تقليل المؤثرات", "حفظ تفضيل تقليل المؤثرات داخل التطبيق.", false)
                PrefSwitch(prefs, "power_data_saver", "تقليل استخدام البيانات", "تفضيل تقليل تحميل الوسائط تلقائياً.", true)
                SettingRow(Icons.Default.BatterySaver, "إعدادات تحسين البطارية", "فتح إعدادات البطارية الخاصة بالتطبيق") { openSystemSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) }
                SettingRow(Icons.Default.BatteryChargingFull, "استخدام البطارية", "عرض استخدام WASL في إعدادات النظام") { openSystemSettings(Settings.ACTION_APPLICATION_DETAILS_SETTINGS) }
            }
            SettingsPage.LANGUAGE -> {
                val language = remember { mutableStateOf(prefs.getString("app_language", "ar") ?: "ar") }
                Text("اختر لغة التطبيق المفضلة:", color = SetMuted)
                listOf("ar" to "العربية", "en" to "English").forEach { (code, label) ->
                    Row(Modifier.fillMaxWidth().clickable {
                        language.value = code
                        prefs.edit().putString("app_language", code).apply()
                        info = if (code == "ar") "تم حفظ العربية كلغة مفضلة. ستُطبق الترجمة الكاملة بعد استكمال ملفات اللغة." else "تم حفظ الإنجليزية كلغة مفضلة. ستُطبق الترجمة الكاملة بعد استكمال ملفات اللغة."
                    }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = language.value == code, onClick = {
                            language.value = code; prefs.edit().putString("app_language", code).apply()
                            info = "تم حفظ اختيار اللغة."
                        })
                        Text(label, color = Color.White, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        }
        info?.let {
            Spacer(Modifier.height(12.dp))
            Text(it, color = if (it.contains("تم")) Color(0xFF75D69A) else Color(0xFFFFA0A0), fontSize = 13.sp)
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
@Composable
private fun SectionTitle(title: String) {
    Text(title, color = SetBlue, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 6.dp, top = 16.dp, bottom = 8.dp))
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp).clickable(onClick = onClick), colors = CardDefaults.cardColors(containerColor = SetCard), shape = RoundedCornerShape(15.dp)) {
        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = SetBlue, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = SetMuted, fontSize = 11.sp)
            }
            Icon(Icons.Default.ChevronRight, null, tint = SetMuted)
        }
    }
}

@Composable
private fun PrefSwitch(prefs: android.content.SharedPreferences, key: String, title: String, subtitle: String, default: Boolean) {
    var checked by remember(key) { mutableStateOf(prefs.getBoolean(key, default)) }
    Card(Modifier.fillMaxWidth().padding(vertical = 5.dp), colors = CardDefaults.cardColors(containerColor = SetCard), shape = RoundedCornerShape(15.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = SetMuted, fontSize = 11.sp)
            }
            Switch(checked = checked, onCheckedChange = {
                checked = it
                prefs.edit().putBoolean(key, it).apply()
            })
        }
    }
}

private fun folderBytes(file: File): Long = runCatching {
    file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}.getOrDefault(0L)

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.2f MB", bytes / (1024.0 * 1024.0))
}
