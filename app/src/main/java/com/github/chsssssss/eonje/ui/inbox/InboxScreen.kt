package com.github.chsssssss.eonje.ui.inbox

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.github.chsssssss.eonje.ui.components.CaptureConsentDialog
import com.github.chsssssss.eonje.ui.components.ConfirmDeleteDialog
import com.github.chsssssss.eonje.ui.components.PlaceholderImage
import com.github.chsssssss.eonje.ui.components.SecondaryButton
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.EonjeTheme
import com.github.chsssssss.eonje.ui.theme.Typography
import kotlinx.coroutines.launch

@Composable
fun InboxScreen(
    onItemClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    InboxContent(
        uiState = uiState,
        onItemClick = onItemClick,
        onRetry = viewModel::onRetry,
        onCleanupStaleClick = viewModel::onCleanupStaleClick,
        onDeleteRequested = viewModel::onDeleteRequested,
        modifier = modifier,
    )

    if (uiState.showCleanupDialog) {
        ConfirmDeleteDialog(
            title = "오래된 게시물 ${uiState.staleItemIds.size}개를 삭제할까요?",
            text = "30일 넘게 정리하지 않은 게시물이에요. 저장된 링크와 캡처, 찾은 후보가 모두 사라져요.",
            onConfirm = viewModel::onConfirmCleanup,
            onDismiss = viewModel::onDismissCleanupDialog,
        )
    }

    if (uiState.consentPostId != null) {
        CaptureConsentDialog(onAgree = viewModel::onConsentAgreed, onDecline = viewModel::onConsentDeclined)
    }

    if (uiState.pendingDeleteId != null) {
        ConfirmDeleteDialog(
            title = "게시물을 삭제할까요?",
            text = "저장된 내용과 찾은 후보가 사라져요.",
            onConfirm = viewModel::onConfirmDelete,
            onDismiss = viewModel::onCancelDelete,
        )
    }
}

@Composable
private fun InboxContent(
    uiState: InboxUiState,
    onItemClick: (String) -> Unit,
    onRetry: (String) -> Unit,
    onCleanupStaleClick: () -> Unit,
    onDeleteRequested: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val itemsByState = uiState.items.groupBy { it.state }

    LazyColumn(
        modifier = modifier.fillMaxSize().background(EonjeColors.background),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item {
            Column(modifier = Modifier.padding(20.dp, 24.dp, 20.dp, 8.dp)) {
                Text("정리함", style = Typography.headlineMedium, color = EonjeColors.textPrimary)
                if (uiState.items.isNotEmpty()) {
                    Text(
                        "가게를 골라주면 지도에 저장돼요",
                        style = Typography.bodyMedium,
                        color = EonjeColors.textMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        if (uiState.items.isEmpty() && !uiState.isLoading) {
            item { EmptyInbox(modifier = Modifier.fillParentMaxHeight(0.7f)) }
        }

        InboxItemState.entries.forEach { state ->
            val items = itemsByState[state].orEmpty()
            if (items.isEmpty()) return@forEach
            item(key = "section_$state") { SectionHeader(state = state, count = items.size) }
            items(items, key = { it.id }) { item ->
                SwipeableInboxRow(
                    item = item,
                    onClick = { onItemClick(item.id) },
                    onRetry = { onRetry(item.id) },
                    onDelete = { onDeleteRequested(item.id) },
                )
            }
        }

        if (uiState.staleItemIds.isNotEmpty()) {
            item {
                StaleCleanupRow(count = uiState.staleItemIds.size, onClick = onCleanupStaleClick)
            }
        }
    }
}

@Composable
private fun SectionHeader(state: InboxItemState, count: Int) {
    val title = when (state) {
        InboxItemState.NEEDS_CHOICE -> "골라주세요"
        InboxItemState.NOT_FOUND -> "가게를 못 찾았어요"
        InboxItemState.NOT_STARTED -> "아직 찾지 않은 캡처"
        InboxItemState.SEARCHING -> "찾는 중"
    }
    Row(
        modifier = Modifier.padding(20.dp, 20.dp, 20.dp, 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, style = Typography.labelLarge, color = EonjeColors.textPrimary)
        Text("$count", style = Typography.labelLarge, color = EonjeColors.textMuted)
    }
}

@Composable
private fun StaleCleanupRow(count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp, 24.dp, 20.dp, 0.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(EonjeColors.surfaceVariant)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "30일 넘은 게시물 ${count}개 한 번에 지우기",
            style = Typography.bodyMedium,
            color = EonjeColors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = EonjeColors.iconMuted, modifier = Modifier.size(20.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableInboxRow(item: InboxItem, onClick: () -> Unit, onRetry: () -> Unit, onDelete: () -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        onDismiss = {
            onDelete()
            // 실제로 밀어서 없애지 않고 항상 제자리로 되돌린다 — 삭제는 확인 다이얼로그를 거친 뒤에만 일어난다.
            scope.launch { dismissState.snapTo(SwipeToDismissBoxValue.Settled) }
        },
        backgroundContent = {
            Box(
                modifier = Modifier.fillMaxSize().background(EonjeColors.danger).padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = null, tint = EonjeColors.background)
            }
        },
    ) {
        InboxRow(
            item = item,
            onClick = onClick,
            onRetry = onRetry,
            // 스와이프를 할 수 없는 스크린 리더 사용자도 삭제할 수 있게 동작 메뉴로도 제공한다.
            modifier = Modifier.semantics {
                customActions = listOf(CustomAccessibilityAction("삭제") { onDelete(); true })
            },
        )
    }
}

@Composable
private fun InboxRow(item: InboxItem, onClick: () -> Unit, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EonjeColors.background)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        PlaceholderImage(modifier = Modifier.size(64.dp), imageUrl = item.thumbnailUrl, cornerRadius = 12.dp)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                item.title ?: if (item.isCapture) "캡처한 이미지" else "인스타그램 게시물",
                style = Typography.titleMedium,
                color = EonjeColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                item.description(),
                style = Typography.bodySmall,
                color = EonjeColors.textMuted,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (item.state == InboxItemState.NOT_FOUND || item.state == InboxItemState.NOT_STARTED) {
                Row(modifier = Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryButton(text = if (item.state == InboxItemState.NOT_FOUND) "다시 찾기" else "가게 찾기", onClick = onRetry, height = 40.dp)
                    SecondaryButton(text = "직접 검색", onClick = onClick, height = 40.dp)
                }
            }
        }
        if (item.state == InboxItemState.NEEDS_CHOICE) {
            Icon(
                Icons.Filled.ChevronRight,
                contentDescription = null,
                tint = EonjeColors.iconMuted,
                modifier = Modifier.align(Alignment.CenterVertically).size(20.dp),
            )
        }
    }
}

private fun InboxItem.description(): String = when (state) {
    // 가게가 하나만 나왔는데 여기 있으면 같은 이름의 후보 중에서 골라야 하는 경우다.
    InboxItemState.NEEDS_CHOICE -> if (extractedCount > 1) "가게 ${extractedCount}곳 · $relativeTime" else "후보 확인 · $relativeTime"
    InboxItemState.NOT_FOUND -> if (isNetworkError) "연결이 원활하지 않았어요 · $relativeTime" else relativeTime
    InboxItemState.NOT_STARTED -> relativeTime
    InboxItemState.SEARCHING -> "찾으면 알림으로 알려드릴게요"
}

@Composable
private fun EmptyInbox(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("정리할 게시물이 없어요", style = Typography.titleMedium, color = EonjeColors.textPrimary)
        Text(
            "가게를 바로 찾지 못한 게시물이 여기에 모여요",
            style = Typography.bodyMedium,
            color = EonjeColors.textMuted,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun InboxScreenPreview() {
    EonjeTheme {
        InboxContent(
            uiState = InboxUiState(
                items = listOf(
                    InboxItem("1", "성수 주말 코스 5곳", "어제", InboxItemState.NEEDS_CHOICE, extractedCount = 5),
                    InboxItem("2", null, "3일 전", InboxItemState.NOT_FOUND, isNetworkError = true),
                    InboxItem("3", null, "방금 전", InboxItemState.SEARCHING, isCapture = true),
                ),
                isLoading = false,
            ),
            onItemClick = {},
            onRetry = {},
            onCleanupStaleClick = {},
            onDeleteRequested = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun InboxScreenEmptyPreview() {
    EonjeTheme {
        InboxContent(
            uiState = InboxUiState(isLoading = false),
            onItemClick = {},
            onRetry = {},
            onCleanupStaleClick = {},
            onDeleteRequested = {},
        )
    }
}
