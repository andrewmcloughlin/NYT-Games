package com.example.data.repository

import com.example.data.local.ConnectionsGameEntity
import com.example.data.local.GameDao
import com.example.data.local.UserStatsEntity
import com.example.data.local.WordleGameEntity
import com.example.ui.wordle.LetterEvaluation
import com.example.ui.wordle.evaluateWordleGuess
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class WordleStarterStat(
    val word: String,
    val playedCount: Int,
    val avgGuessesWhenWon: Float?,
    val avgOpeningHits: Float
)

data class LetterAccuracyStats(
    val correct: Int = 0,
    val present: Int = 0,
    val absent: Int = 0
) {
    val total: Int get() = correct + present + absent
    val correctPct: Int get() = if (total == 0) 0 else ((correct.toFloat() / total) * 100f).toInt()
    val presentPct: Int get() = if (total == 0) 0 else ((present.toFloat() / total) * 100f).toInt()
    val absentPct: Int get() = if (total == 0) 0 else (100 - correctPct - presentPct).coerceAtLeast(0)
}

enum class DailyCompletionStatus {
    NONE,
    WORDLE_ONLY,
    CONNECTIONS_ONLY,
    DAILY_DOUBLE
}

data class DailyActivityPoint(
    val date: LocalDate,
    val status: DailyCompletionStatus
)

data class WeekdayStat(
    val dayOfWeek: DayOfWeek,
    val label: String,
    val played: Int,
    val wins: Int
) {
    val winPercentage: Int get() = if (played == 0) 0 else ((wins.toFloat() / played) * 100f).toInt()
}

data class UserStats(
    val wordlePlayed: Int = 0,
    val wordleWins: Int = 0,
    val wordleCurrentStreak: Int = 0,
    val wordleMaxStreak: Int = 0,
    val wordleGuessDistribution: List<Int> = listOf(0, 0, 0, 0, 0, 0),
    val connectionsPlayed: Int = 0,
    val connectionsWins: Int = 0,
    val connectionsPerfectWins: Int = 0,
    val connectionsCurrentStreak: Int = 0,
    val connectionsMaxStreak: Int = 0,
    // Wordle Extended
    val wordleAverageGuesses: Float = 0f,
    val wordleClutchSaves: Int = 0,
    val wordleQuickSolves: Int = 0,
    val wordleStarterStats: List<WordleStarterStat> = emptyList(),
    val wordleLetterAccuracy: LetterAccuracyStats = LetterAccuracyStats(),
    // Connections Extended
    val connectionsMistakesDistribution: List<Int> = listOf(0, 0, 0, 0, 0),
    val connectionsPurpleFirstCount: Int = 0,
    val connectionsReverseRainbowCount: Int = 0,
    val connectionsOneAwayCount: Int = 0,
    val connectionsFirstCategoryCounts: List<Int> = listOf(0, 0, 0, 0),
    // Combined & Calendar
    val totalWins: Int = 0,
    val dailyDoublesCount: Int = 0,
    val dailyDoubleCurrentStreak: Int = 0,
    val dailyDoubleMaxStreak: Int = 0,
    val recent30Days: List<DailyActivityPoint> = emptyList(),
    val recent30DaysWins: Int = 0,
    val weekdayStats: List<WeekdayStat> = emptyList()
) {
    val wordleWinPercentage: Int
        get() = if (wordlePlayed == 0) 0 else ((wordleWins.toDouble() / wordlePlayed) * 100).toInt()

    val connectionsWinPercentage: Int
        get() = if (connectionsPlayed == 0) 0 else ((connectionsWins.toDouble() / connectionsPlayed) * 100).toInt()
}

class UserStatsRepository(
    private val dao: GameDao,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val intListAdapter = moshi.adapter<List<Int>>(
        Types.newParameterizedType(List::class.java, java.lang.Integer::class.java)
    )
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

    fun observeStats(today: LocalDate = LocalDate.now()): Flow<UserStats> =
        combine(
            dao.observeUserStats(),
            dao.observeAllWordleGames(),
            dao.observeAllConnectionsGames()
        ) { entity, wordleGames, connectionsGames ->
            computeStats(
                entity = entity ?: UserStatsEntity(),
                wordleGames = wordleGames,
                connectionsGames = connectionsGames,
                today = today
            )
        }.flowOn(Dispatchers.Default)

    suspend fun getStats(today: LocalDate = LocalDate.now()): UserStats = withContext(Dispatchers.IO) {
        val entity = dao.getUserStats() ?: UserStatsEntity()
        val wordleGames = dao.getAllWordleGames()
        val connectionsGames = dao.getAllConnectionsGames()
        computeStats(
            entity = entity,
            wordleGames = wordleGames,
            connectionsGames = connectionsGames,
            today = today
        )
    }

    private suspend fun getBaseEntity(): UserStatsEntity = withContext(Dispatchers.IO) {
        dao.getUserStats() ?: UserStatsEntity()
    }

    suspend fun recordWordleGameResult(won: Boolean, guessCount: Int) = withContext(Dispatchers.IO) {
        val current = getBaseEntity()
        val dist = parseIntList(current.wordleGuessDistJson, 6).toMutableList()
        val newPlayed = current.wordlePlayed + 1
        val newWins = if (won) current.wordleWins + 1 else current.wordleWins
        val newCurrentStreak = if (won) current.wordleCurrentStreak + 1 else 0
        val newMaxStreak = maxOf(newCurrentStreak, current.wordleMaxStreak)

        if (won && guessCount in 1..6) {
            dist[guessCount - 1] = dist[guessCount - 1] + 1
        }

        val updatedEntity = current.copy(
            wordlePlayed = newPlayed,
            wordleWins = newWins,
            wordleCurrentStreak = newCurrentStreak,
            wordleMaxStreak = newMaxStreak,
            wordleGuessDistJson = intListAdapter.toJson(dist)
        )

        dao.saveUserStats(updatedEntity)
    }

    suspend fun recordConnectionsGameResult(won: Boolean, mistakes: Int) = withContext(Dispatchers.IO) {
        val current = getBaseEntity()
        val newPlayed = current.connectionsPlayed + 1
        val newWins = if (won) current.connectionsWins + 1 else current.connectionsWins
        val newPerfect = if (won && mistakes == 0) current.connectionsPerfectWins + 1 else current.connectionsPerfectWins
        val newCurrentStreak = if (won) current.connectionsCurrentStreak + 1 else 0
        val newMaxStreak = maxOf(newCurrentStreak, current.connectionsMaxStreak)

        val updatedEntity = current.copy(
            connectionsPlayed = newPlayed,
            connectionsWins = newWins,
            connectionsPerfectWins = newPerfect,
            connectionsCurrentStreak = newCurrentStreak,
            connectionsMaxStreak = newMaxStreak
        )

        dao.saveUserStats(updatedEntity)
    }

    internal fun computeStats(
        entity: UserStatsEntity,
        wordleGames: List<WordleGameEntity>,
        connectionsGames: List<ConnectionsGameEntity>,
        today: LocalDate = LocalDate.now()
    ): UserStats {
        val entityDist = parseIntList(entity.wordleGuessDistJson, 6)

        // --- Wordle Aggregation ---
        var wordleDbPlayed = 0
        var wordleDbWins = 0
        val wordleDbDist = MutableList(6) { 0 }
        var wordleWonGuessSum = 0
        var wordleClutchSaves = 0
        var wordleQuickSolves = 0
        var correctLetters = 0
        var presentLetters = 0
        var absentLetters = 0

        data class StarterAccumulator(
            var played: Int = 0,
            var wonCount: Int = 0,
            var wonGuessesSum: Int = 0,
            var openingHitsSum: Int = 0
        )
        val starterAccumulators = mutableMapOf<String, StarterAccumulator>()

        val wordleWonDates = mutableSetOf<LocalDate>()
        val weekdayPlayed = MutableList(7) { 0 }
        val weekdayWins = MutableList(7) { 0 }

        for (game in wordleGames) {
            val guesses = parseStringList(game.guessesJson).map { it.trim().uppercase() }.filter { it.isNotEmpty() }
            val target = game.targetWord.trim().uppercase()
            val parsedDate = runCatching { LocalDate.parse(game.date) }.getOrNull()

            if (guesses.isNotEmpty() && target.isNotEmpty()) {
                val firstGuess = guesses.first()
                val firstEval = evaluateWordleGuess(firstGuess, target)
                val firstHits = firstEval.count { it == LetterEvaluation.CORRECT || it == LetterEvaluation.PRESENT }
                val acc = starterAccumulators.getOrPut(firstGuess) { StarterAccumulator() }
                acc.played++
                acc.openingHitsSum += firstHits
                if (game.isSolved) {
                    acc.wonCount++
                    acc.wonGuessesSum += guesses.size
                }

                for (guess in guesses) {
                    val eval = evaluateWordleGuess(guess, target)
                    for (letterEval in eval) {
                        when (letterEval) {
                            LetterEvaluation.CORRECT -> correctLetters++
                            LetterEvaluation.PRESENT -> presentLetters++
                            LetterEvaluation.ABSENT -> absentLetters++
                            LetterEvaluation.UNKNOWN -> {}
                        }
                    }
                }
            }

            if (game.isSolved || game.isGameOver) {
                wordleDbPlayed++
                if (parsedDate != null) {
                    val dowIdx = parsedDate.dayOfWeek.value - 1
                    weekdayPlayed[dowIdx] = weekdayPlayed[dowIdx] + 1
                    if (game.isSolved) {
                        weekdayWins[dowIdx] = weekdayWins[dowIdx] + 1
                    }
                }
                if (game.isSolved) {
                    wordleDbWins++
                    if (parsedDate != null) wordleWonDates.add(parsedDate)
                    val guessCount = guesses.size.coerceIn(1, 6)
                    wordleDbDist[guessCount - 1] = wordleDbDist[guessCount - 1] + 1
                    wordleWonGuessSum += guessCount
                    if (guessCount == 6) wordleClutchSaves++
                    if (guessCount <= 3) wordleQuickSolves++
                }
            }
        }

        val mergedDist = List(6) { idx -> maxOf(entityDist[idx], wordleDbDist[idx]) }
        val mergedWordlePlayed = maxOf(entity.wordlePlayed, wordleDbPlayed)
        val mergedWordleWins = maxOf(entity.wordleWins, wordleDbWins)
        val avgGuesses = if (wordleDbWins > 0) wordleWonGuessSum.toFloat() / wordleDbWins else 0f

        val starterStats = starterAccumulators.entries
            .map { (word, acc) ->
                WordleStarterStat(
                    word = word,
                    playedCount = acc.played,
                    avgGuessesWhenWon = if (acc.wonCount > 0) acc.wonGuessesSum.toFloat() / acc.wonCount else null,
                    avgOpeningHits = acc.openingHitsSum.toFloat() / acc.played.coerceAtLeast(1)
                )
            }
            .sortedWith(
                compareByDescending<WordleStarterStat> { it.playedCount }
                    .thenByDescending { it.avgOpeningHits }
                    .thenBy { it.word }
            )
            .take(4)

        // --- Connections Aggregation ---
        var connDbPlayed = 0
        var connDbWins = 0
        var connDbPerfectWins = 0
        val mistakesDist = MutableList(5) { 0 }
        var purpleFirstCount = 0
        var reverseRainbowCount = 0
        var oneAwayCount = 0
        val firstCategoryCounts = MutableList(4) { 0 }
        val connectionsWonDates = mutableSetOf<LocalDate>()

        for (game in connectionsGames) {
            val categories = parseCategories(game.categoriesJson)
            val titleToLevel = categories.associate { cat ->
                cat.title.trim().uppercase() to (if (cat.level in 0..3) cat.level else 0)
            }
            val categoryWordSets = categories.map { cat ->
                val lvl = if (cat.level in 0..3) cat.level else 0
                lvl to cat.words.map { it.trim().uppercase() }.toSet()
            }
            val solvedTitles = parseStringList(game.solvedCategoryTitlesJson)
            val guessHistory = parseGuessHistory(game.guessHistoryJson)
            val parsedDate = runCatching { LocalDate.parse(game.date) }.getOrNull()

            var firstPlayerSolvedLevel: Int? = null

            for (guessWords in guessHistory) {
                val guessSet = guessWords.map { it.trim().uppercase() }.toSet()
                if (guessSet.size == 4 && categoryWordSets.isNotEmpty()) {
                    val exactMatch = categoryWordSets.firstOrNull { (_, words) -> words == guessSet }
                    if (exactMatch != null) {
                        if (firstPlayerSolvedLevel == null) {
                            firstPlayerSolvedLevel = exactMatch.first
                        }
                    } else {
                        val isOneAway = categoryWordSets.any { (_, words) ->
                            words.count { guessSet.contains(it) } == 3
                        }
                        if (isOneAway) {
                            oneAwayCount++
                        }
                    }
                }
            }

            if (firstPlayerSolvedLevel == null && (game.isSolved || !game.isGameOver)) {
                val firstTitle = solvedTitles.firstOrNull()?.trim()?.uppercase()
                if (firstTitle != null) {
                    firstPlayerSolvedLevel = titleToLevel[firstTitle]
                }
            }

            if (firstPlayerSolvedLevel != null && firstPlayerSolvedLevel in 0..3) {
                firstCategoryCounts[firstPlayerSolvedLevel] = firstCategoryCounts[firstPlayerSolvedLevel] + 1
                if (firstPlayerSolvedLevel == 3) {
                    purpleFirstCount++
                }
            }

            if (game.isSolved) {
                val solvedLevels = solvedTitles.mapNotNull { titleToLevel[it.trim().uppercase()] }
                if (solvedLevels == listOf(3, 2, 1, 0)) {
                    reverseRainbowCount++
                }
            }

            if (game.isSolved || game.isGameOver) {
                connDbPlayed++
                if (parsedDate != null) {
                    val dowIdx = parsedDate.dayOfWeek.value - 1
                    weekdayPlayed[dowIdx] = weekdayPlayed[dowIdx] + 1
                    if (game.isSolved) {
                        weekdayWins[dowIdx] = weekdayWins[dowIdx] + 1
                    }
                }
                if (game.isSolved) {
                    connDbWins++
                    if (parsedDate != null) connectionsWonDates.add(parsedDate)
                    val mistakesMade = (4 - game.mistakesRemaining).coerceIn(0, 3)
                    mistakesDist[mistakesMade] = mistakesDist[mistakesMade] + 1
                    if (mistakesMade == 0) {
                        connDbPerfectWins++
                    }
                } else {
                    mistakesDist[4] = mistakesDist[4] + 1
                }
            }
        }

        val mergedConnPlayed = maxOf(entity.connectionsPlayed, connDbPlayed)
        val mergedConnWins = maxOf(entity.connectionsWins, connDbWins)
        val mergedConnPerfect = maxOf(entity.connectionsPerfectWins, connDbPerfectWins)

        // --- Combined & Calendar Aggregation ---
        val dailyDoubleDates = (wordleWonDates intersect connectionsWonDates).sorted()
        var ddMaxStreak = 0
        var runStreak = 0
        var prevDate: LocalDate? = null
        for (d in dailyDoubleDates) {
            runStreak = if (prevDate != null && d == prevDate.plusDays(1)) {
                runStreak + 1
            } else {
                1
            }
            if (runStreak > ddMaxStreak) ddMaxStreak = runStreak
            prevDate = d
        }

        val ddSet = dailyDoubleDates.toSet()
        var ddCurrentStreak = 0
        var cursor = when {
            ddSet.contains(today) -> today
            ddSet.contains(today.minusDays(1)) -> today.minusDays(1)
            else -> null
        }
        while (cursor != null && ddSet.contains(cursor)) {
            ddCurrentStreak++
            cursor = cursor.minusDays(1)
        }

        val recentStart = today.minusDays(29)
        var recentWins = 0
        val recent30Days = (0L..29L).map { offset ->
            val d = recentStart.plusDays(offset)
            val w = wordleWonDates.contains(d)
            val c = connectionsWonDates.contains(d)
            if (w) recentWins++
            if (c) recentWins++
            val status = when {
                w && c -> DailyCompletionStatus.DAILY_DOUBLE
                w -> DailyCompletionStatus.WORDLE_ONLY
                c -> DailyCompletionStatus.CONNECTIONS_ONLY
                else -> DailyCompletionStatus.NONE
            }
            DailyActivityPoint(date = d, status = status)
        }

        val weekdayStats = DayOfWeek.values().mapIndexed { idx, dow ->
            WeekdayStat(
                dayOfWeek = dow,
                label = dow.getDisplayName(TextStyle.SHORT, Locale.US),
                played = weekdayPlayed[idx],
                wins = weekdayWins[idx]
            )
        }

        return UserStats(
            wordlePlayed = mergedWordlePlayed,
            wordleWins = mergedWordleWins,
            wordleCurrentStreak = entity.wordleCurrentStreak,
            wordleMaxStreak = maxOf(entity.wordleMaxStreak, entity.wordleCurrentStreak),
            wordleGuessDistribution = mergedDist,
            connectionsPlayed = mergedConnPlayed,
            connectionsWins = mergedConnWins,
            connectionsPerfectWins = mergedConnPerfect,
            connectionsCurrentStreak = entity.connectionsCurrentStreak,
            connectionsMaxStreak = maxOf(entity.connectionsMaxStreak, entity.connectionsCurrentStreak),
            wordleAverageGuesses = avgGuesses,
            wordleClutchSaves = wordleClutchSaves,
            wordleQuickSolves = wordleQuickSolves,
            wordleStarterStats = starterStats,
            wordleLetterAccuracy = LetterAccuracyStats(
                correct = correctLetters,
                present = presentLetters,
                absent = absentLetters
            ),
            connectionsMistakesDistribution = mistakesDist,
            connectionsPurpleFirstCount = purpleFirstCount,
            connectionsReverseRainbowCount = reverseRainbowCount,
            connectionsOneAwayCount = oneAwayCount,
            connectionsFirstCategoryCounts = firstCategoryCounts,
            totalWins = mergedWordleWins + mergedConnWins,
            dailyDoublesCount = dailyDoubleDates.size,
            dailyDoubleCurrentStreak = ddCurrentStreak,
            dailyDoubleMaxStreak = ddMaxStreak,
            recent30Days = recent30Days,
            recent30DaysWins = recentWins,
            weekdayStats = weekdayStats
        )
    }

    private fun parseIntList(json: String, expectedSize: Int): List<Int> {
        val parsed = try {
            intListAdapter.fromJson(json)
        } catch (_: Exception) {
            null
        }
        return if (parsed != null && parsed.size == expectedSize) parsed else List(expectedSize) { 0 }
    }

    private fun parseStringList(json: String): List<String> {
        return try {
            stringListAdapter.fromJson(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseCategories(json: String): List<ConnectionsCategoryDomain> {
        return try {
            categoryListAdapter.fromJson(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseGuessHistory(json: String): List<List<String>> {
        return try {
            guessHistoryAdapter.fromJson(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
