package com.example.ui.connections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.withTimeoutOrNull
import com.example.data.repository.ConnectionsCategoryDomain
import com.example.ui.theme.ConnectionsBlue
import com.example.ui.theme.ConnectionsGreen
import com.example.ui.theme.ConnectionsMistakeDot
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.ConnectionsPurple
import com.example.ui.theme.ConnectionsTileBg
import com.example.ui.theme.ConnectionsTileBorder
import com.example.ui.theme.ConnectionsTileDarkBg
import com.example.ui.theme.ConnectionsTileDarkBorder
import com.example.ui.theme.ConnectionsTileDarkSelectedBg
import com.example.ui.theme.ConnectionsTileDarkSelectedBorder
import com.example.ui.theme.ConnectionsTileDarkSelectedText
import com.example.ui.theme.ConnectionsTileDarkText
import com.example.ui.theme.ConnectionsTileSelectedBg
import com.example.ui.theme.ConnectionsTileSelectedBorder
import com.example.ui.theme.ConnectionsYellow

import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed

import androidx.compose.ui.text.style.TextOverflow

@Composable
fun ConnectionsSolvedCategoryBanner(
    category: ConnectionsCategoryDomain,
    onWordClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val validLevel = if (category.level in 0..3) category.level else (Math.abs(category.title.hashCode()) % 4)
    val bgColor = when (validLevel) {
        0 -> ConnectionsYellow
        1 -> ConnectionsGreen
        2 -> ConnectionsBlue
        else -> ConnectionsPurple
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(4.7f),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = category.title.uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = Color.Black,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    category.words.forEachIndexed { idx, word ->
                        Text(
                            text = word + (if (idx < category.words.size - 1) ", " else ""),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = Color.Black.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clickable(enabled = onWordClick != null) {
                                onWordClick?.invoke(word)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionsGrid(
    words: List<String>,
    selectedWords: Set<String>,
    onTileClick: (String) -> Unit,
    onSwapPositions: (Int, Int) -> Unit,
    onTileLongClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var draggingIndex by remember { mutableIntStateOf(-1) }
    var dragOffsetX by remember { mutableFloatStateOf(0f) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    val currentWords by rememberUpdatedState(words)
    val currentOnTileClick by rememberUpdatedState(onTileClick)
    val currentOnTileLongClick by rememberUpdatedState(onTileLongClick)
    val currentOnSwapPositions by rememberUpdatedState(onSwapPositions)

    // Store bounds for each cell index to calculate drag targets
    val cellPositions = remember { mutableMapOf<Int, Pair<Offset, IntSize>>() }

    val rows = words.chunked(4)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        rows.forEachIndexed { rowIndex, rowWords ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowWords.forEachIndexed { colIndex, word ->
                    val index = rowIndex * 4 + colIndex
                    val isSelected = selectedWords.contains(word)
                    val isBeingDragged = index == draggingIndex

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1.1f)
                            .onGloballyPositioned { coordinates ->
                                cellPositions[index] = Pair(coordinates.positionInWindow(), coordinates.size)
                            }
                            .zIndex(if (isBeingDragged) 10f else 1f)
                            .graphicsLayer {
                                if (isBeingDragged) {
                                    translationX = dragOffsetX
                                    translationY = dragOffsetY
                                    scaleX = 1.08f
                                    scaleY = 1.08f
                                }
                            }
                            .pointerInput(index) {
                                awaitEachGesture {
                                    try {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val startPos = down.position
                                        var isDrag = false
                                        var activeIdx = index
                                        var currentOffsetX = 0f
                                        var currentOffsetY = 0f
                                        var hasTriggeredLongClick = false

                                        val wordAtCell = currentWords.getOrNull(activeIdx)

                                        val pass = withTimeoutOrNull(350L) {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id }
                                                if (change == null || !change.pressed) {
                                                    return@withTimeoutOrNull false
                                                }
                                                val dragDistance = (change.position - startPos).getDistance()
                                                if (dragDistance > viewConfiguration.touchSlop) {
                                                    return@withTimeoutOrNull true
                                                }
                                            }
                                        }

                                        if (pass == null && currentOnTileLongClick != null && wordAtCell != null) {
                                            hasTriggeredLongClick = true
                                            currentOnTileLongClick!!(wordAtCell)
                                        } else if (pass == true) {
                                            isDrag = true
                                            draggingIndex = activeIdx
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                        }

                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id }
                                            if (change == null || !change.pressed) {
                                                if (!isDrag && !hasTriggeredLongClick) {
                                                    if (wordAtCell != null) {
                                                        currentOnTileClick(wordAtCell)
                                                    }
                                                }
                                                break
                                            }

                                            val dragDistance = (change.position - startPos).getDistance()
                                            if (!isDrag && !hasTriggeredLongClick && dragDistance > viewConfiguration.touchSlop) {
                                                isDrag = true
                                                draggingIndex = activeIdx
                                                dragOffsetX = 0f
                                                dragOffsetY = 0f
                                            }

                                            if (isDrag) {
                                                change.consume()
                                                val dragAmount = change.position - change.previousPosition
                                                currentOffsetX += dragAmount.x
                                                currentOffsetY += dragAmount.y
                                                dragOffsetX = currentOffsetX
                                                dragOffsetY = currentOffsetY

                                                val curPos = cellPositions[activeIdx]?.first
                                                val curSize = cellPositions[activeIdx]?.second
                                                if (curPos != null && curSize != null) {
                                                    val dropCenter = Offset(
                                                        curPos.x + currentOffsetX + curSize.width / 2f,
                                                        curPos.y + currentOffsetY + curSize.height / 2f
                                                    )

                                                    var targetIndex = -1
                                                    cellPositions.forEach { (idx, pair) ->
                                                        if (idx != activeIdx) {
                                                            val pos = pair.first
                                                            val size = pair.second
                                                            if (dropCenter.x in pos.x..(pos.x + size.width) &&
                                                                dropCenter.y in pos.y..(pos.y + size.height)
                                                            ) {
                                                                targetIndex = idx
                                                            }
                                                        }
                                                    }

                                                    if (targetIndex != -1 && targetIndex != activeIdx) {
                                                        val targetPos = cellPositions[targetIndex]?.first
                                                        if (targetPos != null) {
                                                            val deltaX = targetPos.x - curPos.x
                                                            val deltaY = targetPos.y - curPos.y

                                                            currentOffsetX -= deltaX
                                                            currentOffsetY -= deltaY
                                                            dragOffsetX = currentOffsetX
                                                            dragOffsetY = currentOffsetY

                                                            val oldIdx = activeIdx
                                                            activeIdx = targetIndex
                                                            draggingIndex = targetIndex

                                                            currentOnSwapPositions(oldIdx, targetIndex)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    } finally {
                                        draggingIndex = -1
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                    }
                                }
                            }
                    ) {
                        ConnectionsTile(
                            word = word,
                            isSelected = isSelected,
                            isDragging = isBeingDragged,
                            tag = "connections_tile_$index"
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ConnectionsTile(
    word: String,
    isSelected: Boolean,
    isDragging: Boolean,
    onClick: (() -> Unit)? = null,
    tag: String
) {
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val containerBg = when {
        isDarkTheme && isSelected -> ConnectionsTileDarkSelectedBg
        isDarkTheme -> ConnectionsTileDarkBg
        isSelected -> ConnectionsTileSelectedBg
        else -> ConnectionsTileBg
    }
    val bottomBevelColor = when {
        isDarkTheme && isSelected -> ConnectionsTileDarkSelectedBorder
        isDarkTheme -> ConnectionsTileDarkBorder
        isSelected -> ConnectionsTileSelectedBorder
        else -> ConnectionsTileBorder
    }
    val textColor = when {
        isDarkTheme && isSelected -> ConnectionsTileDarkSelectedText
        isDarkTheme -> ConnectionsTileDarkText
        isSelected -> Color.White
        else -> Color.Black
    }

    val elevation = if (isDragging) 8.dp else 0.dp

    // Outer container for 3D bevel bottom border
    Box(
        modifier = Modifier
            .testTag(tag)
            .fillMaxSize()
            .shadow(elevation, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(bottomBevelColor)
            .then(
                if (onClick != null) Modifier.clickable { onClick.invoke() } else Modifier
            )
            .padding(bottom = 3.dp) // creates the 3D bottom border thickness
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                .background(containerBg)
                .padding(horizontal = 4.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = word.uppercase(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                ),
                color = textColor,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
fun ConnectionsControls(
    mistakesRemaining: Int,
    selectedCount: Int,
    onShuffle: () -> Unit,
    onDeselectAll: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Mistakes remaining dots
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Mistakes remaining:",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0..3) {
                    val isRemaining = i < mistakesRemaining
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (isRemaining) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f)
                            )
                    )
                }
            }
        }

        // Action Buttons (NYT Pill Buttons)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onShuffle,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("shuffle_button")
            ) {
                Text(
                    text = "Shuffle",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                )
            }

            OutlinedButton(
                onClick = onDeselectAll,
                enabled = selectedCount > 0,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (selectedCount > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("deselect_button")
            ) {
                Text(
                    text = "Deselect all",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                )
            }

            Button(
                onClick = onSubmit,
                enabled = selectedCount == 4,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                    disabledContainerColor = MaterialTheme.colorScheme.surface,
                    disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                ),
                border = if (selectedCount != 4) BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)) else null,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("submit_connections_button")
            ) {
                Text(
                    text = "Submit",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp
                    )
                )
            }
        }
    }
}
