package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.PathParser
import com.example.ui.theme.NytHeaderBorder
import java.time.LocalDate
import java.time.format.DateTimeFormatter

enum class GameTab {
    WORDLE,
    CONNECTIONS
}

@Composable
fun ConnectionsIcon(
    modifier: Modifier = Modifier,
    alpha: Float = 1.0f
) {
    Canvas(modifier = modifier.graphicsLayer { this.alpha = alpha }) {
        val scaleX = size.width / 1056f
        val scaleY = size.height / 1056f
        scale(scaleX, scaleY, pivot = Offset.Zero) {
            drawRoundRect(
                color = Color.Black,
                size = Size(1056f, 1056f),
                cornerRadius = CornerRadius(70f, 70f)
            )

            val purple = Color(0xFFB771C9)
            val lightGray = Color(0xFFF5F5F5)
            val white = Color.White

            val p1 = PathParser.createPathFromPathData("M40 80C40 57.9086 57.9086 40 80 40H508V254H40V80Z").asComposePath()
            drawPath(path = p1, color = purple)

            drawRect(color = lightGray, topLeft = Offset(548f, 40f), size = Size(214f, 214f))

            val p3 = PathParser.createPathFromPathData("M802 40H976C998.091 40 1016 57.9086 1016 80V254H802V40Z").asComposePath()
            drawPath(path = p3, color = purple)

            drawRect(color = purple, topLeft = Offset(40f, 294f), size = Size(722f, 214f))
            drawRect(color = white, topLeft = Offset(802f, 294f), size = Size(214f, 214f))
            drawRect(color = purple, topLeft = Offset(40f, 548f), size = Size(214f, 214f))
            drawRect(color = lightGray, topLeft = Offset(294f, 548f), size = Size(214f, 214f))
            drawRect(color = purple, topLeft = Offset(548f, 548f), size = Size(468f, 214f))

            val p9 = PathParser.createPathFromPathData("M40 802H254V1016H80C57.9086 1016 40 998.091 40 976V802Z").asComposePath()
            drawPath(path = p9, color = white)

            val p10 = PathParser.createPathFromPathData("M294 802H1016V976C1016 998.091 998.091 1016 976 1016H294V802Z").asComposePath()
            drawPath(path = p10, color = purple)
        }
    }
}

@Composable
fun WordleIcon(
    modifier: Modifier = Modifier,
    alpha: Float = 1.0f
) {
    Canvas(modifier = modifier.graphicsLayer { this.alpha = alpha }) {
        val scaleX = size.width / 1056.34f
        val scaleY = size.height / 1056.34f
        scale(scaleX, scaleY, pivot = Offset.Zero) {
            drawRoundRect(
                color = Color.Black,
                size = Size(1056.34f, 1056.34f),
                cornerRadius = CornerRadius(70f, 70f)
            )

            val lightGray = Color(0xFFF5F5F5)
            val yellow = Color(0xFFDABC45)
            val green = Color(0xFF7BB677)

            val p1 = PathParser.createPathFromPathData("M40 80C40 57.9086 57.9086 40 80 40H338.781V338.781H40V80Z").asComposePath()
            drawPath(path = p1, color = lightGray)

            drawRect(color = lightGray, topLeft = Offset(378.781f, 40f), size = Size(298.781f, 298.781f))

            val p3 = PathParser.createPathFromPathData("M717.562 40H976.344C998.435 40 1016.34 57.9086 1016.34 80V338.781H717.562V40Z").asComposePath()
            drawPath(path = p3, color = lightGray)

            drawRect(color = lightGray, topLeft = Offset(40f, 378.781f), size = Size(298.781f, 298.781f))
            drawRect(color = yellow, topLeft = Offset(378.781f, 378.781f), size = Size(298.781f, 298.781f))
            drawRect(color = green, topLeft = Offset(717.562f, 378.781f), size = Size(298.781f, 298.781f))

            val p7 = PathParser.createPathFromPathData("M40 717.562H338.781V1016.34H80C57.9086 1016.34 40 998.435 40 976.344V717.562Z").asComposePath()
            drawPath(path = p7, color = green)

            drawRect(color = green, topLeft = Offset(378.781f, 717.562f), size = Size(298.781f, 298.781f))

            val p9 = PathParser.createPathFromPathData("M717.562 717.562H1016.34V976.344C1016.34 998.435 998.435 1016.34 976.344 1016.34H717.562V717.562Z").asComposePath()
            drawPath(path = p9, color = green)
        }
    }
}

@Composable
fun TNYNYTHeader(
    selectedTab: GameTab,
    selectedDate: LocalDate,
    puzzleNumber: Int? = null,
    onTabSelected: (GameTab) -> Unit,
    onScrollToToday: (() -> Unit)? = null,
    onScrollToNextUnfinished: (() -> Unit)? = null,
    onOpenArchive: () -> Unit = {},
    onOpenStats: () -> Unit,
    onOpenHelp: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val formattedDate = selectedDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    val puzzleText = if (puzzleNumber != null) " • #$puzzleNumber" else ""
    val isToday = selectedDate == LocalDate.now()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left action: Today shortcut button (when not viewing today's game)
            Box(
                modifier = Modifier.width(72.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (!isToday && onScrollToToday != null) {
                    TextButton(
                        onClick = onScrollToToday,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("today_shortcut_button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Today,
                                contentDescription = "Today",
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Single div combining Date and Game Number (e.g., JUL 29, 2026 • #1868)
            Text(
                text = "${formattedDate.uppercase()}$puzzleText",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                textAlign = TextAlign.Center
            )

            // Right actions: Next Unfinished shortcut + Statistics
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (onScrollToNextUnfinished != null) {
                    TextButton(
                        onClick = onScrollToNextUnfinished,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                        modifier = Modifier.testTag("next_unfinished_shortcut_button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Unfinished",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Outlined.SkipNext,
                                contentDescription = "Next Unfinished Game",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onOpenStats,
                    modifier = Modifier.testTag("stats_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = "Statistics",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))

        // Tab Selector Row with Game Icons
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TabButton(
                isSelected = selectedTab == GameTab.WORDLE,
                onClick = { onTabSelected(GameTab.WORDLE) },
                tag = "wordle_tab",
                modifier = Modifier.weight(1f)
            ) { alpha ->
                WordleIcon(
                    modifier = Modifier.size(26.dp),
                    alpha = alpha
                )
            }
            TabButton(
                isSelected = selectedTab == GameTab.CONNECTIONS,
                onClick = { onTabSelected(GameTab.CONNECTIONS) },
                tag = "connections_tab",
                modifier = Modifier.weight(1f)
            ) { alpha ->
                ConnectionsIcon(
                    modifier = Modifier.size(26.dp),
                    alpha = alpha
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
    }
}

@Composable
private fun TabButton(
    isSelected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    content: @Composable (alpha: Float) -> Unit
) {
    Box(
        modifier = modifier
            .testTag(tag)
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            content(if (isSelected) 1.0f else 0.35f)
            if (isSelected) {
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(3.dp)
                        .background(MaterialTheme.colorScheme.onSurface)
                )
            }
        }
    }
}

