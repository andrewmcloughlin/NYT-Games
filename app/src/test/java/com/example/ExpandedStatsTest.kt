package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ConnectionsGameEntity
import com.example.data.local.UserStatsEntity
import com.example.data.local.WordleGameEntity
import com.example.data.repository.ConnectionsCategoryDomain
import com.example.data.repository.DailyActivityPoint
import com.example.data.repository.DailyCompletionStatus
import com.example.data.repository.LetterAccuracyStats
import com.example.data.repository.UserStats
import com.example.data.repository.UserStatsRepository
import com.example.data.repository.WeekdayStat
import com.example.data.repository.WordleStarterStat
import com.example.ui.components.StatsDialog
import com.example.ui.components.StatsTab
import com.example.ui.theme.TNYNYTTheme
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExpandedStatsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )
    private val categoryListAdapter = moshi.adapter<List<ConnectionsCategoryDomain>>(
        Types.newParameterizedType(List::class.java, ConnectionsCategoryDomain::class.java)
    )
    private val guessHistoryAdapter = moshi.adapter<List<List<String>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(List::class.java, String::class.java)
        )
    )

    private fun createRepo(): UserStatsRepository {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        return UserStatsRepository(AppDatabase.getDatabase(app).gameDao(), moshi)
    }

    @Test
    fun `computeStats aggregates wordle starters letter accuracy clutch saves and quick solves`() {
        val repo = createRepo()
        val wordleGames = listOf(
            // Game 1: STARE vs CRANE (A green, R yellow, E green -> 3 hits), won in 2 (quick solve)
            WordleGameEntity(
                date = "2026-12-01",
                targetWord = "CRANE",
                guessesJson = stringListAdapter.toJson(listOf("STARE", "CRANE")),
                isSolved = true,
                isGameOver = true
            ),
            // Game 2: STARE vs BRICK (R yellow -> 1 hit), won in 6 (clutch save)
            WordleGameEntity(
                date = "2026-12-02",
                targetWord = "BRICK",
                guessesJson = stringListAdapter.toJson(
                    listOf("STARE", "PLUMB", "DOUGH", "FLICK", "TRICK", "BRICK")
                ),
                isSolved = true,
                isGameOver = true
            ),
            // Game 3: Lost in 6
            WordleGameEntity(
                date = "2026-12-03",
                targetWord = "MANGO",
                guessesJson = stringListAdapter.toJson(
                    listOf("CRANE", "LATER", "PANSY", "BANDS", "FANGS", "WANGS")
                ),
                isSolved = false,
                isGameOver = true
            )
        )

        val stats = repo.computeStats(
            entity = UserStatsEntity(),
            wordleGames = wordleGames,
            connectionsGames = emptyList(),
            today = LocalDate.of(2026, 12, 3)
        )

        assertEquals(3, stats.wordlePlayed)
        assertEquals(2, stats.wordleWins)
        assertEquals(4.0f, stats.wordleAverageGuesses, 0.01f)
        assertEquals(1, stats.wordleQuickSolves)
        assertEquals(1, stats.wordleClutchSaves)
        assertEquals(listOf(0, 1, 0, 0, 0, 1), stats.wordleGuessDistribution)

        val topStarter = stats.wordleStarterStats.firstOrNull()
        assertNotNull(topStarter)
        assertEquals("STARE", topStarter?.word)
        assertEquals(2, topStarter?.playedCount)
        assertEquals(2.0f, topStarter?.avgOpeningHits ?: 0f, 0.01f)
        assertEquals(4.0f, topStarter?.avgGuessesWhenWon ?: 0f, 0.01f)

        // 14 guesses total * 5 letters = 70 tiles evaluated
        assertEquals(70, stats.wordleLetterAccuracy.total)
    }

    @Test
    fun `computeStats aggregates connections mistakes one-away purple-first reverse-rainbow and guards loss reveal`() {
        val repo = createRepo()
        val categories = listOf(
            ConnectionsCategoryDomain("YELLOW", listOf("Y1", "Y2", "Y3", "Y4"), 0),
            ConnectionsCategoryDomain("GREEN", listOf("G1", "G2", "G3", "G4"), 1),
            ConnectionsCategoryDomain("BLUE", listOf("B1", "B2", "B3", "B4"), 2),
            ConnectionsCategoryDomain("PURPLE", listOf("P1", "P2", "P3", "P4"), 3)
        )
        val categoriesJson = categoryListAdapter.toJson(categories)

        val connectionsGames = listOf(
            // Game 1: 1 one-away miss, then Purple -> Blue -> Green -> Yellow (Reverse Rainbow + Purple First)
            ConnectionsGameEntity(
                date = "2026-12-01",
                puzzleId = 1001,
                categoriesJson = categoriesJson,
                currentBoardStateJson = "[]",
                solvedCategoryTitlesJson = stringListAdapter.toJson(listOf("PURPLE", "BLUE", "GREEN", "YELLOW")),
                guessHistoryJson = guessHistoryAdapter.toJson(
                    listOf(
                        listOf("P1", "P2", "P3", "Y1"), // one away from Purple
                        listOf("P1", "P2", "P3", "P4"),
                        listOf("B1", "B2", "B3", "B4"),
                        listOf("G1", "G2", "G3", "G4"),
                        listOf("Y1", "Y2", "Y3", "Y4")
                    )
                ),
                mistakesRemaining = 3,
                isSolved = true,
                isGameOver = true
            ),
            // Game 2: Perfect win, Yellow first
            ConnectionsGameEntity(
                date = "2026-12-02",
                puzzleId = 1002,
                categoriesJson = categoriesJson,
                currentBoardStateJson = "[]",
                solvedCategoryTitlesJson = stringListAdapter.toJson(listOf("YELLOW", "GREEN", "BLUE", "PURPLE")),
                guessHistoryJson = guessHistoryAdapter.toJson(
                    listOf(
                        listOf("Y1", "Y2", "Y3", "Y4"),
                        listOf("G1", "G2", "G3", "G4"),
                        listOf("B1", "B2", "B3", "B4"),
                        listOf("P1", "P2", "P3", "P4")
                    )
                ),
                mistakesRemaining = 4,
                isSolved = true,
                isGameOver = true
            ),
            // Game 3: Lost game where all 4 categories were revealed in solvedCategoryTitlesJson
            // Must NOT count revealed Purple as player-solved first! Still counts 1 one-away miss.
            ConnectionsGameEntity(
                date = "2026-12-03",
                puzzleId = 1003,
                categoriesJson = categoriesJson,
                currentBoardStateJson = "[]",
                solvedCategoryTitlesJson = stringListAdapter.toJson(listOf("PURPLE", "BLUE", "GREEN", "YELLOW")),
                guessHistoryJson = guessHistoryAdapter.toJson(
                    listOf(
                        listOf("Y1", "Y2", "Y3", "G1"), // one away from Yellow
                        listOf("Y1", "Y2", "B1", "B2"),
                        listOf("G1", "G2", "P1", "P2"),
                        listOf("B1", "B2", "P1", "P2")
                    )
                ),
                mistakesRemaining = 0,
                isSolved = false,
                isGameOver = true
            )
        )

        val stats = repo.computeStats(
            entity = UserStatsEntity(),
            wordleGames = emptyList(),
            connectionsGames = connectionsGames,
            today = LocalDate.of(2026, 12, 3)
        )

        assertEquals(3, stats.connectionsPlayed)
        assertEquals(2, stats.connectionsWins)
        assertEquals(1, stats.connectionsPerfectWins)
        assertEquals(1, stats.connectionsPurpleFirstCount)
        assertEquals(1, stats.connectionsReverseRainbowCount)
        assertEquals(2, stats.connectionsOneAwayCount)
        assertEquals(listOf(1, 0, 0, 1), stats.connectionsFirstCategoryCounts)
        assertEquals(listOf(1, 1, 0, 0, 1), stats.connectionsMistakesDistribution)
    }

    @Test
    fun `computeStats computes daily doubles 30-day grid and weekday win rates`() {
        val repo = createRepo()
        val today = LocalDate.of(2026, 12, 10) // Thursday

        val wordleGames = listOf(
            WordleGameEntity("2026-12-08", "CRANE", stringListAdapter.toJson(listOf("CRANE")), true, true),
            WordleGameEntity("2026-12-09", "SLATE", stringListAdapter.toJson(listOf("SLATE")), true, true),
            WordleGameEntity("2026-12-10", "BRICK", stringListAdapter.toJson(listOf("BRICK")), true, true)
        )
        val connectionsGames = listOf(
            ConnectionsGameEntity("2026-12-08", 2001, "[]", "[]", "[]", 0, isSolved = false, isGameOver = true),
            ConnectionsGameEntity("2026-12-09", 2002, "[]", "[]", "[]", 4, isSolved = true, isGameOver = true),
            ConnectionsGameEntity("2026-12-10", 2003, "[]", "[]", "[]", 3, isSolved = true, isGameOver = true)
        )

        val stats = repo.computeStats(
            entity = UserStatsEntity(),
            wordleGames = wordleGames,
            connectionsGames = connectionsGames,
            today = today
        )

        assertEquals(5, stats.totalWins)
        assertEquals(2, stats.dailyDoublesCount)
        assertEquals(2, stats.dailyDoubleCurrentStreak)
        assertEquals(2, stats.dailyDoubleMaxStreak)
        assertEquals(30, stats.recent30Days.size)
        assertEquals(5, stats.recent30DaysWins)
        assertEquals(DailyCompletionStatus.WORDLE_ONLY, stats.recent30Days[27].status)
        assertEquals(DailyCompletionStatus.DAILY_DOUBLE, stats.recent30Days[28].status)
        assertEquals(DailyCompletionStatus.DAILY_DOUBLE, stats.recent30Days[29].status)

        val tuesday = stats.weekdayStats.first { it.dayOfWeek == DayOfWeek.TUESDAY }
        assertEquals(2, tuesday.played)
        assertEquals(1, tuesday.wins)
        assertEquals(50, tuesday.winPercentage)

        val thursday = stats.weekdayStats.first { it.dayOfWeek == DayOfWeek.THURSDAY }
        assertEquals(2, thursday.played)
        assertEquals(2, thursday.wins)
        assertEquals(100, thursday.winPercentage)
    }

    @Test
    fun `statsDialog switches across combined wordle and connections tabs`() {
        val today = LocalDate.of(2026, 12, 10)
        val sampleStats = UserStats(
            wordlePlayed = 10,
            wordleWins = 9,
            wordleCurrentStreak = 4,
            wordleMaxStreak = 6,
            wordleGuessDistribution = listOf(0, 2, 3, 2, 1, 1),
            wordleAverageGuesses = 3.6f,
            wordleClutchSaves = 1,
            wordleQuickSolves = 5,
            wordleStarterStats = listOf(
                WordleStarterStat("STARE", playedCount = 6, avgGuessesWhenWon = 3.4f, avgOpeningHits = 2.5f)
            ),
            wordleLetterAccuracy = LetterAccuracyStats(correct = 45, present = 30, absent = 75),
            connectionsPlayed = 8,
            connectionsWins = 7,
            connectionsPerfectWins = 3,
            connectionsCurrentStreak = 3,
            connectionsMaxStreak = 5,
            connectionsMistakesDistribution = listOf(3, 2, 1, 1, 1),
            connectionsPurpleFirstCount = 2,
            connectionsReverseRainbowCount = 1,
            connectionsOneAwayCount = 4,
            connectionsFirstCategoryCounts = listOf(3, 2, 0, 2),
            totalWins = 16,
            dailyDoublesCount = 6,
            dailyDoubleCurrentStreak = 2,
            dailyDoubleMaxStreak = 4,
            recent30Days = (0L..29L).map { offset ->
                DailyActivityPoint(
                    date = today.minusDays(29L - offset),
                    status = if (offset >= 28) DailyCompletionStatus.DAILY_DOUBLE else DailyCompletionStatus.NONE
                )
            },
            recent30DaysWins = 4,
            weekdayStats = DayOfWeek.values().map { dow ->
                WeekdayStat(dayOfWeek = dow, label = dow.name.take(3), played = 2, wins = 2)
            }
        )

        composeRule.setContent {
            TNYNYTTheme(darkTheme = true) {
                StatsDialog(
                    stats = sampleStats,
                    onDismiss = {},
                    initialTab = StatsTab.COMBINED
                )
            }
        }

        // Combined tab visible initially
        composeRule.onNodeWithTag("stats_content_combined").assertIsDisplayed()
        composeRule.onNodeWithText("CROSS-GAME HIGHLIGHTS").assertIsDisplayed()
        composeRule.onNodeWithText("LAST 30 DAYS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("DAY-OF-WEEK WIN RATE").performScrollTo().assertIsDisplayed()

        // Switch to Wordle tab
        composeRule.onNodeWithTag("stats_tab_wordle").performClick()
        composeRule.onNodeWithTag("stats_content_wordle").assertIsDisplayed()
        composeRule.onNodeWithText("GUESS DISTRIBUTION").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("TOP STARTERS & OPENING LUCK").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("STARE").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("LETTER ACCURACY").performScrollTo().assertIsDisplayed()

        // Switch to Connections tab
        composeRule.onNodeWithTag("stats_tab_connections").performClick()
        composeRule.onNodeWithTag("stats_content_connections").assertIsDisplayed()
        composeRule.onNodeWithText("MISTAKES BREAKDOWN (0–4)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("FIRST CATEGORY SOLVED").performScrollTo().assertIsDisplayed()
    }
}
