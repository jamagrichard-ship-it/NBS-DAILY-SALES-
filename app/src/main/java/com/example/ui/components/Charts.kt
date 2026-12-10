package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ChartPoint
import com.example.domain.model.Formatters
import com.example.ui.theme.CardLime
import com.example.ui.theme.CardYellow
import com.example.ui.theme.NavyBorder
import com.example.ui.theme.NavySurfaceElevated
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SalesBarChartCard(
    title: String,
    subtitle: String,
    points: List<ChartPoint>,
    barColor: Color = CardLime,
    modifier: Modifier = Modifier
) {
    var selectedIndex by remember(points) {
        mutableIntStateOf((points.size - 1).coerceAtLeast(0))
    }
    val maxVal = remember(points) {
        points.maxOfOrNull { it.valueCentavos }?.coerceAtLeast(100L) ?: 100L
    }
    val selectedPoint = points.getOrNull(selectedIndex)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                if (selectedPoint != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = NavySurfaceElevated
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = selectedPoint.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                            Text(
                                text = Formatters.formatPeso(selectedPoint.valueCentavos),
                                style = MaterialTheme.typography.titleSmall,
                                color = barColor
                            )
                            if (selectedPoint.quantity > 0) {
                                Text(
                                    text = "${selectedPoint.quantity} PCS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextMuted
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (points.isEmpty() || points.all { it.valueCentavos == 0L }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No sales data recorded in this period yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val animatedScales = points.mapIndexed { idx, pt ->
                    val target = (pt.valueCentavos.toFloat() / maxVal.toFloat()).coerceIn(0.03f, 1f)
                    val anim by animateFloatAsState(
                        targetValue = target,
                        animationSpec = tween(durationMillis = 360),
                        label = "bar_$idx"
                    )
                    anim
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(132.dp)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                        for (step in 1..3) {
                            val y = size.height * (step / 4f)
                            drawLine(
                                color = NavyBorder.copy(alpha = 0.6f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.5f,
                                pathEffect = dash
                            )
                        }
                        val slotWidth = size.width / points.size.coerceAtLeast(1)
                        val barWidth = (slotWidth * 0.52f).coerceIn(14f, 44f)
                        points.forEachIndexed { index, point ->
                            val fraction = if (point.valueCentavos == 0L) 0.04f else animatedScales[index]
                            val barHeight = (size.height - 8f) * fraction
                            val left = index * slotWidth + (slotWidth - barWidth) / 2f
                            val top = size.height - barHeight
                            val isSelected = index == selectedIndex
                            drawRoundRect(
                                color = if (point.valueCentavos == 0L) {
                                    NavyBorder.copy(alpha = 0.45f)
                                } else if (isSelected) {
                                    barColor
                                } else {
                                    barColor.copy(alpha = 0.65f)
                                },
                                topLeft = Offset(left, top),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                        }
                    }

                    Row(modifier = Modifier.matchParentSize()) {
                        points.forEachIndexed { index, _ ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(132.dp)
                                    .clickable { selectedIndex = index }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    points.forEachIndexed { index, point ->
                        Text(
                            text = point.label,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { selectedIndex = index },
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Clip,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (index == selectedIndex) FontWeight.Bold else FontWeight.Medium,
                            color = if (index == selectedIndex) barColor else TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BranchComparisonChartCard(
    branch2249Label: String,
    branch2381Label: String,
    branch2249Today: Long,
    branch2381Today: Long,
    branch2249Week: Long,
    branch2381Week: Long,
    branch2249Mtd: Long,
    branch2381Mtd: Long,
    modifier: Modifier = Modifier
) {
    val buckets = remember(
        branch2249Today, branch2381Today,
        branch2249Week, branch2381Week,
        branch2249Mtd, branch2381Mtd
    ) {
        listOf(
            Triple("Today", branch2249Today, branch2381Today),
            Triple("7 Days", branch2249Week, branch2381Week),
            Triple("MTD", branch2249Mtd, branch2381Mtd)
        )
    }
    val maxVal = buckets.maxOfOrNull { maxOf(it.second, it.third) }?.coerceAtLeast(100L) ?: 100L

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Branch Comparison",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = "Independent totals across Today, 7 Days, and MTD",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendChip(color = CardLime, label = branch2249Label)
                LegendChip(color = CardYellow, label = branch2381Label)
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (buckets.all { it.second == 0L && it.third == 0L }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save a daily report for either branch to compare performance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                ) {
                    val slotWidth = size.width / buckets.size
                    val barW = (slotWidth * 0.24f).coerceIn(14f, 32f)
                    val gap = 8f
                    buckets.forEachIndexed { idx, (_, val1, val2) ->
                        val center = idx * slotWidth + slotWidth / 2f
                        val h1 = (size.height - 8f) * (val1.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                        val h2 = (size.height - 8f) * (val2.toFloat() / maxVal.toFloat()).coerceIn(0.05f, 1f)
                        drawRoundRect(
                            color = if (val1 > 0L) CardLime else NavyBorder.copy(alpha = 0.5f),
                            topLeft = Offset(center - barW - gap / 2f, size.height - h1),
                            size = Size(barW, h1),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                        drawRoundRect(
                            color = if (val2 > 0L) CardYellow else NavyBorder.copy(alpha = 0.5f),
                            topLeft = Offset(center + gap / 2f, size.height - h2),
                            size = Size(barW, h2),
                            cornerRadius = CornerRadius(10f, 10f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    buckets.forEach { (label, val1, val2) ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "${Formatters.formatPesoCompact(val1)} / ${Formatters.formatPesoCompact(val2)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}
