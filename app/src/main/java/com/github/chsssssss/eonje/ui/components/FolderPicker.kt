package com.github.chsssssss.eonje.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.chsssssss.eonje.data.local.FolderEntity
import com.github.chsssssss.eonje.domain.model.FolderVisuals
import com.github.chsssssss.eonje.ui.theme.EonjeColors
import com.github.chsssssss.eonje.ui.theme.Typography

const val UNCLASSIFIED_LABEL = "미분류"

/** 폴더 색 점 — 지도 마커와 같은 색이라 목록·칩에서 범례처럼 읽힌다. */
@Composable
fun FolderDot(color: Int, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(modifier = modifier.size(size).background(Color(color), CircleShape))
}

/**
 * 장소를 넣을 폴더를 고르는 시트. 폴더는 장소당 하나라 누르는 즉시 적용되고, `folderId == null`은 미분류다.
 * "새 폴더 만들기"를 누르면 같은 시트 안에서 만들기 화면으로 바뀐다. 폴더 삭제는 "편집"을 눌렀을 때만 보인다.
 */
@Composable
fun FolderPickerContent(
    folders: List<FolderEntity>,
    selectedFolderId: String?,
    onSelectFolder: (String?) -> Unit,
    onCreateFolder: (name: String, color: Int) -> Unit,
    onDeleteFolder: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeCounts: Map<String?, Int> = emptyMap(),
) {
    var isCreating by remember { mutableStateOf(false) }
    var isEditing by remember { mutableStateOf(false) }
    var folderPendingDelete by remember { mutableStateOf<FolderEntity?>(null) }

    if (isCreating) {
        AddFolderContent(usedColors = folders.map { it.color }, onCreate = onCreateFolder, modifier = modifier)
        return
    }

    Column(modifier = modifier.fillMaxWidth().padding(20.dp, 0.dp, 20.dp, 20.dp)) {
        Row(modifier = Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "어느 폴더에 넣을까요?",
                style = Typography.titleLarge,
                color = EonjeColors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            if (folders.isNotEmpty()) {
                TextButton(onClick = { isEditing = !isEditing }) {
                    Text(if (isEditing) "완료" else "편집", style = Typography.labelLarge, color = EonjeColors.textMuted)
                }
            }
        }

        LazyColumn(modifier = Modifier.weight(1f, fill = false).heightIn(max = 336.dp)) {
            items(folders, key = { it.id }) { folder ->
                FolderRow(
                    label = folder.name,
                    color = folder.color,
                    count = placeCounts[folder.id],
                    selected = selectedFolderId == folder.id,
                    onClick = { onSelectFolder(folder.id) },
                    onDeleteClick = if (isEditing) ({ folderPendingDelete = folder }) else null,
                )
            }
            item {
                FolderRow(
                    label = UNCLASSIFIED_LABEL,
                    color = FolderVisuals.UNCLASSIFIED_COLOR,
                    count = placeCounts[null],
                    selected = selectedFolderId == null,
                    onClick = { onSelectFolder(null) },
                    onDeleteClick = null,
                )
            }
        }

        HorizontalDivider(color = EonjeColors.border)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clickable(role = Role.Button) { isCreating = true },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = EonjeColors.textPrimary, modifier = Modifier.size(20.dp))
            Text("새 폴더 만들기", style = Typography.bodyLarge, color = EonjeColors.textPrimary)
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

@Composable
private fun FolderRow(
    label: String,
    color: Int,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    onDeleteClick: (() -> Unit)?,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FolderDot(color, size = 12.dp)
        Text(
            label,
            style = Typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = EonjeColors.textPrimary,
            maxLines = 1,
        )
        Text(
            count?.toString().orEmpty(),
            style = Typography.bodySmall,
            color = EonjeColors.textMuted,
            modifier = Modifier.weight(1f),
        )
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = EonjeColors.accent)
        if (onDeleteClick != null) {
            IconButton(onClick = onDeleteClick) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "$label 폴더 삭제", tint = EonjeColors.danger)
            }
        }
    }
}

@Composable
fun DeleteFolderDialog(folderName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDeleteDialog(
        title = "'$folderName' 폴더를 삭제할까요?",
        text = "폴더 안의 장소는 지워지지 않고 미분류로 옮겨져요.",
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** 새 폴더 만들기 — 이름과 지도에서 쓸 색만 고른다. 색은 아직 안 쓴 것이 미리 골라져 있다. */
@Composable
fun AddFolderContent(
    usedColors: List<Int>,
    onCreate: (name: String, color: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(FolderVisuals.nextColor(usedColors)) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(20.dp, 4.dp, 20.dp, 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("새 폴더", style = Typography.titleLarge, color = EonjeColors.textPrimary)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EonjeColors.surfaceVariant)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FolderDot(selectedColor, size = 12.dp)
            BasicTextField(
                value = name,
                onValueChange = { name = it },
                textStyle = Typography.bodyLarge.copy(color = EonjeColors.textPrimary),
                cursorBrush = SolidColor(EonjeColors.accent),
                singleLine = true,
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (name.isEmpty()) {
                            Text("폴더 이름", style = Typography.bodyLarge, color = EonjeColors.textMuted)
                        }
                        inner()
                    }
                },
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("지도에 표시할 색", style = Typography.bodyMedium, color = EonjeColors.textMuted)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                FolderVisuals.colorPalette.forEachIndexed { index, color ->
                    ColorSwatch(
                        color = color,
                        label = "색 ${index + 1}",
                        selected = color == selectedColor,
                        onClick = { selectedColor = color },
                    )
                }
            }
        }

        PrimaryButton(
            text = "폴더 만들기",
            enabled = name.isNotBlank(),
            onClick = { onCreate(name, selectedColor) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ColorSwatch(color: Int, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .then(if (selected) Modifier.border(2.dp, EonjeColors.accent, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        FolderDot(color, size = 36.dp)
    }
}
