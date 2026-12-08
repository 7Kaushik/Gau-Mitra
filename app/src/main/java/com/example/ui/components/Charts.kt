package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.GauMitraThemeExtras
import com.example.ui.viewmodel.DailyMilkSeriesPoint
import com.example.ui.viewmodel.NamedValuePoint
import com.example.util.DateUtils

@Composable
fun DualSeriesMilkChartCard(
    title: String,
    subtitle: String,
    points: List<DailyMilkSeriesPoint>,
    modifier: Modifier = Modifier
) {
    val extras = GauMitraThemeExtras.colors
    var selectedIdx by remember(points) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChartLegendDot("Morning", extras.morningSeries)
                    ChartLegendDot("Evening", extras.eveningSeries)
                }
            }

            if (points.isNotEmpty() && selectedIdx in points.indices) {
                val p = points[selectedIdx]
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${p.label}: Total ${DateUtils.formatLitres(p.totalLitres)} (Morning ${DateUtils.formatLitres(p.morningLitres)} • Evening ${DateUtils.formatLitres(p.eveningLitres)})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            val maxVal = (points.maxOfOrNull { maxOf(it.morningLitres, it.eveningLitres) } ?: 0.0).coerceAtLeast(1.0)
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            val highlightColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty()) {
                                val slot = (offset.x / (size.width.toFloat() / points.size)).toInt()
                                    .coerceIn(0, points.lastIndex)
                                selectedIdx = slot
                            }
                        }
                    }
            ) {
                if (points.isEmpty()) return@Canvas
                val slotW = size.width / points.size
                val barW = (slotW * 0.28f).coerceAtMost(22.dp.toPx())
                val gap = 4.dp.toPx()

                // Horizontal grid lines
                for (i in 0..3) {
                    val y = size.height * (i / 3f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                points.forEachIndexed { idx, pt ->
                    val centerX = idx * slotW + slotW / 2f
                    if (idx == selectedIdx) {
                        drawRoundRect(
                            color = highlightColor,
                            topLeft = Offset(idx * slotW + 4.dp.toPx(), 0f),
                            size = Size(slotW - 8.dp.toPx(), size.height),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }

                    val mHeight = ((pt.morningLitres / maxVal) * (size.height - 12.dp.toPx())).toFloat().coerceAtLeast(3f)
                    val eHeight = ((pt.eveningLitres / maxVal) * (size.height - 12.dp.toPx())).toFloat().coerceAtLeast(3f)

                    drawRoundRect(
                        color = extras.morningSeries,
                        topLeft = Offset(centerX - barW - gap / 2f, size.height - mHeight),
                        size = Size(barW, mHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = extras.eveningSeries,
                        topLeft = Offset(centerX + gap / 2f, size.height - eHeight),
                        size = Size(barW, eHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                points.forEachIndexed { idx, pt ->
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == selectedIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun SingleBarChartCard(
    title: String,
    subtitle: String,
    points: List<NamedValuePoint>,
    unitSuffix: String = "L",
    barColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(points) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (points.isNotEmpty() && selectedIdx in points.indices) {
                val p = points[selectedIdx]
                Spacer(modifier = Modifier.height(6.dp))
                val formatted = when (unitSuffix) {
                    "₹" -> DateUtils.formatInr(p.value)
                    "L" -> DateUtils.formatLitres(p.value)
                    "pts" -> "${p.value.toInt()} pts"
                    "°C" -> String.format(java.util.Locale.US, "%.1f °C", p.value)
                    else -> String.format(java.util.Locale.US, "%.1f %s", p.value, unitSuffix)
                }
                Text(
                    text = "${p.label}: $formatted",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            val maxVal = (points.maxOfOrNull { it.value } ?: 0.0).coerceAtLeast(1.0)
            val gridColor = MaterialTheme.colorScheme.outlineVariant

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(130.dp)
                    .pointerInput(points) {
                        detectTapGestures { offset ->
                            if (points.isNotEmpty()) {
                                val slot = (offset.x / (size.width.toFloat() / points.size)).toInt()
                                    .coerceIn(0, points.lastIndex)
                                selectedIdx = slot
                            }
                        }
                    }
            ) {
                if (points.isEmpty()) return@Canvas
                val slotW = size.width / points.size
                val barW = (slotW * 0.48f).coerceAtMost(32.dp.toPx())

                for (i in 0..2) {
                    val y = size.height * (i / 2f)
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                }

                points.forEachIndexed { idx, pt ->
                    val h = ((pt.value / maxVal) * (size.height - 10.dp.toPx())).toFloat().coerceAtLeast(4f)
                    val x = idx * slotW + (slotW - barW) / 2f
                    drawRoundRect(
                        color = if (idx == selectedIdx) barColor else barColor.copy(alpha = 0.65f),
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                points.forEachIndexed { idx, pt ->
                    Text(
                        text = pt.label.take(7),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                        color = if (idx == selectedIdx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun BreakdownProgressCard(
    title: String,
    items: List<Pair<String, Double>>,
    isCurrency: Boolean = true,
    modifier: Modifier = Modifier
) {
    val total = items.sumOf { it.second }.coerceAtLeast(1.0)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(12.dp))
            if (items.isEmpty()) {
                Text(
                    "No records available yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEach { (label, amount) ->
                    val pct = (amount / total).toFloat().coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (isCurrency) DateUtils.formatInr(amount) else DateUtils.formatLitres(amount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50)),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
fun SensorTrendChartCard(
    title: String,
    subtitle: String,
    points: List<NamedValuePoint>,
    unitSuffix: String,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    var selectedIdx by remember(points) { mutableIntStateOf((points.size - 1).coerceAtLeast(0)) }

    fun formatValue(value: Double): String = when (unitSuffix) {
        "°C" -> String.format(java.util.Locale.US, "%.1f °C", value)
        "pts" -> "${value.toInt()} pts"
        else -> String.format(java.util.Locale.US, "%.1f %s", value, unitSuffix)
    }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (points.isNotEmpty() && selectedIdx in points.indices) {
                    val selected = points[selectedIdx]
                    Surface(
                        color = lineColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "${selected.label} • ${formatValue(selected.value)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = lineColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val rawMin = points.minOfOrNull { it.value } ?: 0.0
            val rawMax = points.maxOfOrNull { it.value } ?: 1.0
            val pad = ((rawMax - rawMin) * 0.15).coerceAtLeast(1.0)
            val minBound = (rawMin - pad).let { if (unitSuffix == "pts") it.coerceAtLeast(0.0) else it }
            val maxBound = rawMax + pad
            val span = (maxBound - minBound).coerceAtLeast(1.0)
            val gridColor = MaterialTheme.colorScheme.outlineVariant

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .height(136.dp)
                        .padding(end = 8.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatValue(maxBound),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatValue((minBound + maxBound) / 2.0),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatValue(minBound),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(136.dp)
                        .pointerInput(points) {
                            detectTapGestures { offset ->
                                if (points.size > 1) {
                                    val step = size.width.toFloat() / (points.size - 1)
                                    val slot = kotlin.math.round(offset.x / step).toInt()
                                        .coerceIn(0, points.lastIndex)
                                    selectedIdx = slot
                                }
                            }
                        }
                ) {
                    if (points.isEmpty()) return@Canvas
                    val padY = 10.dp.toPx()
                    val padX = 8.dp.toPx()
                    val drawW = (size.width - padX * 2).coerceAtLeast(1f)
                    val drawH = (size.height - padY * 2).coerceAtLeast(1f)

                    for (i in 0..2) {
                        val y = padY + drawH * (i / 2f)
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
                    }

                    val coords = points.mapIndexed { idx, pt ->
                        val x = if (points.size == 1) size.width / 2f
                        else padX + (idx.toFloat() / (points.size - 1)) * drawW
                        val norm = ((pt.value - minBound) / span).toFloat().coerceIn(0f, 1f)
                        val y = padY + (1f - norm) * drawH
                        Offset(x, y)
                    }

                    if (coords.size > 1) {
                        val linePath = Path().apply {
                            moveTo(coords.first().x, coords.first().y)
                            for (i in 1 until coords.size) {
                                lineTo(coords[i].x, coords[i].y)
                            }
                        }
                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(coords.last().x, size.height)
                            lineTo(coords.first().x, size.height)
                            close()
                        }
                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                                startY = padY,
                                endY = size.height
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = lineColor,
                            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }

                    coords.forEachIndexed { idx, c ->
                        val isSelected = idx == selectedIdx
                        if (isSelected) {
                            drawCircle(
                                color = lineColor.copy(alpha = 0.22f),
                                radius = 9.dp.toPx(),
                                center = c
                            )
                        }
                        drawCircle(
                            color = lineColor,
                            radius = if (isSelected) 4.5.dp.toPx() else 3.dp.toPx(),
                            center = c
                        )
                    }
                }
            }

            if (points.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                val labelIndices = when {
                    points.size <= 4 -> points.indices.toList()
                    else -> listOf(0, points.size / 3, (points.size * 2) / 3, points.lastIndex).distinct()
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    labelIndices.forEach { idx ->
                        Text(
                            text = points[idx].label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (idx == selectedIdx) FontWeight.Bold else FontWeight.Normal,
                            color = if (idx == selectedIdx) lineColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
