package com.example.ui.connections

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppDatabase
import com.example.data.local.ConnectionsGameEntity
import com.example.data.remote.NytGamesApi
import com.example.data.repository.ConnectionsCategoryDomain
import com.example.data.repository.ConnectionsRepository
import com.example.data.repository.UserStats
import com.example.data.repository.UserStatsRepository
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

data class ConnectionsDaySummary(
    val date: LocalDate,
    val puzzleId: Int,
    val guessRows: List<List<Int>>, // Chronological 4-tile rows of category difficulty levels (0..3)
    val solvedCount: Int,
    val mistakesRemaining: Int,
    val isSolved: Boolean,
    val isGameOver: Boolean
)

data class ConnectionsUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val puzzleId: Int = 1,
    val allCategories: List<ConnectionsCategoryDomain> = emptyList(),
    val solvedCategories: List<ConnectionsCategoryDomain> = emptyList(),
    val currentBoardWords: List<String> = emptyList(), // 16 or fewer remaining unsolved words in grid order
    val selectedWords: Set<String> = emptySet(),
    val mistakesRemaining: Int = 4,
    val isSolved: Boolean = false,
    val isGameOver: Boolean = false,
    val messageBanner: String? = null,
    val pastGuesses: Set<Set<String>> = emptySet(),
    val guessHistory: List<Set<String>> = emptyList(),
    val stats: UserStats = UserStats(),
    val showStatsDialog: Boolean = false,
    val showHelpDialog: Boolean = false,
    val showArchiveDialog: Boolean = false,
    val definitionWord: String? = null,
    val isLoading: Boolean = false
)

class ConnectionsViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val api = NytGamesApi.create()
    private val repository = ConnectionsRepository(database.gameDao(), api)
    private val statsRepository = UserStatsRepository(database.gameDao())

    private val _dateStates = mutableMapOf<LocalDate, MutableStateFlow<ConnectionsUiState>>()
    private var cachedStats = UserStats()

    val connectionsSummaries: StateFlow<Map<LocalDate, ConnectionsDaySummary>> =
        database.gameDao().observeAllConnectionsGames()
            .map { entities ->
                buildMap {
                    for (entity in entities) {
                        val parsedDate = runCatching { LocalDate.parse(entity.date) }.getOrNull() ?: continue
                        val categories = repository.deserializeCategories(entity.categoriesJson)
                        val wordToLevel = buildMap {
                            for (cat in categories) {
                                val resolvedLevel = if (cat.level in 0..3) cat.level else 0
                                for (word in cat.words) {
                                    put(word, resolvedLevel)
                                }
                            }
                        }
                        val solvedTitles = repository.deserializeStringList(entity.solvedCategoryTitlesJson).toSet()
                        val rawHistory = repository.deserializeGuessHistory(entity.guessHistoryJson)
                        val guessRows = if (rawHistory.isNotEmpty()) {
                            rawHistory.map { guessWords ->
                                guessWords.take(4).map { w -> wordToLevel[w] ?: 0 }
                            }
                        } else if (solvedTitles.isNotEmpty() || entity.isSolved || entity.isGameOver) {
                            categories.filter { solvedTitles.contains(it.title) }
                                .map { cat ->
                                    val lvl = if (cat.level in 0..3) cat.level else 0
                                    List(4) { lvl }
                                }
                        } else {
                            emptyList()
                        }

                        put(
                            parsedDate,
                            ConnectionsDaySummary(
                                date = parsedDate,
                                puzzleId = entity.puzzleId,
                                guessRows = guessRows,
                                solvedCount = solvedTitles.size,
                                mistakesRemaining = entity.mistakesRemaining,
                                isSolved = entity.isSolved,
                                isGameOver = entity.isGameOver
                            )
                        )
                    }
                }
            }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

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
            loadStats()
        }
    }

    fun getUiState(date: LocalDate): StateFlow<ConnectionsUiState> {
        return _dateStates.getOrPut(date) {
            val flow = MutableStateFlow(ConnectionsUiState(selectedDate = date, stats = cachedStats, isLoading = true))
            loadDateInternal(date, flow)
            flow
        }.asStateFlow()
    }

    val uiState: StateFlow<ConnectionsUiState> get() = getUiState(LocalDate.now())

    fun loadDate(date: LocalDate) {
        getUiState(date)
    }

    private fun loadDateInternal(date: LocalDate, flow: MutableStateFlow<ConnectionsUiState>) {
        viewModelScope.launch {
            flow.update { it.copy(isLoading = true, messageBanner = null) }
            val dateStr = date.toString()
            val game = repository.getGameForDate(dateStr)
            val saved = repository.getSavedGame(dateStr)

            if (saved != null) {
                val solvedCatTitles = repository.deserializeStringList(saved.solvedCategoryTitlesJson).toSet()
                val savedBoard = repository.deserializeStringList(saved.currentBoardStateJson)
                val savedBoardSet = savedBoard.toSet()

                val solvedCats = if (saved.isSolved || (saved.isGameOver && saved.mistakesRemaining <= 0)) {
                    game.categories
                } else {
                    game.categories.filter { cat ->
                        solvedCatTitles.contains(cat.title) || (savedBoardSet.isNotEmpty() && cat.words.none { savedBoardSet.contains(it) })
                    }
                }
                val solvedWords = solvedCats.flatMap { it.words }.toSet()

                val remainingWords = if (savedBoard.isNotEmpty()) {
                    savedBoard.filter { !solvedWords.contains(it) }
                } else {
                    game.categories.flatMap { it.words }.filter { !solvedWords.contains(it) }.shuffled()
                }

                val restoredHistory = repository.deserializeGuessHistory(saved.guessHistoryJson)
                    .map { it.toSet() }
                    .ifEmpty {
                        // Backfill from solved categories if saved prior to guessHistoryJson support
                        solvedCats.map { it.words.toSet() }
                    }

                flow.update {
                    it.copy(
                        selectedDate = date,
                        puzzleId = game.puzzleId,
                        allCategories = game.categories,
                        solvedCategories = solvedCats,
                        currentBoardWords = remainingWords,
                        selectedWords = emptySet(),
                        mistakesRemaining = saved.mistakesRemaining,
                        isSolved = saved.isSolved,
                        isGameOver = saved.isGameOver,
                        pastGuesses = restoredHistory.toSet(),
                        guessHistory = restoredHistory,
                        isLoading = false
                    )
                }
            } else {
                // Initial shuffle for fresh game
                val initialWords = game.categories.flatMap { it.words }.shuffled()
                flow.update {
                    it.copy(
                        selectedDate = date,
                        puzzleId = game.puzzleId,
                        allCategories = game.categories,
                        solvedCategories = emptyList(),
                        currentBoardWords = initialWords,
                        selectedWords = emptySet(),
                        mistakesRemaining = 4,
                        isSolved = false,
                        isGameOver = false,
                        pastGuesses = emptySet(),
                        isLoading = false
                    )
                }
            }
        }
    }

    fun onTileClicked(date: LocalDate = LocalDate.now(), word: String) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.isSolved || state.isGameOver) return

        val currentSelection = state.selectedWords
        if (currentSelection.contains(word)) {
            flow.update { it.copy(selectedWords = currentSelection - word, messageBanner = null) }
        } else {
            if (currentSelection.size < 4) {
                flow.update { it.copy(selectedWords = currentSelection + word, messageBanner = null) }
            }
        }
    }

    fun swapTilePositions(date: LocalDate = LocalDate.now(), fromIndex: Int, toIndex: Int) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.isSolved || state.isGameOver) return
        if (fromIndex !in state.currentBoardWords.indices || toIndex !in state.currentBoardWords.indices) return
        if (fromIndex == toIndex) return

        val newList = state.currentBoardWords.toMutableList()
        val temp = newList[fromIndex]
        newList[fromIndex] = newList[toIndex]
        newList[toIndex] = temp

        flow.update { it.copy(currentBoardWords = newList) }
        saveCurrentProgress(date)
    }

    fun shuffleBoard(date: LocalDate = LocalDate.now()) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.isSolved || state.isGameOver) return
        flow.update { it.copy(currentBoardWords = it.currentBoardWords.shuffled(), messageBanner = null) }
        saveCurrentProgress(date)
    }

    fun deselectAll(date: LocalDate = LocalDate.now()) {
        val flow = _dateStates[date] ?: return
        if (flow.value.isLoading) return
        flow.update { it.copy(selectedWords = emptySet(), messageBanner = null) }
    }

    fun submitSelection(date: LocalDate = LocalDate.now()) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        if (state.isLoading || state.isSolved || state.isGameOver || state.selectedWords.size != 4) return

        // Check duplicate submission
        if (state.pastGuesses.contains(state.selectedWords)) {
            flow.update { it.copy(messageBanner = "Already guessed!") }
            return
        }

        val selection = state.selectedWords
        val newPastGuesses = state.pastGuesses + setOf(selection)
        val newGuessHistory = state.guessHistory + listOf(selection)

        // Check if selection matches any category
        val matchedCategory = state.allCategories.find { cat ->
            cat.words.toSet() == selection
        }

        if (matchedCategory != null) {
            val newSolvedCats = state.solvedCategories + matchedCategory
            val remainingWords = state.currentBoardWords.filter { !matchedCategory.words.contains(it) }
            val isWon = newSolvedCats.size == 4

            flow.update {
                it.copy(
                    solvedCategories = newSolvedCats,
                    currentBoardWords = remainingWords,
                    selectedWords = emptySet(),
                    isSolved = isWon,
                    isGameOver = isWon,
                    pastGuesses = newPastGuesses,
                    guessHistory = newGuessHistory,
                    messageBanner = if (isWon) "Great job!" else null
                )
            }

            viewModelScope.launch {
                if (isWon) {
                    statsRepository.recordConnectionsGameResult(won = true, mistakes = 4 - state.mistakesRemaining)
                    loadStats()
                    flow.update { it.copy(showStatsDialog = true) }
                }
            }
        } else {
            // Check "One away..." condition (3 out of 4 correct)
            val isOneAway = state.allCategories.any { cat ->
                val matchCount = cat.words.count { selection.contains(it) }
                matchCount == 3
            }

            val newMistakes = state.mistakesRemaining - 1
            val isLoss = newMistakes <= 0

            val newSolvedOnLoss = if (isLoss) {
                val allUnsolved = state.allCategories.filter { cat ->
                    !state.solvedCategories.contains(cat)
                }
                state.solvedCategories + allUnsolved
            } else {
                state.solvedCategories
            }

            flow.update {
                it.copy(
                    solvedCategories = newSolvedOnLoss,
                    currentBoardWords = if (isLoss) emptyList() else it.currentBoardWords,
                    selectedWords = if (isLoss) emptySet() else it.selectedWords,
                    mistakesRemaining = newMistakes,
                    isGameOver = isLoss,
                    pastGuesses = newPastGuesses,
                    guessHistory = newGuessHistory,
                    messageBanner = when {
                        isLoss -> "Next time!"
                        isOneAway -> "One away..."
                        else -> "Incorrect"
                    }
                )
            }

            viewModelScope.launch {
                if (isLoss) {
                    statsRepository.recordConnectionsGameResult(won = false, mistakes = 4)
                    loadStats()
                    flow.update { it.copy(showStatsDialog = true) }
                }
            }
        }

        saveCurrentProgress(date)
    }

    private fun saveCurrentProgress(date: LocalDate) {
        val flow = _dateStates[date] ?: return
        val state = flow.value
        viewModelScope.launch {
            withContext(NonCancellable) {
                val entity = ConnectionsGameEntity(
                    date = state.selectedDate.toString(),
                    puzzleId = state.puzzleId,
                    categoriesJson = repository.serializeCategories(state.allCategories),
                    currentBoardStateJson = repository.serializeStringList(state.currentBoardWords),
                    solvedCategoryTitlesJson = repository.serializeStringList(state.solvedCategories.map { it.title }),
                    mistakesRemaining = state.mistakesRemaining,
                    isSolved = state.isSolved,
                    isGameOver = state.isGameOver,
                    guessHistoryJson = repository.serializeGuessHistory(state.guessHistory.map { it.toList() })
                )
                repository.saveGame(entity)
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

    fun showDefinition(date: LocalDate = LocalDate.now(), word: String) { _dateStates[date]?.update { it.copy(definitionWord = word) } }
    fun hideDefinition(date: LocalDate = LocalDate.now()) { _dateStates[date]?.update { it.copy(definitionWord = null) } }

    suspend fun findNextUnfinishedDate(currentDate: LocalDate): LocalDate {
        val completedInDb = database.gameDao().getCompletedConnectionsDates().toSet()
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
            val isFinishedInMem = inMemState?.isSolved == true || inMemState?.isGameOver == true
            val isFinishedInDb = completedInDb.contains(checkDate.toString())

            if (!isFinishedInMem && !isFinishedInDb) {
                return checkDate
            }
        }
        return currentDate
    }
}
