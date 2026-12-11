package com.example.ui.wordle

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.WordleGameEntity
import com.example.data.remote.NytGamesApi
import com.example.data.repository.UserStats
import com.example.data.repository.UserStatsRepository
import com.example.data.repository.WordleRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

enum class GameStatus {
    IN_PROGRESS,
    WON,
    LOST
}

enum class LetterEvaluation {
    CORRECT, // Green
    PRESENT, // Yellow
    ABSENT,  // Gray
    UNKNOWN  // Not evaluated yet
}

enum class WordleValidationType {
    VALID_BOUNCE,
    INVALID_WIGGLE
}

data class ValidationFeedback(
    val type: WordleValidationType,
    val eventId: Long
)

data class WordleDaySummary(
    val date: LocalDate,
    val puzzleNumber: Int,
    val evaluatedRows: List<List<LetterEvaluation>>,
    val isSolved: Boolean,
    val isGameOver: Boolean
)

fun evaluateWordleGuess(guess: String, targetWord: String): List<LetterEvaluation> {
    val result = MutableList(guess.length) { LetterEvaluation.ABSENT }
    val targetUpper = targetWord.uppercase()
    val guessUpper = guess.uppercase()
    val targetCharCounts = mutableMapOf<Char, Int>()

    for (ch in targetUpper) {
        targetCharCounts[ch] = (targetCharCounts[ch] ?: 0) + 1
    }

    // Pass 1: Mark CORRECT (Green)
    for (i in guessUpper.indices) {
        if (i < targetUpper.length && guessUpper[i] == targetUpper[i]) {
            result[i] = LetterEvaluation.CORRECT
            val count = targetCharCounts[guessUpper[i]] ?: 0
            if (count > 0) targetCharCounts[guessUpper[i]] = count - 1
        }
    }

    // Pass 2: Mark PRESENT (Yellow)
    for (i in guessUpper.indices) {
        if (result[i] != LetterEvaluation.CORRECT) {
            val ch = guessUpper[i]
            val count = targetCharCounts[ch] ?: 0
            if (count > 0) {
                result[i] = LetterEvaluation.PRESENT
                targetCharCounts[ch] = count - 1
            } else {
                result[i] = LetterEvaluation.ABSENT
            }
        }
    }

    return result
}

data class WordleUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val puzzleNumber: Int = 1,
    val targetWord: String = "",
    val guesses: List<String> = emptyList(),
    val currentInput: String = "",
    val selectedColIndex: Int? = null,
    val validationFeedback: ValidationFeedback? = null,
    val gameStatus: GameStatus = GameStatus.IN_PROGRESS,
    val errorMessage: String? = null,
    val stats: UserStats = UserStats(),
    val showStatsDialog: Boolean = false,
    val showHelpDialog: Boolean = false,
    val showArchiveDialog: Boolean = false,
    val isLoading: Boolean = false
) {
    fun getLetterStatusMap(): Map<Char, LetterEvaluation> {
        val map = mutableMapOf<Char, LetterEvaluation>()
        for (guess in guesses) {
            val guessUpper = guess.uppercase()
            val targetUpper = targetWord.uppercase()
            for (i in guessUpper.indices) {
                val ch = guessUpper[i]
                if (targetUpper.length > i && targetUpper[i] == ch) {
                    map[ch] = LetterEvaluation.CORRECT
                } else if (targetUpper.contains(ch)) {
                    if (map[ch] != LetterEvaluation.CORRECT) {
                        map[ch] = LetterEvaluation.PRESENT
                    }
                } else {
                    if (map[ch] != LetterEvaluation.CORRECT && map[ch] != LetterEvaluation.PRESENT) {
                        map[ch] = LetterEvaluation.ABSENT
                    }
                }
            }
        }
        return map
    }

    fun evaluateGuess(guess: String): List<LetterEvaluation> = evaluateWordleGuess(guess, targetWord)
}

class WordleViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val api = NytGamesApi.create()
    private val repository = WordleRepository(database.gameDao(), api, context = application)
    private val statsRepository = UserStatsRepository(database.gameDao())

    private val _dateStates = mutableMapOf<LocalDate, MutableStateFlow<WordleUiState>>()
    private var cachedStats = UserStats()
    private var nextValidationEventId = 0L

    val wordleSummaries: StateFlow<Map<LocalDate, WordleDaySummary>> =
        database.gameDao().observeAllWordleGames()
            .map { entities ->
                buildMap {
                    for (entity in entities) {
                        val parsedDate = runCatching { LocalDate.parse(entity.date) }.getOrNull() ?: continue
                        val guesses = repository.deserializeGuesses(entity.guessesJson)
                        val target = entity.targetWord.ifEmpty { repository.getTargetWordForDate(parsedDate) }
                        val rows = guesses.map { guess -> evaluateWordleGuess(guess, target) }
                        put(
                            parsedDate,
                            WordleDaySummary(
                                date = parsedDate,
                                puzzleNumber = repository.getPuzzleNumberForDate(parsedDate),
                                evaluatedRows = rows,
                                isSolved = entity.isSolved,
                                isGameOver = entity.isGameOver
                            )
                        )
                    }
                }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun getPuzzleNumberForDate(date: LocalDate): Int = repository.getPuzzleNumberForDate(date)

    init {
        viewModelScope.launch {
            statsRepository.observeStats().collect { latestStats ->
                cachedStats = latestStats
                _dateStates.values.forEach { flow ->
                    flow.update { it.copy(stats = latestStats) }
                }
            }
        }
        viewModelScope.launch {
            repository.preloadDictionary()
            repository.syncWordleData()
            loadStats()
        }
    }

    fun getUiState(date: LocalDate): StateFlow<WordleUiState> {
        return _dateStates.getOrPut(date) {
            val flow = MutableStateFlow(WordleUiState(selectedDate = date, stats = cachedStats, isLoading = true))
            loadDateInternal(date, flow)
            flow
        }.asStateFlow()
    }

    val uiState: StateFlow<WordleUiState> get() = getUiState(LocalDate.now())

    fun loadDate(date: LocalDate) {
        getUiState(date)
    }

    private fun loadDateInternal(date: LocalDate, flow: MutableStateFlow<WordleUiState>) {
        viewModelScope.launch {
            flow.update { it.copy(isLoading = true, errorMessage = null) }
            val dateStr = date.toString()
            val saved = repository.getSavedGame(dateStr)

            if (saved != null && saved.targetWord.isNotEmpty()) {
                val guesses = repository.deserializeGuesses(saved.guessesJson)
                val status = when {
                    saved.isSolved -> GameStatus.WON
                    saved.isGameOver -> GameStatus.LOST
                    else -> GameStatus.IN_PROGRESS
                }

                flow.update {
                    it.copy(
                        selectedDate = date,
                        puzzleNumber = repository.getPuzzleNumberForDate(date),
                        targetWord = saved.targetWord,
                        guesses = guesses,
                        currentInput = "",
                        selectedColIndex = null,
                        validationFeedback = null,
                        gameStatus = status,
                        isLoading = false
                    )
                }

                val (_, puzzleNum) = repository.getOrFetchTargetWordForDate(date)
                flow.update { it.copy(puzzleNumber = puzzleNum) }
            } else {
                val (target, puzzleNum) = repository.getOrFetchTargetWordForDate(date)
                val latestSaved = saved ?: repository.getSavedGame(dateStr)

                if (latestSaved != null) {
                    val guesses = repository.deserializeGuesses(latestSaved.guessesJson)
                    val status = when {
                        latestSaved.isSolved -> GameStatus.WON
                        latestSaved.isGameOver -> GameStatus.LOST
                        else -> GameStatus.IN_PROGRESS
                    }

                    flow.update {
                        it.copy(
                            selectedDate = date,
                            puzzleNumber = puzzleNum,
                            targetWord = latestSaved.targetWord.ifEmpty { target },
                            guesses = guesses,
                            currentInput = "",
                            selectedColIndex = null,
                            validationFeedback = null,
                            gameStatus = status,
                            isLoading = false
                        )
                    }
                } else {
                    flow.update {
                        it.copy(
                            selectedDate = date,
                            puzzleNumber = puzzleNum,
                            targetWord = target,
                            guesses = emptyList(),
                            currentInput = "",
                            selectedColIndex = null,
                            validationFeedback = null,
                            gameStatus = GameStatus.IN_PROGRESS,
                            isLoading = false
                        )
                    }
                }
            }
        }
    }

    fun onActiveTileClicked(date: LocalDate = LocalDate.now(), colIndex: Int) {
        if (colIndex !in 0..4) return
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.targetWord.isEmpty() || state.gameStatus != GameStatus.IN_PROGRESS) return
        flow.update { current ->
            val nextSelection = if (current.selectedColIndex == colIndex) null else colIndex
            current.copy(selectedColIndex = nextSelection, errorMessage = null)
        }
    }

    fun onKeyTyped(date: LocalDate = LocalDate.now(), char: Char) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.targetWord.isEmpty() || state.gameStatus != GameStatus.IN_PROGRESS) return

        val slots = CharArray(5) { i -> state.currentInput.getOrElse(i) { ' ' } }
        val targetIndex = state.selectedColIndex?.takeIf { it in 0..4 }
            ?: slots.indexOfFirst { it == ' ' }
        if (targetIndex !in 0..4) return

        val wasEmpty = slots[targetIndex] == ' '
        slots[targetIndex] = char.uppercaseChar()
        val updatedInput = String(slots).trimEnd(' ')

        val nextSelection = if (state.selectedColIndex != null && wasEmpty) {
            val nextEmpty = targetIndex + 1
            if (nextEmpty <= 4 && slots[nextEmpty] == ' ') nextEmpty else null
        } else {
            null
        }

        val nextFeedback = if (!slots.any { it == ' ' }) {
            val candidate = String(slots).uppercase()
            val feedbackType = if (repository.isValidWord(candidate)) {
                WordleValidationType.VALID_BOUNCE
            } else {
                WordleValidationType.INVALID_WIGGLE
            }
            ValidationFeedback(feedbackType, ++nextValidationEventId)
        } else {
            null
        }

        flow.update {
            it.copy(
                currentInput = updatedInput,
                selectedColIndex = nextSelection,
                validationFeedback = nextFeedback,
                errorMessage = null
            )
        }
    }

    fun onBackspace(date: LocalDate = LocalDate.now()) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.targetWord.isEmpty() || state.gameStatus != GameStatus.IN_PROGRESS) return

        val slots = CharArray(5) { i -> state.currentInput.getOrElse(i) { ' ' } }
        val selected = state.selectedColIndex?.takeIf { it in 0..4 }

        if (selected != null) {
            if (slots[selected] != ' ') {
                slots[selected] = ' '
                flow.update {
                    it.copy(
                        currentInput = String(slots).trimEnd(' '),
                        selectedColIndex = selected,
                        validationFeedback = null,
                        errorMessage = null
                    )
                }
            } else if (selected > 0) {
                val prevIdx = selected - 1
                slots[prevIdx] = ' '
                flow.update {
                    it.copy(
                        currentInput = String(slots).trimEnd(' '),
                        selectedColIndex = prevIdx,
                        validationFeedback = null,
                        errorMessage = null
                    )
                }
            } else {
                flow.update { it.copy(selectedColIndex = null, errorMessage = null) }
            }
            return
        }

        val lastFilledIndex = slots.indexOfLast { it != ' ' }
        if (lastFilledIndex == -1) return
        slots[lastFilledIndex] = ' '
        flow.update {
            it.copy(
                currentInput = String(slots).trimEnd(' '),
                validationFeedback = null,
                errorMessage = null
            )
        }
    }

    fun onSubmitGuess(date: LocalDate = LocalDate.now()) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.targetWord.isEmpty() || state.gameStatus != GameStatus.IN_PROGRESS) return

        val slots = CharArray(5) { i -> state.currentInput.getOrElse(i) { ' ' } }
        if (slots.any { it == ' ' }) {
            flow.update { it.copy(errorMessage = "Not enough letters", selectedColIndex = null) }
            return
        }

        val candidate = String(slots).uppercase()
        if (!repository.isValidWord(candidate)) {
            flow.update {
                it.copy(
                    errorMessage = "Not in word list",
                    selectedColIndex = null,
                    validationFeedback = ValidationFeedback(
                        WordleValidationType.INVALID_WIGGLE,
                        ++nextValidationEventId
                    )
                )
            }
            return
        }

        val newGuesses = state.guesses + candidate
        val isWon = candidate.equals(state.targetWord, ignoreCase = true)
        val isLost = !isWon && newGuesses.size >= 6

        val newStatus = when {
            isWon -> GameStatus.WON
            isLost -> GameStatus.LOST
            else -> GameStatus.IN_PROGRESS
        }

        flow.update {
            it.copy(
                guesses = newGuesses,
                currentInput = "",
                selectedColIndex = null,
                validationFeedback = null,
                gameStatus = newStatus,
                errorMessage = null
            )
        }

        // Persist to Room
        viewModelScope.launch {
            withContext(NonCancellable) {
                val entity = WordleGameEntity(
                    date = state.selectedDate.toString(),
                    targetWord = state.targetWord,
                    guessesJson = repository.serializeGuesses(newGuesses),
                    isSolved = isWon,
                    isGameOver = isWon || isLost
                )
                repository.saveGame(entity)

                if (isWon || isLost) {
                    statsRepository.recordWordleGameResult(isWon, newGuesses.size)
                    loadStats()
                    // Show stats dialog automatically after win/loss
                    flow.update { it.copy(showStatsDialog = true) }
                }
            }
        }
    }

    private suspend fun loadStats() {
        cachedStats = statsRepository.getStats()
        _dateStates.values.forEach { flow ->
            flow.update { it.copy(stats = cachedStats) }
        }
    }

    fun showStats(date: LocalDate = LocalDate.now()) { _dateStates[date]?.update { it.copy(showStatsDialog = true) } }
    fun hideStats(date: LocalDate = LocalDate.now()) { _dateStates[date]?.update { it.copy(showStatsDialog = false) } }

    fun showHelp(date: LocalDate = LocalDate.now()) { _dateStates[date]?.update { it.copy(showHelpDialog = true) } }
    fun hideHelp(date: LocalDate = LocalDate.now()) { _dateStates[date]?.update { it.copy(showHelpDialog = false) } }

    fun showArchive(date: LocalDate = LocalDate.now()) { _dateStates[date]?.update { it.copy(showArchiveDialog = true) } }
    fun hideArchive(date: LocalDate = LocalDate.now()) { _dateStates[date]?.update { it.copy(showArchiveDialog = false) } }

    suspend fun findNextUnfinishedDate(currentDate: LocalDate): LocalDate {
        val completedInDb = database.gameDao().getCompletedWordleDates().toSet()
        val today = LocalDate.now()
        val currentPageIndex = (today.toEpochDay() - currentDate.toEpochDay()).toInt().coerceIn(0, 364)

        val pageOrder = if (currentPageIndex == 0) {
            (1..364) + listOf(0)
        } else {
            (0..364).filter { it != currentPageIndex }
        }

        for (p in pageOrder) {
            val checkDate = today.minusDays(p.toLong())
            val inMemState = _dateStates[checkDate]?.value
            val isFinishedInMem = inMemState?.gameStatus == GameStatus.WON || inMemState?.gameStatus == GameStatus.LOST
            val isFinishedInDb = completedInDb.contains(checkDate.toString())

            if (!isFinishedInMem && !isFinishedInDb) {
                return checkDate
            }
        }
        return currentDate
    }
}
