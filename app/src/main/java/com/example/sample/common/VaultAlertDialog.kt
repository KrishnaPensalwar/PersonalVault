package com.example.sample.common

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.sp

private val DialogDescription = Color(0xFF5C6578)

/**
 * Shared vault alert dialog. Keeps a consistent description text style
 * (color #5C6578, 13.sp, 18.sp line height) across the app.
 *
 * Pass [body] for custom content (e.g. a list of options) instead of [text].
 * Pass a null [confirmText] to omit the confirm button.
 */
@Composable
fun VaultAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmText: String?,
    onConfirm: () -> Unit,
    text: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = Color.Unspecified,
    confirmColor: Color = Color.Unspecified,
    dismissText: String? = "Cancel",
    onDismiss: () -> Unit = onDismissRequest,
    body: (@Composable ColumnScope.() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        icon = icon?.let { { Icon(it, contentDescription = null, tint = iconTint) } },
        title = { Text(title) },
        text = when {
            body != null -> ({ Column(content = body) })
            text != null -> ({ VaultDialogText(text) })
            else -> null
        },
        confirmButton = {
            if (confirmText != null) {
                TextButton(onClick = onConfirm) {
                    Text(confirmText, color = confirmColor)
                }
            }
        },
        dismissButton = dismissText?.let {
            { TextButton(onClick = onDismiss) { Text(it) } }
        },
    )
}

@Composable
fun VaultDialogText(text: String) {
    Text(
        text,
        color = DialogDescription,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
}
