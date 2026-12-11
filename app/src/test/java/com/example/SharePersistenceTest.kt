package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ConnectionsGameEntity
import com.example.data.local.WordleGameEntity
import com.example.data.remote.NytGamesApi
import com.example.data.remote.NytWordleResponse
import com.example.data.remote.RemoteConnectionsGame
import com.example.data.repository.ConnectionsCategoryDomain
import com.example.data.repository.ConnectionsRepository
import com.example.data.repository.WordleRepository
import com.example.ui.connections.ConnectionsUiState
import com.example.ui.util.ShareUtils
import com.example.ui.wordle.GameStatus
import com.example.ui.wordle.WordleUiState
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SharePersistenceTest {

    private val fakeApi = object : NytGamesApi {
        override suspend fun getConnectionsGames(): List<RemoteConnectionsGame> = emptyList()
        override suspend fun getWordleProphecyWords(): List<String> = emptyList()
        override suspend fun getWordleProphecyWordsTxt(): ResponseBody = "".toResponseBody()
        override suspend fun getWordleSolutionByDate(date: String): NytWordleResponse {
            return NytWordleResponse(id = 1868, solution = "CRANE", printDate = date, daysSinceLaunch = 1868)
        }
    }

    @Test
    fun `wordle partial guesses persist across db reopen and produce full share text`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("test_wordle_share.db")
        dbFile.delete()

        val today = LocalDate.of(2026, 8, 6)
        val dateStr = today.toString()

        // Session 1: submit 2 guesses
        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val repo1 = WordleRepository(db1.gameDao(), fakeApi)
        val initialGuesses = listOf("SLATE", "AUDIO")
        repo1.saveGame(
            WordleGameEntity(
                date = dateStr,
                targetWord = "CRANE",
                guessesJson = repo1.serializeGuesses(initialGuesses),
                isSolved = false,
                isGameOver = false
            )
        )
        db1.close()

        // Session 2: reopen DB, restore guesses, submit winning guess, share
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val repo2 = WordleRepository(db2.gameDao(), fakeApi)
        val saved = repo2.getSavedGame(dateStr)
        assertNotNull(saved)
        val restoredGuesses = repo2.deserializeGuesses(saved!!.guessesJson)
        assertEquals(initialGuesses, restoredGuesses)

        val finalGuesses = restoredGuesses + "CRANE"
        val shareText = ShareUtils.generateWordleShareText(
            WordleUiState(
                selectedDate = today,
                puzzleNumber = 1868,
                targetWord = saved.targetWord,
                guesses = finalGuesses,
                gameStatus = GameStatus.WON
            )
        )
        db2.close()
        dbFile.delete()

        val lines = shareText.lines()
        assertEquals("Wordle #1868 3/6", lines[0])
        assertEquals("", lines[1])
        assertEquals(5, lines.size) // header + blank + 3 emoji rows
        assertEquals("🟩🟩🟩🟩🟩", lines[4])
    }

    @Test
    fun `connections partial guessHistory persists across db reopen and produces full share text`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = context.getDatabasePath("test_connections_share.db")
        dbFile.delete()

        val today = LocalDate.of(2026, 8, 6)
        val dateStr = today.toString()
        val categories = listOf(
            ConnectionsCategoryDomain("CAT0", listOf("A1", "A2", "A3", "A4"), 0),
            ConnectionsCategoryDomain("CAT1", listOf("B1", "B2", "B3", "B4"), 1),
            ConnectionsCategoryDomain("CAT2", listOf("C1", "C2", "C3", "C4"), 2),
            ConnectionsCategoryDomain("CAT3", listOf("D1", "D2", "D3", "D4"), 3)
        )

        // Session 1: 1 wrong guess + 1 solved category
        val db1 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val repo1 = ConnectionsRepository(db1.gameDao(), fakeApi)
        val session1History = listOf(
            listOf("A1", "A2", "B1", "C1"),
            listOf("A1", "A2", "A3", "A4")
        )
        repo1.saveGame(
            ConnectionsGameEntity(
                date = dateStr,
                puzzleId = 500,
                categoriesJson = repo1.serializeCategories(categories),
                currentBoardStateJson = repo1.serializeStringList(categories.drop(1).flatMap { it.words }),
                solvedCategoryTitlesJson = repo1.serializeStringList(listOf("CAT0")),
                mistakesRemaining = 3,
                isSolved = false,
                isGameOver = false,
                guessHistoryJson = repo1.serializeGuessHistory(session1History)
            )
        )
        db1.close()

        // Session 2: reopen DB, restore guessHistory, solve remaining 3 categories
        val db2 = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.name)
            .allowMainThreadQueries()
            .build()
        val repo2 = ConnectionsRepository(db2.gameDao(), fakeApi)
        val saved = repo2.getSavedGame(dateStr)
        assertNotNull(saved)
        val restoredHistory = repo2.deserializeGuessHistory(saved!!.guessHistoryJson).map { it.toSet() }
        assertEquals(2, restoredHistory.size)

        val fullHistory = restoredHistory + listOf(
            setOf("B1", "B2", "B3", "B4"),
            setOf("C1", "C2", "C3", "C4"),
            setOf("D1", "D2", "D3", "D4")
        )

        val shareText = ShareUtils.generateConnectionsShareText(
            ConnectionsUiState(
                selectedDate = today,
                puzzleId = 500,
                allCategories = categories,
                solvedCategories = categories,
                isSolved = true,
                isGameOver = true,
                guessHistory = fullHistory
            )
        )
        db2.close()
        dbFile.delete()

        val lines = shareText.lines()
        assertEquals("Connections", lines[0])
        assertEquals("Puzzle #500", lines[1])
        assertEquals(7, lines.size) // 2 header lines + 5 guess rows
        assertEquals("🟨🟨🟩🟦", lines[2])
        assertEquals("🟨🟨🟨🟨", lines[3])
        assertEquals("🟩🟩🟩🟩", lines[4])
        assertEquals("🟦🟦🟦🟦", lines[5])
        assertEquals("🟪🟪🟪🟪", lines[6])
    }

    @Test
    fun `wordle repository validates words against comprehensive english dictionary asset`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = WordleRepository(db.gameDao(), fakeApi, context = context)
        repo.preloadDictionary()

        val expectedValid = listOf(
            "CRANE", "AGAPE", "UNBOX", "WAGYU", "COVID",
            "MATHS", "TACOS", "CYBER", "EMOJI", "LASER", "LITRE", "TYRES"
        )
        for (word in expectedValid) {
            org.junit.Assert.assertTrue("Expected $word to be valid", repo.isValidWord(word))
        }

        val expectedInvalid = listOf("ZZZZZ", "XQZWK", "ABCDE", "ABCD")
        for (word in expectedInvalid) {
            org.junit.Assert.assertFalse("Expected $word to be invalid", repo.isValidWord(word))
        }

        db.close()
    }
}
