package com.github.chsssssss.eonje.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Photo
import androidx.compose.material.icons.outlined.Screenshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.github.chsssssss.eonje.ui.components.PaperPlaneIcon
import com.github.chsssssss.eonje.ui.components.PrimaryButton
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.EonjeTheme
import com.github.chsssssss.eonje.ui.theme.Typography

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val onFinishState by rememberUpdatedState(onFinish)
    LaunchedEffect(Unit) {
        viewModel.finished.collect { onFinishState() }
    }

    OnboardingContent(onComplete = viewModel::onComplete, modifier = modifier)
}

/** 넘겨 볼 것 없이 한 화면에서 공유 방법을 끝까지 보여준다. */
@Composable
private fun OnboardingContent(onComplete: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EonjeColors.background)
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(top = 56.dp, bottom = 24.dp),
        ) {
            Text(
                "가고 싶은 맛집,\n공유 한 번이면 저장돼요",
                style = Typography.headlineMedium,
                color = EonjeColors.textPrimary,
            )
            Column(
                modifier = Modifier.padding(top = 44.dp),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                GuideStep(
                    icon = Icons.Outlined.Photo,
                    title = "인스타그램에서 맛집 게시물을 열어요",
                    body = "사진과 릴스 모두 괜찮아요",
                )
                GuideStep(
                    icon = PaperPlaneIcon,
                    title = "공유 버튼에서 '언제가지'를 골라요",
                    body = "안 보이면 '더 보기'를 눌러주세요",
                )
                GuideStep(
                    icon = Icons.Outlined.Map,
                    title = "가게를 찾아 지도에 저장해요",
                    body = "못 찾은 게시물은 정리함에 모아둘게요",
                )
                GuideStep(
                    icon = Icons.Outlined.Screenshot,
                    title = "비공개 게시물은 캡처해서 공유해요",
                    body = "가게 이름이 보이게 찍어주세요. 이미지는 Google AI가 읽어요",
                )
            }
        }
        PrimaryButton(text = "시작하기", onClick = onComplete, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun GuideStep(icon: ImageVector, title: String, body: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape).background(EonjeColors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = EonjeColors.textPrimary, modifier = Modifier.size(22.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Typography.titleMedium, color = EonjeColors.textPrimary)
            Text(body, style = Typography.bodyMedium, color = EonjeColors.textMuted)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingScreenPreview() {
    EonjeTheme {
        OnboardingContent(onComplete = {})
    }
}
