package com.github.chsssssss.eonje.ui.resolve

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import com.github.chsssssss.eonje.domain.model.FolderVisuals
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.ui.components.CaptureViewer
import com.github.chsssssss.eonje.ui.components.FolderDot
import com.github.chsssssss.eonje.ui.components.FolderPickerContent
import com.github.chsssssss.eonje.ui.components.PlaceCandidateRow
import com.github.chsssssss.eonje.ui.components.PlaceholderImage
import com.github.chsssssss.eonje.ui.components.PrimaryButton
import com.github.chsssssss.eonje.ui.components.SearchField
import com.github.chsssssss.eonje.ui.components.SecondaryButton
import com.github.chsssssss.eonje.ui.components.UNCLASSIFIED_LABEL
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.EonjeTheme
import com.github.chsssssss.eonje.ui.theme.Typography

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResolveScreen(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ResolveViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is ResolveEvent.Toast -> Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
                ResolveEvent.NavigateBack -> onNavigateBack()
                is ResolveEvent.OpenUrl -> {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, event.url.toUri()))
                    }.onFailure {
                        Toast.makeText(context, "열 수 있는 앱이 없어요", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    ResolveContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onQueryChange = viewModel::onQueryChange,
        onSelectCandidate = viewModel::onSelectCandidate,
        onRetry = viewModel::onRetry,
        onOpenOriginal = viewModel::onOpenOriginal,
        onConfirm = viewModel::onConfirm,
        onToggleGroupChecked = viewModel::onToggleGroupChecked,
        onToggleGroupExpanded = viewModel::onToggleGroupExpanded,
        onSelectMultiCandidate = viewModel::onSelectMultiCandidate,
        onOpenSearch = viewModel::onOpenSearch,
        onOpenFolderPicker = viewModel::onOpenFolderPicker,
        modifier = modifier,
    )

    if (uiState.showCapture) {
        CaptureViewer(imageUrl = uiState.thumbnailUrl, onDismiss = viewModel::onDismissCapture)
    }

    if (uiState.showFolderPicker) {
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissFolderPicker,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EonjeColors.surface,
        ) {
            FolderPickerContent(
                folders = uiState.folders,
                selectedFolderId = uiState.selectedFolderId,
                onSelectFolder = viewModel::onSelectFolder,
                onCreateFolder = viewModel::onCreateFolder,
                onDeleteFolder = viewModel::onDeleteFolder,
            )
        }
    }

    if (uiState.searchTarget != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissSearch,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EonjeColors.surface,
        ) {
            Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f)) {
                SearchField(
                    query = uiState.query,
                    onQueryChange = viewModel::onQueryChange,
                    placeholder = "가게 이름으로 검색",
                    modifier = Modifier.padding(20.dp, 0.dp, 20.dp, 8.dp),
                )
                SearchResultList(
                    uiState = uiState,
                    onSelect = viewModel::onPickSearchResult,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ResolveContent(
    uiState: ResolveUiState,
    onNavigateBack: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectCandidate: (PlaceCandidate) -> Unit,
    onRetry: () -> Unit,
    onOpenOriginal: () -> Unit,
    onConfirm: () -> Unit,
    onToggleGroupChecked: (Int) -> Unit,
    onToggleGroupExpanded: (Int) -> Unit,
    onSelectMultiCandidate: (Int, PlaceCandidate) -> Unit,
    onOpenSearch: (SearchTarget) -> Unit,
    onOpenFolderPicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize().background(EonjeColors.background).imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로가기", tint = EonjeColors.textPrimary)
            }
            if (!uiState.isLoadingPost) {
                Text(
                    if (uiState.isMultiMode) "저장할 가게 고르기" else "가게 찾기",
                    style = Typography.titleLarge,
                    color = EonjeColors.textPrimary,
                )
            }
        }

        // 게시물을 읽기 전엔 어느 모드인지 몰라서, 검색 화면이 잠깐 비쳤다 바뀌지 않도록 비워둔다.
        if (uiState.isLoadingPost) return@Column

        PostStrip(uiState = uiState, onOpenOriginal = onOpenOriginal)

        if (uiState.isMultiMode) {
            MultiGroupList(
                groups = uiState.multiGroups,
                onToggleChecked = onToggleGroupChecked,
                onToggleExpanded = onToggleGroupExpanded,
                onSelectCandidate = onSelectMultiCandidate,
                onOpenSearch = onOpenSearch,
                modifier = Modifier.weight(1f),
            )
        } else {
            if (uiState.canRetry && uiState.query.isEmpty()) {
                RetryNotice(isCapture = uiState.isCapture, onRetry = onRetry)
            }
            SearchField(
                query = uiState.query,
                onQueryChange = onQueryChange,
                placeholder = "가게 이름으로 검색",
                modifier = Modifier.padding(20.dp, 8.dp),
            )
            SearchResultList(
                uiState = uiState,
                onSelect = onSelectCandidate,
                modifier = Modifier.weight(1f),
            )
        }

        SaveBar(uiState = uiState, onOpenFolderPicker = onOpenFolderPicker, onConfirm = onConfirm)
    }
}

/** 어떤 게시물을 정리하는 중인지 알려주는 줄. 누르면 원본을 인스타그램에서 열고, 캡처면 이미지를 크게 보여준다. */
@Composable
private fun PostStrip(uiState: ResolveUiState, onOpenOriginal: () -> Unit) {
    val openLabel = if (uiState.isCapture) "크게 보기" else "원본 보기"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = openLabel, onClick = onOpenOriginal)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaceholderImage(modifier = Modifier.size(56.dp), imageUrl = uiState.thumbnailUrl, cornerRadius = 12.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                uiState.postTitle ?: if (uiState.isCapture) "캡처한 이미지" else "인스타그램 게시물",
                style = Typography.bodyMedium,
                color = EonjeColors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(uiState.subtitle, style = Typography.labelSmall, color = EonjeColors.textMuted)
        }
        Text(openLabel, style = Typography.labelLarge, color = EonjeColors.textPrimary)
    }
}

@Composable
private fun RetryNotice(isCapture: Boolean, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (isCapture) {
                "가게 이름을 못 찾았어요.\n직접 검색해 저장해주세요."
            } else {
                "가게 이름을 못 찾았어요.\n직접 검색하거나, 가게 이름이 보이게 캡처해서 공유해주세요."
            },
            style = Typography.bodyMedium,
            color = EonjeColors.textSecondary,
            modifier = Modifier.weight(1f),
        )
        SecondaryButton(text = "다시 찾기", onClick = onRetry, height = 44.dp)
    }
}

@Composable
private fun SearchResultList(
    uiState: ResolveUiState,
    onSelect: (PlaceCandidate) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        when {
            uiState.query.isBlank() -> Unit
            uiState.isSearching -> CircularProgressIndicator(
                color = EonjeColors.accent,
                strokeWidth = 3.dp,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 40.dp).size(28.dp),
            )
            uiState.hasSearchError -> ResultMessage("검색하지 못했어요. 인터넷 연결을 확인해주세요")
            uiState.results.isEmpty() -> ResultMessage("검색 결과가 없어요")
            else -> LazyColumn(contentPadding = PaddingValues(start = 6.dp, end = 6.dp, bottom = 16.dp)) {
                items(uiState.results, key = { it.kakaoPlaceId }) { candidate ->
                    PlaceCandidateRow(
                        candidate = candidate,
                        selected = uiState.selected?.kakaoPlaceId == candidate.kakaoPlaceId,
                        onClick = { onSelect(candidate) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultMessage(text: String) {
    Text(
        text,
        style = Typography.bodyMedium,
        color = EonjeColors.textMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 40.dp),
    )
}

@Composable
private fun MultiGroupList(
    groups: List<MultiCandidateGroup>,
    onToggleChecked: (Int) -> Unit,
    onToggleExpanded: (Int) -> Unit,
    onSelectCandidate: (Int, PlaceCandidate) -> Unit,
    onOpenSearch: (SearchTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(vertical = 8.dp)) {
        items(groups, key = { it.extractionIndex }) { group ->
            GroupItem(
                group = group,
                onToggleChecked = { onToggleChecked(group.extractionIndex) },
                onToggleExpanded = { onToggleExpanded(group.extractionIndex) },
                onSelectCandidate = { candidate -> onSelectCandidate(group.extractionIndex, candidate) },
                onSearch = { onOpenSearch(SearchTarget.Group(group.extractionIndex)) },
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onOpenSearch(SearchTarget.NewGroup) }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = EonjeColors.textPrimary, modifier = Modifier.size(24.dp))
                Text("다른 가게 추가", style = Typography.titleMedium, color = EonjeColors.textPrimary)
            }
        }
    }
}

@Composable
private fun GroupItem(
    group: MultiCandidateGroup,
    onToggleChecked: () -> Unit,
    onToggleExpanded: () -> Unit,
    onSelectCandidate: (PlaceCandidate) -> Unit,
    onSearch: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .toggleable(value = group.checked, role = Role.Checkbox, onValueChange = { onToggleChecked() })
                    .padding(start = 20.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckMark(checked = group.checked)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        group.selected?.name ?: group.extractedName,
                        style = Typography.titleMedium,
                        color = EonjeColors.textPrimary,
                    )
                    Text(
                        when {
                            group.selected != null -> group.selected.address
                            group.isSearching -> "찾고 있어요"
                            group.hasSearchError -> "검색하지 못했어요. 인터넷 연결을 확인해주세요"
                            else -> "검색 결과가 없어요"
                        },
                        style = Typography.bodySmall,
                        color = EonjeColors.textMuted,
                    )
                }
            }
            IconButton(onClick = onToggleExpanded, modifier = Modifier.padding(end = 8.dp)) {
                Icon(
                    if (group.expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (group.expanded) "후보 접기" else "다른 후보 보기",
                    tint = EonjeColors.iconMuted,
                )
            }
        }

        if (group.expanded) {
            // 후보는 체크박스 안쪽으로 들여써서 어느 항목에 딸린 것인지 보이게 한다.
            Column(modifier = Modifier.padding(start = 44.dp, end = 12.dp, bottom = 8.dp)) {
                group.candidates.forEach { candidate ->
                    PlaceCandidateRow(
                        candidate = candidate,
                        selected = group.selected?.kakaoPlaceId == candidate.kakaoPlaceId,
                        onClick = { onSelectCandidate(candidate) },
                    )
                }
                Text(
                    "찾는 가게가 없어요, 직접 검색",
                    style = Typography.labelLarge,
                    color = EonjeColors.textPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Button, onClick = onSearch)
                        .padding(14.dp),
                )
            }
        }
    }
}

@Composable
private fun CheckMark(checked: Boolean) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(shape)
            .background(if (checked) EonjeColors.accent else Color.Transparent)
            .border(1.5.dp, if (checked) EonjeColors.accent else EonjeColors.iconMuted, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = EonjeColors.onAccent, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
private fun SaveBar(uiState: ResolveUiState, onOpenFolderPicker: () -> Unit, onConfirm: () -> Unit) {
    val places = uiState.placesToSave
    HorizontalDivider(color = EonjeColors.border)
    Column(modifier = Modifier.padding(20.dp, 0.dp, 20.dp, 16.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clickable(role = Role.Button, onClick = onOpenFolderPicker),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "저장할 폴더",
                style = Typography.bodyMedium,
                color = EonjeColors.textMuted,
                modifier = Modifier.weight(1f),
            )
            FolderDot(uiState.selectedFolder?.color ?: FolderVisuals.UNCLASSIFIED_COLOR)
            Text(
                uiState.selectedFolder?.name ?: UNCLASSIFIED_LABEL,
                style = Typography.bodyLarge,
                color = EonjeColors.textPrimary,
            )
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = EonjeColors.iconMuted, modifier = Modifier.size(20.dp))
        }
        PrimaryButton(
            text = when {
                uiState.isSaving -> "저장하고 있어요"
                places.isEmpty() -> "가게를 골라주세요"
                places.size == 1 -> "${places.first().candidate.name} 저장"
                else -> "${places.size}곳 저장"
            },
            enabled = places.isNotEmpty() && !uiState.isSaving,
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private val previewCandidate = PlaceCandidate("1", "소하염", "서울 성동구 연무장길 45", "한식", 37.544, 127.055)

@Composable
private fun ResolvePreview(uiState: ResolveUiState) {
    EonjeTheme {
        ResolveContent(
            uiState = uiState,
            onNavigateBack = {},
            onQueryChange = {},
            onSelectCandidate = {},
            onRetry = {},
            onOpenOriginal = {},
            onConfirm = {},
            onToggleGroupChecked = {},
            onToggleGroupExpanded = {},
            onSelectMultiCandidate = { _, _ -> },
            onOpenSearch = {},
            onOpenFolderPicker = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ResolveScreenPreview() {
    ResolvePreview(
        ResolveUiState(
            isLoadingPost = false,
            subtitle = "3일 전 저장",
            query = "소하염",
            results = listOf(previewCandidate),
            selected = previewCandidate,
        )
    )
}

@Preview(showBackground = true)
@Composable
private fun ResolveScreenMultiPreview() {
    val other = PlaceCandidate("2", "대림창고", "서울 성동구 성수이로 78", "카페", 37.545, 127.056)
    ResolvePreview(
        ResolveUiState(
            isLoadingPost = false,
            postTitle = "성수 주말 코스 5곳",
            subtitle = "3일 전 저장",
            isMultiMode = true,
            multiGroups = listOf(
                MultiCandidateGroup(0, "소하염", listOf(previewCandidate), previewCandidate, checked = true),
                MultiCandidateGroup(1, "대림창고", listOf(other), other, checked = true, expanded = true),
            ),
        )
    )
}
