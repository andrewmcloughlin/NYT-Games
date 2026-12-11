package com.example.ui.connections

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ArchiveDialog
import com.example.ui.components.DefinitionDialog
import com.example.ui.components.GameTab
import com.example.ui.components.HelpDialog
import com.example.ui.components.ShareCard
import com.example.ui.components.StatsDialog
import com.example.ui.components.StatsTab
import com.example.ui.util.ShareUtils

import java.time.LocalDate

@Composable
fun ConnectionsScreen(
    date: LocalDate,
    viewModel: ConnectionsViewModel,
    modifier: Modifier = Modifier,
    onBoardMeasured: (LayoutCoordinates) -> Unit = {}
) {
    val uiState by viewModel.getUiState(date).collectAsState()

    uiState.definitionWord?.let { word ->
        DefinitionDialog(
            word = word,
            onDismiss = { viewModel.hideDefinition(date) }
        )
    }

    if (uiState.showStatsDialog) {
        StatsDialog(
            stats = uiState.stats,
            onDismiss = { viewModel.hideStats(date) },
            shareText = if (uiState.isSolved || uiState.isGameOver) ShareUtils.generateConnectionsShareText(uiState) else null,
            initialTab = StatsTab.CONNECTIONS
        )
    }

    if (uiState.showHelpDialog) {
        HelpDialog(
            selectedTab = GameTab.CONNECTIONS,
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
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (uiState.solvedCategories.isNotEmpty()) {
                                Modifier.onGloballyPositioned(onBoardMeasured)
                            } else {
                                Modifier
                            }
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Solved Categories Banners
                    uiState.solvedCategories.forEach { category ->
                        ConnectionsSolvedCategoryBanner(
                            category = category,
                            onWordClick = { word -> viewModel.showDefinition(date, word) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Message Banner
                    Column(
                        modifier = Modifier
                            .height(36.dp)
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        this.AnimatedVisibility(
                            visible = uiState.messageBanner != null,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            uiState.messageBanner?.let { msg ->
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

                    Spacer(modifier = Modifier.height(8.dp))

                    // Active Word Tile Grid
                    if (uiState.currentBoardWords.isNotEmpty()) {
                        ConnectionsGrid(
                            words = uiState.currentBoardWords,
                            selectedWords = uiState.selectedWords,
                            onTileClick = { viewModel.onTileClicked(date, it) },
                            onSwapPositions = { from, to -> viewModel.swapTilePositions(date, from, to) },
                            onTileLongClick = { word -> viewModel.showDefinition(date, word) },
                            modifier = if (uiState.solvedCategories.isEmpty()) {
                                Modifier.onGloballyPositioned(onBoardMeasured)
                            } else {
                                Modifier
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Controls Bar
                if (!uiState.isSolved && !uiState.isGameOver) {
                    ConnectionsControls(
                        mistakesRemaining = uiState.mistakesRemaining,
                        selectedCount = uiState.selectedWords.size,
                        onShuffle = { viewModel.shuffleBoard(date) },
                        onDeselectAll = { viewModel.deselectAll(date) },
                        onSubmit = { viewModel.submitSelection(date) }
                    )
                } else {
                    ShareCard(
                        shareText = ShareUtils.generateConnectionsShareText(uiState)
                    )
                }
            }
        }
    }
}
