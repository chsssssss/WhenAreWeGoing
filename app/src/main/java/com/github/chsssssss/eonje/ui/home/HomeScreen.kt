package com.github.chsssssss.eonje.ui.home

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.github.chsssssss.eonje.domain.model.LocationAvailability
import com.github.chsssssss.eonje.domain.model.PlaceCandidate
import com.github.chsssssss.eonje.ui.components.AddFolderContent
import com.github.chsssssss.eonje.ui.components.FolderPickerContent
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.EonjeTheme
import com.github.chsssssss.eonje.ui.theme.Typography
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** 바텀시트가 멈출 수 있는 세 지점 — 핸들만 보이는 접힘, 화면의 절반, 거의 전체 펼침. */
internal enum class SheetStop { Peek, Mid, Full }

private val SHEET_PEEK_HEIGHT = 136.dp // 핸들+검색창+폴더 칩이 다 보이는 높이
private val SheetShape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
private const val SHEET_MID_FRACTION = 0.5f
private const val SHEET_FULL_FRACTION = 0.95f

// AnchoredDraggableState(initialValue, anchors) 생성자는 snapAnimationSpec을 초기화하지 않는다
// (lateinit 상태로 남음) — settle()에 직접 넘겨줘야 한다.
internal val SHEET_SNAP_ANIMATION_SPEC = spring<Float>()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
    requestedPlaceId: String? = null,
    onRequestedPlaceHandled: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val newPlaceSearch by viewModel.newPlaceSearch.collectAsState()
    // 홈 화면 위젯에서 장소를 탭해 들어온 경우 — 시트 상세 모드로 바로 연다(존재 확인은 AppShellViewModel이 끝냄).
    LaunchedEffect(requestedPlaceId) {
        if (requestedPlaceId != null) {
            viewModel.showPlace(requestedPlaceId)
            onRequestedPlaceHandled()
        }
    }
    val context = LocalContext.current
    LocationPermissionRequester(onResult = viewModel::refreshCurrentLocation)
    OnResumeEffect(onResume = {
        viewModel.refreshCurrentLocation()
        viewModel.refreshPlaceLocations()
    })
    val locationNotice by viewModel.locationNotice.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.toastMessages.collect { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    HomeContent(
        uiState = uiState,
        onSelectPlace = viewModel::onSelectPlace,
        onSearchQueryChange = viewModel::onSearchQueryChange,
        onSelectFolderFilter = viewModel::onSelectFolderFilter,
        newPlaceSearch = newPlaceSearch,
        onSaveNewPlace = viewModel::onSaveNewPlace,
        onOpenFolderPicker = viewModel::onOpenFolderPicker,
        onOpenCreateFolderSheet = viewModel::onOpenCreateFolderSheet,
        onDeleteFolder = viewModel::onDeleteFolder,
        onSaveMemo = viewModel::onSaveMemo,
        onDeletePlace = viewModel::onDeletePlace,
        onOpenGuide = onOpenGuide,
        locationNotice = locationNotice,
        onDismissLocationNotice = viewModel::onDismissLocationNotice,
        onLocationPermissionResult = viewModel::refreshCurrentLocation,
        modifier = modifier,
    )

    if (uiState.folderPickerForPlaceId != null) {
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissFolderPicker,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EonjeColors.surface,
        ) {
            FolderPickerContent(
                folders = uiState.folders,
                selectedFolderId = uiState.folderPickerForPlace?.folderId,
                onSelectFolder = viewModel::onSelectFolder,
                onCreateFolder = viewModel::onCreateFolder,
                onDeleteFolder = viewModel::onDeleteFolder,
                placeCounts = uiState.placeCounts,
            )
        }
    }

    if (uiState.showCreateFolderSheet) {
        ModalBottomSheet(
            onDismissRequest = viewModel::onDismissCreateFolderSheet,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EonjeColors.surface,
        ) {
            AddFolderContent(
                usedColors = uiState.folders.map { it.color },
                onCreate = viewModel::onCreateEmptyFolder,
            )
        }
    }
}

/**
 * 지도를 현재 위치 중심으로 띄우기 위한 권한 요청. 거부해도 저장한 장소는 그대로 보이고,
 * 지도만 저장된 장소 기준으로 그려진다. 거부·기기 위치 꺼짐은 지도 위 배너([LocationNoticeBanner])가
 * 설정 화면으로 안내하고, 돌아오면 [HomeScreen]의 ON_RESUME에서 다시 확인한다.
 */
@Composable
private fun LocationPermissionRequester(onResult: () -> Unit) {
    val context = LocalContext.current
    val onResultState = rememberUpdatedState(onResult)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { onResultState.value() },
    )

    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }
}

/** 화면이 다시 보일 때마다 호출 — 설정 화면에서 위치를 켜거나 권한을 주고 돌아온 경우를 잡는다. */
@Composable
private fun OnResumeEffect(onResume: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val onResumeState = rememberUpdatedState(onResume)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) onResumeState.value()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}

/**
 * 현재 위치를 못 쓰는 이유와 해결 버튼. 닫으면 이번 실행 동안은 다시 안 뜬다.
 * - 기기 위치 꺼짐: 기기 위치 설정 화면으로 보낸다.
 * - 권한 거부: 안드로이드가 아직 다시 묻는 걸 허용하면(shouldShowRequestPermissionRationale) 시스템 권한
 *   팝업을 다시 띄운다 — 앱을 나가지 않고 한 번에 끝난다. 두 번 거부·"다시 묻지 않음" 이후엔 팝업이 안 뜨므로
 *   앱 정보 화면으로 보낸다(위치 권한 페이지로 바로 가는 공개 인텐트는 없음).
 */
@Composable
private fun LocationNoticeBanner(
    availability: LocationAvailability,
    onPermissionResult: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val onPermissionResultState = rememberUpdatedState(onPermissionResult)
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = { onPermissionResultState.value() },
    )
    val message = when (availability) {
        LocationAvailability.LOCATION_OFF -> "위치가 꺼져 있어 내 위치를 못 찾아요"
        else -> "위치 권한이 없어 내 위치를 못 찾아요"
    }
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(shape)
            .background(EonjeColors.surface)
            .border(1.dp, EonjeColors.border, shape)
            .padding(start = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.LocationOff, contentDescription = null, tint = EonjeColors.iconMuted, modifier = Modifier.size(18.dp))
        Text(
            message,
            style = Typography.bodySmall,
            color = EonjeColors.textSecondary,
            modifier = Modifier.weight(1f).padding(start = 10.dp),
        )
        TextButton(onClick = {
            val canAskAgain = activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
            when {
                availability == LocationAvailability.LOCATION_OFF ->
                    context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                canAskAgain ->
                    permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION))
                else -> context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${context.packageName}".toUri())
                )
            }
        }) {
            Text("설정", style = Typography.labelLarge, color = EonjeColors.accent)
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Close, contentDescription = "닫기", tint = EonjeColors.iconMuted, modifier = Modifier.size(18.dp))
        }
    }
}

/**
 * 지도가 항상 배경으로 깔리고, 그 위에 바텀시트가 얹히는 구조 — 토글 없이 시트 상태로
 * 지도/리스트 비중을 조절한다. 장소를 선택하면(마커든 카드든) 시트 내용이 목록에서 상세로
 * 바뀌면서 Mid(화면 절반) 지점까지 올라온다. 표준 BottomSheetScaffold는 정지 지점이 2개뿐이라
 * Peek/Mid/Full 3단을 다 쓰려고 AnchoredDraggableState로 직접 구현했다.
 */
@Composable
private fun HomeContent(
    uiState: HomeUiState,
    onSelectPlace: (String?) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectFolderFilter: (FolderFilter) -> Unit,
    onOpenFolderPicker: (String) -> Unit,
    onOpenCreateFolderSheet: () -> Unit,
    onDeleteFolder: (String) -> Unit,
    onSaveMemo: (placeId: String, memo: String) -> Unit,
    onDeletePlace: (String) -> Unit,
    onSaveNewPlace: (PlaceCandidate) -> Unit,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier,
    newPlaceSearch: NewPlaceSearchState = NewPlaceSearchState(),
    locationNotice: LocationAvailability? = null,
    onDismissLocationNotice: () -> Unit = {},
    onLocationPermissionResult: () -> Unit = {},
) {
    val density = LocalDensity.current
    val windowHeightPx = LocalWindowInfo.current.containerSize.height
    var containerHeightPx by remember { mutableStateOf(0f) }
    // 실제 높이로 앵커를 잡기 전엔 오프셋이 0(화면 맨 위)이라, 그 사이 프레임에 시트가 위로 번쩍 보이지 않게 화면 밖에 둔다.
    var sheetAnchorsReady by remember { mutableStateOf(false) }

    val sheetState = remember {
        AnchoredDraggableState(
            initialValue = SheetStop.Mid,
            anchors = DraggableAnchors {
                SheetStop.Peek at 0f
                SheetStop.Mid at 0f
                SheetStop.Full at 0f
            },
        )
    }

    LaunchedEffect(containerHeightPx) {
        if (containerHeightPx <= 0f) return@LaunchedEffect
        val peekPx = with(density) { SHEET_PEEK_HEIGHT.toPx() }
        val midPx = containerHeightPx * SHEET_MID_FRACTION
        val fullPx = containerHeightPx * SHEET_FULL_FRACTION
        // newTarget을 생략하면 '현재 오프셋에 가장 가까운 정지점'으로 스냅하는데, 첫 측정 전 임시 앵커가 전부 0f(화면 맨 위)라
        // 처음 열 때 Full로 올라간 채 시작했다. 지금 목표 정지점(처음엔 Mid)을 그대로 유지한다.
        sheetState.updateAnchors(
            newAnchors = DraggableAnchors {
                SheetStop.Peek at (containerHeightPx - peekPx)
                SheetStop.Mid at (containerHeightPx - midPx)
                SheetStop.Full at (containerHeightPx - fullPx)
            },
            newTarget = sheetState.targetValue,
        )
        sheetAnchorsReady = true
    }

    val highlighted = uiState.highlighted
    val isDetailMode = highlighted != null

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    // 선택 상태가 바뀔 때마다(마커/카드 탭, 닫기) Mid로 스냅한다 — 목록/상세 공통.
    // 저장된 장소가 하나도 없으면 지도에 보여줄 게 없고, 빈 상태 안내가 잘리므로 Full까지 올린다.
    LaunchedEffect(uiState.selectedPlaceId, containerHeightPx, uiState.hasNoSavedPlaces) {
        if (containerHeightPx <= 0f) return@LaunchedEffect
        if (isDetailMode) focusManager.clearFocus()
        sheetState.animateTo(if (uiState.hasNoSavedPlaces && !isDetailMode) SheetStop.Full else SheetStop.Mid)
    }

    // 상세를 보다가 뒤로가기를 누르면 앱이 꺼지지 않고 목록으로 돌아간다. 검색 중이면 검색을 먼저 끝낸다.
    BackHandler(enabled = isDetailMode || uiState.searchQuery.isNotEmpty()) {
        if (isDetailMode) onSelectPlace(null) else onSearchQueryChange("")
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { containerHeightPx = it.height.toFloat() },
    ) {
        KakaoMapView(
            places = uiState.places,
            highlightedId = uiState.selectedPlaceId,
            currentLocation = uiState.currentLocation,
            onPlaceClick = onSelectPlace,
            modifier = Modifier.fillMaxSize(),
            bottomPaddingPx = (containerHeightPx * SHEET_MID_FRACTION).roundToInt(),
        )

        val sheetHeightDp = with(density) { (containerHeightPx * SHEET_FULL_FRACTION).toDp() }
            .let { if (containerHeightPx > 0f) it else with(density) { (windowHeightPx * SHEET_FULL_FRACTION).toDp() } }

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .height(sheetHeightDp)
                .offset {
                    val y = if (sheetAnchorsReady) sheetState.requireOffset() else windowHeightPx.toFloat()
                    IntOffset(0, y.roundToInt())
                },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .shadow(12.dp, SheetShape)
                    .background(EonjeColors.surface),
            ) {
                if (isDetailMode) {
                    PlaceDetailSheetContent(
                        sheetState = sheetState,
                        place = highlighted,
                        posts = uiState.selectedPlacePosts,
                        onClose = { onSelectPlace(null) },
                        onOpenFolderPicker = { onOpenFolderPicker(highlighted.id) },
                        onSaveMemo = { memo -> onSaveMemo(highlighted.id, memo) },
                        onDelete = { onDeletePlace(highlighted.id) },
                    )
                } else {
                    PlaceListSheetContent(
                        sheetState = sheetState,
                        uiState = uiState,
                        newPlaceSearch = newPlaceSearch,
                        onSearchQueryChange = onSearchQueryChange,
                        onSearchFocused = { scope.launch { sheetState.animateTo(SheetStop.Full) } },
                        onSelectFolderFilter = onSelectFolderFilter,
                        onPlaceClick = onSelectPlace,
                        onSaveNewPlace = onSaveNewPlace,
                        onAddFolder = onOpenCreateFolderSheet,
                        onDeleteFolder = onDeleteFolder,
                        onOpenGuide = onOpenGuide,
                    )
                }
            }
        }

        // 빈 상태에선 시트가 Full이라 지도 위쪽이 거의 가려지므로 시트보다 위에 그린다.
        if (locationNotice != null) {
            LocationNoticeBanner(
                availability = locationNotice,
                onPermissionResult = onLocationPermissionResult,
                onDismiss = onDismissLocationNotice,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
    }
}

private val previewPlaces = listOf(
    HomePlace("p1", "연남토마", "파스타", "서울 마포구 동교로", 37.5657, 126.9247),
    HomePlace("p2", "잇쇼우", "이자카야", "서울 용산구 이태원로", 37.5347, 126.9946),
    HomePlace("p3", "소격동 국수집", "국수", "서울 종로구 소격동", 37.5773, 126.9822),
    HomePlace("p4", "한남 스시하루", "스시", "서울 용산구 한남대로", 37.5344, 127.0016),
)

@Preview(showBackground = true, backgroundColor = 0xFF121316)
@Composable
private fun HomeScreenListPreview() {
    EonjeTheme {
        HomeContent(
            uiState = HomeUiState(places = previewPlaces),
            onSelectPlace = {},
            onSearchQueryChange = {},
            onSelectFolderFilter = {},
            onOpenFolderPicker = {},
            onOpenCreateFolderSheet = {},
            onDeleteFolder = {},
            onSaveMemo = { _, _ -> },
            onDeletePlace = {},
            onSaveNewPlace = {},
            onOpenGuide = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF121316)
@Composable
private fun HomeScreenDetailPreview() {
    EonjeTheme {
        HomeContent(
            uiState = HomeUiState(
                places = previewPlaces,
                selectedPlaceId = previewPlaces.first().id,
            ),
            onSelectPlace = {},
            onSearchQueryChange = {},
            onSelectFolderFilter = {},
            onOpenFolderPicker = {},
            onOpenCreateFolderSheet = {},
            onDeleteFolder = {},
            onSaveMemo = { _, _ -> },
            onDeletePlace = {},
            onSaveNewPlace = {},
            onOpenGuide = {},
        )
    }
}
