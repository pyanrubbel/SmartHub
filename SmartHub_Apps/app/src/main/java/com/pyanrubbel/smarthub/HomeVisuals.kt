package com.pyanrubbel.smarthub

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding

internal enum class SmartHubIcon {
    Home,
    Navigation,
    Music,
    Bluetooth,
    Wifi,
    Cellular,
    Battery,
    Weather,
    Location
}

@Composable
internal fun HubCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color? = null,
    borderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val colors = CardDefaults.cardColors(
        containerColor = containerColor ?: MaterialTheme.colorScheme.surface
    )
    val elevation = CardDefaults.cardElevation(
        defaultElevation = 0.dp,
        pressedElevation = 0.dp,
        focusedElevation = 0.dp,
        hoveredElevation = 0.dp,
        draggedElevation = 0.dp,
        disabledElevation = 0.dp
    )
    val border = BorderStroke(
        1.dp,
        borderColor ?: if (onClick == null) {
            MaterialTheme.colorScheme.outlineVariant
        } else {
            MaterialTheme.colorScheme.outline
        }
    )

    if (onClick == null) {
        Card(
            modifier = modifier,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            content = content
        )
    } else {
        Card(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            shape = shape,
            colors = colors,
            elevation = elevation,
            border = border,
            content = content
        )
    }
}

@Composable
internal fun HubPageHeader(
    eyebrow: String,
    title: String,
    supportingText: String? = null,
    accent: Color = MaterialTheme.colorScheme.primary,
    titleModifier: Modifier = Modifier
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            eyebrow.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = titleModifier
        )
        if (!supportingText.isNullOrBlank()) {
            Text(
                supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun SmartHubLogo(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier = modifier.size(40.dp)) {
        val corner = size.minDimension * 0.3f
        drawRoundRect(
            color = primary,
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(corner)
        )

        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val node = size.minDimension * 0.09f
        val radius = size.minDimension * 0.3f
        val points = listOf(
            Offset(center.x, center.y - radius),
            Offset(center.x + radius, center.y),
            Offset(center.x, center.y + radius),
            Offset(center.x - radius, center.y)
        )
        points.forEach { point ->
            drawLine(
                color = onPrimary,
                start = center,
                end = point,
                strokeWidth = size.minDimension * 0.055f,
                cap = StrokeCap.Round
            )
            drawCircle(onPrimary, node, point)
        }
            drawCircle(onPrimary, size.minDimension * 0.13f, center)
            drawCircle(primary, size.minDimension * 0.055f, center)
    }
}

@Composable
internal fun SmartHubGlyph(
    icon: SmartHubIcon,
    tint: Color,
    modifier: Modifier = Modifier,
    batteryPercent: Int? = null
) {
    Canvas(modifier = modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val strokeWidth = size.minDimension * 0.11f
        val stroke = Stroke(
            width = strokeWidth,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )

        when (icon) {
            SmartHubIcon.Home -> {
                val house = Path().apply {
                    moveTo(w * 0.12f, h * 0.48f)
                    lineTo(cx, h * 0.12f)
                    lineTo(w * 0.88f, h * 0.48f)
                    lineTo(w * 0.78f, h * 0.48f)
                    lineTo(w * 0.78f, h * 0.88f)
                    lineTo(w * 0.56f, h * 0.88f)
                    lineTo(w * 0.56f, h * 0.64f)
                    lineTo(w * 0.42f, h * 0.64f)
                    lineTo(w * 0.42f, h * 0.88f)
                    lineTo(w * 0.22f, h * 0.88f)
                    lineTo(w * 0.22f, h * 0.48f)
                    close()
                }
                drawPath(house, tint, style = stroke)
            }

            SmartHubIcon.Navigation -> {
                drawCircle(
                    tint,
                    radius = size.minDimension * 0.38f,
                    center = Offset(cx, cy),
                    style = stroke
                )
                val pointer = Path().apply {
                    moveTo(cx + w * 0.18f, cy - h * 0.2f)
                    lineTo(cx + w * 0.04f, cy + h * 0.06f)
                    lineTo(cx - w * 0.16f, cy + h * 0.2f)
                    lineTo(cx - w * 0.04f, cy - h * 0.05f)
                    close()
                }
                drawPath(pointer, tint)
            }

            SmartHubIcon.Music -> {
                val note = Path().apply {
                    moveTo(w * 0.58f, h * 0.18f)
                    lineTo(w * 0.58f, h * 0.67f)
                    cubicTo(w * 0.53f, h * 0.58f, w * 0.32f, h * 0.59f, w * 0.24f, h * 0.72f)
                }
                drawPath(note, tint, style = stroke)
                drawLine(
                    tint,
                    Offset(w * 0.58f, h * 0.18f),
                    Offset(w * 0.82f, h * 0.12f),
                    strokeWidth,
                    StrokeCap.Round
                )
                drawLine(
                    tint,
                    Offset(w * 0.82f, h * 0.12f),
                    Offset(w * 0.82f, h * 0.53f),
                    strokeWidth,
                    StrokeCap.Round
                )
                drawCircle(tint, w * 0.11f, Offset(w * 0.24f, h * 0.78f))
                drawCircle(tint, w * 0.11f, Offset(w * 0.7f, h * 0.68f))
            }

            SmartHubIcon.Bluetooth -> {
                val side = w * 0.31f
                val top = h * 0.12f
                val bottom = h * 0.88f
                val mid = h * 0.5f
                val path = Path().apply {
                    moveTo(cx, top)
                    lineTo(cx + side, cy - h * 0.16f)
                    lineTo(cx, mid)
                    lineTo(cx + side, cy + h * 0.16f)
                    lineTo(cx, bottom)
                    moveTo(cx - side, cy - h * 0.16f)
                    lineTo(cx, mid)
                    lineTo(cx - side, cy + h * 0.16f)
                }
                drawPath(path, tint, style = stroke)
                drawLine(tint, Offset(cx, top), Offset(cx, bottom), strokeWidth, StrokeCap.Round)
            }

            SmartHubIcon.Wifi -> {
                for (fraction in listOf(0.82f, 0.56f, 0.3f)) {
                    val arcSize = Size(w * fraction, h * fraction)
                    drawArc(
                        color = tint,
                        startAngle = 225f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(cx - arcSize.width / 2f, cy - arcSize.height / 2f),
                        size = arcSize,
                        style = stroke
                    )
                }
                drawCircle(tint, strokeWidth * 0.8f, Offset(cx, cy + h * 0.32f))
            }

            SmartHubIcon.Cellular -> {
                val barWidth = w * 0.14f
                val gap = w * 0.07f
                val barHeights = listOf(0.28f, 0.45f, 0.63f, 0.82f)
                barHeights.forEachIndexed { index, fraction ->
                    val left = w * 0.12f + index * (barWidth + gap)
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(left, h * (1f - fraction) * 0.88f),
                        size = Size(barWidth, h * fraction * 0.88f),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth * 0.35f)
                    )
                }
            }

            SmartHubIcon.Battery -> {
                val frameLeft = w * 0.1f
                val frameTop = h * 0.25f
                val frameWidth = w * 0.72f
                val frameHeight = h * 0.5f
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(frameLeft, frameTop),
                    size = Size(frameWidth, frameHeight),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.08f),
                    style = stroke
                )
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(frameLeft + frameWidth, h * 0.4f),
                    size = Size(w * 0.1f, h * 0.2f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.05f)
                )
                val fillFraction = ((batteryPercent ?: 0).coerceIn(0, 100)) / 100f
                if (fillFraction > 0f) {
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(frameLeft + w * 0.08f, frameTop + h * 0.09f),
                        size = Size(
                            (frameWidth - w * 0.16f) * fillFraction,
                            frameHeight - h * 0.18f
                        ),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(h * 0.04f)
                    )
                }
            }

            SmartHubIcon.Weather -> {
                val sun = Offset(w * 0.34f, h * 0.36f)
                val sunRadius = size.minDimension * 0.12f
                drawCircle(tint, sunRadius, sun, style = stroke)
                for (angle in 0..7) {
                    val radians = Math.toRadians(angle * 45.0)
                    val inner = sunRadius * 1.6f
                    val outer = sunRadius * 2.25f
                    drawLine(
                        tint,
                        Offset(
                            sun.x + kotlin.math.cos(radians).toFloat() * inner,
                            sun.y + kotlin.math.sin(radians).toFloat() * inner
                        ),
                        Offset(
                            sun.x + kotlin.math.cos(radians).toFloat() * outer,
                            sun.y + kotlin.math.sin(radians).toFloat() * outer
                        ),
                        strokeWidth,
                        StrokeCap.Round
                    )
                }
                val cloud = Path().apply {
                    moveTo(w * 0.2f, h * 0.68f)
                    cubicTo(w * 0.2f, h * 0.57f, w * 0.31f, h * 0.52f, w * 0.4f, h * 0.55f)
                    cubicTo(w * 0.45f, h * 0.34f, w * 0.76f, h * 0.37f, w * 0.77f, h * 0.59f)
                    cubicTo(w * 0.95f, h * 0.58f, w * 0.93f, h * 0.8f, w * 0.77f, h * 0.8f)
                    lineTo(w * 0.32f, h * 0.8f)
                    cubicTo(w * 0.24f, h * 0.8f, w * 0.2f, h * 0.75f, w * 0.2f, h * 0.68f)
                }
                drawPath(cloud, tint, style = stroke)
            }

            SmartHubIcon.Location -> {
                val pin = Path().apply {
                    moveTo(cx, h * 0.9f)
                    cubicTo(w * 0.4f, h * 0.67f, w * 0.18f, h * 0.48f, w * 0.18f, h * 0.34f)
                    cubicTo(w * 0.18f, h * 0.08f, w * 0.82f, h * 0.08f, w * 0.82f, h * 0.34f)
                    cubicTo(w * 0.82f, h * 0.48f, w * 0.6f, h * 0.67f, cx, h * 0.9f)
                }
                drawPath(pin, tint, style = stroke)
                drawCircle(tint, size.minDimension * 0.1f, Offset(cx, h * 0.34f), style = stroke)
            }
        }
    }
}
