package com.example.ui.wordle

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KeyBgDark
import com.example.ui.theme.KeyBgLight
import com.example.ui.theme.WordleGrayDark
import com.example.ui.theme.WordleGrayLight
import com.example.ui.theme.WordleGreen
import com.example.ui.theme.WordleYellow
import kotlinx.coroutines.delay

@Composable
fun WordleGrid(
    guesses: List<String>,
    currentInput: String,
    gameStatus: GameStatus,
    targetWord: String,
    evaluateGuess: (String) -> List<LetterEvaluation>,
    selectedColIndex: Int? = null,
    validationFeedback: ValidationFeedback? = null,
    onActiveTileClick: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        for (rowIndex in 0..5) {
            val isSubmitted = rowIndex < guesses.size
            val isCurrentRow = rowIndex == guesses.size && gameStatus == GameStatus.IN_PROGRESS
            val rowText = when {
                isSubmitted -> guesses[rowIndex]
                isCurrentRow -> currentInput.padEnd(5, ' ')
                else -> "     "
            }
            val evaluations = if (isSubmitted) {
                evaluateGuess(guesses[rowIndex])
            } else {
                List(5) { LetterEvaluation.UNKNOWN }
            }

            WordleRow(
                rowText = rowText,
                isSubmitted = isSubmitted,
                isCurrentRow = isCurrentRow,
                selectedColIndex = if (isCurrentRow) selectedColIndex else null,
                validationFeedback = if (isCurrentRow) validationFeedback else null,
                onTileClick = if (isCurrentRow) onActiveTileClick else null,
                evaluations = evaluations,
                rowIndex = rowIndex
            )
        }
    }
}

@Composable
fun WordleRow(
    rowText: String,
    isSubmitted: Boolean,
    isCurrentRow: Boolean,
    selectedColIndex: Int?,
    validationFeedback: ValidationFeedback? = null,
    onTileClick: ((Int) -> Unit)?,
    evaluations: List<LetterEvaluation>,
    rowIndex: Int
) {
    val shakeOffsetX = remember { Animatable(0f) }
    var lastHandledEventId by remember { mutableLongStateOf(validationFeedback?.eventId ?: 0L) }

    LaunchedEffect(isCurrentRow, validationFeedback?.eventId) {
        val feedback = validationFeedback
        if (isCurrentRow && feedback != null && feedback.eventId > lastHandledEventId) {
            lastHandledEventId = feedback.eventId
            if (feedback.type == WordleValidationType.INVALID_WIGGLE) {
                shakeOffsetX.snapTo(0f)
                shakeOffsetX.animateTo(
                    targetValue = 0f,
                    animationSpec = keyframes {
                        durationMillis = 260
                        -8f at 45
                        8f at 105
                        -5f at 165
                        4f at 215
                        0f at 260
                    }
                )
            } else {
                shakeOffsetX.snapTo(0f)
            }
        } else if (shakeOffsetX.value != 0f) {
            shakeOffsetX.snapTo(0f)
        }
    }

    val bounceEventId = if (isCurrentRow && validationFeedback?.type == WordleValidationType.VALID_BOUNCE) {
        validationFeedback.eventId
    } else {
        null
    }

    Row(
        modifier = Modifier.graphicsLayer {
            translationX = shakeOffsetX.value * density
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (colIndex in 0..4) {
            val char = rowText.getOrElse(colIndex) { ' ' }
            val evaluation = evaluations.getOrElse(colIndex) { LetterEvaluation.UNKNOWN }
            val isSelected = isCurrentRow && selectedColIndex == colIndex

            WordleTile(
                char = char,
                isSubmitted = isSubmitted,
                isSelected = isSelected,
                colIndex = colIndex,
                bounceFeedbackEventId = bounceEventId,
                evaluation = evaluation,
                onClick = if (isCurrentRow && onTileClick != null) {
                    { onTileClick(colIndex) }
                } else {
                    null
                },
                tag = "wordle_tile_${rowIndex}_$colIndex"
            )
        }
    }
}

@Composable
fun WordleTile(
    char: Char,
    isSubmitted: Boolean,
    isSelected: Boolean = false,
    colIndex: Int = 0,
    bounceFeedbackEventId: Long? = null,
    evaluation: LetterEvaluation,
    onClick: (() -> Unit)? = null,
    tag: String
) {
    val rotation = remember { Animatable(0f) }
    val bounceOffsetY = remember { Animatable(0f) }
    var lastHandledBounceEventId by remember { mutableLongStateOf(bounceFeedbackEventId ?: 0L) }

    LaunchedEffect(isSubmitted) {
        if (isSubmitted) {
            rotation.animateTo(
                targetValue = 180f,
                animationSpec = tween(durationMillis = 400)
            )
        }
    }

    LaunchedEffect(isSubmitted, bounceFeedbackEventId) {
        val eventId = bounceFeedbackEventId
        if (!isSubmitted && eventId != null && eventId > lastHandledBounceEventId) {
            lastHandledBounceEventId = eventId
            bounceOffsetY.snapTo(0f)
            delay(colIndex * 30L)
            bounceOffsetY.animateTo(
                targetValue = -7f,
                animationSpec = tween(durationMillis = 85)
            )
            bounceOffsetY.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        } else if (bounceOffsetY.value != 0f) {
            bounceOffsetY.snapTo(0f)
        }
    }

    val isFlipped = rotation.value >= 90f
    val displayBgColor = when {
        isSubmitted && isFlipped -> when (evaluation) {
            LetterEvaluation.CORRECT -> WordleGreen
            LetterEvaluation.PRESENT -> WordleYellow
            LetterEvaluation.ABSENT -> WordleGrayDark
            LetterEvaluation.UNKNOWN -> Color.Transparent
        }
        isSelected -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
        else -> Color.Transparent
    }

    val textColor = if (isSubmitted && isFlipped) {
        Color.White
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    val borderColor = when {
        isSubmitted -> displayBgColor
        isSelected -> MaterialTheme.colorScheme.onSurface
        char != ' ' -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.outline
    }
    val borderWidth = if (isSelected && !isSubmitted) 3.dp else 2.dp

    Box(
        modifier = Modifier
            .testTag(tag)
            .size(56.dp)
            .graphicsLayer {
                rotationX = rotation.value
                translationY = bounceOffsetY.value * density
                cameraDistance = 8f * density
            }
            .clip(RoundedCornerShape(4.dp))
            .background(displayBgColor)
            .border(borderWidth, borderColor, RoundedCornerShape(4.dp))
            .then(
                if (onClick != null) Modifier.clickable { onClick() } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        if (char != ' ') {
            Text(
                text = "$char",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.SansSerif
                ),
                color = textColor,
                modifier = Modifier.graphicsLayer {
                    // Reverse flipping effect for text readability
                    if (isFlipped) rotationX = 180f
                }
            )
        }
        if (isSelected && !isSubmitted) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 5.dp)
                    .width(24.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.onSurface)
            )
        }
    }
}

@Composable
fun WordleKeyboard(
    letterStatusMap: Map<Char, LetterEvaluation>,
    onKeyTyped: (Char) -> Unit,
    onBackspace: () -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val row1 = listOf('Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P')
    val row2 = listOf('A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L')
    val row3 = listOf('Z', 'X', 'C', 'V', 'B', 'N', 'M')

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Row 1
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            row1.forEach { key ->
                KeyButton(
                    keyChar = key,
                    evaluation = letterStatusMap[key] ?: LetterEvaluation.UNKNOWN,
                    onClick = { onKeyTyped(key) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Row 2
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.weight(0.5f))
            row2.forEach { key ->
                KeyButton(
                    keyChar = key,
                    evaluation = letterStatusMap[key] ?: LetterEvaluation.UNKNOWN,
                    onClick = { onKeyTyped(key) },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.weight(0.5f))
        }

        // Row 3
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // ENTER Key
            Box(
                modifier = Modifier
                    .testTag("keyboard_enter")
                    .weight(1.5f)
                    .height(62.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(KeyBgLight)
                    .clickable { onSubmit() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "ENTER",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = Color.White
                )
            }

            row3.forEach { key ->
                KeyButton(
                    keyChar = key,
                    evaluation = letterStatusMap[key] ?: LetterEvaluation.UNKNOWN,
                    onClick = { onKeyTyped(key) },
                    modifier = Modifier.weight(1f)
                )
            }

            // BACKSPACE Key
            Box(
                modifier = Modifier
                    .testTag("keyboard_backspace")
                    .weight(1.5f)
                    .height(62.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(KeyBgLight)
                    .clickable { onBackspace() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = "Backspace",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun KeyButton(
    keyChar: Char,
    evaluation: LetterEvaluation,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = when (evaluation) {
        LetterEvaluation.CORRECT -> WordleGreen
        LetterEvaluation.PRESENT -> WordleYellow
        LetterEvaluation.ABSENT -> WordleGrayDark
        LetterEvaluation.UNKNOWN -> KeyBgLight
    }

    val textColor = Color.White

    Box(
        modifier = modifier
            .testTag("key_$keyChar")
            .height(62.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bgColor)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$keyChar",
            style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            ),
            color = textColor
        )
    }
}
