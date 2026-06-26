package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Star
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.HistoricalRateEntity
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun InteractiveChart(
    historicalRates: List<HistoricalRateEntity>,
    baseCode: String,
    targetCode: String,
    isFavorite: Boolean,
    isWatchlisted: Boolean,
    onToggleFavorite: () -> Unit,
    onToggleWatchlist: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (historicalRates.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(200.dp)
                .background(
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f),
                    RoundedCornerShape(16.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "📈",
                    style = MaterialTheme.typography.displayMedium
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No historical rate trend data",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
    val textLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)

    // Calculate statistics
    val ratesList = historicalRates.map { it.rate }
    val minRate = ratesList.minOrNull() ?: 0.0
    val maxRate = ratesList.maxOrNull() ?: 1.0
    val rateRange = maxRate - minRate
    // Add 10% padding to top and bottom of Y-axis
    val yMin = if (rateRange == 0.0) minRate * 0.9 else minRate - (rateRange * 0.1)
    val yMax = if (rateRange == 0.0) maxRate * 1.1 else maxRate + (rateRange * 0.1)
    val yRange = yMax - yMin

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var activeDragOffset by remember { mutableStateOf<Offset?>(null) }

    val density = LocalDensity.current

    val formatInputDate: (String) -> String = remember {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val formatFunc: (String) -> String = { dateStr ->
            try {
                val date = parser.parse(dateStr)
                if (date != null) formatter.format(date) else dateStr
            } catch (e: Exception) {
                dateStr
            }
        }
        formatFunc
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(16.dp)
            .testTag("interactive_chart_card")
    ) {
        // Chart Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "$baseCode to $targetCode Trend",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    
                    // Favorite Exchange Toggle (Heart)
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = if (isFavorite) "Remove Pair from Favorites" else "Add Pair to Favorites",
                            tint = if (isFavorite) Color(0xFFE91E63) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Watchlist Currency Toggle (Star)
                    IconButton(
                        onClick = onToggleWatchlist,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = if (isWatchlisted) "Remove Currency from Watchlist" else "Add Currency to Watchlist",
                            tint = if (isWatchlisted) Color(0xFFFFB300) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Text(
                    text = "Past 30 Days",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Interactive Tooltip Info
            selectedIndex?.let { index ->
                if (index in historicalRates.indices) {
                    val point = historicalRates[index]
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = String.format("%.4f", point.rate),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = formatInputDate(point.date),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } ?: run {
                // Show average or latest change
                val currentRate = historicalRates.last().rate
                val initialRate = historicalRates.first().rate
                val changePct = if (initialRate != 0.0) ((currentRate - initialRate) / initialRate) * 100 else 0.0
                val changeColor = if (changePct >= 0) Color(0xFF4CAF50) else Color(0xFFF44336)
                val sign = if (changePct >= 0) "+" else ""

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = String.format("%.4f", currentRate),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$sign${String.format("%.2f", changePct)}%",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = changeColor
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Chart Area
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(historicalRates) {
                        detectDragGestures(
                            onDrag = { change, _ ->
                                activeDragOffset = change.position
                                val width = size.width
                                val stepX = width / (historicalRates.size - 1).coerceAtLeast(1)
                                val index = (change.position.x / stepX)
                                    .coerceIn(0f, (historicalRates.size - 1).toFloat())
                                    .roundToInt()
                                selectedIndex = index
                            },
                            onDragEnd = {
                                selectedIndex = null
                                activeDragOffset = null
                            },
                            onDragCancel = {
                                selectedIndex = null
                                activeDragOffset = null
                            }
                        )
                    }
                    .pointerInput(historicalRates) {
                        detectTapGestures(
                            onTap = { position ->
                                val width = size.width
                                val stepX = width / (historicalRates.size - 1).coerceAtLeast(1)
                                val index = (position.x / stepX)
                                    .coerceIn(0f, (historicalRates.size - 1).toFloat())
                                    .roundToInt()
                                selectedIndex = if (selectedIndex == index) null else index
                            }
                        )
                    }
            ) {
                val width = size.width
                val height = size.height

                // 1. Draw Grid lines (Y Axis)
                val gridLines = 4
                for (i in 0..gridLines) {
                    val y = (height / gridLines) * i
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                // 2. Map coordinates
                val pointsCount = historicalRates.size
                val stepX = width / (pointsCount - 1).coerceAtLeast(1)

                val points = historicalRates.mapIndexed { idx, rateEntity ->
                    val x = idx * stepX
                    // Invert Y coordinate since Canvas 0,0 is Top-Left
                    val yRatio = (rateEntity.rate - yMin) / yRange
                    val y = height - (yRatio.toFloat() * height)
                    Offset(x, y)
                }

                // 3. Draw gradient background under line
                if (points.isNotEmpty()) {
                    val fillPath = Path().apply {
                        moveTo(points.first().x, height)
                        points.forEach { lineTo(it.x, it.y) }
                        lineTo(points.last().x, height)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.35f),
                                primaryColor.copy(alpha = 0.0f)
                            )
                        )
                    )
                }

                // 4. Draw curve line
                if (points.isNotEmpty()) {
                    val strokePath = Path().apply {
                        moveTo(points.first().x, points.first().y)
                        for (i in 1 until points.size) {
                            val pPrev = points[i - 1]
                            val pCurr = points[i]
                            // Smooth bezier curve helper
                            val controlPoint1 = Offset(pPrev.x + stepX / 2f, pPrev.y)
                            val controlPoint2 = Offset(pCurr.x - stepX / 2f, pCurr.y)
                            cubicTo(
                                controlPoint1.x, controlPoint1.y,
                                controlPoint2.x, controlPoint2.y,
                                pCurr.x, pCurr.y
                            )
                        }
                    }

                    drawPath(
                        path = strokePath,
                        color = primaryColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    )
                }

                // 5. Draw active interaction vertical line & indicator dot
                selectedIndex?.let { index ->
                    if (index in points.indices) {
                        val activePoint = points[index]

                        // Vertical guide line
                        drawLine(
                            color = primaryColor.copy(alpha = 0.4f),
                            start = Offset(activePoint.x, 0f),
                            end = Offset(activePoint.x, height),
                            strokeWidth = 1.5.dp.toPx()
                        )

                        // Outer ring indicator
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.2f),
                            radius = 12.dp.toPx(),
                            center = activePoint
                        )

                        // Inner solid indicator dot
                        drawCircle(
                            color = primaryColor,
                            radius = 6.dp.toPx(),
                            center = activePoint
                        )
                    }
                }
            }
        }

        // Min/Max and dates labels row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = formatInputDate(historicalRates.first().date),
                style = MaterialTheme.typography.bodySmall,
                color = textLabelColor
            )
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Min: ${String.format("%.4f", minRate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = textLabelColor,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "Max: ${String.format("%.4f", maxRate)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = textLabelColor,
                    fontFamily = FontFamily.Monospace
                )
            }
            Text(
                text = formatInputDate(historicalRates.last().date),
                style = MaterialTheme.typography.bodySmall,
                color = textLabelColor
            )
        }
    }
}

// Float rounded index extension helper
private fun Float.roundToInt(): Int = (this + 0.5f).toInt()
