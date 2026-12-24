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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

@Composable
fun FocentraBackdrop(
    modifier: Modifier = Modifier,
    bottomGlow: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    val ext = FocentraThemeTokens.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(ext.bgTop, ext.bgBottom)
                    )
                )
                // Upper-right deep forest emerald ambient wash
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ext.emerald.copy(alpha = if (ext.isDark) 0.24f else 0.14f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.10f),
                        radius = size.width * 0.92f
                    ),
                    radius = size.width * 0.92f,
                    center = Offset(size.width * 0.85f, size.height * 0.10f)
                )
                // Lower-left forest depth bloom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ext.forestDeep.copy(alpha = if (ext.isDark) 0.72f else 0.35f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.14f, size.height * 0.74f),
                        radius = size.width * 0.95f
                    ),
                    radius = size.width * 0.95f,
                    center = Offset(size.width * 0.14f, size.height * 0.74f)
                )
                if (bottomGlow) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                ext.emerald.copy(alpha = if (ext.isDark) 0.20f else 0.10f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.5f, size.height * 0.90f),
                            radius = size.width * 0.78f
                        ),
                        radius = size.width * 0.78f,
                        center = Offset(size.width * 0.5f, size.height * 0.90f)
                    )
                }
            },
        content = content
    )
}

@Composable
fun FocentraCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    highlightedBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val shape = RoundedCornerShape(24.dp)
    val borderColor = if (highlightedBorder) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else if (elevated) {
        ext.cardBorderStrong
    } else {
        ext.cardBorder
    }

    val glassBrush = if (ext.isDark) {
        if (elevated) {
            Brush.verticalGradient(
                colors = listOf(
                    ext.cardElevated.copy(alpha = 0.88f),
                    ext.card.copy(alpha = 0.74f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    ext.card.copy(alpha = 0.76f),
                    ext.bgTop.copy(alpha = 0.62f)
                )
            )
        }
    } else {
        val base = if (elevated) ext.cardElevated else ext.card
        Brush.verticalGradient(colors = listOf(base, base))
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = if (elevated && !ext.isDark) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .background(brush = glassBrush)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Hero translucent emerald-gradient card (#0B3323 -> #087D55) reserved for primary progress
 * surfaces such as the Home Daily Study Progress card and the Active Focus Timer panel.
 */
@Composable
fun FocentraHeroCard(
    modifier: Modifier = Modifier,
    highlightedBorder: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val ext = FocentraThemeTokens.colors
    val shape = RoundedCornerShape(28.dp)
    val borderColor = if (highlightedBorder) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    } else {
        ext.cardBorderStrong
    }
    val heroBrush = if (ext.isDark) {
        Brush.linearGradient(
            colors = listOf(
                ext.forestDeep.copy(alpha = 0.92f),
                ext.bgTop.copy(alpha = 0.88f),
                ext.emerald.copy(alpha = 0.42f)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 1100f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                ext.cardElevated,
                ext.forestDeep.copy(alpha = 0.68f)
            )
        )
    }

    Surface(
        modifier = modifier
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .background(brush = heroBrush)
                .padding(contentPadding),
            content = content
        )
    }
}

/**
 * Distinctive segmented vertical-bar progress indicator inspired by modern forest-green
 * study dashboards: emerald active ticks, dimmed remaining ticks, and a crisp white marker bar.
 */
@Composable
fun SegmentedTickProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    tickCount: Int = 24,
    height: Dp = 30.dp,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    markerColor: Color = Color.White
) {
    val ext = FocentraThemeTokens.colors
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "segmented_tick_progress"
    )
    val inactiveColor = if (ext.isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        ext.ringTrack
    }

    val resolvedMarkerColor = if (ext.isDark) markerColor else MaterialTheme.colorScheme.onBackground

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics {
                contentDescription = "${(clamped * 100).toInt()} percent complete"
            }
    ) {
        val count = tickCount.coerceAtLeast(6)
        val step = size.width / count
        val barW = (step * 0.56f).coerceIn(3.dp.toPx(), 7.dp.toPx())
        val activeIndex = ((animated * (count - 1))).toInt().coerceIn(0, count - 1)
        val tickH = size.height * 0.72f
        val tickTop = (size.height - tickH) / 2f

        for (i in 0 until count) {
            val x = i * step + (step - barW) / 2f
            val isMarker = i == activeIndex && animated > 0.01f
            if (isMarker) {
                drawRoundRect(
                    color = resolvedMarkerColor,
                    topLeft = Offset(x - 0.5.dp.toPx(), 0f),
                    size = Size(barW + 1.dp.toPx(), size.height),
                    cornerRadius = CornerRadius((barW + 1.dp.toPx()) / 2f, (barW + 1.dp.toPx()) / 2f)
                )
            } else {
                val color = if (i < activeIndex && animated > 0.01f) {
                    val fade = 0.58f + 0.42f * (i.toFloat() / activeIndex.coerceAtLeast(1))
                    activeColor.copy(alpha = fade)
                } else {
                    inactiveColor
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, tickTop),
                    size = Size(barW, tickH),
                    cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                )
            }
        }
    }
}

/**
 * Clean translucent pill switch with optional selective orange (#FF922E) or emerald (#35DA86) accent.
 * Enforces a minimum 48dp touch target for accessibility.
 */
@Composable
fun FocentraSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    useTimerAccent: Boolean = false
) {
    val ext = FocentraThemeTokens.colors
    val accent = if (useTimerAccent) ext.amberAccent else MaterialTheme.colorScheme.primary
    val trackColor = if (checked) {
        if (ext.isDark) Color(0xFFF5F8F5) else accent
    } else {
        if (ext.isDark) Color.White.copy(alpha = 0.14f) else ext.ringTrack
    }
    val thumbOffset by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "focentra_switch_thumb"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .width(52.dp)
            .height(30.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(trackColor)
            .border(
                width = 1.dp,
                color = if (checked) Color.Transparent else ext.cardBorderStrong,
                shape = RoundedCornerShape(100.dp)
            )
            .clickable { onCheckedChange(!checked) }
            .padding(3.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .align(if (thumbOffset > 0.5f) Alignment.CenterEnd else Alignment.CenterStart)
                .clip(CircleShape)
                .background(
                    when {
                        checked && ext.isDark -> accent
                        checked -> Color.White
                        else -> Color.White.copy(alpha = if (ext.isDark) 0.55f else 0.92f)
                    }
                )
        )
    }
}

@Composable
fun FocentraPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val tagMod = if (testTag != null) Modifier.testTag(testTag) else Modifier
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .then(tagMod),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = FocentraThemeTokens.colors.ringTrack,
            disabledContentColor = FocentraThemeTokens.colors.textMuted
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp)
    ) {
        if (icon != null) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.1.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun FocentraTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Navigate back",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailing != null) {
            trailing()
        }
    }
}

/**
 * Refined Focentra circular progress ring with recessed track, subtle emerald sweep gradient,
 * tabular numeric display, and optional crisp directional arrow cap.
 */
@Composable
fun GoalProgressRing(
    progress: Float,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    size: Dp = 216.dp,
    strokeWidth: Dp = 20.dp,
    showArrowCap: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val ext = FocentraThemeTokens.colors
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "goal_ring_progress"
    )
    val highlight = ext.highlight

    Box(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = "$centerTitle, $centerSubtitle, ${(progress.coerceIn(0f, 1f) * 100).toInt()} percent"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + 10.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val radius = arcSize.width / 2f

            // Subtle ambient tint behind active arc (restrained, never flashy)
            if (animatedProgress > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.07f), Color.Transparent),
                        center = center,
                        radius = this.size.width / 2f
                    ),
                    radius = this.size.width / 2f,
                    center = center
                )
            }

            // Recessed track
            drawArc(
                color = ext.ringTrack,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Hairline inner ring for subtle depth
            drawArc(
                color = ext.cardBorder.copy(alpha = 0.65f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset + strokePx * 0.48f, inset + strokePx * 0.48f),
                size = Size(arcSize.width - strokePx * 0.96f, arcSize.height - strokePx * 0.96f),
                style = Stroke(width = 1.dp.toPx())
            )

            val sweep = (animatedProgress * 360f).coerceAtLeast(if (animatedProgress > 0f) 4f else 0f)
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.65f),
                            accentColor,
                            highlight,
                            accentColor
                        ),
                        center = center
                    ),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )

                if (showArrowCap && animatedProgress >= 0.05f) {
                    val endAngleRad = (-90f + sweep) * (PI / 180.0)
                    val tipX = (center.x + radius * cos(endAngleRad)).toFloat()
                    val tipY = (center.y + radius * sin(endAngleRad)).toFloat()
                    val tangentRad = endAngleRad + PI / 2.0
                    val arrowLen = strokePx * 0.25f

                    val dirX = cos(tangentRad).toFloat()
                    val dirY = sin(tangentRad).toFloat()
                    val perpX = -dirY
                    val perpY = dirX

                    val arrowPath = Path().apply {
                        moveTo(tipX + dirX * arrowLen * 0.75f, tipY + dirY * arrowLen * 0.75f)
                        lineTo(
                            tipX - dirX * arrowLen * 0.55f + perpX * arrowLen * 0.75f,
                            tipY - dirY * arrowLen * 0.55f + perpY * arrowLen * 0.75f
                        )
                        moveTo(tipX + dirX * arrowLen * 0.75f, tipY + dirY * arrowLen * 0.75f)
                        lineTo(
                            tipX - dirX * arrowLen * 0.55f - perpX * arrowLen * 0.75f,
                            tipY - dirY * arrowLen * 0.55f - perpY * arrowLen * 0.75f
                        )
                    }
                    drawPath(
                        path = arrowPath,
                        color = ext.bgBottom,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = strokeWidth + 20.dp)
        ) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontSize = if (size >= 220.dp) 34.sp else 28.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

data class DayRingData(
    val label: String,
    val progress: Float,
    val isToday: Boolean,
    val minutesCompleted: Int
)

@Composable
fun WeeklyRingsRow(
    days: List<DayRingData>,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        days.forEach { day ->
            val pillMod = if (day.isToday) {
                Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(ext.cardElevated)
                    .border(1.dp, primaryColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            } else {
                Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
            }
            Column(
                modifier = pillMod.semantics {
                    contentDescription = "${day.label}: ${day.minutesCompleted} minutes"
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(if (day.isToday) primaryColor else Color.Transparent),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = day.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (day.isToday) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Canvas(modifier = Modifier.size(28.dp)) {
                    val stroke = 3.5.dp.toPx()
                    drawArc(
                        color = ext.ringTrack,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    val sweep = (day.progress.coerceIn(0f, 1f) * 360f)
                    if (sweep > 0f) {
                        drawArc(
                            color = if (day.progress >= 1f) ext.highlight else primaryColor,
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = stroke, cap = StrokeCap.Round)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f, fill = false),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (actionText != null && onAction != null) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionText,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    color: Color = MaterialTheme.colorScheme.primary,
    containerColor: Color = color.copy(alpha = 0.13f),
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(100.dp))
            .background(containerColor)
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(100.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    description: String,
    ctaText: String? = null,
    onCta: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    FocentraCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 22.dp, horizontal = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 260.dp)
            )
            if (ctaText != null && onCta != null) {
                Spacer(modifier = Modifier.height(16.dp))
                FocentraPrimaryButton(
                    text = ctaText,
                    onClick = onCta,
                    modifier = Modifier.widthIn(min = 168.dp, max = 220.dp)
                )
            }
        }
    }
}

data class BarChartPoint(
    val label: String,
    val value: Float,
    val valueLabel: String,
    val color: Color? = null
)

@Composable
fun MiniBarChart(
    points: List<BarChartPoint>,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp,
    accentColor: Color = MaterialTheme.colorScheme.primary
) {
    val ext = FocentraThemeTokens.colors
    val maxVal = (points.maxOfOrNull { it.value } ?: 1f).coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            if (points.isEmpty()) return@Canvas
            val count = points.size
            val slotW = size.width / count
            val barW = (slotW * 0.46f).coerceAtMost(32.dp.toPx())
            val maxBarH = size.height - 8.dp.toPx()

            // Subtle mid & bottom guide lines
            drawLine(
                color = ext.divider,
                start = Offset(0f, size.height - maxBarH * 0.5f),
                end = Offset(size.width, size.height - maxBarH * 0.5f),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = ext.cardBorder,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx()
            )

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.value / maxVal).coerceIn(0f, 1f)
                val barH = (maxBarH * ratio).coerceAtLeast(if (pt.value > 0f) 6.dp.toPx() else 2.dp.toPx())
                val x = idx * slotW + (slotW - barW) / 2f
                val y = size.height - barH
                val barColor = pt.color ?: accentColor
                drawRoundRect(
                    color = if (ext.isDark) Color.White.copy(alpha = 0.05f) else ext.ringTrack,
                    topLeft = Offset(x, size.height - maxBarH),
                    size = Size(barW, maxBarH),
                    cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                )
                if (pt.value > 0f) {
                    val highlightTop = androidx.compose.ui.graphics.lerp(barColor, Color.White, 0.24f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                highlightTop,
                                barColor,
                                barColor.copy(alpha = 0.36f)
                            ),
                            startY = y,
                            endY = size.height
                        ),
                        topLeft = Offset(x, y),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(9.dp.toPx(), 9.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { pt ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = pt.valueLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = pt.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
