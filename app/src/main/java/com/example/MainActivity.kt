package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.ui.components.GameTab
import com.example.ui.components.TNYNYTHeader
import com.example.ui.connections.ConnectionsScreen
import com.example.ui.connections.ConnectionsViewModel
import com.example.ui.overview.PuzzleHistoryOverview
import com.example.ui.theme.TNYNYTTheme
import com.example.ui.wordle.WordleKeyboard
import com.example.ui.wordle.WordleScreen
import com.example.ui.wordle.WordleViewModel
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val wordleViewModel: WordleViewModel by viewModels()
    private val connectionsViewModel: ConnectionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            TNYNYTTheme {
                val coroutineScope = rememberCoroutineScope()
                val density = LocalDensity.current
                val horizontalPagerState = rememberPagerState(initialPage = 0) { 2 }
                val verticalPagerState = rememberPagerState(initialPage = 0) { 365 }
                val gridListState = rememberLazyListState()

                val selectedTab = GameTab.values()[horizontalPagerState.currentPage]
                val today = remember { LocalDate.now() }

                val activeDate = remember {
                    derivedStateOf {
                        val closestPage = (verticalPagerState.currentPage + verticalPagerState.currentPageOffsetFraction.roundToInt()).coerceIn(0, 364)
                        today.minusDays(closestPage.toLong())
                    }
                }.value

                val horizontalProgress = remember {
                    derivedStateOf {
                        (horizontalPagerState.currentPage + horizontalPagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
                    }
                }.value

                val activeWordleState by wordleViewModel.getUiState(activeDate).collectAsState()
                val activeConnectionsState by connectionsViewModel.getUiState(activeDate).collectAsState()
                val wordleSummaries by wordleViewModel.wordleSummaries.collectAsState()
                val connectionsSummaries by connectionsViewModel.connectionsSummaries.collectAsState()

                val activePuzzleNumber = if (selectedTab == GameTab.WORDLE) activeWordleState.puzzleNumber else activeConnectionsState.puzzleId
                val activeViewModelDate = if (selectedTab == GameTab.WORDLE) activeWordleState.selectedDate else activeConnectionsState.selectedDate

                var isZoomedOut by remember { mutableStateOf(false) }
                var isPinching by remember { mutableStateOf(false) }
                var livePinchZoom by remember { mutableFloatStateOf(1f) }

                var rootWidthPx by remember { mutableFloatStateOf(0f) }
                var rootHeightPx by remember { mutableFloatStateOf(0f) }
                var zoomAnchorDate by remember { mutableStateOf(today) }
                var zoomAnchorTab by remember { mutableStateOf(GameTab.WORDLE) }

                val cardBoundsMap = remember { HashMap<Pair<LocalDate, GameTab>, Rect>() }
                val gridBoundsMap = remember { HashMap<Pair<LocalDate, GameTab>, Rect>() }
                val liveBoardBoundsMap = remember { HashMap<Pair<LocalDate, GameTab>, Rect>() }

                var measuredAnchorCardRect by remember { mutableStateOf<Rect?>(null) }
                var measuredAnchorGridRect by remember { mutableStateOf<Rect?>(null) }
                var measuredLiveBoardRect by remember { mutableStateOf<Rect?>(null) }
                var interactiveRootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

                val targetZoomProgress = when {
                    isPinching && !isZoomedOut -> ((1f - livePinchZoom) / 0.42f).coerceIn(0f, 0.85f)
                    isPinching && isZoomedOut -> (1f - ((livePinchZoom - 1f) / 0.45f)).coerceIn(0.15f, 1f)
                    isZoomedOut -> 1f
                    else -> 0f
                }

                val zoomProgress by animateFloatAsState(
                    targetValue = targetZoomProgress,
                    animationSpec = if (isPinching) {
                        snap()
                    } else {
                        spring(
                            dampingRatio = 0.92f,
                            stiffness = 260f
                        )
                    },
                    label = "puzzle_overview_zoom_progress"
                )

                val currentIsZoomedOut by rememberUpdatedState(isZoomedOut)
                val currentVerticalPage by rememberUpdatedState(verticalPagerState.currentPage)
                val currentActiveDate by rememberUpdatedState(activeDate)
                val currentSelectedTab by rememberUpdatedState(selectedTab)

                val statusBarTopPx = WindowInsets.statusBars.getTop(density).toFloat()
                val cardCornerRadiusPx = with(density) { 14.dp.toPx() }

                val fallbackAnchorCardRect = remember(
                    rootWidthPx,
                    rootHeightPx,
                    zoomAnchorDate,
                    zoomAnchorTab,
                    statusBarTopPx,
                    gridListState.firstVisibleItemIndex
                ) {
                    val safeRootW = rootWidthPx.coerceAtLeast(320f)
                    val safeRootH = rootHeightPx.coerceAtLeast(640f)
                    val contentMaxWidthPx = with(density) { 600.dp.toPx() }
                    val horizontalPadPx = with(density) { 16.dp.toPx() }
                    val verticalPadPx = with(density) { 12.dp.toPx() }
                    val columnGapPx = with(density) { 12.dp.toPx() }
                    val rowHeaderOffsetPx = with(density) { 28.dp.toPx() }
                    val rowHeightPx = with(density) { 194.dp.toPx() }
                    val cardHeightPx = with(density) { 154.dp.toPx() }

                    val contentW = minOf(safeRootW, contentMaxWidthPx).coerceAtLeast(100f)
                    val contentLeft = (safeRootW - contentW) / 2f
                    val cardW = ((contentW - horizontalPadPx * 2f - columnGapPx) / 2f).coerceAtLeast(48f)
                    val cardLeft = if (zoomAnchorTab == GameTab.WORDLE) {
                        contentLeft + horizontalPadPx
                    } else {
                        contentLeft + horizontalPadPx + cardW + columnGapPx
                    }
                    val anchorRowIndex = (today.toEpochDay() - zoomAnchorDate.toEpochDay()).toInt().coerceIn(0, 364)
                    val relativeRow = (anchorRowIndex - gridListState.firstVisibleItemIndex).coerceIn(-1, 4)
                    val cardTop = (statusBarTopPx + verticalPadPx + relativeRow * rowHeightPx + rowHeaderOffsetPx)
                        .coerceIn(-cardHeightPx, safeRootH - cardHeightPx)
                    Rect(left = cardLeft, top = cardTop, right = cardLeft + cardW, bottom = cardTop + cardHeightPx)
                }

                val anchorCardRect = measuredAnchorCardRect ?: fallbackAnchorCardRect

                val fallbackAnchorGridRect = remember(anchorCardRect) {
                    val miniW = with(density) { 79.5.dp.toPx() }.coerceAtMost(anchorCardRect.width * 0.65f)
                    val miniH = with(density) { 96.dp.toPx() }.coerceAtMost(anchorCardRect.height * 0.72f)
                    val left = anchorCardRect.center.x - miniW / 2f
                    val top = anchorCardRect.top + with(density) { 38.dp.toPx() }
                    Rect(left = left, top = top, right = left + miniW, bottom = top + miniH)
                }
                val anchorGridRect = measuredAnchorGridRect ?: fallbackAnchorGridRect

                val fallbackLiveBoardRect = remember(rootWidthPx, rootHeightPx, statusBarTopPx) {
                    val safeRootW = rootWidthPx.coerceAtLeast(320f)
                    val safeRootH = rootHeightPx.coerceAtLeast(640f)
                    val maxBoardW = with(density) { 330.dp.toPx() }
                    val boardW = minOf(safeRootW - with(density) { 48.dp.toPx() }, maxBoardW).coerceAtLeast(120f)
                    val boardH = boardW * 1.18f
                    val left = (safeRootW - boardW) / 2f
                    val centerY = statusBarTopPx + (safeRootH - statusBarTopPx) * 0.38f
                    val top = (centerY - boardH / 2f).coerceAtLeast(statusBarTopPx)
                    Rect(left = left, top = top, right = left + boardW, bottom = top + boardH)
                }
                val liveBoardRect = measuredLiveBoardRect ?: fallbackLiveBoardRect

                val safeRootW = rootWidthPx.coerceAtLeast(1f)
                val safeRootH = rootHeightPx.coerceAtLeast(1f)
                val gridRatio = (anchorGridRect.width / liveBoardRect.width).coerceIn(0.16f, 0.75f)
                val clampedZoom = zoomProgress.coerceIn(0f, 1f)
                val frameScale = gridRatio.toDouble().pow(clampedZoom.toDouble()).toFloat()
                val canvasScale = (frameScale / gridRatio).coerceAtLeast(1f)
                val moveT = ((1f - frameScale) / (1f - gridRatio)).coerceIn(0f, 1f)

                val boardCenterX = liveBoardRect.center.x
                val boardCenterY = liveBoardRect.center.y
                val gridCenterX = anchorGridRect.center.x
                val gridCenterY = anchorGridRect.center.y

                val shrinkingCardShape = remember(
                    anchorCardRect,
                    anchorGridRect,
                    liveBoardRect,
                    gridRatio,
                    frameScale,
                    canvasScale,
                    moveT,
                    clampedZoom,
                    safeRootW,
                    safeRootH,
                    cardCornerRadiusPx
                ) {
                    GenericShape { _, _ ->
                        val screenCardLeft = gridCenterX + (anchorCardRect.left - gridCenterX) * canvasScale + (boardCenterX - gridCenterX) * (1f - moveT)
                        val screenCardTop = gridCenterY + (anchorCardRect.top - gridCenterY) * canvasScale + (boardCenterY - gridCenterY) * (1f - moveT)
                        val screenCardRight = gridCenterX + (anchorCardRect.right - gridCenterX) * canvasScale + (boardCenterX - gridCenterX) * (1f - moveT)
                        val screenCardBottom = gridCenterY + (anchorCardRect.bottom - gridCenterY) * canvasScale + (boardCenterY - gridCenterY) * (1f - moveT)
                        val screenCardRadius = cardCornerRadiusPx * canvasScale

                        val clipT = (clampedZoom / 0.25f).coerceIn(0f, 1f)
                        val clipLeft = screenCardLeft * clipT
                        val clipTop = screenCardTop * clipT
                        val clipRight = safeRootW + (screenCardRight - safeRootW) * clipT
                        val clipBottom = safeRootH + (screenCardBottom - safeRootH) * clipT
                        val clipRadius = screenCardRadius * clipT

                        val currentCenterX = boardCenterX + (gridCenterX - boardCenterX) * moveT
                        val currentCenterY = boardCenterY + (gridCenterY - boardCenterY) * moveT

                        val localLeft = boardCenterX + (clipLeft - currentCenterX) / frameScale
                        val localTop = boardCenterY + (clipTop - currentCenterY) / frameScale
                        val localRight = (boardCenterX + (clipRight - currentCenterX) / frameScale).coerceAtLeast(localLeft + 1f)
                        val localBottom = (boardCenterY + (clipBottom - currentCenterY) / frameScale).coerceAtLeast(localTop + 1f)
                        val localRadius = clipRadius / frameScale

                        addRoundRect(
                            RoundRect(
                                left = localLeft,
                                top = localTop,
                                right = localRight,
                                bottom = localBottom,
                                cornerRadius = CornerRadius(localRadius, localRadius)
                            )
                        )
                    }
                }

                BackHandler(enabled = isZoomedOut) {
                    zoomAnchorDate = activeDate
                    zoomAnchorTab = selectedTab
                    measuredAnchorCardRect = cardBoundsMap[activeDate to selectedTab]
                    measuredAnchorGridRect = gridBoundsMap[activeDate to selectedTab]
                    measuredLiveBoardRect = liveBoardBoundsMap[activeDate to selectedTab]
                    isPinching = false
                    livePinchZoom = 1f
                    isZoomedOut = false
                }

                // Synchronize date selection from ViewModels (e.g. from Archive Dialog) to verticalPagerState
                LaunchedEffect(activeViewModelDate) {
                    val targetPage = (today.toEpochDay() - activeViewModelDate.toEpochDay()).toInt().coerceIn(0, 364)
                    if (verticalPagerState.currentPage != targetPage) {
                        verticalPagerState.animateScrollToPage(targetPage)
                    }
                }

                LaunchedEffect(activeDate, selectedTab) {
                    measuredLiveBoardRect = liveBoardBoundsMap[activeDate to selectedTab]
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .onSizeChanged { size ->
                            rootWidthPx = size.width.toFloat()
                            rootHeightPx = size.height.toFloat()
                        }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                var zoom = 1f
                                var pinchStarted = false
                                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                do {
                                    val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                                    val pressedCount = event.changes.count { it.pressed }
                                    if (pressedCount >= 2) {
                                        val zoomChange = event.calculateZoom()
                                        if (zoomChange != 1f) {
                                            zoom *= zoomChange
                                            if (!pinchStarted && abs(zoom - 1f) > 0.02f) {
                                                pinchStarted = true
                                                isPinching = true
                                                if (!currentIsZoomedOut) {
                                                    val anchorD = currentActiveDate
                                                    val anchorT = currentSelectedTab
                                                    zoomAnchorDate = anchorD
                                                    zoomAnchorTab = anchorT
                                                    measuredAnchorCardRect = cardBoundsMap[anchorD to anchorT]
                                                    measuredAnchorGridRect = gridBoundsMap[anchorD to anchorT]
                                                    measuredLiveBoardRect = liveBoardBoundsMap[anchorD to anchorT]
                                                    val alignIndex = (currentVerticalPage - 1).coerceAtLeast(0)
                                                    coroutineScope.launch {
                                                        gridListState.scrollToItem(alignIndex)
                                                    }
                                                } else {
                                                    val visibleItems = gridListState.layoutInfo.visibleItemsInfo
                                                    val targetPage = if (visibleItems.isNotEmpty()) {
                                                        val viewportCenter = (gridListState.layoutInfo.viewportStartOffset + gridListState.layoutInfo.viewportEndOffset) / 2
                                                        visibleItems.minByOrNull { item ->
                                                            abs((item.offset + item.size / 2) - viewportCenter)
                                                        }?.index?.coerceIn(0, 364) ?: currentVerticalPage
                                                    } else {
                                                        currentVerticalPage
                                                    }
                                                    val centeredDate = today.minusDays(targetPage.toLong())
                                                    val anchorT = currentSelectedTab
                                                    zoomAnchorDate = centeredDate
                                                    zoomAnchorTab = anchorT
                                                    measuredAnchorCardRect = cardBoundsMap[centeredDate to anchorT]
                                                    measuredAnchorGridRect = gridBoundsMap[centeredDate to anchorT]
                                                    measuredLiveBoardRect = liveBoardBoundsMap[centeredDate to anchorT]
                                                    coroutineScope.launch {
                                                        verticalPagerState.scrollToPage(targetPage)
                                                    }
                                                }
                                            }
                                            if (pinchStarted) {
                                                livePinchZoom = zoom
                                                event.changes.forEach { change ->
                                                    if (change.positionChanged()) {
                                                        change.consume()
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } while (event.changes.any { it.pressed })

                                if (pinchStarted) {
                                    isPinching = false
                                    livePinchZoom = 1f
                                    if (!currentIsZoomedOut && zoom < 0.84f) {
                                        val alignIndex = (currentVerticalPage - 1).coerceAtLeast(0)
                                        coroutineScope.launch {
                                            gridListState.scrollToItem(alignIndex)
                                            isZoomedOut = true
                                        }
                                    } else if (currentIsZoomedOut && zoom > 1.15f) {
                                        val visibleItems = gridListState.layoutInfo.visibleItemsInfo
                                        val targetPage = if (visibleItems.isNotEmpty()) {
                                            val viewportCenter = (gridListState.layoutInfo.viewportStartOffset + gridListState.layoutInfo.viewportEndOffset) / 2
                                            visibleItems.minByOrNull { item ->
                                                abs((item.offset + item.size / 2) - viewportCenter)
                                            }?.index?.coerceIn(0, 364) ?: currentVerticalPage
                                        } else {
                                            currentVerticalPage
                                        }
                                        val centeredDate = today.minusDays(targetPage.toLong())
                                        zoomAnchorDate = centeredDate
                                        zoomAnchorTab = currentSelectedTab
                                        measuredAnchorCardRect = cardBoundsMap[centeredDate to currentSelectedTab]
                                        measuredAnchorGridRect = gridBoundsMap[centeredDate to currentSelectedTab]
                                        measuredLiveBoardRect = liveBoardBoundsMap[centeredDate to currentSelectedTab]
                                        coroutineScope.launch {
                                            verticalPagerState.scrollToPage(targetPage)
                                            isZoomedOut = false
                                        }
                                    }
                                }
                            }
                        }
                ) {
                    // Bottom spatial canvas layer: scales & pans smoothly around the anchored mini-grid
                    if (zoomProgress > 0.005f || isZoomedOut || isPinching) {
                        val overviewAlpha = ((clampedZoom - 0.04f) / 0.32f).coerceIn(0f, 1f)

                        PuzzleHistoryOverview(
                            listState = gridListState,
                            wordleSummaries = wordleSummaries,
                            connectionsSummaries = connectionsSummaries,
                            activeDate = activeDate,
                            activeTab = selectedTab,
                            getWordlePuzzleNumber = { date -> wordleViewModel.getPuzzleNumberForDate(date) },
                            containerColor = Color.Transparent,
                            onCardPositioned = { date, tab, bounds ->
                                cardBoundsMap[date to tab] = bounds
                                if (date == zoomAnchorDate && tab == zoomAnchorTab && bounds != measuredAnchorCardRect) {
                                    measuredAnchorCardRect = bounds
                                }
                            },
                            onGridPositioned = { date, tab, bounds ->
                                gridBoundsMap[date to tab] = bounds
                                if (date == zoomAnchorDate && tab == zoomAnchorTab && bounds != measuredAnchorGridRect) {
                                    measuredAnchorGridRect = bounds
                                }
                            },
                            onRowDisposed = { date ->
                                cardBoundsMap.remove(date to GameTab.WORDLE)
                                cardBoundsMap.remove(date to GameTab.CONNECTIONS)
                                gridBoundsMap.remove(date to GameTab.WORDLE)
                                gridBoundsMap.remove(date to GameTab.CONNECTIONS)
                            },
                            onSelectGame = { tappedDate, tappedTab ->
                                zoomAnchorDate = tappedDate
                                zoomAnchorTab = tappedTab
                                measuredAnchorCardRect = cardBoundsMap[tappedDate to tappedTab]
                                measuredAnchorGridRect = gridBoundsMap[tappedDate to tappedTab]
                                measuredLiveBoardRect = liveBoardBoundsMap[tappedDate to tappedTab]
                                coroutineScope.launch {
                                    val targetPage = (today.toEpochDay() - tappedDate.toEpochDay()).toInt().coerceIn(0, 364)
                                    verticalPagerState.scrollToPage(targetPage)
                                    horizontalPagerState.scrollToPage(tappedTab.ordinal)
                                    isPinching = false
                                    livePinchZoom = 1f
                                    isZoomedOut = false
                                }
                            },
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(
                                        pivotFractionX = (gridCenterX / safeRootW).coerceIn(0f, 1f),
                                        pivotFractionY = (gridCenterY / safeRootH).coerceIn(0f, 1f)
                                    )
                                    scaleX = canvasScale
                                    scaleY = canvasScale
                                    translationX = (boardCenterX - gridCenterX) * (1f - moveT)
                                    translationY = (boardCenterY - gridCenterY) * (1f - moveT)
                                    alpha = overviewAlpha
                                }
                        )
                    }

                    // Top interactive puzzle layer: shrinks/expands directly from liveBoardRect onto anchorGridRect
                    // while clipped strictly inside the transformed card border during cross-fade (0.25..0.72)
                    if (zoomProgress < 0.75f) {
                        val interactiveAlpha = (1f - ((clampedZoom - 0.25f) / 0.47f).coerceIn(0f, 1f))
                        val headerAndKeyboardAlpha = (1f - (clampedZoom / 0.26f).coerceIn(0f, 1f))

                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin(
                                        pivotFractionX = (boardCenterX / safeRootW).coerceIn(0f, 1f),
                                        pivotFractionY = (boardCenterY / safeRootH).coerceIn(0f, 1f)
                                    )
                                    scaleX = frameScale
                                    scaleY = frameScale
                                    translationX = (gridCenterX - boardCenterX) * moveT
                                    translationY = (gridCenterY - boardCenterY) * moveT
                                    alpha = interactiveAlpha
                                    if (moveT > 0.001f) {
                                        clip = true
                                        shape = shrinkingCardShape
                                    }
                                }
                                .onGloballyPositioned { interactiveRootCoords = it }
                                .background(MaterialTheme.colorScheme.background)
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        ) {
                            TNYNYTHeader(
                                selectedTab = selectedTab,
                                selectedDate = activeDate,
                                puzzleNumber = activePuzzleNumber,
                                onTabSelected = { tab ->
                                    if (!isZoomedOut && !isPinching) {
                                        coroutineScope.launch {
                                            horizontalPagerState.animateScrollToPage(tab.ordinal)
                                        }
                                    }
                                },
                                onScrollToToday = {
                                    if (!isZoomedOut && !isPinching) {
                                        coroutineScope.launch {
                                            verticalPagerState.animateScrollToPage(0)
                                        }
                                    }
                                },
                                onScrollToNextUnfinished = {
                                    if (!isZoomedOut && !isPinching) {
                                        coroutineScope.launch {
                                            val targetDate = if (selectedTab == GameTab.WORDLE) {
                                                wordleViewModel.findNextUnfinishedDate(activeDate)
                                            } else {
                                                connectionsViewModel.findNextUnfinishedDate(activeDate)
                                            }
                                            val targetPage = (today.toEpochDay() - targetDate.toEpochDay()).toInt().coerceIn(0, 364)
                                            verticalPagerState.animateScrollToPage(targetPage)
                                        }
                                    }
                                },
                                onOpenStats = {
                                    if (!isZoomedOut && !isPinching) {
                                        if (selectedTab == GameTab.WORDLE) {
                                            wordleViewModel.showStats(activeDate)
                                        } else {
                                            connectionsViewModel.showStats(activeDate)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .graphicsLayer {
                                        alpha = headerAndKeyboardAlpha
                                    }
                            )

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                VerticalPager(
                                    state = verticalPagerState,
                                    userScrollEnabled = !isZoomedOut && !isPinching,
                                    modifier = Modifier.fillMaxSize()
                                ) { datePageIndex ->
                                    val pageDate = remember(datePageIndex) {
                                        today.minusDays(datePageIndex.toLong())
                                    }

                                    val pageHorizontalState = if (datePageIndex == verticalPagerState.currentPage) {
                                        horizontalPagerState
                                    } else {
                                        rememberPagerState(initialPage = horizontalPagerState.currentPage) { 2 }
                                    }

                                    HorizontalPager(
                                        state = pageHorizontalState,
                                        userScrollEnabled = !isZoomedOut && !isPinching,
                                        modifier = Modifier.fillMaxSize()
                                    ) { tabIndex ->
                                        val pageTab = GameTab.values()[tabIndex]
                                        val reportBoardCoords: (LayoutCoordinates) -> Unit = { boardCoords ->
                                            val rootCoords = interactiveRootCoords
                                            if (rootCoords != null && rootCoords.isAttached && boardCoords.isAttached) {
                                                val bounds = rootCoords.localBoundingBoxOf(boardCoords, clipBounds = false)
                                                if (bounds.width > 0f && bounds.height > 0f) {
                                                    liveBoardBoundsMap[pageDate to pageTab] = bounds
                                                    if (pageDate == activeDate && pageTab == selectedTab && bounds != measuredLiveBoardRect) {
                                                        measuredLiveBoardRect = bounds
                                                    }
                                                }
                                            }
                                        }
                                        when (pageTab) {
                                            GameTab.WORDLE -> WordleScreen(
                                                date = pageDate,
                                                viewModel = wordleViewModel,
                                                onBoardMeasured = reportBoardCoords
                                            )
                                            GameTab.CONNECTIONS -> ConnectionsScreen(
                                                date = pageDate,
                                                viewModel = connectionsViewModel,
                                                onBoardMeasured = reportBoardCoords
                                            )
                                        }
                                    }
                                }

                                // Fixed bottom Wordle Keyboard that stays stationary during vertical scroll
                                // and smoothly slides/fades away on Connections or spatial zoom-out
                                var keyboardHeightPx by remember { mutableFloatStateOf(0f) }

                                WordleKeyboard(
                                    letterStatusMap = activeWordleState.getLetterStatusMap(),
                                    onKeyTyped = {
                                        if (!isZoomedOut && !isPinching) {
                                            wordleViewModel.onKeyTyped(activeDate, it)
                                        }
                                    },
                                    onBackspace = {
                                        if (!isZoomedOut && !isPinching) {
                                            wordleViewModel.onBackspace(activeDate)
                                        }
                                    },
                                    onSubmit = {
                                        if (!isZoomedOut && !isPinching) {
                                            wordleViewModel.onSubmitGuess(activeDate)
                                        }
                                    },
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .onGloballyPositioned { coordinates ->
                                            if (coordinates.size.height > 0) {
                                                keyboardHeightPx = coordinates.size.height.toFloat()
                                            }
                                        }
                                        .graphicsLayer {
                                            val slideDistance = if (keyboardHeightPx > 0f) keyboardHeightPx + 100f else 1000f
                                            translationY = slideDistance * horizontalProgress
                                            alpha = headerAndKeyboardAlpha
                                        }
                                        .padding(bottom = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

