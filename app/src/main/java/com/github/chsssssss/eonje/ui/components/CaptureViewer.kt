package com.github.chsssssss.eonje.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.SubcomposeAsyncImage
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.Typography

/** 링크가 없는 캡처 게시물의 "원본" — 저장해둔 이미지를 앱 안에서 화면 너비에 맞춰 보여준다. 긴 캡처는 스크롤한다. */
@Composable
fun CaptureViewer(imageUrl: String?, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(modifier = Modifier.fillMaxSize().background(EonjeColors.background)) {
            Box(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                SubcomposeAsyncImage(
                    model = imageUrl,
                    contentDescription = "저장한 캡처 이미지",
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                    error = {
                        Text(
                            "이미지를 불러올 수 없어요",
                            style = Typography.bodyMedium,
                            color = EonjeColors.textMuted,
                            modifier = Modifier.padding(start = 20.dp, top = 80.dp),
                        )
                    },
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
                    .clip(CircleShape)
                    .background(EonjeColors.background),
            ) {
                Icon(Icons.Filled.Close, contentDescription = "닫기", tint = EonjeColors.textPrimary)
            }
        }
    }
}
