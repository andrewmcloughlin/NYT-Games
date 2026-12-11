package com.example.ui.overview

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.GameTab
import com.example.ui.connections.ConnectionsDaySummary
import com.example.ui.theme.ConnectionsBlue
import com.example.ui.theme.ConnectionsGreen
import com.example.ui.theme.ConnectionsMistakeDot
import com.example.ui.theme.ConnectionsPurple
import com.example.ui.theme.ConnectionsTileBg
import com.example.ui.theme.ConnectionsTileBorder
import com.example.ui.theme.ConnectionsTileDarkBg
import com.example.ui.theme.ConnectionsTileDarkBorder
import com.example.ui.theme.ConnectionsYellow
import com.example.ui.theme.NytBorderDark
import com.example.ui.theme.NytBorderLight
import com.example.ui.theme.NytLightSurface
import com.example.ui.theme.WordleGrayDark
import com.example.ui.theme.WordleGrayLight
import com.example.ui.theme.WordleGreen
import com.example.ui.theme.WordleYellow
import com.example.ui.wordle.LetterEvaluation
import com.example.ui.wordle.WordleDaySummary
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DayHeaderFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d")
private val PastYearHeaderFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

@Composable
fun PuzzleHistoryOverview(
    listState: LazyListState,
    wordleSummaries: Map<LocalDate, WordleDaySummary>,
    connectionsSummaries: Map<LocalDate, ConnectionsDaySummary>,
    activeDate: LocalDate,
    activeTab: GameTab,
    getWordlePuzzleNumber: (LocalDate) -> Int,
    onSelectGame: (LocalDate, GameTab) -> Unit,
    modifier: Modifier = Modifier,
    daysCount: Int = 365,
    today: LocalDate = LocalDate.now(),
    containerColor: Color = MaterialTheme.colorScheme.background,
    onCardPositioned: (LocalDate, GameTab, Rect) -> Unit = { _, _, _ -> },
    onGridPositioned: (LocalDate, GameTab, Rect) -> Unit = { _, _, _ -> },
    onRowDisposed: (LocalDate) -> Unit = {}
) {
    var overviewCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = containerColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { overviewCoordinates = it }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .fillMaxHeight()
                        .testTag("puzzle_history_overview_grid"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        count = daysCount,
                        key = { index -> today.minusDays(index.toLong()).toString() }
                    ) { index ->
                        val date = remember(today, index) { today.minusDays(index.toLong()) }
                        val wordleSummary = wordleSummaries[date]
                        val connectionsSummary = connectionsSummaries[date]
                        val wordlePuzzleNumber = remember(date, wordleSummary) {
                            wordleSummary?.puzzleNumber ?: getWordlePuzzleNumber(date)
                        }

                        DisposableEffect(date) {
                            onDispose { onRowDisposed(date) }
                        }

                        OverviewDayRow(
                            date = date,
                            today = today,
                            wordlePuzzleNumber = wordlePuzzleNumber,
                            wordleSummary = wordleSummary,
                            connectionsSummary = connectionsSummary,
                            isWordleSelected = date == activeDate && activeTab == GameTab.WORDLE,
                            isConnectionsSelected = date == activeDate && activeTab == GameTab.CONNECTIONS,
                            onSelectGame = onSelectGame,
                            getOverviewCoordinates = { overviewCoordinates },
                            onCardPositioned = onCardPositioned,
                            onGridPositioned = onGridPositioned
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewDayRow(
    date: LocalDate,
    today: LocalDate,
    wordlePuzzleNumber: Int,
    wordleSummary: WordleDaySummary?,
    connectionsSummary: ConnectionsDaySummary?,
    isWordleSelected: Boolean,
    isConnectionsSelected: Boolean,
    onSelectGame: (LocalDate, GameTab) -> Unit,
    getOverviewCoordinates: () -> LayoutCoordinates?,
    onCardPositioned: (LocalDate, GameTab, Rect) -> Unit,
    onGridPositioned: (LocalDate, GameTab, Rect) -> Unit
) {
    val dateLabel = remember(date, today) {
        when (date) {
            today -> "Today · ${date.format(DayHeaderFormatter)}"
            today.minusDays(1) -> "Yesterday · ${date.format(DayHeaderFormatter)}"
            else -> if (date.year == today.year) {
                date.format(DayHeaderFormatter)
            } else {
                date.format(PastYearHeaderFormatter)
            }
        }
    }

    val wordleSolved = wordleSummary?.isSolved == true
    val connectionsSolved = connectionsSummary?.isSolved == true
    val completedCount = (if (wordleSolved) 1 else 0) + (if (connectionsSolved) 1 else 0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("overview_day_row_$date")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 0.2.sp
                ),
                color = if (isWordleSelected || isConnectionsSelected) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.78f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (completedCount > 0) {
                Text(
                    text = "$completedCount/2 solved",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    ),
                    color = WordleGreen
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WordleMiniCard(
                date = date,
                puzzleNumber = wordlePuzzleNumber,
                summary = wordleSummary,
                isSelected = isWordleSelected,
                onClick = { onSelectGame(date, GameTab.WORDLE) },
                onGridMeasured = { gridCoords ->
                    val rootCoords = getOverviewCoordinates()
                    if (rootCoords != null && rootCoords.isAttached && gridCoords.isAttached) {
                        val bounds = rootCoords.localBoundingBoxOf(gridCoords, clipBounds = false)
                        if (bounds.width > 0f && bounds.height > 0f) {
                            onGridPositioned(date, GameTab.WORDLE, bounds)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { cardCoords ->
                        val rootCoords = getOverviewCoordinates()
                        if (rootCoords != null && rootCoords.isAttached && cardCoords.isAttached) {
                            val bounds = rootCoords.localBoundingBoxOf(cardCoords, clipBounds = false)
                            if (bounds.width > 0f && bounds.height > 0f) {
                                onCardPositioned(date, GameTab.WORDLE, bounds)
                            }
                        }
                    }
            )

            ConnectionsMiniCard(
                date = date,
                summary = connectionsSummary,
                isSelected = isConnectionsSelected,
                onClick = { onSelectGame(date, GameTab.CONNECTIONS) },
                onGridMeasured = { gridCoords ->
                    val rootCoords = getOverviewCoordinates()
                    if (rootCoords != null && rootCoords.isAttached && gridCoords.isAttached) {
                        val bounds = rootCoords.localBoundingBoxOf(gridCoords, clipBounds = false)
                        if (bounds.width > 0f && bounds.height > 0f) {
                            onGridPositioned(date, GameTab.CONNECTIONS, bounds)
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { cardCoords ->
                        val rootCoords = getOverviewCoordinates()
                        if (rootCoords != null && rootCoords.isAttached && cardCoords.isAttached) {
                            val bounds = rootCoords.localBoundingBoxOf(cardCoords, clipBounds = false)
                            if (bounds.width > 0f && bounds.height > 0f) {
                                onCardPositioned(date, GameTab.CONNECTIONS, bounds)
                            }
                        }
                    }
            )
        }
    }
}

@Composable
private fun WordleMiniCard(
    date: LocalDate,
    puzzleNumber: Int,
    summary: WordleDaySummary?,
    isSelected: Boolean,
    onClick: () -> Unit,
    onGridMeasured: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val hasAttempts = summary != null && (summary.evaluatedRows.isNotEmpty() || summary.isGameOver)

    val cardBg = if (isDark) {
        MaterialTheme.colorScheme.surface
    } else {
        if (hasAttempts) MaterialTheme.colorScheme.background else NytLightSurface.copy(alpha = 0.45f)
    }

    val emptyCellBg = if (isDark) {
        MaterialTheme.colorScheme.background.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.background.copy(alpha = 0.75f)
    }
    val emptyCellBorder = if (isDark) {
        NytBorderDark.copy(alpha = if (hasAttempts) 0.75f else 0.45f)
    } else {
        NytBorderLight.copy(alpha = if (hasAttempts) 0.9f else 0.55f)
    }

    val statusText = when {
        summary?.isSolved == true -> "${summary.evaluatedRows.size}/6"
        summary?.isGameOver == true -> "X/6"
        summary != null && summary.evaluatedRows.isNotEmpty() -> "${summary.evaluatedRows.size}/6"
        else -> "#$puzzleNumber"
    }

    val statusColor = when {
        summary?.isSolved == true -> WordleGreen
        summary?.isGameOver == true -> MaterialTheme.colorScheme.error
        summary != null && summary.evaluatedRows.isNotEmpty() -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
    }

    val cardDescription = when {
        summary?.isSolved == true -> "Wordle for $date, solved in ${summary.evaluatedRows.size} of 6"
        summary?.isGameOver == true -> "Wordle for $date, missed"
        summary != null && summary.evaluatedRows.isNotEmpty() -> "Wordle for $date, ${summary.evaluatedRows.size} of 6 guesses"
        else -> "Wordle for $date, unplayed"
    }

    Surface(
        modifier = modifier
            .height(154.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Open Wordle",
                onClick = onClick
            )
            .semantics { contentDescription = cardDescription }
            .testTag("overview_wordle_card_$date"),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = if (hasAttempts) 0.75f else 0.35f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "WORDLE",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (hasAttempts) 0.9f else 0.55f)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    ),
                    color = statusColor
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier = Modifier.onGloballyPositioned(onGridMeasured),
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                for (rowIdx in 0 until 6) {
                    val rowEvals = summary?.evaluatedRows?.getOrNull(rowIdx)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        for (colIdx in 0 until 5) {
                            val eval = rowEvals?.getOrNull(colIdx)
                            val cellColor = when (eval) {
                                LetterEvaluation.CORRECT -> WordleGreen
                                LetterEvaluation.PRESENT -> WordleYellow
                                LetterEvaluation.ABSENT -> if (isDark) WordleGrayDark else WordleGrayLight
                                else -> null
                            }
                            if (cellColor != null) {
                                Box(
                                    modifier = Modifier
                                        .size(13.5.dp)
                                        .clip(RoundedCornerShape(2.5.dp))
                                        .background(cellColor)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(13.5.dp)
                                        .clip(RoundedCornerShape(2.5.dp))
                                        .background(emptyCellBg)
                                        .border(1.dp, emptyCellBorder, RoundedCornerShape(2.5.dp))
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ConnectionsMiniCard(
    date: LocalDate,
    summary: ConnectionsDaySummary?,
    isSelected: Boolean,
    onClick: () -> Unit,
    onGridMeasured: (LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val hasAttempts = summary != null && summary.guessRows.isNotEmpty()

    val cardBg = if (isDark) {
        MaterialTheme.colorScheme.surface
    } else {
        if (hasAttempts) MaterialTheme.colorScheme.background else NytLightSurface.copy(alpha = 0.45f)
    }

    val mutedSquareBg = if (isDark) {
        ConnectionsTileDarkBg.copy(alpha = if (hasAttempts) 0.8f else 0.55f)
    } else {
        ConnectionsTileBg.copy(alpha = if (hasAttempts) 0.9f else 0.65f)
    }
    val mutedSquareBorder = if (isDark) {
        ConnectionsTileDarkBorder.copy(alpha = 0.85f)
    } else {
        ConnectionsTileBorder.copy(alpha = if (hasAttempts) 0.9f else 0.55f)
    }

    val cardDescription = when {
        summary?.isSolved == true -> "Connections for $date, solved"
        summary?.isGameOver == true -> "Connections for $date, out of mistakes"
        hasAttempts -> "Connections for $date, ${summary!!.solvedCount} of 4 categories solved"
        else -> "Connections for $date, unplayed"
    }

    Surface(
        modifier = modifier
            .height(154.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                role = Role.Button,
                onClickLabel = "Open Connections",
                onClick = onClick
            )
            .semantics { contentDescription = cardDescription }
            .testTag("overview_connections_card_$date"),
        shape = RoundedCornerShape(14.dp),
        color = cardBg,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = if (hasAttempts) 0.75f else 0.35f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "CONNECTIONS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (hasAttempts) 0.9f else 0.55f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                when {
                    summary?.isSolved == true -> {
                        Text(
                            text = "Solved",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = WordleGreen
                        )
                    }
                    summary?.isGameOver == true -> {
                        Text(
                            text = "0 left",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    hasAttempts -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val remainingDots = summary!!.mistakesRemaining.coerceIn(0, 4)
                            for (i in 0 until remainingDots) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(ConnectionsMistakeDot)
                                )
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = "4×4",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            if (!hasAttempts) {
                // Muted 4x4 empty grid for unplayed games
                ConnectionsMiniBlockGrid(
                    playedRows = emptyList(),
                    trailingMutedRows = 4,
                    mutedSquareBg = mutedSquareBg,
                    mutedSquareBorder = mutedSquareBorder,
                    modifier = Modifier.onGloballyPositioned(onGridMeasured)
                )
            } else {
                val activeSummary = summary!!
                val remainingCategories = if (!activeSummary.isSolved && !activeSummary.isGameOver) {
                    (4 - activeSummary.solvedCount).coerceIn(0, 4)
                } else {
                    0
                }
                // Keep partial preview tidy while showing every live guess attempt
                val trailingMuted = if (activeSummary.guessRows.size + remainingCategories <= 6) {
                    remainingCategories
                } else {
                    (6 - activeSummary.guessRows.size).coerceAtLeast(0)
                }
                ConnectionsMiniBlockGrid(
                    playedRows = activeSummary.guessRows,
                    trailingMutedRows = trailingMuted,
                    mutedSquareBg = mutedSquareBg,
                    mutedSquareBorder = mutedSquareBorder,
                    modifier = Modifier.onGloballyPositioned(onGridMeasured)
                )
            }

            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun ConnectionsMiniBlockGrid(
    playedRows: List<List<Int>>,
    trailingMutedRows: Int,
    mutedSquareBg: Color,
    mutedSquareBorder: Color,
    modifier: Modifier = Modifier
) {
    val totalRows = (playedRows.size + trailingMutedRows).coerceAtLeast(1)
    val squareSize: Dp
    val rowGap: Dp
    val cornerRadius: Dp
    when {
        totalRows <= 4 -> {
            squareSize = 16.5.dp
            rowGap = 4.dp
            cornerRadius = 3.5.dp
        }
        totalRows <= 6 -> {
            squareSize = 13.dp
            rowGap = 3.dp
            cornerRadius = 2.5.dp
        }
        else -> {
            squareSize = 10.5.dp
            rowGap = 2.dp
            cornerRadius = 2.dp
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(rowGap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (row in playedRows) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (col in 0 until 4) {
                    val level = row.getOrNull(col) ?: 0
                    Box(
                        modifier = Modifier
                            .size(squareSize)
                            .clip(RoundedCornerShape(cornerRadius))
                            .background(connectionsCategoryColor(level))
                    )
                }
            }
        }

        repeat(trailingMutedRows) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .size(squareSize)
                            .clip(RoundedCornerShape(cornerRadius))
                            .background(mutedSquareBg)
                            .border(1.dp, mutedSquareBorder, RoundedCornerShape(cornerRadius))
                    )
                }
            }
        }
    }
}

private fun connectionsCategoryColor(level: Int): Color = when (level) {
    0 -> ConnectionsYellow
    1 -> ConnectionsGreen
    2 -> ConnectionsBlue
    3 -> ConnectionsPurple
    else -> ConnectionsYellow
}
