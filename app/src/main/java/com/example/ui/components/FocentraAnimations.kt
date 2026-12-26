package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Centralized motion configuration for Focentra.
 * Respects both user preferences (Animations, Reduced Motion, Celebrations, Confetti)
 * and the Android system animator duration scale.
 */
@Immutable
data class FocentraMotionConfig(
    val animationsEnabled: Boolean = true,
    val reducedMotion: Boolean = false,
    val celebrationEffectsEnabled: Boolean = true,
    val confettiEnabled: Boolean = true
) {
    val allowMotion: Boolean get() = animationsEnabled && !reducedMotion
    val allowCelebrations: Boolean get() = animationsEnabled && celebrationEffectsEnabled
    val allowConfetti: Boolean get() = allowCelebrations && !reducedMotion && confettiEnabled

    fun durationMs(normal: Int): Int = when {
        !animationsEnabled -> 0
        reducedMotion -> (normal / 3).coerceAtLeast(80)
        else -> normal
    }
}

val LocalFocentraMotionConfig = compositionLocalOf { FocentraMotionConfig() }
val LocalImeVisible = compositionLocalOf { false }

/**
 * Subtle spring press scale for buttons and interactive cards.
 * Uses only graphicsLayer so layout passes are never invalidated.
 */
fun Modifier.focentraPressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val motion = LocalFocentraMotionConfig.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && motion.allowMotion) pressedScale else 1f,
        animationSpec = if (motion.allowMotion) {
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium)
        } else {
            tween(durationMillis = 0)
        },
        label = "press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Smooth animated integer counter for minutes, streaks, unlocked counts, and percentages.
 */
@Composable
fun FocentraAnimatedCounter(
    value: Int,
    style: TextStyle,
    color: Color = MaterialTheme.colorScheme.onSurface,
    suffix: String = "",
    prefix: String = "",
    formatter: ((Int) -> String)? = null,
    modifier: Modifier = Modifier
) {
    val motion = LocalFocentraMotionConfig.current
    val animatedValue by animateIntAsState(
        targetValue = value,
        animationSpec = tween(
            durationMillis = motion.durationMs(560),
            easing = FastOutSlowInEasing
        ),
        label = "animated_counter"
    )
    val display = if (formatter != null) formatter(animatedValue) else animatedValue.toString()
    Text(
        text = "$prefix$display$suffix",
        style = style,
        color = color,
        modifier = modifier
    )
}

/**
 * Smooth animated circular progress ring with optional emerald glow when goal reaches 100%.
 */
@Composable
fun FocentraAnimatedProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    strokeWidth: Dp = 8.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    progressColor: Color = MaterialTheme.colorScheme.primary,
    completeColor: Color = MaterialTheme.colorScheme.primary,
    centerContent: @Composable () -> Unit = {}
) {
    val motion = LocalFocentraMotionConfig.current
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(
            durationMillis = motion.durationMs(700),
            easing = FastOutSlowInEasing
        ),
        label = "progress_ring"
    )
    val activeColor = if (clamped >= 1f) completeColor else progressColor

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Subtle glow halo when completed
            if (clamped >= 1f) {
                drawArc(
                    color = completeColor.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset - 2f, inset - 2f),
                    size = Size(arcSize.width + 4f, arcSize.height + 4f),
                    style = Stroke(width = strokePx + 6f, cap = StrokeCap.Round)
                )
            }

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedProgress > 0.004f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        centerContent()
    }
}

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val color: Color,
    val sizeDp: Float,
    val spinSpeed: Float,
    val isRect: Boolean
)

/**
 * Refined, battery-friendly single-shot particle burst for celebrations.
 * Automatically stops once complete and respects Reduced Motion / Confetti toggles.
 */
@Composable
fun FocentraParticleBurst(
    triggerKey: Any,
    modifier: Modifier = Modifier,
    particleCount: Int = 34,
    colors: List<Color> = listOf(
        Color(0xFF4ADE80),
        Color(0xFFD7FF64),
        Color(0xFFFBBF24),
        Color(0xFFF59E0B),
        Color(0xFF34D399),
        Color(0xFFE5F3D8)
    ),
    durationMs: Int = 1350
) {
    val motion = LocalFocentraMotionConfig.current
    if (!motion.allowConfetti) return

    val progress = remember(triggerKey) { Animatable(0f) }
    val particles = remember(triggerKey, particleCount) {
        val rng = Random(triggerKey.hashCode())
        List(particleCount) { idx ->
            val angle = (idx.toFloat() / particleCount) * (2f * PI.toFloat()) + (rng.nextFloat() - 0.5f) * 0.35f
            ConfettiParticle(
                angleRad = angle,
                speed = 0.52f + rng.nextFloat() * 0.58f,
                color = colors[idx % colors.size],
                sizeDp = 5f + rng.nextFloat() * 5.5f,
                spinSpeed = (rng.nextFloat() - 0.5f) * 420f,
                isRect = rng.nextBoolean()
            )
        }
    }

    LaunchedEffect(triggerKey) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = durationMs, easing = LinearEasing)
        )
    }

    val p = progress.value
    if (p <= 0f || p >= 1f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height * 0.42f
        val maxRadius = minOf(size.width, size.height) * 0.46f
        val alpha = (1f - p * p).coerceIn(0f, 1f)
        val easeOut = 1f - (1f - p) * (1f - p)
        val gravity = size.height * 0.22f * p * p

        particles.forEach { pt ->
            val dist = maxRadius * pt.speed * easeOut
            val x = cx + cos(pt.angleRad) * dist
            val y = cy + sin(pt.angleRad) * dist + gravity
            val s = pt.sizeDp * density * (1f - 0.25f * p)
            rotate(degrees = pt.spinSpeed * p, pivot = Offset(x, y)) {
                if (pt.isRect) {
                    drawRoundRect(
                        color = pt.color.copy(alpha = alpha),
                        topLeft = Offset(x - s * 0.65f, y - s * 0.38f),
                        size = Size(s * 1.3f, s * 0.76f),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                } else {
                    drawCircle(
                        color = pt.color.copy(alpha = alpha),
                        radius = s * 0.48f,
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

/**
 * Custom animated vector flame representing Focentra study streak momentum.
 * Uses subtle organic scale/flicker only when streak > 0 and motion is allowed.
 */
@Composable
fun FocentraAnimatedFlame(
    streakDays: Int,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    isMilestoneHighlight: Boolean = false
) {
    val motion = LocalFocentraMotionConfig.current
    val active = streakDays > 0
    val flicker = if (active && motion.allowMotion) {
        val inf = rememberInfiniteTransition(label = "flame_flicker")
        val f by inf.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.07f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isMilestoneHighlight) 720 else 1150, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "flame_scale"
        )
        f
    } else {
        1f
    }

    val outerTop = when {
        !active -> Color(0xFF566B5E)
        streakDays >= 30 -> Color(0xFFFDE047)
        streakDays >= 7 -> Color(0xFFFBBF24)
        else -> Color(0xFFFB923C)
    }
    val outerBottom = when {
        !active -> Color(0xFF334239)
        streakDays >= 30 -> Color(0xFFEA580C)
        streakDays >= 7 -> Color(0xFFEA580C)
        else -> Color(0xFFDC2626)
    }
    val coreColor = when {
        !active -> Color(0xFF6B8073)
        streakDays >= 14 -> Color(0xFFFEF9C3)
        else -> Color(0xFFFDE68A)
    }

    Canvas(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = flicker
                scaleY = flicker
            }
    ) {
        val w = this.size.width
        val h = this.size.height

        if (active) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(outerTop.copy(alpha = if (isMilestoneHighlight) 0.42f else 0.22f), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.58f),
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * 0.5f, h * 0.58f)
            )
        }

        val outer = Path().apply {
            moveTo(w * 0.50f, h * 0.08f)
            cubicTo(w * 0.62f, h * 0.26f, w * 0.86f, h * 0.42f, w * 0.82f, h * 0.68f)
            cubicTo(w * 0.79f, h * 0.86f, w * 0.64f, h * 0.94f, w * 0.50f, h * 0.94f)
            cubicTo(w * 0.32f, h * 0.94f, w * 0.16f, h * 0.82f, w * 0.18f, h * 0.62f)
            cubicTo(w * 0.20f, h * 0.46f, w * 0.32f, h * 0.38f, w * 0.36f, h * 0.28f)
            cubicTo(w * 0.38f, h * 0.36f, w * 0.42f, h * 0.38f, w * 0.44f, h * 0.24f)
            cubicTo(w * 0.46f, h * 0.16f, w * 0.48f, h * 0.12f, w * 0.50f, h * 0.08f)
            close()
        }
        drawPath(
            path = outer,
            brush = Brush.verticalGradient(
                colors = listOf(outerTop, outerBottom),
                startY = h * 0.08f,
                endY = h * 0.94f
            )
        )

        val inner = Path().apply {
            moveTo(w * 0.50f, h * 0.42f)
            cubicTo(w * 0.59f, h * 0.54f, w * 0.68f, h * 0.62f, w * 0.65f, h * 0.76f)
            cubicTo(w * 0.63f, h * 0.85f, w * 0.56f, h * 0.89f, w * 0.50f, h * 0.89f)
            cubicTo(w * 0.42f, h * 0.89f, w * 0.34f, h * 0.83f, w * 0.36f, h * 0.72f)
            cubicTo(w * 0.38f, h * 0.60f, w * 0.45f, h * 0.52f, w * 0.50f, h * 0.42f)
            close()
        }
        drawPath(
            path = inner,
            color = coreColor.copy(alpha = if (active) 0.92f else 0.55f)
        )
    }
}
