package com.example.ui.wordle

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ArchiveDialog
import com.example.ui.components.GameTab
import com.example.ui.components.HelpDialog
import com.example.ui.components.ShareCard
import com.example.ui.components.StatsDialog
import com.example.ui.components.StatsTab
import com.example.ui.util.ShareUtils

import java.time.LocalDate

@Composable
fun WordleScreen(
    date: LocalDate,
    viewModel: WordleViewModel,
    modifier: Modifier = Modifier,
    onBoardMeasured: (LayoutCoordinates) -> Unit = {}
) {
    val uiState by viewModel.getUiState(date).collectAsState()

    if (uiState.showStatsDialog) {
        StatsDialog(
            stats = uiState.stats,
            onDismiss = { viewModel.hideStats(date) },
            shareText = if (uiState.gameStatus != GameStatus.IN_PROGRESS) ShareUtils.generateWordleShareText(uiState) else null,
            initialTab = StatsTab.WORDLE
        )
    }

    if (uiState.showHelpDialog) {
        HelpDialog(
            selectedTab = GameTab.WORDLE,
            onDismiss = { viewModel.hideHelp(date) }
        )
    }

    if (uiState.showArchiveDialog) {
        ArchiveDialog(
            currentDate = uiState.selectedDate,
            onDateSelected = { viewModel.loadDate(it) },
            onDismiss = { viewModel.hideArchive(date) }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (uiState.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Error / Banner message pop-up
                val bannerText = when {
                    uiState.errorMessage != null -> uiState.errorMessage
                    uiState.gameStatus == GameStatus.WON -> "Splendid! Answer: ${uiState.targetWord}"
                    uiState.gameStatus == GameStatus.LOST -> "Game Over! Solution: ${uiState.targetWord}"
                    else -> null
                }

                Column(
                    modifier = Modifier
                        .height(36.dp)
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    this.AnimatedVisibility(
                        visible = bannerText != null,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        bannerText?.let { msg ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(MaterialTheme.colorScheme.onSurface)
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.surface
                                )
                            }
                        }
                    }
                }

                // Main 6x5 Grid
                WordleGrid(
                    guesses = uiState.guesses,
                    currentInput = uiState.currentInput,
                    gameStatus = uiState.gameStatus,
                    targetWord = uiState.targetWord,
                    evaluateGuess = { uiState.evaluateGuess(it) },
                    selectedColIndex = uiState.selectedColIndex,
                    validationFeedback = uiState.validationFeedback,
                    onActiveTileClick = { colIndex -> viewModel.onActiveTileClicked(date, colIndex) },
                    modifier = Modifier.onGloballyPositioned(onBoardMeasured)
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (uiState.gameStatus != GameStatus.IN_PROGRESS) {
                    ShareCard(
                        shareText = ShareUtils.generateWordleShareText(uiState),
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Reserved space for the bottom-fixed keyboard
                Spacer(modifier = Modifier.height(220.dp))
            }
        }
    }
}
