package com.github.chsssssss.eonje.ui.settings

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import com.github.chsssssss.eonje.BuildConfig
import com.github.chsssssss.eonje.domain.model.ThemeMode
import com.github.chsssssss.eonje.ui.components.CaptureConsentDialog
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.EonjeTheme
import com.github.chsssssss.eonje.ui.theme.Typography

private const val PRIVACY_POLICY_URL =
    "https://app.notion.com/p/3e025d524d6b801186e1fe9c88fa93b4"
private const val CONTACT_EMAIL = "chaheesun42@gmail.com"

@Composable
fun SettingsScreen(
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsContent(
        themeMode = uiState.themeMode,
        onThemeModeSelected = viewModel::onThemeModeSelected,
        isCaptureConsentAgreed = uiState.isCaptureConsentAgreed,
        onCaptureConsentToggled = viewModel::onCaptureConsentToggled,
        onOpenGuide = onOpenGuide,
        modifier = modifier,
    )

    if (uiState.showCaptureConsentDialog) {
        CaptureConsentDialog(
            onAgree = viewModel::onCaptureConsentAgreed,
            onDecline = viewModel::onCaptureConsentDeclined,
        )
    }
}

@Composable
private fun SettingsContent(
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
    isCaptureConsentAgreed: Boolean,
    onCaptureConsentToggled: (Boolean) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EonjeColors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
        Text("설정", style = Typography.headlineMedium, color = EonjeColors.textPrimary)

        Text(
            "화면 테마",
            style = Typography.bodyLarge,
            color = EonjeColors.textPrimary,
            modifier = Modifier.padding(top = 28.dp, bottom = 12.dp),
        )
        ThemeModeSelector(themeMode = themeMode, onThemeModeSelected = onThemeModeSelected)

        Column(modifier = Modifier.padding(top = 20.dp)) {
            SettingsRow(
                label = "캡처를 Google AI로 읽기",
                modifier = Modifier.toggleable(
                    value = isCaptureConsentAgreed,
                    role = Role.Switch,
                    onValueChange = onCaptureConsentToggled,
                ),
            ) {
                Switch(
                    checked = isCaptureConsentAgreed,
                    onCheckedChange = null,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = EonjeColors.onAccent,
                        checkedTrackColor = EonjeColors.accent,
                        uncheckedThumbColor = EonjeColors.iconMuted,
                        uncheckedTrackColor = EonjeColors.surfaceVariant,
                        uncheckedBorderColor = EonjeColors.border,
                    ),
                )
            }
            SettingsLinkRow(label = "사용법", onClick = onOpenGuide)
            SettingsLinkRow(
                label = "개인정보처리방침",
                onClick = { context.openExternal(Intent(Intent.ACTION_VIEW, PRIVACY_POLICY_URL.toUri())) },
            )
            SettingsLinkRow(
                label = "문의하기",
                onClick = {
                    context.openExternal(
                        Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
                            putExtra(Intent.EXTRA_EMAIL, arrayOf(CONTACT_EMAIL))
                            putExtra(Intent.EXTRA_SUBJECT, "[언제가지] 문의")
                        }
                    )
                },
            )
            SettingsRow(label = "버전") {
                Text(BuildConfig.VERSION_NAME, style = Typography.bodyMedium, color = EonjeColors.textMuted)
            }
        }
    }
}

private fun Context.openExternal(intent: Intent) {
    runCatching { startActivity(intent) }
        .onFailure { Toast.makeText(this, "열 수 있는 앱이 없어요", Toast.LENGTH_SHORT).show() }
}

@Composable
private fun ThemeModeSelector(
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
) {
    val options = listOf(
        ThemeMode.SYSTEM to "시스템 설정",
        ThemeMode.LIGHT to "라이트",
        ThemeMode.DARK to "다크",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EonjeColors.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEach { (mode, label) ->
            val selected = mode == themeMode
            ThemeOptionChip(
                selected = selected,
                label = label,
                onClick = { onThemeModeSelected(mode) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ThemeOptionChip(
    selected: Boolean,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) EonjeColors.accent else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = Typography.labelMedium,
            color = if (selected) EonjeColors.onAccent else EonjeColors.textSecondary,
        )
    }
}

@Composable
private fun SettingsLinkRow(label: String, onClick: () -> Unit) {
    SettingsRow(label = label, modifier = Modifier.clickable(role = Role.Button, onClick = onClick)) {
        Icon(
            Icons.Filled.ChevronRight,
            contentDescription = null,
            tint = EonjeColors.iconMuted,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SettingsRow(label: String, modifier: Modifier = Modifier, trailing: @Composable () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().height(56.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Typography.bodyLarge, color = EonjeColors.textPrimary)
        trailing()
    }
    HorizontalDivider(color = EonjeColors.border)
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    EonjeTheme {
        SettingsContent(
            themeMode = ThemeMode.SYSTEM,
            onThemeModeSelected = {},
            isCaptureConsentAgreed = true,
            onCaptureConsentToggled = {},
            onOpenGuide = {},
        )
    }
}
