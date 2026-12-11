package com.example.data.repository

import android.content.Context
import com.example.data.embedded.EmbeddedWordleData
import com.example.data.local.GameDao
import com.example.data.local.WordleGameEntity
import com.example.data.remote.NytGamesApi
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

class WordleRepository(
    private val dao: GameDao,
    private val api: NytGamesApi,
    private val context: Context? = null,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
    private val stringListAdapter = moshi.adapter<List<String>>(
        Types.newParameterizedType(List::class.java, String::class.java)
    )

    private val wordleBaseDate = LocalDate.of(2021, 6, 19)

    private var cachedSolutions: List<String> = EmbeddedWordleData.SOLUTIONS
    private var cachedGuesses: Set<String> = EmbeddedWordleData.VALID_GUESSES

    private val fetchedWordleSolutions = ConcurrentHashMap<String, String>()
    private val fetchedPuzzleNumbers = ConcurrentHashMap<String, Int>()

    companion object {
        private const val DICTIONARY_ASSET = "english_5_letter_words.txt"

        @Volatile
        private var comprehensiveWordsCache: Set<String>? = null

        private fun getComprehensiveDictionary(context: Context?): Set<String> {
            comprehensiveWordsCache?.let { return it }
            val appContext = context?.applicationContext ?: return emptySet()
            return synchronized(this) {
                comprehensiveWordsCache?.let { return@synchronized it }
                val loaded = try {
                    appContext.assets.open(DICTIONARY_ASSET).bufferedReader().use { reader ->
                        buildSet(21000) {
                            reader.forEachLine { line ->
                                val word = line.trim().lowercase()
                                if (word.length == 5) {
                                    add(word)
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    emptySet()
                }
                if (loaded.isNotEmpty()) {
                    comprehensiveWordsCache = loaded
                }
                loaded
            }
        }
    }

    suspend fun preloadDictionary() = withContext(Dispatchers.IO) {
        getComprehensiveDictionary(context)
    }

    suspend fun syncWordleData() = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        // Scrape today and previous 14 days
        for (i in 0..14) {
            val d = today.minusDays(i.toLong())
            try {
                getOrFetchTargetWordForDate(d)
            } catch (_: Exception) {
            }
        }
    }

    suspend fun getOrFetchTargetWordForDate(date: LocalDate): Pair<String, Int> = withContext(Dispatchers.IO) {
        val dateStr = date.toString()
        val cachedWord = fetchedWordleSolutions[dateStr]
        val cachedNum = fetchedPuzzleNumbers[dateStr]
        if (cachedWord != null && cachedNum != null) {
            return@withContext Pair(cachedWord, cachedNum)
        }

        try {
            val response = api.getWordleSolutionByDate(dateStr)
            val scrapedWord = response.solution.uppercase()
            val puzzleNum = response.id ?: response.daysSinceLaunch ?: getPuzzleNumberForDate(date)

            fetchedWordleSolutions[dateStr] = scrapedWord
            fetchedPuzzleNumbers[dateStr] = puzzleNum
            return@withContext Pair(scrapedWord, puzzleNum)
        } catch (_: Exception) {
            val savedGame = dao.getWordleGame(dateStr)
            if (savedGame != null && savedGame.targetWord.isNotEmpty()) {
                val num = getPuzzleNumberForDate(date)
                return@withContext Pair(savedGame.targetWord.uppercase(), num)
            }
            val fallbackWord = getFallbackTargetWordForDate(date)
            val num = getPuzzleNumberForDate(date)
            return@withContext Pair(fallbackWord, num)
        }
    }

    fun getFallbackTargetWordForDate(date: LocalDate): String {
        val daysSinceBase = ChronoUnit.DAYS.between(wordleBaseDate, date).coerceAtLeast(0)
        val index = (daysSinceBase % cachedSolutions.size).toInt()
        return cachedSolutions[index].uppercase()
    }

    fun getTargetWordForDate(date: LocalDate): String {
        val dateStr = date.toString()
        return fetchedWordleSolutions[dateStr] ?: getFallbackTargetWordForDate(date)
    }

    fun getPuzzleNumberForDate(date: LocalDate): Int {
        val dateStr = date.toString()
        return fetchedPuzzleNumbers[dateStr] ?: (ChronoUnit.DAYS.between(wordleBaseDate, date).toInt() + 1)
    }

    fun isValidWord(word: String): Boolean {
        val lower = word.trim().lowercase()
        if (lower.length != 5) return false
        val upper = lower.uppercase()
        val fullDict = getComprehensiveDictionary(context)
        return fullDict.contains(lower) ||
               cachedGuesses.contains(lower) ||
               cachedSolutions.contains(lower) ||
               fetchedWordleSolutions.containsValue(upper)
    }

    suspend fun getSavedGame(dateStr: String): WordleGameEntity? {
        return dao.getWordleGame(dateStr)
    }

    suspend fun saveGame(game: WordleGameEntity) {
        dao.insertOrUpdateWordleGame(game)
    }

    fun serializeGuesses(guesses: List<String>): String {
        return stringListAdapter.toJson(guesses)
    }

    fun deserializeGuesses(json: String): List<String> {
        return try {
            stringListAdapter.fromJson(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }
}
