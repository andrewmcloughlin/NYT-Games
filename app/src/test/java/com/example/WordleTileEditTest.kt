package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.ui.wordle.GameStatus
import com.example.ui.wordle.WordleValidationType
import com.example.ui.wordle.WordleViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WordleTileEditTest {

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
    fun `tapping tile on unsubmitted or rejected guess replaces only that letter`() = runTest {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val date = LocalDate.of(2026, 8, 6)
        val dao = com.example.data.local.AppDatabase.getDatabase(app).gameDao()
        kotlinx.coroutines.runBlocking {
            dao.insertOrUpdateWordleGame(
                com.example.data.local.WordleGameEntity(
                    date = date.toString(),
                    targetWord = "ROATE",
                    guessesJson = "[]",
                    isSolved = false,
                    isGameOver = false
                )
            )
        }

        val vm = WordleViewModel(app)
        vm.getUiState(date)
        testDispatcher.scheduler.advanceUntilIdle()

        var waitCycles = 0
        while (vm.getUiState(date).value.isLoading && waitCycles < 200) {
            Thread.sleep(20)
            testDispatcher.scheduler.advanceUntilIdle()
            waitCycles++
        }
        assertEquals(false, vm.getUiState(date).value.isLoading)

        // Type 4 letters: no validation feedback yet
        for (ch in listOf('C', 'R', 'A', 'N')) {
            vm.onKeyTyped(date, ch)
            assertNull(vm.getUiState(date).value.validationFeedback)
        }

        // Type 5th letter 'Q' -> invalid word emits wiggle immediately with NO banner
        vm.onKeyTyped(date, 'Q')
        assertEquals("CRANQ", vm.getUiState(date).value.currentInput)
        val firstInvalidFeedback = vm.getUiState(date).value.validationFeedback
        assertNotNull(firstInvalidFeedback)
        assertEquals(WordleValidationType.INVALID_WIGGLE, firstInvalidFeedback!!.type)
        assertNull(vm.getUiState(date).value.errorMessage)

        // Submit -> rejected as not in word list, shows banner AND emits fresh wiggle event
        vm.onSubmitGuess(date)
        assertEquals("Not in word list", vm.getUiState(date).value.errorMessage)
        assertEquals("CRANQ", vm.getUiState(date).value.currentInput)
        assertEquals(0, vm.getUiState(date).value.guesses.size)
        val submitInvalidFeedback = vm.getUiState(date).value.validationFeedback
        assertNotNull(submitInvalidFeedback)
        assertEquals(WordleValidationType.INVALID_WIGGLE, submitInvalidFeedback!!.type)
        assertTrue(submitInvalidFeedback.eventId > firstInvalidFeedback.eventId)

        // Tap position 4 ('Q') and replace with 'E' -> "CRANE" emits VALID_BOUNCE immediately
        vm.onActiveTileClicked(date, 4)
        assertEquals(4, vm.getUiState(date).value.selectedColIndex)
        assertNull(vm.getUiState(date).value.errorMessage)

        vm.onKeyTyped(date, 'E')
        assertEquals("CRANE", vm.getUiState(date).value.currentInput)
        assertNull(vm.getUiState(date).value.selectedColIndex)
        val validFeedback = vm.getUiState(date).value.validationFeedback
        assertNotNull(validFeedback)
        assertEquals(WordleValidationType.VALID_BOUNCE, validFeedback!!.type)
        assertTrue(validFeedback.eventId > submitInvalidFeedback.eventId)

        // Tap position 2 ('A') -> press Backspace -> clears only slot 2 & clears feedback -> type 'O' -> "CRONE"
        vm.onActiveTileClicked(date, 2)
        assertEquals(2, vm.getUiState(date).value.selectedColIndex)
        vm.onBackspace(date)
        assertEquals("CR NE", vm.getUiState(date).value.currentInput)
        assertEquals(2, vm.getUiState(date).value.selectedColIndex)
        assertNull(vm.getUiState(date).value.validationFeedback)

        vm.onKeyTyped(date, 'O')
        assertEquals("CRONE", vm.getUiState(date).value.currentInput)
        assertNull(vm.getUiState(date).value.selectedColIndex)
        val editedValidFeedback = vm.getUiState(date).value.validationFeedback
        assertNotNull(editedValidFeedback)
        assertEquals(WordleValidationType.VALID_BOUNCE, editedValidFeedback!!.type)
        assertTrue(editedValidFeedback.eventId > validFeedback.eventId)

        // Edit to invalid word via slot tap -> emits INVALID_WIGGLE with no banner
        vm.onActiveTileClicked(date, 4)
        vm.onKeyTyped(date, 'Z')
        assertEquals("CRONZ", vm.getUiState(date).value.currentInput)
        val editedInvalidFeedback = vm.getUiState(date).value.validationFeedback
        assertNotNull(editedInvalidFeedback)
        assertEquals(WordleValidationType.INVALID_WIGGLE, editedInvalidFeedback!!.type)
        assertNull(vm.getUiState(date).value.errorMessage)

        // Change back to "CRANE" and submit -> clears validationFeedback
        vm.onActiveTileClicked(date, 2)
        vm.onKeyTyped(date, 'A')
        vm.onActiveTileClicked(date, 4)
        vm.onKeyTyped(date, 'E')
        assertEquals("CRANE", vm.getUiState(date).value.currentInput)

        vm.onSubmitGuess(date)
        assertEquals(listOf("CRANE"), vm.getUiState(date).value.guesses)
        assertEquals("", vm.getUiState(date).value.currentInput)
        assertNull(vm.getUiState(date).value.validationFeedback)
        assertEquals(GameStatus.IN_PROGRESS.takeIf { vm.getUiState(date).value.targetWord != "CRANE" } ?: GameStatus.WON, vm.getUiState(date).value.gameStatus)
    }
}
