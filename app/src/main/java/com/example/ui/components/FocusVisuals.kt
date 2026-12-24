package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Open-bottom horseshoe focus gauge inspired by calm glassmorphic timer aesthetics:
 * warm amber-gold sweep gradient with glowing knob marker (or calm mint during breaks).
 */
@Composable
fun FocusArcGauge(
    progress: Float,
    clockText: String,
    centerLabel: String,
    pillText: String,
    isBreakPhase: Boolean,
    isPaused: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 248.dp,
    strokeWidth: Dp = 14.dp
) {
    val ext = FocentraThemeTokens.colors
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "focus_arc_progress"
    )
    val startColor = when {
        isPaused -> ext.warning
        isBreakPhase -> ext.info
        else -> ext.amberAccent
    }
    val endColor = when {
        isPaused -> ext.amberHighlight
        isBreakPhase -> MaterialTheme.colorScheme.primary
        else -> ext.amberHighlight
    }
    val trackColor = if (ext.isDark) Color(0xFFEAF5F0).copy(alpha = 0.85f) else ext.ringTrack

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(size)) {
                val strokePx = strokeWidth.toPx()
                val pad = strokePx + 6.dp.toPx()
                val diameter = this.size.minDimension - pad * 2f
                val topLeft = Offset((this.size.width - diameter) / 2f, (this.size.height - diameter) / 2f)
                val arcSize = Size(diameter, diameter)
                val startAngle = 150f
                val maxSweep = 240f
                val activeSweep = maxSweep * animatedProgress

                // Subtle inner atmospheric halo for calm depth
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            (if (isBreakPhase) ext.emerald else startColor).copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(this.size.width / 2f, this.size.height / 2f),
                        radius = diameter * 0.56f
                    ),
                    radius = diameter * 0.56f,
                    center = Offset(this.size.width / 2f, this.size.height / 2f)
                )

                // Outer frosted remaining track
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = maxSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                // Active amber-gold (or mint during break) arc
                if (activeSweep > 0.5f) {
                    drawArc(
                        brush = Brush.linearGradient(
                            colors = listOf(startColor, endColor),
                            start = Offset(topLeft.x, topLeft.y + diameter),
                            end = Offset(topLeft.x + diameter, topLeft.y)
                        ),
                        startAngle = startAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                }

                // Glowing endpoint knob indicator
                val knobAngleRad = (startAngle + activeSweep) * (PI / 180.0)
                val radius = diameter / 2f
                val cx = this.size.width / 2f + (radius * cos(knobAngleRad)).toFloat()
                val cy = this.size.height / 2f + (radius * sin(knobAngleRad)).toFloat()
                drawCircle(
                    color = endColor.copy(alpha = 0.28f),
                    radius = strokePx * 1.15f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White,
                    radius = strokePx * 0.72f,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = startColor,
                    radius = strokePx * 0.44f,
                    center = Offset(cx, cy)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 10.dp)
            ) {
                Text(
                    text = clockText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontFamily = MonoFontFamily,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = centerLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        letterSpacing = 0.4.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Pill hint directly beneath the open arc mouth
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = ext.cardElevated,
            border = BorderStroke(1.dp, ext.cardBorder)
        ) {
            Text(
                text = pillText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp)
            )
        }
    }
}

/**
 * Tactile 3-action pill control bar (Left icon • Dark circular center action • Right icon)
 * with a subtle upward pointer notch echoing calm physical timer hardware.
 */
@Composable
fun FocusControlDock(
    leftIcon: ImageVector,
    leftContentDescription: String,
    onLeftClick: () -> Unit,
    centerIcon: ImageVector,
    centerContentDescription: String,
    onCenterClick: () -> Unit,
    rightIcon: ImageVector,
    rightContentDescription: String,
    onRightClick: () -> Unit,
    leftTestTag: String? = null,
    centerTestTag: String = "timer_pause_button",
    rightTestTag: String = "timer_stop_button",
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    val pillColor = if (ext.isDark) Color(0xFFE7F2EC) else Color(0xFFE4EFE9)
    val darkButtonColor = if (ext.isDark) Color(0xFF0E1D18) else Color(0xFF102A20)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Subtle upward pointer notch
        Canvas(modifier = Modifier.size(width = 16.dp, height = 8.dp)) {
            val path = Path().apply {
                moveTo(size.width / 2f, 0f)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(path = path, color = pillColor.copy(alpha = 0.85f))
        }
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = pillColor,
            shadowElevation = 6.dp
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onLeftClick,
                    modifier = if (leftTestTag != null) Modifier.testTag(leftTestTag) else Modifier
                ) {
                    Icon(
                        imageVector = leftIcon,
                        contentDescription = leftContentDescription,
                        tint = darkButtonColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(darkButtonColor)
                        .border(2.dp, ext.amberAccent.copy(alpha = 0.35f), CircleShape)
                        .clickable(onClick = onCenterClick)
                        .testTag(centerTestTag),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = centerIcon,
                        contentDescription = centerContentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                IconButton(
                    onClick = onRightClick,
                    modifier = Modifier.testTag(rightTestTag)
                ) {
                    Icon(
                        imageVector = rightIcon,
                        contentDescription = rightContentDescription,
                        tint = darkButtonColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

/**
 * Three tactile rounded numeric tiles (e.g., Focus / Short Break / Long Break)
 * allowing quick one-tap preset cycling right inside the Focus Studio setup card.
 */
@Composable
fun IntervalMetricTiles(
    focusMinutes: Int,
    shortBreakMinutes: Int,
    longBreakMinutes: Int,
    onCycleFocus: () -> Unit,
    onCycleShortBreak: () -> Unit,
    onCycleLongBreak: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = ext.card,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTile("Focus", "$focusMinutes", isPrimary = true, onClick = onCycleFocus, modifier = Modifier.weight(1f))
            MetricTile("Short Break", "$shortBreakMinutes", isPrimary = false, onClick = onCycleShortBreak, modifier = Modifier.weight(1f))
            MetricTile("Long Break", "$longBreakMinutes", isPrimary = false, onClick = onCycleLongBreak, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp)
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(18.dp),
            color = if (isPrimary) {
                ext.amberContainer.copy(alpha = 0.85f)
            } else {
                if (ext.isDark) Color.White.copy(alpha = 0.08f) else ext.cardElevated
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isPrimary) ext.amberAccent.copy(alpha = 0.45f) else ext.cardBorderStrong
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = MonoFontFamily,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (isPrimary) ext.amberHighlight else MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

/**
 * Horizontal session-length bar combining warm amber-gold progress fill with
 * a clean diagonal emerald-hatched remaining track.
 */
@Composable
fun StripedDurationBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp
) {
    val ext = FocentraThemeTokens.colors
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = 300),
        label = "striped_duration_fill"
    )
    val stripeColor = MaterialTheme.colorScheme.primary
    val baseTrack = if (ext.isDark) Color(0xFF10241D) else ext.ringTrack

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(100.dp))
    ) {
        val h = size.height
        val w = size.width
        val corner = CornerRadius(h / 2f, h / 2f)

        // Base recessed track
        drawRoundRect(color = baseTrack, cornerRadius = corner)

        // Diagonal emerald stripes across the full track
        val step = 10.dp.toPx()
        val strokeW = 3.5.dp.toPx()
        var x = -h
        while (x < w + h) {
            drawLine(
                color = stripeColor.copy(alpha = if (ext.isDark) 0.55f else 0.35f),
                start = Offset(x, h),
                end = Offset(x + h * 0.7f, 0f),
                strokeWidth = strokeW,
                cap = StrokeCap.Round
            )
            x += step
        }

        // Filled amber-gold bar clipped cleanly
        val fillW = (w * animated).coerceIn(h, w)
        clipRect(left = 0f, top = 0f, right = fillW, bottom = h) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(ext.amberAccent, ext.amberHighlight)
                ),
                size = Size(fillW, h),
                cornerRadius = corner
            )
        }
    }
}
