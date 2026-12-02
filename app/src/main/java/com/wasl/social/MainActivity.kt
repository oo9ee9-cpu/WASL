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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

@Composable
private fun WaslApp() {
    MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Color(0xFF29294F), primary = Violet)) {
        AuthScreen()
    }
}

@Composable
private fun AuthScreen() {
    var isSignUp by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var accepted by remember { mutableStateOf(true) }
    var message by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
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
            Text(if (isSignUp) "Create an account or sign in to start sharing moments." else "Sign in to reconnect with your people.", color = Muted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
            Spacer(Modifier.height(27.dp))
            Row(Modifier.fillMaxWidth().clip(CircleShape).background(Color(0x332F315F)).border(1.dp, Color(0x556B6A9A), CircleShape).padding(4.dp)) {
                AuthTab("Sign In", !isSignUp, Modifier.weight(1f)) { isSignUp = false; message = null }
                AuthTab("Create Account", isSignUp, Modifier.weight(1f)) { isSignUp = true; message = null }
            }
            Spacer(Modifier.height(24.dp))
            if (isSignUp) {
                AuthField(name, { name = it }, "Full Name", Icons.Default.Person)
                Spacer(Modifier.height(13.dp))
            }
            AuthField(email, { email = it }, "Email Address", Icons.Default.Email)
            Spacer(Modifier.height(13.dp))
            AuthField(password, { password = it }, "Password", Icons.Default.Lock, true, showPassword) { showPassword = !showPassword }
            if (isSignUp) {
                Spacer(Modifier.height(13.dp))
                AuthField(confirm, { confirm = it }, "Confirm Password", Icons.Default.Lock, true)
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Checkbox(checked = accepted, onCheckedChange = { accepted = it }, colors = CheckboxDefaults.colors(checkedColor = Violet, uncheckedColor = Muted))
                    Text("I agree to the ", color = Muted, fontSize = 12.sp)
                    Text("Terms of Service", color = Color(0xFFB6A5FF), fontSize = 12.sp)
                    Text(" and ", color = Muted, fontSize = 12.sp)
                    Text("Privacy Policy", color = Color(0xFFB6A5FF), fontSize = 12.sp)
                }
            } else {
                Spacer(Modifier.height(12.dp))
                Text("Forgot password?", color = Color(0xFFB6A5FF), fontSize = 13.sp, modifier = Modifier.align(Alignment.End).clickable { message = "Password recovery will be connected to Supabase." })
            }
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    message = when {
                        email.isBlank() || password.isBlank() -> "Enter your email and password."
                        !email.contains("@") -> "Enter a valid email address."
                        isSignUp && name.isBlank() -> "Enter your full name."
                        isSignUp && password != confirm -> "Passwords do not match."
                        isSignUp && password.length < 8 -> "Use at least 8 characters for your password."
                        isSignUp && !accepted -> "Please accept the terms to continue."
                        else -> "UI milestone only: Supabase authentication is not connected yet."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(58.dp).shadow(12.dp, RoundedCornerShape(15.dp)),
                shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent), contentPadding = PaddingValues(0.dp)
            ) {
                Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Violet, Purple))), contentAlignment = Alignment.Center) {
                    Text(if (isSignUp) "Create Account" else "Sign In", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(25.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                HorizontalDivider(Modifier.weight(1f), color = Color(0x557F7DAA))
                Text("  Or continue with  ", color = Muted, fontSize = 13.sp)
                HorizontalDivider(Modifier.weight(1f), color = Color(0x557F7DAA))
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                SocialButton("G", Color(0xFF4285F4)) { message = "Google OAuth will be enabled after provider configuration." }
                SocialButton("f", Color(0xFF2784F4)) { message = "Facebook OAuth will be enabled after Meta and Supabase configuration." }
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
