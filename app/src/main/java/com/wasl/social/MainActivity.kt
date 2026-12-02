package com.wasl.social

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val SUPABASE_URL = "https://wvkyalwjjepquhvxfdka.supabase.co"
private const val SUPABASE_ANON_KEY = "sb_publishable_VFpXWfhZlQgImmBCHZ581g_D-lNEwcp"

private val Night = Color(0xFF10112F)
private val Muted = Color(0xFFB9B9D2)
private val Violet = Color(0xFF6655F5)
private val Purple = Color(0xFFAD4BEE)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(22, 20, 61)
        window.navigationBarColor = android.graphics.Color.rgb(16, 17, 47)
        setContent { WaslApp() }
    }
}

private fun supabaseRequest(path: String, method: String, body: JSONObject): JSONObject {
    val connection = (URL("$SUPABASE_URL$path").openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 15000
        readTimeout = 20000
        setRequestProperty("apikey", SUPABASE_ANON_KEY)
        setRequestProperty("Content-Type", "application/json")
        setRequestProperty("Accept", "application/json")
        doOutput = true
    }
    try {
        connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream else connection.errorStream
        val response = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        val json = if (response.isBlank()) JSONObject() else JSONObject(response)
        if (code !in 200..299) {
            val detail = json.optString("msg").ifBlank { json.optString("message") }
                .ifBlank { json.optString("error_description") }
                .ifBlank { json.optString("error") }
                .ifBlank { "Request failed ($code)" }
            throw IllegalStateException(detail)
        }
        return json
    } finally {
        connection.disconnect()
    }
}

private fun saveSession(context: android.content.Context, result: JSONObject) {
    val access = result.optString("access_token")
    if (access.isNotBlank()) context.getSharedPreferences("wasl_session", 0).edit()
        .putString("access_token", access)
        .putString("refresh_token", result.optString("refresh_token"))
        .putString("user_id", result.optJSONObject("user")?.optString("id").orEmpty())
        .apply()
}

private suspend fun authenticate(context: android.content.Context, identifier: String, password: String, signupName: String?, username: String?): String =
    withContext(Dispatchers.IO) {
        val isEmail = identifier.contains("@")
        if (signupName != null) {
            val payload = JSONObject()
                .put("email", identifier.trim())
                .put("password", password)
                .put("data", JSONObject().put("full_name", signupName.trim()).put("username", username!!.trim().lowercase()))
            val result = supabaseRequest("/functions/v1/register-user", "POST",
                JSONObject().put("email", identifier.trim()).put("password", password)
                    .put("full_name", signupName.trim()).put("username", username!!.trim().lowercase()))
            saveSession(context, result)
            "AUTH_SUCCESS"
        } else if (isEmail) {
            val result = supabaseRequest("/auth/v1/token?grant_type=password", "POST",
                JSONObject().put("email", identifier.trim()).put("password", password))
            saveSession(context, result)
            "تم تسجيل الدخول بنجاح."
        } else {
            val result = supabaseRequest("/functions/v1/username-login", "POST",
                JSONObject().put("username", identifier.trim().lowercase()).put("password", password))
            saveSession(context, result)
            if (result.has("access_token")) "تم تسجيل الدخول بنجاح."
            else throw IllegalStateException("تعذر تسجيل الدخول باسم المستخدم.")
        }
    }

private suspend fun sendPasswordReset(email: String) = withContext(Dispatchers.IO) {
    supabaseRequest("/auth/v1/recover", "POST", JSONObject().put("email", email.trim()))
}

@Composable
private fun WaslApp() {
    val context = LocalContext.current
    var authenticated by remember {
        mutableStateOf(context.getSharedPreferences("wasl_session", 0).getString("access_token", null).isNullOrBlank().not())
    }
    MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Color(0xFF29294F), primary = Violet)) {
        if (authenticated) {
            HomeScreen(onSignOut = {
                context.getSharedPreferences("wasl_session", 0).edit().clear().apply()
                authenticated = false
            })
        } else {
            AuthScreen(onAuthenticated = { authenticated = true })
        }
    }
}

@Composable
private fun AuthScreen(onAuthenticated: () -> Unit) {
    var isSignUp by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var accepted by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val background = Brush.linearGradient(listOf(Color(0xFF21194E), Color(0xFF151638), Color(0xFF172D60)), start = Offset.Zero, end = Offset(1000f, 1800f))

    Box(Modifier.fillMaxSize().background(background)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(34.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                NetworkMark(Modifier.size(66.dp))
                Spacer(Modifier.width(13.dp))
                Column {
                    Text("WASL", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("Connect, Share & Belong", color = Muted, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(34.dp))
            Text(if (isSignUp) "Welcome to WASL" else "Welcome Back", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(if (isSignUp) "Create an account or sign in to start sharing moments." else "Sign in with your username or email.", color = Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
            Spacer(Modifier.height(27.dp))
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(Color(0x332F315F)).border(1.dp, Color(0x556B6A9A), CircleShape).padding(4.dp)) {
                AuthTab("Create Account", isSignUp, Modifier.weight(1f)) { isSignUp = true; message = null }
                AuthTab("Sign In", !isSignUp, Modifier.weight(1f)) { isSignUp = false; message = null }
            }
            Spacer(Modifier.height(24.dp))
            if (isSignUp) {
                AuthField(name, { name = it }, "Full Name", Icons.Default.Person)
                Spacer(Modifier.height(13.dp))
                AuthField(username, { username = it.filter { ch -> ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch == '_' || ch == '.' }.take(24) }, "Username (unique)", Icons.Default.Person)
                Text("3–24 characters • letters, numbers, _ and . • must be unique", color = Muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth().padding(top = 5.dp, start = 4.dp))
                Spacer(Modifier.height(13.dp))
            }
            AuthField(identifier, { identifier = it }, if (isSignUp) "Email Address" else "Username or Email", Icons.Default.Email)
            Spacer(Modifier.height(13.dp))
            AuthField(password, { password = it }, "Password", Icons.Default.Lock, true, showPassword) { showPassword = !showPassword }
            if (isSignUp) {
                Spacer(Modifier.height(13.dp))
                AuthField(confirm, { confirm = it }, "Confirm Password", Icons.Default.Lock, true)
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = accepted, onCheckedChange = { accepted = it }, colors = CheckboxDefaults.colors(checkedColor = Violet, uncheckedColor = Muted))
                    Text("I agree to the Terms of Service and Privacy Policy", color = Muted, fontSize = 11.sp)
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text("Forgot password?", color = Color(0xFFB6A5FF), fontSize = 13.sp, modifier = Modifier.align(Alignment.End).clickable {
                    if (!identifier.contains("@")) message = "أدخل بريدك الإلكتروني أولاً لاستعادة كلمة المرور."
                    else scope.launch {
                        busy = true
                        message = try { sendPasswordReset(identifier); "أرسلنا رابط استعادة كلمة المرور إلى بريدك." }
                        catch (e: Exception) { e.message ?: "تعذر إرسال رابط الاستعادة." }
                        finally { busy = false }
                    }
                })
            }
            Spacer(Modifier.height(18.dp))
            Button(
                enabled = !busy,
                onClick = {
                    val error = when {
                        identifier.isBlank() || password.isBlank() -> "أدخل بيانات تسجيل الدخول."
                        isSignUp && name.isBlank() -> "أدخل اسمك الكامل."
                        isSignUp && username.length !in 3..24 -> "اسم المستخدم يجب أن يكون بين 3 و24 حرفاً."
                        isSignUp && !username.matches(Regex("[A-Za-z0-9_.]{3,24}")) -> "اسم المستخدم يقبل الحروف والأرقام و _ و . فقط."
                        isSignUp && !identifier.contains("@") -> "أدخل بريداً إلكترونياً صحيحاً للتسجيل."
                        isSignUp && password.length < 8 -> "كلمة المرور يجب أن تكون 8 أحرف على الأقل."
                        isSignUp && password != confirm -> "كلمتا المرور غير متطابقتين."
                        isSignUp && !accepted -> "وافق على الشروط وسياسة الخصوصية أولاً."
                        else -> null
                    }
                    if (error != null) message = error else scope.launch {
                        busy = true
                        message = try {
                            val result = authenticate(context, identifier, password, if (isSignUp) name else null, if (isSignUp) username else null)
                            if (result == "AUTH_SUCCESS" || result == "تم تسجيل الدخول بنجاح.") {
                                onAuthenticated()
                                null
                            } else result
                        } catch (e: Exception) { e.message ?: "حدث خطأ في الاتصال." }
                        finally { busy = false }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(58.dp).shadow(12.dp, RoundedCornerShape(15.dp)),
                shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, disabledContainerColor = Color.Transparent), contentPadding = PaddingValues(0.dp)
            ) {
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Violet, Purple))), contentAlignment = Alignment.Center) {
                    Text(if (busy) "Please wait..." else if (isSignUp) "Create Account" else "Sign In", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f), color = Color(0x557F7DAA))
                Text("  Or continue with  ", color = Muted, fontSize = 13.sp)
                HorizontalDivider(Modifier.weight(1f), color = Color(0x557F7DAA))
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SocialButton("G", Color(0xFF4285F4)) { message = "يتطلب تسجيل Google إعداد OAuth في Supabase وGoogle Cloud." }
                SocialButton("f", Color(0xFF2784F4)) { message = "يتطلب تسجيل Facebook إعداد OAuth في Supabase وMeta." }
            }
            Spacer(Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isSignUp) "Already have an account? " else "New to WASL? ", color = Muted, fontSize = 13.sp)
                Text(if (isSignUp) "Sign In" else "Create Account", color = Color(0xFFC0A2FF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { isSignUp = !isSignUp; message = null })
            }
            Spacer(Modifier.height(30.dp))
        }
        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
        LaunchedEffect(message) { message?.let { snackbar.showSnackbar(it); message = null } }
    }
}


@Composable
private fun HomeScreen(onSignOut: () -> Unit) {
    var selected by remember { mutableStateOf("Home") }
    val tabs = listOf("Home", "Search", "Create", "Activity", "Profile")
    Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF21194E), Color(0xFF151638), Color(0xFF172D60))))) {
        Column(Modifier.fillMaxSize().padding(22.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NetworkMark(Modifier.size(42.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("WASL", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                }
                Text("Sign out", color = Color(0xFFC0A2FF), modifier = Modifier.clickable { onSignOut() })
            }
            Spacer(Modifier.height(42.dp))
            Text("Welcome to WASL 👋", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("You’re connected. Start sharing your moments.", color = Muted, fontSize = 15.sp)
            Spacer(Modifier.height(28.dp))
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0x337C7B9E)), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(20.dp)) {
                    Text("Your feed is ready", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text("Posts from people you follow will appear here.", color = Muted, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0x337C7B9E)).padding(vertical = 15.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                tabs.forEach { tab ->
                    Text(tab, color = if (selected == tab) Color(0xFFC0A2FF) else Muted, fontSize = 11.sp,
                        fontWeight = if (selected == tab) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clickable { selected = tab })
                }
            }
        }
    }
}

@Composable
private fun AuthTab(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(modifier.height(48.dp).clip(CircleShape).background(if (selected) Brush.horizontalGradient(listOf(Violet, Purple)) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = if (selected) Color.White else Muted, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun AuthField(
    value: String, onValueChange: (String) -> Unit, hint: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    password: Boolean = false, visible: Boolean = false, onToggle: (() -> Unit)? = null
) {
    Row(Modifier.fillMaxWidth().height(59.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x3B77769F)).border(1.dp, Color(0x557E7DAA), RoundedCornerShape(12.dp)).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = Color(0xFFB9B8D8), modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(13.dp))
        BasicTextField(
            value = value, onValueChange = onValueChange, modifier = Modifier.weight(1f), singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
            visualTransformation = if (password && !visible) PasswordVisualTransformation() else VisualTransformation.None,
            decorationBox = { inner -> Box { if (value.isEmpty()) Text(hint, color = Color(0xFFB9B9D2), fontSize = 15.sp); inner() } }
        )
        if (password && onToggle != null) {
            IconButton(onClick = onToggle) {
                Icon(if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = "Toggle password visibility", tint = Muted)
            }
        }
    }
}

@Composable
private fun SocialButton(label: String, tint: Color, onClick: () -> Unit) {
    Box(Modifier.size(width = 104.dp, height = 58.dp).clip(RoundedCornerShape(13.dp)).background(Color(0x337C7B9E)).border(1.dp, Color(0x667C7BA5), RoundedCornerShape(13.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(label, color = tint, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun NetworkMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val p = listOf(Offset(size.width*.18f,size.height*.62f),Offset(size.width*.35f,size.height*.22f),Offset(size.width*.66f,size.height*.16f),Offset(size.width*.54f,size.height*.52f),Offset(size.width*.82f,size.height*.75f),Offset(size.width*.36f,size.height*.86f),Offset(size.width*.73f,size.height*.42f))
        val edges = listOf(0 to 1,1 to 2,1 to 3,3 to 2,3 to 5,5 to 0,3 to 6,6 to 4,4 to 5)
        edges.forEach { (a,b) -> drawLine(Brush.linearGradient(listOf(Color(0xFF50C8F4),Color(0xFFB34BEE))),p[a],p[b],strokeWidth=3.5f,cap=androidx.compose.ui.graphics.StrokeCap.Round) }
        p.forEachIndexed { i, point -> drawCircle(Brush.linearGradient(listOf(Color(0xFF4FC7F3),Color(0xFFB34BEE))),if(i==3) 10.dp.toPx() else 6.dp.toPx(),point) }
    }
}
