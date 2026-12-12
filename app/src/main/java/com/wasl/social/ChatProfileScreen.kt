package com.wasl.social

import androidx.compose.runtime.Composable

@Composable
fun ChatProfileScreen(user: WaslUser, onBack: () -> Unit) {
    PublicUserProfileScreen(userId = user.id, onBack = onBack)
}
