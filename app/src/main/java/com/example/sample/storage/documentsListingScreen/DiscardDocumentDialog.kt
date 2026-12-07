package com.example.sample.storage.documentsListingScreen

import androidx.compose.runtime.Composable
import com.example.sample.common.VaultAlertDialog

@Composable
fun DiscardDocumentDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    VaultAlertDialog(
        onDismissRequest = onDismiss,
        title = "Discard Document?",
        text = "Are you sure you want to discard this document? It won't be saved.",
        confirmText = "Discard",
        onConfirm = onConfirm,
    )
}
