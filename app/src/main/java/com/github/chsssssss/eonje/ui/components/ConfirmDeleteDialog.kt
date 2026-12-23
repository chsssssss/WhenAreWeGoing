package com.github.chsssssss.eonje.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.Typography

/** 되돌릴 수 없는 삭제를 확인받는 다이얼로그 — 삭제 버튼만 위험 색으로 구분한다. */
@Composable
fun ConfirmDeleteDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = Typography.titleLarge) },
        text = { Text(text, style = Typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text("삭제", color = EonjeColors.danger) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소") }
        },
        containerColor = EonjeColors.surface,
        titleContentColor = EonjeColors.textPrimary,
        textContentColor = EonjeColors.textSecondary,
    )
}
