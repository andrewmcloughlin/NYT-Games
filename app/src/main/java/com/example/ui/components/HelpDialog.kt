package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.ui.theme.ConnectionsBlue
import com.example.ui.theme.ConnectionsGreen
import com.example.ui.theme.ConnectionsPurple
import com.example.ui.theme.ConnectionsYellow
import com.example.ui.theme.WordleGrayDark
import com.example.ui.theme.WordleGreen
import com.example.ui.theme.WordleYellow

@Composable
fun HelpDialog(
    selectedTab: GameTab,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .testTag("help_dialog"),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedTab == GameTab.WORDLE) "How to Play Wordle" else "How to Play Connections",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (selectedTab == GameTab.WORDLE) {
                    Text(
                        text = "Guess the WORDLE in 6 tries.\n" +
                                "• Each guess must be a valid 5-letter word.\n" +
                                "• The color of the tiles will change to show how close your guess was to the word.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Examples",
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    // Green sample
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExampleTile(char = 'W', color = WordleGreen)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "W is in the word and in the correct spot.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    // Yellow sample
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExampleTile(char = 'I', color = WordleYellow)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "I is in the word but in the wrong spot.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    // Gray sample
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ExampleTile(char = 'U', color = WordleGrayDark)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "U is not in the word in any spot.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
                        )
                    }
                } else {
                    Text(
                        text = "Find groups of four items that share something in common.\n\n" +
                                "• Select four items and tap 'Submit' to check if your guess is correct.\n" +
                                "• DRAG AND SWAP: You can drag tiles around the grid to arrange them while thinking!\n" +
                                "• Category difficulty colors:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    CategoryDifficultySample(color = ConnectionsYellow, label = "Yellow: Straightforward / Easy")
                    Spacer(modifier = Modifier.height(6.dp))
                    CategoryDifficultySample(color = ConnectionsGreen, label = "Green: Medium difficulty")
                    Spacer(modifier = Modifier.height(6.dp))
                    CategoryDifficultySample(color = ConnectionsBlue, label = "Blue: Hard difficulty")
                    Spacer(modifier = Modifier.height(6.dp))
                    CategoryDifficultySample(color = ConnectionsPurple, label = "Purple: Tricky / Wordplay")
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = "Got it!",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.surface
                    )
                }
            }
        }
    }
}

@Composable
private fun ExampleTile(char: Char, color: Color) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .background(color, shape = RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "$char",
            style = MaterialTheme.typography.titleMedium.copy(color = Color.White)
        )
    }
}

@Composable
private fun CategoryDifficultySample(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .background(color, shape = RoundedCornerShape(4.dp))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
        )
    }
}
