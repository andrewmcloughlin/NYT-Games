package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GameDao {
    // Wordle
    @Query("SELECT * FROM wordle_games WHERE date = :date LIMIT 1")
    suspend fun getWordleGame(date: String): WordleGameEntity?

    @Query("SELECT * FROM wordle_games")
    fun observeAllWordleGames(): Flow<List<WordleGameEntity>>

    @Query("SELECT * FROM wordle_games")
    suspend fun getAllWordleGames(): List<WordleGameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateWordleGame(game: WordleGameEntity)

    @Query("SELECT date FROM wordle_games WHERE isSolved = 1 OR isGameOver = 1")
    suspend fun getCompletedWordleDates(): List<String>

    // Connections
    @Query("SELECT * FROM connections_games WHERE date = :date LIMIT 1")
    suspend fun getConnectionsGame(date: String): ConnectionsGameEntity?

    @Query("SELECT * FROM connections_games")
    fun observeAllConnectionsGames(): Flow<List<ConnectionsGameEntity>>

    @Query("SELECT * FROM connections_games")
    suspend fun getAllConnectionsGames(): List<ConnectionsGameEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateConnectionsGame(game: ConnectionsGameEntity)

    @Query("SELECT date FROM connections_games WHERE isSolved = 1 OR isGameOver = 1")
    suspend fun getCompletedConnectionsDates(): List<String>

    // User Stats
    @Query("SELECT * FROM user_stats WHERE id = 'main_stats' LIMIT 1")
    suspend fun getUserStats(): UserStatsEntity?

    @Query("SELECT * FROM user_stats WHERE id = 'main_stats' LIMIT 1")
    fun observeUserStats(): Flow<UserStatsEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveUserStats(stats: UserStatsEntity)
}
