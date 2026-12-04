package com.wasl.social

import androidx.compose.runtime.Composable

@Composable
internal fun CreateGroupScreen(onBack: () -> Unit, onCreated: (WaslCreatedEntity) -> Unit) {
    CreateEntityForm(kind = WaslEntityKind.GROUP, onBack = onBack, onCreated = onCreated)
}
