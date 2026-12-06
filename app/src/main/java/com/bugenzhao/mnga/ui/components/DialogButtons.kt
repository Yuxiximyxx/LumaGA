package com.bugenzhao.mnga.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * The standard two-button confirmation row (layout spec §11.2): two
 * equal-width 48dp capsule buttons with a 12dp gap — a muted filled
 * capsule for cancel, a primary capsule for confirm, or an
 * error-tinted capsule when [dangerConfirm] marks the confirm as
 * destructive. Replaces the old end-aligned plain TextButton pairs in
 * confirmation dialogs. Dialogs with input fields, option lists or a
 * variable button set keep their own rows by design.
 */
@Composable
fun DialogConfirmRow(
    cancelText: String,
    confirmText: String,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
    dangerConfirm: Boolean = false,
    confirmEnabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(
            text = cancelText,
            onClick = onCancel,
            modifier = Modifier.weight(1f),
            cornerRadius = 24.dp,
            minHeight = 48.dp,
            colors = ButtonDefaults.textButtonColors(),
        )
        TextButton(
            text = confirmText,
            onClick = onConfirm,
            modifier = Modifier.weight(1f),
            enabled = confirmEnabled,
            cornerRadius = 24.dp,
            minHeight = 48.dp,
            colors = if (dangerConfirm) {
                ButtonDefaults.textButtonColors(
                    color = MiuixTheme.colorScheme.errorContainer,
                    textColor = MiuixTheme.colorScheme.error,
                )
            } else {
                ButtonDefaults.textButtonColorsPrimary()
            },
        )
    }
}
