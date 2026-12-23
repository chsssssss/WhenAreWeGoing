package com.github.chsssssss.eonje.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.Typography

/**
 * 캡처 이미지를 Google로 보내기 전에 받는 동의. 바깥을 누르거나 뒤로 가면 동의하지 않은 것으로 본다.
 * 문구를 바꾸면 개인정보처리방침과 어긋나지 않는지 함께 확인한다.
 */
@Composable
fun CaptureConsentDialog(onAgree: () -> Unit, onDecline: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text("캡처 이미지를 Google로 보낼까요?", style = Typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "캡처에서 가게 이름을 찾으려면 이미지를 Google의 AI 서비스 Gemini(미국 등)로 보내야 해요.",
                    style = Typography.bodyMedium,
                )
                Text(
                    "Google은 이미지를 제품 개선에 쓸 수 있고, 사람이 볼 수도 있어요. 보관 기간은 Google 정책을 따라요.",
                    style = Typography.bodyMedium,
                )
                Text(
                    "이름, 연락처, 대화, 얼굴이 보이는 캡처는 보내지 마세요.",
                    style = Typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "동의하면 앞으로 공유하는 캡처도 보내요. 설정에서 언제든 끌 수 있어요. 동의하지 않아도 캡처는 저장되고, 가게를 직접 검색할 수 있어요.",
                    style = Typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onAgree) { Text("동의하고 찾기", color = EonjeColors.textPrimary) }
        },
        dismissButton = {
            TextButton(onClick = onDecline) { Text("동의 안 함", color = EonjeColors.textSecondary) }
        },
        containerColor = EonjeColors.surface,
        titleContentColor = EonjeColors.textPrimary,
        textContentColor = EonjeColors.textSecondary,
    )
}
