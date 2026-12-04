package com.wasl.social

import androidx.compose.runtime.Composable

@Composable
internal fun CreateChannelScreen(onBack: () -> Unit, onCreated: (WaslCreatedEntity) -> Unit) {
    CreateEntityForm(kind = WaslEntityKind.CHANNEL, onBack = onBack, onCreated = onCreated)
}
