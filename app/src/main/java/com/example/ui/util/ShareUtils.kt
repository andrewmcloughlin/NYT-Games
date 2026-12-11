package com.example.ui.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.example.ui.connections.ConnectionsUiState
import com.example.ui.wordle.GameStatus
import com.example.ui.wordle.LetterEvaluation
import com.example.ui.wordle.WordleUiState

object ShareUtils {

    fun generateWordleShareText(uiState: WordleUiState): String {
        val scoreStr = if (uiState.gameStatus == GameStatus.WON) "${uiState.guesses.size}/6" else "X/6"
        val sb = StringBuilder()
        sb.append("Wordle #${uiState.puzzleNumber} $scoreStr\n\n")

        for (guess in uiState.guesses) {
            val evals = uiState.evaluateGuess(guess)
            for (eval in evals) {
                val emoji = when (eval) {
                    LetterEvaluation.CORRECT -> "🟩"
                    LetterEvaluation.PRESENT -> "🟨"
                    LetterEvaluation.ABSENT -> "⬛"
                    else -> "⬛"
                }
                sb.append(emoji)
            }
            sb.append("\n")
        }
        return sb.toString().trimEnd()
    }

    fun generateConnectionsShareText(uiState: ConnectionsUiState): String {
        val sb = StringBuilder()
        sb.append("Connections\nPuzzle #${uiState.puzzleId}\n")

        val wordToLevel = mutableMapOf<String, Int>()
        for (cat in uiState.allCategories) {
            for (word in cat.words) {
                wordToLevel[word] = cat.level
            }
        }

        fun levelToEmoji(level: Int): String = when (level) {
            0 -> "🟨"
            1 -> "🟩"
            2 -> "🟦"
            3 -> "🟪"
            else -> "🟩"
        }

        if (uiState.guessHistory.isNotEmpty()) {
            for (guessSet in uiState.guessHistory) {
                for (word in guessSet) {
                    val level = wordToLevel[word] ?: 0
                    sb.append(levelToEmoji(level))
                }
                sb.append("\n")
            }
        } else {
            for (cat in uiState.solvedCategories) {
                val line = levelToEmoji(cat.level).repeat(4)
                sb.append(line).append("\n")
            }
        }
        return sb.toString().trimEnd()
    }

    fun copyToClipboard(context: Context, text: String, label: String = "Game Results") {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(context, "Copied results to clipboard!", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, text: String, title: String = "Share Results") {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, title)
        context.startActivity(shareIntent)
    }
}
