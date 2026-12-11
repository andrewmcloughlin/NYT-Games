package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wordle_games")
data class WordleGameEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val targetWord: String,
    val guessesJson: String, // JSON array of guesses
    val isSolved: Boolean,
    val isGameOver: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "connections_games")
data class ConnectionsGameEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val puzzleId: Int,
    val categoriesJson: String, // JSON array of categories
    val currentBoardStateJson: String, // JSON array of current 16 tile positions
    val solvedCategoryTitlesJson: String, // JSON array of solved category titles
    val mistakesRemaining: Int,
    val isSolved: Boolean,
    val isGameOver: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val guessHistoryJson: String = "[]" // JSON array of 4-word guess attempts
)

@Entity(tableName = "user_stats")
data class UserStatsEntity(
    @PrimaryKey val id: String = "main_stats",
    // Wordle Stats
    val wordlePlayed: Int = 0,
    val wordleWins: Int = 0,
    val wordleCurrentStreak: Int = 0,
    val wordleMaxStreak: Int = 0,
    val wordleGuessDistJson: String = "[0,0,0,0,0,0]", // counts for 1..6 guesses
    // Connections Stats
    val connectionsPlayed: Int = 0,
    val connectionsWins: Int = 0,
    val connectionsPerfectWins: Int = 0, // Wins with 0 mistakes
    val connectionsCurrentStreak: Int = 0,
    val connectionsMaxStreak: Int = 0
)
