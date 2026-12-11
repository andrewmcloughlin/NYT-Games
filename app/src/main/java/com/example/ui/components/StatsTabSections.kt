package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.DailyCompletionStatus
import com.example.data.repository.UserStats
import com.example.ui.theme.ConnectionsBlue
import com.example.ui.theme.ConnectionsGreen
import com.example.ui.theme.ConnectionsPurple
import com.example.ui.theme.ConnectionsYellow
import com.example.ui.theme.WordleGrayDark
import com.example.ui.theme.WordleGrayLight
import com.example.ui.theme.WordleGreen
import com.example.ui.theme.WordleYellow
import java.util.Locale

@Composable
internal fun CombinedStatsTab(stats: UserStats) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_content_combined"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StatSectionCard(title = "CROSS-GAME HIGHLIGHTS") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatMetricItem(value = "${stats.totalWins}", label = "Total\nWins")
                StatMetricItem(value = "${stats.dailyDoublesCount}", label = "Daily\nDoubles")
                StatMetricItem(value = "${stats.dailyDoubleCurrentStreak}", label = "DD\nStreak")
                StatMetricItem(value = "${stats.dailyDoubleMaxStreak}", label = "Best\nDD")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Daily Double: winning both Wordle and Connections on the same puzzle date.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }

        val doublesLast30 = stats.recent30Days.count { it.status == DailyCompletionStatus.DAILY_DOUBLE }
        StatSectionCard(
            title = "LAST 30 DAYS",
            trailingBadge = "${stats.recent30DaysWins} wins · $doublesLast30 doubles"
        ) {
            val points = stats.recent30Days
            if (points.isEmpty()) {
                EmptyStatsHint("Activity over the last 30 days will appear here.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (row in 0 until 3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0 until 10) {
                                val point = points.getOrNull(row * 10 + col)
                                val cellColor = when (point?.status) {
                                    DailyCompletionStatus.DAILY_DOUBLE -> WordleGreen
                                    DailyCompletionStatus.WORDLE_ONLY -> WordleYellow
                                    DailyCompletionStatus.CONNECTIONS_ONLY -> ConnectionsPurple
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                                }
                                val cellDesc = when (point?.status) {
                                    DailyCompletionStatus.DAILY_DOUBLE -> "${point.date}: Both solved"
                                    DailyCompletionStatus.WORDLE_ONLY -> "${point.date}: Wordle solved"
                                    DailyCompletionStatus.CONNECTIONS_ONLY -> "${point.date}: Connections solved"
                                    else -> "${point?.date ?: ""}: Not solved"
                                }
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(cellColor)
                                        .semantics { contentDescription = cellDesc }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = WordleGreen, label = "Double")
                    LegendDot(color = WordleYellow, label = "Wordle")
                    LegendDot(color = ConnectionsPurple, label = "Connections")
                    LegendDot(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), label = "None")
                }
            }
        }

        StatSectionCard(title = "DAY-OF-WEEK WIN RATE") {
            val activeWeekdays = stats.weekdayStats.filter { it.played > 0 }
            if (activeWeekdays.isEmpty()) {
                EmptyStatsHint("Finish puzzles to unlock your strongest weekday.")
            } else {
                val bestWinPct = activeWeekdays.maxOf { it.winPercentage }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    for (dayStat in stats.weekdayStats) {
                        val targetFill = if (dayStat.played == 0) 0.06f else (dayStat.winPercentage / 100f).coerceIn(0.12f, 1f)
                        val animatedFill by animateFloatAsState(
                            targetValue = targetFill,
                            animationSpec = tween(durationMillis = 400),
                            label = "weekday_${dayStat.label}"
                        )
                        val isBest = dayStat.played > 0 && dayStat.winPercentage == bestWinPct && bestWinPct > 0
                        val barColor = when {
                            dayStat.played == 0 -> MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
                            isBest -> WordleGreen
                            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (dayStat.played > 0) "${dayStat.winPercentage}%" else "—",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (isBest) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (isBest) WordleGreen else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.65f)
                                    .height(72.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(animatedFill)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(barColor)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = dayStat.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${dayStat.wins}/${dayStat.played}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WordleStatsTab(stats: UserStats) {
    val isDark = isSystemInDarkTheme()
    val grayColor = if (isDark) WordleGrayDark else WordleGrayLight

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_content_wordle"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StatSectionCard(title = "OVERVIEW") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatMetricItem(value = "${stats.wordlePlayed}", label = "Played")
                StatMetricItem(value = "${stats.wordleWinPercentage}", label = "Win %")
                StatMetricItem(value = "${stats.wordleCurrentStreak}", label = "Current\nStreak")
                StatMetricItem(value = "${stats.wordleMaxStreak}", label = "Max\nStreak")
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val avgText = if (stats.wordleAverageGuesses > 0f) {
                    String.format(Locale.US, "%.1f", stats.wordleAverageGuesses)
                } else {
                    "—"
                }
                StatMetricItem(value = avgText, label = "Avg\nGuesses")
                StatMetricItem(value = "${stats.wordleQuickSolves}", label = "Quick\n(≤3)")
                StatMetricItem(value = "${stats.wordleClutchSaves}", label = "Clutch\n(6/6)")
            }
        }

        StatSectionCard(title = "GUESS DISTRIBUTION") {
            val maxCount = stats.wordleGuessDistribution.maxOrNull()?.coerceAtLeast(1) ?: 1
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0..5) {
                    val count = stats.wordleGuessDistribution.getOrElse(i) { 0 }
                    DistributionBarRow(
                        label = "${i + 1}",
                        count = count,
                        maxCount = maxCount,
                        barColor = WordleGreen
                    )
                }
            }
        }

        StatSectionCard(title = "TOP STARTERS & OPENING LUCK") {
            if (stats.wordleStarterStats.isEmpty()) {
                EmptyStatsHint("Play Wordle to see your top opening words and turn-1 hit averages.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (starter in stats.wordleStarterStats) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    color = WordleGreen.copy(alpha = 0.16f),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = starter.word,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${starter.playedCount}x",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                                )
                            }

                            val hitsText = String.format(Locale.US, "%.1f hits", starter.avgOpeningHits)
                            val winAvgText = starter.avgGuessesWhenWon?.let {
                                " · " + String.format(Locale.US, "%.1f avg", it)
                            } ?: ""
                            Text(
                                text = "$hitsText$winAvgText",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        StatSectionCard(title = "LETTER ACCURACY") {
            val acc = stats.wordleLetterAccuracy
            if (acc.total == 0) {
                EmptyStatsHint("Submit guesses to track your green, yellow, and gray accuracy.")
            } else {
                val cWeight = acc.correct.toFloat().coerceAtLeast(0.01f)
                val pWeight = acc.present.toFloat().coerceAtLeast(0.01f)
                val aWeight = acc.absent.toFloat().coerceAtLeast(0.01f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp)),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (acc.correct > 0) {
                        Box(
                            modifier = Modifier
                                .weight(cWeight)
                                .fillMaxHeight()
                                .background(WordleGreen)
                        )
                    }
                    if (acc.present > 0) {
                        Box(
                            modifier = Modifier
                                .weight(pWeight)
                                .fillMaxHeight()
                                .background(WordleYellow)
                        )
                    }
                    if (acc.absent > 0) {
                        Box(
                            modifier = Modifier
                                .weight(aWeight)
                                .fillMaxHeight()
                                .background(grayColor)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    AccuracyBreakdownItem(color = WordleGreen, label = "Correct", pct = acc.correctPct, count = acc.correct)
                    AccuracyBreakdownItem(color = WordleYellow, label = "Present", pct = acc.presentPct, count = acc.present)
                    AccuracyBreakdownItem(color = grayColor, label = "Absent", pct = acc.absentPct, count = acc.absent)
                }
            }
        }
    }
}

@Composable
internal fun ConnectionsStatsTab(stats: UserStats) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("stats_content_connections"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StatSectionCard(title = "OVERVIEW") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatMetricItem(value = "${stats.connectionsPlayed}", label = "Played")
                StatMetricItem(value = "${stats.connectionsWinPercentage}", label = "Win %")
                StatMetricItem(value = "${stats.connectionsCurrentStreak}", label = "Current\nStreak")
                StatMetricItem(value = "${stats.connectionsMaxStreak}", label = "Max\nStreak")
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatMetricItem(value = "${stats.connectionsPerfectWins}", label = "Perfect")
                StatMetricItem(value = "${stats.connectionsPurpleFirstCount}", label = "Purple\nFirst")
                StatMetricItem(value = "${stats.connectionsReverseRainbowCount}", label = "Reverse\nRainbow")
                StatMetricItem(value = "${stats.connectionsOneAwayCount}", label = "One\nAway")
            }
        }

        StatSectionCard(title = "MISTAKES BREAKDOWN (0–4)") {
            val maxCount = stats.connectionsMistakesDistribution.maxOrNull()?.coerceAtLeast(1) ?: 1
            val labels = listOf("0", "1", "2", "3", "4+")
            val colors = listOf(
                ConnectionsGreen,
                ConnectionsYellow,
                ConnectionsBlue,
                ConnectionsPurple,
                MaterialTheme.colorScheme.error.copy(alpha = 0.85f)
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0..4) {
                    val count = stats.connectionsMistakesDistribution.getOrElse(i) { 0 }
                    DistributionBarRow(
                        label = labels[i],
                        count = count,
                        maxCount = maxCount,
                        barColor = colors[i],
                        labelWidth = 24.dp
                    )
                }
            }
        }

        StatSectionCard(title = "FIRST CATEGORY SOLVED") {
            val totalFirsts = stats.connectionsFirstCategoryCounts.sum()
            if (totalFirsts == 0) {
                EmptyStatsHint("Solve a category to see which color tier you spot first.")
            } else {
                val tierLabels = listOf("Yellow", "Green", "Blue", "Purple")
                val tierColors = listOf(ConnectionsYellow, ConnectionsGreen, ConnectionsBlue, ConnectionsPurple)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..3) {
                        val count = stats.connectionsFirstCategoryCounts.getOrElse(i) { 0 }
                        val pct = ((count.toFloat() / totalFirsts) * 100f).toInt()
                        val targetFraction = (count.toFloat() / totalFirsts).coerceIn(0.04f, 1f)
                        val animatedFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            animationSpec = tween(durationMillis = 380),
                            label = "first_cat_$i"
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LegendDot(color = tierColors[i], label = tierLabels[i], modifier = Modifier.width(74.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                            ) {
                                if (count > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(animatedFraction)
                                            .fillMaxHeight()
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(tierColors[i])
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$count ($pct%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                textAlign = TextAlign.End,
                                modifier = Modifier.width(56.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StatSectionCard(
    title: String,
    trailingBadge: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!trailingBadge.isNullOrBlank()) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = WordleGreen
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
internal fun StatMetricItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 11.sp,
                lineHeight = 13.sp
            ),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DistributionBarRow(
    label: String,
    count: Int,
    maxCount: Int,
    barColor: Color,
    labelWidth: androidx.compose.ui.unit.Dp = 16.dp
) {
    val targetFraction = if (count == 0) 0.08f else (count.toFloat() / maxCount).coerceIn(0.12f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 360),
        label = "dist_bar_$label"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(labelWidth)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .weight(1f)
                .height(20.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (count > 0) barColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.width(26.dp)
        )
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AccuracyBreakdownItem(
    color: Color,
    label: String,
    pct: Int,
    count: Int
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Column {
            Text(
                text = "$label $pct%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "$count tiles",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun EmptyStatsHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    )
}
