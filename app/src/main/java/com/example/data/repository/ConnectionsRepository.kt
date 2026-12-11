package com.example.data.repository

import com.example.data.embedded.EmbeddedConnectionsData
import com.example.data.local.ConnectionsGameEntity
import com.example.data.local.GameDao
import com.example.data.remote.NytGamesApi
import com.example.data.remote.RemoteConnectionsGame
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@JsonClass(generateAdapter = true)
data class ConnectionsCategoryDomain(
    val title: String,
    val words: List<String>,
    val level: Int // 0: Yellow, 1: Green, 2: Blue, 3: Purple
)

@JsonClass(generateAdapter = true)
data class ConnectionsGameDomain(
    val puzzleId: Int,
    val date: String,
    val categories: List<ConnectionsCategoryDomain>
)

class ConnectionsRepository(
    private val dao: GameDao,
    private val api: NytGamesApi,
    private val moshi: Moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
) {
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

    private var remoteGamesCache: List<RemoteConnectionsGame>? = null

    suspend fun getGameForDate(dateStr: String): ConnectionsGameDomain = withContext(Dispatchers.IO) {
        // 1. Try remote games list
        if (remoteGamesCache == null) {
            try {
                remoteGamesCache = api.getConnectionsGames()
            } catch (_: Exception) {
                // Ignore network error and proceed
            }
        }

        // Search in remote games
        val remoteMatch = remoteGamesCache?.find { it.date == dateStr }
        if (remoteMatch != null) {
            val categories = remoteMatch.getResolvedCategories().mapIndexed { index, remoteCat ->
                val level = if (remoteCat.level != null && remoteCat.level in 0..3) remoteCat.level else (index % 4)
                ConnectionsCategoryDomain(
                    title = remoteCat.getResolvedTitle(),
                    words = remoteCat.getResolvedWords().map { it.uppercase().trim() },
                    level = level
                )
            }
            if (categories.size == 4 && categories.all { it.words.size == 4 }) {
                return@withContext ConnectionsGameDomain(
                    puzzleId = remoteMatch.id ?: 1,
                    date = dateStr,
                    categories = categories
                )
            }
        }

        // 2. Try embedded dataset match
        val embeddedMatch = EmbeddedConnectionsData.PUZZLES.find { it.date == dateStr }
        if (embeddedMatch != null) {
            val categories = embeddedMatch.getResolvedCategories().mapIndexed { index, remoteCat ->
                val level = if (remoteCat.level != null && remoteCat.level in 0..3) remoteCat.level else (index % 4)
                ConnectionsCategoryDomain(
                    title = remoteCat.getResolvedTitle(),
                    words = remoteCat.getResolvedWords().map { it.uppercase().trim() },
                    level = level
                )
            }
            return@withContext ConnectionsGameDomain(
                puzzleId = embeddedMatch.id ?: 1,
                date = dateStr,
                categories = categories
            )
        }

        // 3. Fallback: cycle through embedded dataset by hash of date
        val puzzleIndex = Math.abs(dateStr.hashCode()) % EmbeddedConnectionsData.PUZZLES.size
        val fallback = EmbeddedConnectionsData.PUZZLES[puzzleIndex]
        val categories = fallback.getResolvedCategories().mapIndexed { index, remoteCat ->
            val level = if (remoteCat.level != null && remoteCat.level in 0..3) remoteCat.level else (index % 4)
            ConnectionsCategoryDomain(
                title = remoteCat.getResolvedTitle(),
                words = remoteCat.getResolvedWords().map { it.uppercase().trim() },
                level = level
            )
        }
        return@withContext ConnectionsGameDomain(
            puzzleId = fallback.id ?: (100 + puzzleIndex),
            date = dateStr,
            categories = categories
        )
    }

    suspend fun getSavedGame(dateStr: String): ConnectionsGameEntity? {
        return dao.getConnectionsGame(dateStr)
    }

    suspend fun saveGame(game: ConnectionsGameEntity) {
        dao.insertOrUpdateConnectionsGame(game)
    }

    fun serializeStringList(list: List<String>): String = stringListAdapter.toJson(list)
    fun deserializeStringList(json: String): List<String> = try {
        stringListAdapter.fromJson(json) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    fun serializeCategories(categories: List<ConnectionsCategoryDomain>): String =
        categoryListAdapter.toJson(categories)

    fun deserializeCategories(json: String): List<ConnectionsCategoryDomain> = try {
        categoryListAdapter.fromJson(json) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }

    fun serializeGuessHistory(history: List<List<String>>): String =
        guessHistoryAdapter.toJson(history)

    fun deserializeGuessHistory(json: String): List<List<String>> = try {
        guessHistoryAdapter.fromJson(json) ?: emptyList()
    } catch (_: Exception) {
        emptyList()
    }
}
