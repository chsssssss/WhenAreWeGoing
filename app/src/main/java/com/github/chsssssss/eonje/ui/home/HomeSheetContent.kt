package com.github.chsssssss.eonje.ui.home

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.github.chsssssss.eonje.data.local.FolderEntity
import com.github.chsssssss.eonje.domain.model.FolderVisuals
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.ui.components.CaptureViewer
import com.github.chsssssss.eonje.ui.components.ConfirmDeleteDialog
import com.github.chsssssss.eonje.ui.components.DeleteFolderDialog
import com.github.chsssssss.eonje.ui.components.FolderDot
import com.github.chsssssss.eonje.ui.components.PaperPlaneIcon
import com.github.chsssssss.eonje.ui.components.PlaceCandidateRow
import com.github.chsssssss.eonje.ui.components.PlaceholderImage
import com.github.chsssssss.eonje.ui.components.PrimaryButton
import com.github.chsssssss.eonje.ui.components.SearchField
import com.github.chsssssss.eonje.ui.components.SecondaryButton
import com.github.chsssssss.eonje.ui.components.UNCLASSIFIED_LABEL
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.Typography

@Composable
private fun SheetHandle() {
    Box(modifier = Modifier.fillMaxWidth().height(24.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(EonjeColors.border)
        )
    }
}

/**
 * 리스트/상세 콘텐츠를 스크롤하다가 더 내릴 게 없으면(맨 위까지 다 스크롤됐는데 계속 아래로
 * 당기면) 그 남는 드래그양을 시트한테 넘겨서 시트가 대신 내려가게 한다 — 반대로 시트가 아직
 * Full까지 안 올라온 상태에서 위로 당기면 리스트를 스크롤하기 전에 시트부터 마저 올린다.
 */
@Composable
private fun rememberSheetNestedScrollConnection(
    sheetState: AnchoredDraggableState<SheetStop>,
): NestedScrollConnection = remember(sheetState) {
    object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val delta = available.y
            return if (delta < 0 && sheetState.requireOffset() > sheetState.anchors.minPosition()) {
                Offset(0f, sheetState.dispatchRawDelta(delta))
            } else {
                Offset.Zero
            }
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            return if (available.y > 0) {
                Offset(0f, sheetState.dispatchRawDelta(available.y))
            } else {
                Offset.Zero
            }
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            return if (available.y < 0 && sheetState.requireOffset() > sheetState.anchors.minPosition()) {
                sheetState.settle(SHEET_SNAP_ANIMATION_SPEC)
                available
            } else {
                Velocity.Zero
            }
        }

        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
            return if (available.y > 0) {
                sheetState.settle(SHEET_SNAP_ANIMATION_SPEC)
                available
            } else {
                Velocity.Zero
            }
        }
    }
}

/**
 * 시트 목록 모드: 검색창 + 폴더 칩 + 장소 목록. 검색창 하나로 저장한 가게와 아직 저장 안 한 가게를 함께 찾는다.
 * 핸들뿐 아니라 헤더 전체가 드래그 대상이다 — 폴더 칩 줄은 가로 스크롤만 되는 영역이라
 * nestedScroll로는 세로 드래그가 시트에 전달되지 않아서, 헤더 전체를 직접 anchoredDraggable에 건다.
 */
@Composable
internal fun PlaceListSheetContent(
    sheetState: AnchoredDraggableState<SheetStop>,
    uiState: HomeUiState,
    newPlaceSearch: NewPlaceSearchState,
    onSearchQueryChange: (String) -> Unit,
    onSearchFocused: () -> Unit,
    onSelectFolderFilter: (FolderFilter) -> Unit,
    onPlaceClick: (String) -> Unit,
    onSaveNewPlace: (PlaceCandidate) -> Unit,
    onAddFolder: () -> Unit,
    onDeleteFolder: (String) -> Unit,
    onOpenGuide: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxWidth().anchoredDraggable(sheetState, Orientation.Vertical)) {
            SheetHandle()
            SearchField(
                query = uiState.searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "저장한 가게, 새 가게 검색",
                onFocused = onSearchFocused,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            // 검색은 폴더와 상관없이 전체에서 하므로, 검색하는 동안엔 폴더 칩을 감춘다.
            if (uiState.searchQuery.isBlank()) {
                FolderChipsRow(
                    folders = uiState.folders,
                    selected = uiState.folderFilter,
                    onSelect = onSelectFolderFilter,
                    onAddFolder = onAddFolder,
                    onDeleteFolder = onDeleteFolder,
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .nestedScroll(rememberSheetNestedScrollConnection(sheetState)),
        ) {
            when {
                uiState.searchQuery.isNotBlank() -> SearchResults(
                    savedPlaces = uiState.places,
                    newPlaceSearch = newPlaceSearch,
                    onPlaceClick = onPlaceClick,
                    onSaveNewPlace = onSaveNewPlace,
                )
                uiState.hasNoSavedPlaces -> EmptyPlacesGuide(onOpenGuide = onOpenGuide)
                uiState.places.isEmpty() -> EmptyMessage("이 폴더에는 아직 장소가 없어요")
                else -> LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(uiState.places, key = { it.id }) { place ->
                        PlaceRow(place = place, onClick = { onPlaceClick(place.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderChipsRow(
    folders: List<FolderEntity>,
    selected: FolderFilter,
    onSelect: (FolderFilter) -> Unit,
    onAddFolder: () -> Unit,
    onDeleteFolder: (String) -> Unit,
) {
    var folderPendingDelete by remember { mutableStateOf<FolderEntity?>(null) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(label = "전체", selected = selected is FolderFilter.All, onClick = { onSelect(FolderFilter.All) })
        folders.forEach { folder ->
            FilterChip(
                label = folder.name,
                color = folder.color,
                selected = selected is FolderFilter.ByFolder && selected.folderId == folder.id,
                onClick = { onSelect(FolderFilter.ByFolder(folder.id)) },
                onLongClick = { folderPendingDelete = folder },
            )
        }
        if (folders.isNotEmpty()) {
            FilterChip(
                label = UNCLASSIFIED_LABEL,
                color = FolderVisuals.UNCLASSIFIED_COLOR,
                selected = selected is FolderFilter.Unclassified,
                onClick = { onSelect(FolderFilter.Unclassified) },
            )
        }
        IconButton(onClick = onAddFolder, modifier = Modifier.size(44.dp)) {
            Icon(Icons.Filled.Add, contentDescription = "폴더 추가", tint = EonjeColors.textMuted, modifier = Modifier.size(20.dp))
        }
    }

    folderPendingDelete?.let { target ->
        DeleteFolderDialog(
            folderName = target.name,
            onConfirm = {
                onDeleteFolder(target.id)
                folderPendingDelete = null
            },
            onDismiss = { folderPendingDelete = null },
        )
    }
}

/** 보이는 칩은 34dp지만 누르는 영역은 44dp로 잡는다. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    color: Int? = null,
    onLongClick: (() -> Unit)? = null,
) {
    Box(
        modifier = Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(17.dp))
            .combinedClickable(
                role = Role.Tab,
                onLongClickLabel = if (onLongClick != null) "폴더 삭제" else null,
                onLongClick = onLongClick,
                onClick = onClick,
            )
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .background(if (selected) EonjeColors.accent else EonjeColors.surfaceVariant)
                .padding(horizontal = 13.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (color != null) FolderDot(color)
            Text(
                label,
                style = Typography.labelLarge,
                color = if (selected) EonjeColors.onAccent else EonjeColors.textSecondary,
            )
        }
    }
}

@Composable
private fun PlaceRow(place: HomePlace, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlaceholderImage(modifier = Modifier.size(60.dp), imageUrl = place.thumbnailUrl, cornerRadius = 12.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                place.name,
                style = Typography.titleMedium,
                color = EonjeColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                // 메모가 있으면 주소보다 메모가 고를 때 더 도움이 된다.
                place.memo.ifBlank { place.metaLine() },
                style = Typography.bodySmall,
                color = EonjeColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (place.folderName != null) {
            Row(
                modifier = Modifier.padding(start = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FolderDot(place.folderColor, size = 7.dp)
                Text(place.folderName, style = Typography.labelSmall, color = EonjeColors.textMuted, maxLines = 1)
            }
        }
    }
}

private fun HomePlace.metaLine(): String {
    val notice = when (locationStatus) {
        LocationStatus.FOUND -> ""
        LocationStatus.LOADING -> "위치를 찾고 있어요"
        LocationStatus.NOT_FOUND -> "카카오맵에서 위치를 찾지 못했어요"
        LocationStatus.FAILED -> "인터넷에 연결되면 위치가 보여요"
    }
    return listOf(category.substringAfterLast(">").trim(), address, notice).filter { it.isNotBlank() }.joinToString(" · ")
}

/** 저장한 가게를 먼저, 그 아래에 카카오에서 찾은 새 가게를 보여준다. 새 가게를 누르면 바로 저장된다. */
@Composable
private fun SearchResults(
    savedPlaces: List<HomePlace>,
    newPlaceSearch: NewPlaceSearchState,
    onPlaceClick: (String) -> Unit,
    onSaveNewPlace: (PlaceCandidate) -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize().imePadding(), contentPadding = PaddingValues(bottom = 24.dp)) {
        if (savedPlaces.isNotEmpty()) {
            item { SectionTitle("저장한 가게") }
            items(savedPlaces, key = { it.id }) { place ->
                PlaceRow(place = place, onClick = { onPlaceClick(place.id) })
            }
        }
        item { SectionTitle("새로 저장하기") }
        when {
            newPlaceSearch.isSearching -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EonjeColors.accent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                }
            }
            newPlaceSearch.hasError -> item { EmptyMessage("새 가게를 검색하지 못했어요. 인터넷 연결을 확인해주세요") }
            newPlaceSearch.results.isEmpty() -> item { EmptyMessage("새로 찾은 가게가 없어요") }
            else -> items(newPlaceSearch.results, key = { "new_${it.kakaoPlaceId}" }) { candidate ->
                Row(
                    modifier = Modifier.padding(start = 6.dp, end = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlaceCandidateRow(
                        candidate = candidate,
                        onClick = { onSaveNewPlace(candidate) },
                        modifier = Modifier.weight(1f),
                    )
                    Text("저장", style = Typography.labelLarge, color = EonjeColors.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = Typography.labelLarge,
        color = EonjeColors.textPrimary,
        modifier = Modifier.padding(20.dp, 14.dp, 20.dp, 6.dp),
    )
}

@Composable
private fun EmptyMessage(text: String) {
    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = Typography.bodyMedium, color = EonjeColors.textMuted)
    }
}

/** 저장된 장소가 하나도 없을 때(필터·검색 결과가 비어있는 경우는 제외) 첫 공유를 유도하는 안내. */
@Composable
private fun EmptyPlacesGuide(onOpenGuide: () -> Unit) {
    // 시트를 Mid로 내려도 버튼까지 닿을 수 있게 스크롤로 감싼다 — nestedScroll이 남는 드래그는 시트로 넘긴다.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(PaperPlaneIcon, contentDescription = null, tint = EonjeColors.textPrimary, modifier = Modifier.size(32.dp))
        Text(
            "아직 저장한 가게가 없어요",
            style = Typography.titleLarge,
            color = EonjeColors.textPrimary,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            "인스타그램 공유에서 '언제가지'를 골라보세요",
            style = Typography.bodyMedium,
            color = EonjeColors.textMuted,
            modifier = Modifier.padding(top = 6.dp),
        )
        SecondaryButton(
            text = "사용법 보기",
            onClick = onOpenGuide,
            height = 44.dp,
            modifier = Modifier.padding(top = 24.dp),
        )
    }
}

/**
 * 시트 상세 모드: 마커든 목록이든 장소를 탭하면 이 내용으로 바뀌면서 Mid까지 올라온다.
 * 핸들만 고정하고 이름부터 게시물까지는 한 스크롤 영역에 둔다 — 스크롤이 맨 위에 닿으면
 * nestedScroll이 남는 드래그를 시트로 넘겨서 어디를 잡고 끌어도 시트가 움직인다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaceDetailSheetContent(
    sheetState: AnchoredDraggableState<SheetStop>,
    place: HomePlace,
    posts: List<HomePlacePost>,
    onClose: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onSaveMemo: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    var isEditingMemo by remember(place.id) { mutableStateOf(false) }
    var isConfirmingDelete by remember(place.id) { mutableStateOf(false) }
    var openedCapture by remember(place.id) { mutableStateOf<HomePlacePost?>(null) }
    val openPost = { post: HomePlacePost ->
        if (post.url != null) context.openUrl(post.url) else openedCapture = post
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.fillMaxWidth().anchoredDraggable(sheetState, Orientation.Vertical)) {
            SheetHandle()
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .nestedScroll(rememberSheetNestedScrollConnection(sheetState))
                .verticalScroll(rememberScrollState())
                .padding(20.dp, 0.dp, 20.dp, 24.dp),
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f).padding(top = 4.dp)) {
                    Text(place.name, style = Typography.headlineMedium, color = EonjeColors.textPrimary)
                    Text(
                        place.metaLine(),
                        style = Typography.bodyMedium,
                        color = EonjeColors.textMuted,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                Row(modifier = Modifier.offset(x = 12.dp)) {
                    MoreMenu(onDeleteClick = { isConfirmingDelete = true })
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = "닫기", tint = EonjeColors.textPrimary)
                    }
                }
            }

            Row(
                modifier = Modifier.padding(top = 18.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 좌표를 못 찾아도 장소 ID로 카카오맵의 가게 페이지는 열 수 있다.
                val canOpenPlacePage = place.locationStatus == LocationStatus.NOT_FOUND || place.locationStatus == LocationStatus.FAILED
                if (canOpenPlacePage && place.kakaoPlaceId != null) {
                    PrimaryButton(
                        text = "카카오맵에서 보기",
                        onClick = { context.openUrl("https://place.map.kakao.com/${place.kakaoPlaceId}") },
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    PrimaryButton(
                        text = "길찾기",
                        onClick = { context.openDirections(place) },
                        enabled = place.locationStatus != LocationStatus.LOADING,
                        modifier = Modifier.weight(1f),
                    )
                }
                posts.firstOrNull()?.let { post ->
                    SecondaryButton(
                        text = if (post.url != null) "원본 게시물" else "캡처 보기",
                        onClick = { openPost(post) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            DetailRow(label = "폴더", onClick = onOpenFolderPicker) {
                FolderDot(place.folderColor)
                Text(place.folderName ?: UNCLASSIFIED_LABEL, style = Typography.bodyLarge, color = EonjeColors.textPrimary)
            }
            DetailRow(label = "메모", onClick = { isEditingMemo = true }) {
                Text(
                    place.memo.ifBlank { "나만의 메모 남기기" },
                    style = Typography.bodyLarge,
                    color = if (place.memo.isBlank()) EonjeColors.textMuted else EonjeColors.textPrimary,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }

            if (posts.isNotEmpty()) {
                Text(
                    "저장한 게시물 ${posts.size}",
                    style = Typography.titleMedium,
                    color = EonjeColors.textPrimary,
                    modifier = Modifier.padding(top = 24.dp, bottom = 12.dp),
                )
                PostGrid(posts = posts, onPostClick = openPost)
            }
        }
    }

    openedCapture?.let { post ->
        CaptureViewer(imageUrl = post.thumbnailUrl, onDismiss = { openedCapture = null })
    }

    if (isEditingMemo) {
        ModalBottomSheet(
            onDismissRequest = { isEditingMemo = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EonjeColors.surface,
        ) {
            MemoEditor(
                initialMemo = place.memo,
                onSave = {
                    onSaveMemo(it)
                    isEditingMemo = false
                },
            )
        }
    }

    if (isConfirmingDelete) {
        ConfirmDeleteDialog(
            title = "'${place.name}'을(를) 삭제할까요?",
            text = "지도와 폴더에서 사라지고, 메모도 함께 지워져요.",
            onConfirm = {
                isConfirmingDelete = false
                onDelete()
            },
            onDismiss = { isConfirmingDelete = false },
        )
    }
}

@Composable
private fun MoreMenu(onDeleteClick: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isOpen = true }) {
            Icon(Icons.Filled.MoreHoriz, contentDescription = "더보기", tint = EonjeColors.textPrimary)
        }
        DropdownMenu(expanded = isOpen, onDismissRequest = { isOpen = false }, containerColor = EonjeColors.surface) {
            DropdownMenuItem(
                text = { Text("장소 삭제", style = Typography.bodyLarge, color = EonjeColors.danger) },
                onClick = {
                    isOpen = false
                    onDeleteClick()
                },
            )
        }
    }
}

@Composable
private fun DetailRow(label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Typography.bodyMedium, color = EonjeColors.textMuted, modifier = Modifier.width(56.dp))
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            content()
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = EonjeColors.iconMuted, modifier = Modifier.size(20.dp))
    }
    HorizontalDivider(color = EonjeColors.border)
}

/** 이 가게가 나온 게시물 사진을 두 칸씩 보여준다. 누르면 인스타그램에서 열고, 캡처면 이미지를 크게 보여준다. */
@Composable
private fun PostGrid(posts: List<HomePlacePost>, onPostClick: (HomePlacePost) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        posts.chunked(2).forEach { rowPosts ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowPosts.forEach { post ->
                    PlaceholderImage(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) { onPostClick(post) }
                            .semantics { contentDescription = "${post.savedAt}한 게시물 열기" },
                        imageUrl = post.thumbnailUrl,
                        cornerRadius = 12.dp,
                    )
                }
                if (rowPosts.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MemoEditor(initialMemo: String, onSave: (String) -> Unit) {
    var memo by remember { mutableStateOf(initialMemo) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .padding(20.dp, 4.dp, 20.dp, 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("메모", style = Typography.titleLarge, color = EonjeColors.textPrimary)
        BasicTextField(
            value = memo,
            onValueChange = { memo = it },
            textStyle = Typography.bodyLarge.copy(color = EonjeColors.textPrimary),
            cursorBrush = SolidColor(EonjeColors.accent),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 240.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EonjeColors.surfaceVariant)
                .padding(16.dp),
            decorationBox = { inner ->
                Box {
                    if (memo.isEmpty()) {
                        Text("예: 웨이팅 있음, 창가 자리 추천", style = Typography.bodyLarge, color = EonjeColors.textMuted)
                    }
                    inner()
                }
            },
        )
        PrimaryButton(text = "저장", onClick = { onSave(memo) }, modifier = Modifier.fillMaxWidth())
    }
}

/** 카카오맵 공식 공유 링크 — 앱이 깔려 있으면 앱에서, 없으면 모바일 웹에서 길찾기가 열린다. */
private fun Context.openDirections(place: HomePlace) {
    val lat = place.latitude
    val lng = place.longitude
    if (lat == null || lng == null) {
        Toast.makeText(this, "위치 정보가 없어서 길찾기를 열 수 없어요", Toast.LENGTH_SHORT).show()
        return
    }
    openUrl("https://map.kakao.com/link/to/${Uri.encode(place.name)},$lat,$lng")
}

private fun Context.openUrl(url: String) {
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    }.onFailure {
        Toast.makeText(this, "열 수 있는 앱이 없어요", Toast.LENGTH_SHORT).show()
    }
}
