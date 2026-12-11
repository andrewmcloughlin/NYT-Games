package com.example

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ConnectionsGameEntity
import com.example.data.local.WordleGameEntity
import com.example.data.repository.ConnectionsCategoryDomain
import com.example.data.repository.ConnectionsRepository
import com.example.data.remote.NytGamesApi
import com.example.ui.components.GameTab
import com.example.ui.connections.ConnectionsDaySummary
import com.example.ui.connections.ConnectionsViewModel
import com.example.ui.overview.PuzzleHistoryOverview
import com.example.ui.theme.TNYNYTTheme
import com.example.ui.wordle.LetterEvaluation
import com.example.ui.wordle.WordleDaySummary
import com.example.ui.wordle.WordleViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PuzzleHistoryOverviewTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `wordle and connections reactive summaries reflect unplayed partial and solved states`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = AppDatabase.getDatabase(app)
        val dao = db.gameDao()
        val connectionsRepo = ConnectionsRepository(dao, NytGamesApi.create())

        val partialDate = LocalDate.of(2026, 9, 10)
        val solvedDate = LocalDate.of(2026, 9, 9)
        val unplayedDate = LocalDate.of(2026, 9, 8)

        runBlocking {
            dao.insertOrUpdateWordleGame(
                WordleGameEntity(
                    date = partialDate.toString(),
                    targetWord = "CRANE",
                    guessesJson = "[\"STARE\"]",
                    isSolved = false,
                    isGameOver = false
                )
            )
            dao.insertOrUpdateWordleGame(
                WordleGameEntity(
                    date = solvedDate.toString(),
                    targetWord = "SLATE",
                    guessesJson = "[\"CRANE\",\"SLATE\"]",
                    isSolved = true,
                    isGameOver = true
                )
            )

            val categories = listOf(
                ConnectionsCategoryDomain("YELLOW", listOf("A1", "A2", "A3", "A4"), 0),
                ConnectionsCategoryDomain("GREEN", listOf("B1", "B2", "B3", "B4"), 1),
                ConnectionsCategoryDomain("BLUE", listOf("C1", "C2", "C3", "C4"), 2),
                ConnectionsCategoryDomain("PURPLE", listOf("D1", "D2", "D3", "D4"), 3)
            )
            dao.insertOrUpdateConnectionsGame(
                ConnectionsGameEntity(
                    date = partialDate.toString(),
                    puzzleId = 900,
                    categoriesJson = connectionsRepo.serializeCategories(categories),
                    currentBoardStateJson = connectionsRepo.serializeStringList(
                        listOf("B1", "B2", "B3", "B4", "C1", "C2", "C3", "C4", "D1", "D2", "D3", "D4")
                    ),
                    solvedCategoryTitlesJson = connectionsRepo.serializeStringList(listOf("YELLOW")),
                    mistakesRemaining = 3,
                    isSolved = false,
                    isGameOver = false,
                    guessHistoryJson = connectionsRepo.serializeGuessHistory(
                        listOf(
                            listOf("A1", "A2", "A3", "B1"),
                            listOf("A1", "A2", "A3", "A4")
                        )
                    )
                )
            )
        }

        val wordleVm = WordleViewModel(app)
        val connectionsVm = ConnectionsViewModel(app)
        testDispatcher.scheduler.advanceUntilIdle()

        val wordleMap = wordleVm.wordleSummaries.first { it.containsKey(partialDate) && it.containsKey(solvedDate) }
        assertNull(wordleMap[unplayedDate])

        val partialWordle = wordleMap[partialDate]
        assertNotNull(partialWordle)
        assertEquals(1, partialWordle!!.evaluatedRows.size)
        assertEquals(
            listOf(
                LetterEvaluation.ABSENT,  // S
                LetterEvaluation.ABSENT,  // T
                LetterEvaluation.CORRECT, // A
                LetterEvaluation.PRESENT, // R
                LetterEvaluation.CORRECT  // E
            ),
            partialWordle.evaluatedRows.first()
        )
        assertEquals(false, partialWordle.isSolved)

        val solvedWordle = wordleMap[solvedDate]
        assertNotNull(solvedWordle)
        assertEquals(2, solvedWordle!!.evaluatedRows.size)
        assertEquals(true, solvedWordle.isSolved)

        val connectionsMap = connectionsVm.connectionsSummaries.first { it.containsKey(partialDate) }
        assertNull(connectionsMap[unplayedDate])
        val partialConnections = connectionsMap[partialDate]
        assertNotNull(partialConnections)
        assertEquals(listOf(listOf(0, 0, 0, 1), listOf(0, 0, 0, 0)), partialConnections!!.guessRows)
        assertEquals(1, partialConnections.solvedCount)
        assertEquals(3, partialConnections.mistakesRemaining)
        assertEquals(false, partialConnections.isSolved)
    }

    @Test
    fun `overview grid renders emoji cards without letters and routes taps to selected game and date`() {
        val today = LocalDate.of(2026, 12, 11)
        val yesterday = today.minusDays(1)
        var selectedTarget: Pair<LocalDate, GameTab>? = null

        val wordleSummaries = mapOf(
            today to WordleDaySummary(
                date = today,
                puzzleNumber = 1800,
                evaluatedRows = listOf(
                    listOf(
                        LetterEvaluation.ABSENT,
                        LetterEvaluation.PRESENT,
                        LetterEvaluation.CORRECT,
                        LetterEvaluation.ABSENT,
                        LetterEvaluation.CORRECT
                    )
                ),
                isSolved = false,
                isGameOver = false
            )
        )
        val connectionsSummaries = mapOf(
            yesterday to ConnectionsDaySummary(
                date = yesterday,
                puzzleId = 750,
                guessRows = listOf(
                    listOf(0, 0, 0, 0),
                    listOf(1, 1, 1, 1),
                    listOf(2, 2, 2, 2),
                    listOf(3, 3, 3, 3)
                ),
                solvedCount = 4,
                mistakesRemaining = 4,
                isSolved = true,
                isGameOver = true
            )
        )

        val reportedBounds = mutableMapOf<Pair<LocalDate, GameTab>, androidx.compose.ui.geometry.Rect>()
        val reportedGridBounds = mutableMapOf<Pair<LocalDate, GameTab>, androidx.compose.ui.geometry.Rect>()

        composeRule.setContent {
            TNYNYTTheme {
                val listState = rememberLazyListState()
                PuzzleHistoryOverview(
                    listState = listState,
                    wordleSummaries = wordleSummaries,
                    connectionsSummaries = connectionsSummaries,
                    activeDate = today,
                    activeTab = GameTab.WORDLE,
                    getWordlePuzzleNumber = { 1800 },
                    onCardPositioned = { date, tab, bounds ->
                        reportedBounds[date to tab] = bounds
                    },
                    onGridPositioned = { date, tab, bounds ->
                        reportedGridBounds[date to tab] = bounds
                    },
                    onSelectGame = { date, tab -> selectedTarget = date to tab },
                    today = today
                )
            }
        }

        composeRule.onNodeWithTag("puzzle_history_overview_grid").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_wordle_card_$today").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_connections_card_$today").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_wordle_card_$yesterday").assertIsDisplayed()
        composeRule.onNodeWithTag("overview_connections_card_$yesterday").assertIsDisplayed()
        composeRule.onNodeWithText("1/6").assertIsDisplayed()
        composeRule.onNodeWithText("Solved").assertIsDisplayed()

        val todayWordleBounds = reportedBounds[today to GameTab.WORDLE]
        val todayConnectionsBounds = reportedBounds[today to GameTab.CONNECTIONS]
        val todayWordleGrid = reportedGridBounds[today to GameTab.WORDLE]
        val todayConnectionsGrid = reportedGridBounds[today to GameTab.CONNECTIONS]
        assertNotNull(todayWordleBounds)
        assertNotNull(todayConnectionsBounds)
        assertNotNull(todayWordleGrid)
        assertNotNull(todayConnectionsGrid)
        assertTrue(todayWordleBounds!!.width > 0f && todayWordleBounds.height > 0f)
        assertTrue(todayConnectionsBounds!!.left > todayWordleBounds.right)
        assertTrue(todayWordleGrid!!.left >= todayWordleBounds.left && todayWordleGrid.right <= todayWordleBounds.right)
        assertTrue(todayWordleGrid.top >= todayWordleBounds.top && todayWordleGrid.bottom <= todayWordleBounds.bottom)
        assertTrue(todayConnectionsGrid!!.left >= todayConnectionsBounds.left && todayConnectionsGrid.right <= todayConnectionsBounds.right)

        // Top headers and keyboard must not be shown inside overview grid
        composeRule.onNodeWithTag("stats_button").assertDoesNotExist()
        composeRule.onNodeWithTag("wordle_tab").assertDoesNotExist()

        composeRule.onNodeWithTag("overview_connections_card_$yesterday").performClick()
        assertEquals(yesterday to GameTab.CONNECTIONS, selectedTarget)

        composeRule.onNodeWithTag("overview_wordle_card_$today").performClick()
        assertEquals(today to GameTab.WORDLE, selectedTarget)
    }
}
