package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.AchievementTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class TierPalette(
    val rimLight: Color,
    val rimDark: Color,
    val faceLight: Color,
    val faceDark: Color,
    val symbol: Color,
    val glow: Color,
    val labelColor: Color
)

fun tierPaletteFor(tier: AchievementTier, unlocked: Boolean): TierPalette {
    if (!unlocked) {
        return TierPalette(
            rimLight = Color(0xFF42544A),
            rimDark = Color(0xFF233028),
            faceLight = Color(0xFF27362D),
            faceDark = Color(0xFF17221B),
            symbol = Color(0xFF667C6E),
            glow = Color.Transparent,
            labelColor = Color(0xFF889E90)
        )
    }
    return when (tier) {
        AchievementTier.BRONZE -> TierPalette(
            rimLight = Color(0xFFF0B784),
            rimDark = Color(0xFF8C4E22),
            faceLight = Color(0xFFC97B40),
            faceDark = Color(0xFF6F3A16),
            symbol = Color(0xFFFFF1E2),
            glow = Color(0xFFCD7F32),
            labelColor = Color(0xFFE9A970)
        )
        AchievementTier.SILVER -> TierPalette(
            rimLight = Color(0xFFF1F5F9),
            rimDark = Color(0xFF64748B),
            faceLight = Color(0xFFCBD5E1),
            faceDark = Color(0xFF475569),
            symbol = Color(0xFFFFFFFF),
            glow = Color(0xFFCBD5E1),
            labelColor = Color(0xFFE2E8F0)
        )
        AchievementTier.GOLD -> TierPalette(
            rimLight = Color(0xFFFFF2A6),
            rimDark = Color(0xFFB45309),
            faceLight = Color(0xFFFACC15),
            faceDark = Color(0xFFA16207),
            symbol = Color(0xFFFFFBEB),
            glow = Color(0xFFFACC15),
            labelColor = Color(0xFFFDE047)
        )
        AchievementTier.PLATINUM -> TierPalette(
            rimLight = Color(0xFFE0F2FE),
            rimDark = Color(0xFF0E7490),
            faceLight = Color(0xFF67E8F9),
            faceDark = Color(0xFF155E75),
            symbol = Color(0xFFF0F9FF),
            glow = Color(0xFF38BDF8),
            labelColor = Color(0xFF7DD3FC)
        )
        AchievementTier.SPECIAL -> TierPalette(
            rimLight = Color(0xFFE9FFB2),
            rimDark = Color(0xFF15803D),
            faceLight = Color(0xFF4ADE80),
            faceDark = Color(0xFF0F4C2D),
            symbol = Color(0xFFF4FFE8),
            glow = Color(0xFF4ADE80),
            labelColor = Color(0xFFD7FF64)
        )
    }
}

/**
 * Custom vector medal/badge artwork for Focentra Achievements.
 * Renders distinct medal silhouettes per rarity tier (shield, octagon, scalloped seal,
 * hex crystal, crowned sunburst) with metallic gradients, beveled inner ring, specular
 * sheen, and bespoke symbol illustration — never plain icons inside circles.
 */
@Composable
fun AchievementBadgeArt(
    iconName: String,
    tierKey: String,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    showGlow: Boolean = unlocked
) {
    val tier = AchievementTier.fromKey(tierKey)
    val palette = tierPaletteFor(tier, unlocked)

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f

        // 1. Subtle radial aura behind unlocked medals
        if (unlocked && showGlow) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.glow.copy(alpha = 0.34f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = r * 1.25f
                ),
                radius = r * 1.25f,
                center = Offset(cx, cy)
            )
        }

        // 2. Small decorative side ribbon tails for Gold / Platinum / Special
        if (tier == AchievementTier.GOLD || tier == AchievementTier.PLATINUM || tier == AchievementTier.SPECIAL) {
            val leftTail = Path().apply {
                moveTo(cx - r * 0.38f, cy + r * 0.65f)
                lineTo(cx - r * 0.56f, h * 0.96f)
                lineTo(cx - r * 0.28f, h * 0.88f)
                lineTo(cx - r * 0.14f, h * 0.97f)
                lineTo(cx - r * 0.08f, cy + r * 0.72f)
                close()
            }
            val rightTail = Path().apply {
                moveTo(cx + r * 0.38f, cy + r * 0.65f)
                lineTo(cx + r * 0.56f, h * 0.96f)
                lineTo(cx + r * 0.28f, h * 0.88f)
                lineTo(cx + r * 0.14f, h * 0.97f)
                lineTo(cx + r * 0.08f, cy + r * 0.72f)
                close()
            }
            drawPath(leftTail, color = palette.rimDark.copy(alpha = if (unlocked) 0.92f else 0.55f))
            drawPath(rightTail, color = palette.rimDark.copy(alpha = if (unlocked) 0.92f else 0.55f))
        }

        // 3. Outer medal silhouette tailored to rarity tier
        val outerPath = buildTierMedalPath(tier, cx, cy, r)
        drawPath(
            path = outerPath,
            brush = Brush.linearGradient(
                colors = listOf(palette.rimLight, palette.rimDark, palette.rimLight.copy(alpha = 0.8f)),
                start = Offset(cx - r, cy - r),
                end = Offset(cx + r, cy + r)
            )
        )

        // 4. Inner recessed face
        val innerPath = buildTierMedalPath(tier, cx, cy, r * 0.82f)
        drawPath(
            path = innerPath,
            brush = Brush.radialGradient(
                colors = listOf(palette.faceLight, palette.faceDark),
                center = Offset(cx - r * 0.20f, cy - r * 0.24f),
                radius = r * 1.15f
            )
        )

        // 5. Fine inner metallic bevel ring
        drawPath(
            path = buildTierMedalPath(tier, cx, cy, r * 0.73f),
            color = palette.rimLight.copy(alpha = if (unlocked) 0.45f else 0.20f),
            style = Stroke(width = maxOf(1.2f, w * 0.02f))
        )

        // 6. Specular highlight sheen across top-left arc
        if (unlocked) {
            drawArc(
                brush = Brush.linearGradient(
                    colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
                    start = Offset(cx - r * 0.5f, cy - r * 0.7f),
                    end = Offset(cx + r * 0.3f, cy)
                ),
                startAngle = -150f,
                sweepAngle = 110f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.64f, cy - r * 0.64f),
                size = Size(r * 1.28f, r * 1.28f),
                style = Stroke(width = maxOf(2f, w * 0.045f), cap = StrokeCap.Round)
            )
        }

        // 7. Bespoke center emblem artwork
        drawBadgeEmblem(
            iconName = iconName,
            cx = cx,
            cy = cy,
            s = r * 0.44f,
            color = palette.symbol,
            strokeW = maxOf(1.8f, w * 0.042f)
        )
    }
}

private fun buildTierMedalPath(tier: AchievementTier, cx: Float, cy: Float, r: Float): Path {
    return when (tier) {
        AchievementTier.BRONZE -> Path().apply {
            // Classic rounded shield
            moveTo(cx, cy - r * 0.96f)
            lineTo(cx + r * 0.84f, cy - r * 0.62f)
            cubicTo(cx + r * 0.88f, cy + r * 0.16f, cx + r * 0.56f, cy + r * 0.72f, cx, cy + r * 0.98f)
            cubicTo(cx - r * 0.56f, cy + r * 0.72f, cx - r * 0.88f, cy + r * 0.16f, cx - r * 0.84f, cy - r * 0.62f)
            close()
        }
        AchievementTier.SILVER -> polygonPath(cx, cy, r * 0.96f, sides = 8, startAngleDeg = -67.5f)
        AchievementTier.GOLD -> scallopedPath(cx, cy, outerR = r * 1.0f, innerR = r * 0.86f, lobes = 12)
        AchievementTier.PLATINUM -> polygonPath(cx, cy, r * 0.98f, sides = 6, startAngleDeg = -90f)
        AchievementTier.SPECIAL -> scallopedPath(cx, cy, outerR = r * 1.02f, innerR = r * 0.82f, lobes = 8)
    }
}

private fun polygonPath(cx: Float, cy: Float, r: Float, sides: Int, startAngleDeg: Float): Path {
    return Path().apply {
        for (i in 0 until sides) {
            val rad = (startAngleDeg + (360f / sides) * i) * (PI / 180.0)
            val x = cx + (cos(rad) * r).toFloat()
            val y = cy + (sin(rad) * r).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private fun scallopedPath(cx: Float, cy: Float, outerR: Float, innerR: Float, lobes: Int): Path {
    return Path().apply {
        val steps = lobes * 2
        for (i in 0 until steps) {
            val rad = (-90f + (360f / steps) * i) * (PI / 180.0)
            val radMid = (-90f + (360f / steps) * (i + 0.5f)) * (PI / 180.0)
            val r1 = if (i % 2 == 0) outerR else innerR
            val r2 = if (i % 2 == 0) innerR else outerR
            val x1 = cx + (cos(rad) * r1).toFloat()
            val y1 = cy + (sin(rad) * r1).toFloat()
            val x2 = cx + (cos(radMid) * r2).toFloat()
            val y2 = cy + (sin(radMid) * r2).toFloat()
            if (i == 0) moveTo(x1, y1)
            quadraticTo(x1, y1, x2, y2)
        }
        close()
    }
}

private fun DrawScope.drawBadgeEmblem(
    iconName: String,
    cx: Float,
    cy: Float,
    s: Float,
    color: Color,
    strokeW: Float
) {
    val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    when (iconName.lowercase()) {
        "spark" -> {
            val p = Path().apply {
                moveTo(cx, cy - s * 1.15f)
                quadraticTo(cx + s * 0.14f, cy - s * 0.14f, cx + s * 1.10f, cy)
                quadraticTo(cx + s * 0.14f, cy + s * 0.14f, cx, cy + s * 1.15f)
                quadraticTo(cx - s * 0.14f, cy + s * 0.14f, cx - s * 1.10f, cy)
                quadraticTo(cx - s * 0.14f, cy - s * 0.14f, cx, cy - s * 1.15f)
                close()
            }
            drawPath(p, color = color)
        }
        "flame" -> {
            val p = Path().apply {
                moveTo(cx, cy - s * 1.05f)
                cubicTo(cx + s * 0.35f, cy - s * 0.55f, cx + s * 0.85f, cy - s * 0.15f, cx + s * 0.72f, cy + s * 0.48f)
                cubicTo(cx + s * 0.62f, cy + s * 0.90f, cx + s * 0.30f, cy + s * 1.05f, cx, cy + s * 1.05f)
                cubicTo(cx - s * 0.36f, cy + s * 1.05f, cx - s * 0.76f, cy + s * 0.76f, cx - s * 0.72f, cy + s * 0.30f)
                cubicTo(cx - s * 0.68f, cy - s * 0.12f, cx - s * 0.38f, cy - s * 0.32f, cx - s * 0.28f, cy - s * 0.58f)
                cubicTo(cx - s * 0.14f, cy - s * 0.35f, cx - s * 0.08f, cy - s * 0.75f, cx, cy - s * 1.05f)
                close()
            }
            drawPath(p, color = color)
            drawCircle(color = Color(0x55000000), radius = s * 0.24f, center = Offset(cx, cy + s * 0.48f))
        }
        "crown" -> {
            val p = Path().apply {
                moveTo(cx - s * 0.92f, cy + s * 0.62f)
                lineTo(cx - s * 0.92f, cy - s * 0.38f)
                lineTo(cx - s * 0.38f, cy + s * 0.12f)
                lineTo(cx, cy - s * 0.68f)
                lineTo(cx + s * 0.38f, cy + s * 0.12f)
                lineTo(cx + s * 0.92f, cy - s * 0.38f)
                lineTo(cx + s * 0.92f, cy + s * 0.62f)
                close()
            }
            drawPath(p, color = color)
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - s * 0.88f, cy + s * 0.74f),
                size = Size(s * 1.76f, s * 0.22f),
                cornerRadius = CornerRadius(s * 0.1f, s * 0.1f)
            )
        }
        "trophy" -> {
            val cup = Path().apply {
                moveTo(cx - s * 0.62f, cy - s * 0.78f)
                lineTo(cx + s * 0.62f, cy - s * 0.78f)
                lineTo(cx + s * 0.44f, cy + s * 0.10f)
                cubicTo(cx + s * 0.34f, cy + s * 0.44f, cx - s * 0.34f, cy + s * 0.44f, cx - s * 0.44f, cy + s * 0.10f)
                close()
            }
            drawPath(cup, color = color)
            drawLine(color, Offset(cx, cy + s * 0.36f), Offset(cx, cy + s * 0.78f), strokeWidth = strokeW * 1.2f, cap = StrokeCap.Round)
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - s * 0.48f, cy + s * 0.72f),
                size = Size(s * 0.96f, s * 0.24f),
                cornerRadius = CornerRadius(s * 0.1f, s * 0.1f)
            )
            // Handles
            drawArc(
                color = color,
                startAngle = 100f,
                sweepAngle = 170f,
                useCenter = false,
                topLeft = Offset(cx - s * 0.94f, cy - s * 0.62f),
                size = Size(s * 0.50f, s * 0.58f),
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = -90f,
                sweepAngle = 170f,
                useCenter = false,
                topLeft = Offset(cx + s * 0.44f, cy - s * 0.62f),
                size = Size(s * 0.50f, s * 0.58f),
                style = stroke
            )
        }
        "timer" -> {
            drawCircle(color = color, radius = s * 0.76f, center = Offset(cx, cy + s * 0.08f), style = stroke)
            drawLine(color, Offset(cx - s * 0.28f, cy - s * 0.88f), Offset(cx + s * 0.28f, cy - s * 0.88f), strokeW, StrokeCap.Round)
            drawLine(color, Offset(cx, cy + s * 0.08f), Offset(cx, cy - s * 0.36f), strokeW, StrokeCap.Round)
            drawLine(color, Offset(cx, cy + s * 0.08f), Offset(cx + s * 0.32f, cy + s * 0.24f), strokeW, StrokeCap.Round)
        }
        "hourglass" -> {
            val top = Path().apply {
                moveTo(cx - s * 0.62f, cy - s * 0.86f)
                lineTo(cx + s * 0.62f, cy - s * 0.86f)
                lineTo(cx + s * 0.14f, cy)
                lineTo(cx - s * 0.14f, cy)
                close()
            }
            val bot = Path().apply {
                moveTo(cx - s * 0.14f, cy)
                lineTo(cx + s * 0.14f, cy)
                lineTo(cx + s * 0.62f, cy + s * 0.86f)
                lineTo(cx - s * 0.62f, cy + s * 0.86f)
                close()
            }
            drawPath(top, color = color, style = stroke)
            drawPath(bot, color = color, style = stroke)
            drawPath(
                Path().apply {
                    moveTo(cx - s * 0.38f, cy + s * 0.74f)
                    lineTo(cx + s * 0.38f, cy + s * 0.74f)
                    lineTo(cx, cy + s * 0.28f)
                    close()
                },
                color = color
            )
        }
        "shield" -> {
            val p = Path().apply {
                moveTo(cx, cy - s * 0.92f)
                lineTo(cx + s * 0.78f, cy - s * 0.56f)
                cubicTo(cx + s * 0.78f, cy + s * 0.20f, cx + s * 0.48f, cy + s * 0.70f, cx, cy + s * 0.96f)
                cubicTo(cx - s * 0.48f, cy + s * 0.70f, cx - s * 0.78f, cy + s * 0.20f, cx - s * 0.78f, cy - s * 0.56f)
                close()
            }
            drawPath(p, color = color, style = stroke)
            val check = Path().apply {
                moveTo(cx - s * 0.32f, cy + s * 0.04f)
                lineTo(cx - s * 0.06f, cy + s * 0.32f)
                lineTo(cx + s * 0.38f, cy - s * 0.22f)
            }
            drawPath(check, color = color, style = stroke)
        }
        "check" -> {
            val check = Path().apply {
                moveTo(cx - s * 0.72f, cy + s * 0.06f)
                lineTo(cx - s * 0.16f, cy + s * 0.62f)
                lineTo(cx + s * 0.76f, cy - s * 0.52f)
            }
            drawPath(check, color = color, style = Stroke(width = strokeW * 1.35f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        "cycle" -> {
            drawArc(
                color = color,
                startAngle = -60f,
                sweepAngle = 220f,
                useCenter = false,
                topLeft = Offset(cx - s * 0.74f, cy - s * 0.74f),
                size = Size(s * 1.48f, s * 1.48f),
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = 190f,
                sweepAngle = 70f,
                useCenter = false,
                topLeft = Offset(cx - s * 0.74f, cy - s * 0.74f),
                size = Size(s * 1.48f, s * 1.48f),
                style = stroke
            )
            val arrow = Path().apply {
                moveTo(cx + s * 0.10f, cy - s * 0.94f)
                lineTo(cx + s * 0.50f, cy - s * 0.62f)
                lineTo(cx + s * 0.06f, cy - s * 0.36f)
            }
            drawPath(arrow, color = color, style = stroke)
        }
        "goal", "target" -> {
            drawCircle(color = color, radius = s * 0.84f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = color, radius = s * 0.44f, center = Offset(cx, cy), style = stroke)
            drawCircle(color = color, radius = s * 0.16f, center = Offset(cx, cy))
        }
        "laurel" -> {
            drawArc(
                color = color,
                startAngle = 115f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(cx - s * 0.82f, cy - s * 0.72f),
                size = Size(s * 1.64f, s * 1.56f),
                style = stroke
            )
            drawArc(
                color = color,
                startAngle = -70f,
                sweepAngle = 135f,
                useCenter = false,
                topLeft = Offset(cx - s * 0.82f, cy - s * 0.72f),
                size = Size(s * 1.64f, s * 1.56f),
                style = stroke
            )
            val star = Path().apply {
                for (i in 0 until 10) {
                    val rad = (-90f + i * 36f) * (PI / 180.0)
                    val rr = if (i % 2 == 0) s * 0.42f else s * 0.19f
                    val px = cx + (cos(rad) * rr).toFloat()
                    val py = cy + (sin(rad) * rr).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(star, color = color)
        }
        "calendar" -> {
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - s * 0.76f, cy - s * 0.60f),
                size = Size(s * 1.52f, s * 1.38f),
                cornerRadius = CornerRadius(s * 0.22f, s * 0.22f),
                style = stroke
            )
            drawLine(color, Offset(cx - s * 0.76f, cy - s * 0.18f), Offset(cx + s * 0.76f, cy - s * 0.18f), strokeW)
            drawLine(color, Offset(cx - s * 0.36f, cy - s * 0.86f), Offset(cx - s * 0.36f, cy - s * 0.46f), strokeW, StrokeCap.Round)
            drawLine(color, Offset(cx + s * 0.36f, cy - s * 0.86f), Offset(cx + s * 0.36f, cy - s * 0.46f), strokeW, StrokeCap.Round)
            drawCircle(color = color, radius = s * 0.14f, center = Offset(cx, cy + s * 0.28f))
        }
        "book" -> {
            val leftPage = Path().apply {
                moveTo(cx, cy - s * 0.56f)
                cubicTo(cx - s * 0.34f, cy - s * 0.74f, cx - s * 0.66f, cy - s * 0.68f, cx - s * 0.84f, cy - s * 0.52f)
                lineTo(cx - s * 0.84f, cy + s * 0.58f)
                cubicTo(cx - s * 0.60f, cy + s * 0.46f, cx - s * 0.28f, cy + s * 0.46f, cx, cy + s * 0.68f)
                close()
            }
            val rightPage = Path().apply {
                moveTo(cx, cy - s * 0.56f)
                cubicTo(cx + s * 0.34f, cy - s * 0.74f, cx + s * 0.66f, cy - s * 0.68f, cx + s * 0.84f, cy - s * 0.52f)
                lineTo(cx + s * 0.84f, cy + s * 0.58f)
                cubicTo(cx + s * 0.60f, cy + s * 0.46f, cx + s * 0.28f, cy + s * 0.46f, cx, cy + s * 0.68f)
                close()
            }
            drawPath(leftPage, color = color, style = stroke)
            drawPath(rightPage, color = color, style = stroke)
            drawLine(color, Offset(cx, cy - s * 0.56f), Offset(cx, cy + s * 0.68f), strokeW)
        }
        "compass" -> {
            drawCircle(color = color, radius = s * 0.82f, center = Offset(cx, cy), style = stroke)
            val needle = Path().apply {
                moveTo(cx + s * 0.38f, cy - s * 0.38f)
                lineTo(cx + s * 0.10f, cy + s * 0.14f)
                lineTo(cx - s * 0.38f, cy + s * 0.38f)
                lineTo(cx - s * 0.10f, cy - s * 0.14f)
                close()
            }
            drawPath(needle, color = color)
        }
        "sunrise" -> {
            drawArc(
                color = color,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(cx - s * 0.56f, cy - s * 0.24f),
                size = Size(s * 1.12f, s * 1.04f)
            )
            drawLine(color, Offset(cx - s * 0.86f, cy + s * 0.34f), Offset(cx + s * 0.86f, cy + s * 0.34f), strokeW, StrokeCap.Round)
            drawLine(color, Offset(cx, cy - s * 0.84f), Offset(cx, cy - s * 0.46f), strokeW, StrokeCap.Round)
            drawLine(color, Offset(cx - s * 0.64f, cy - s * 0.48f), Offset(cx - s * 0.40f, cy - s * 0.24f), strokeW, StrokeCap.Round)
            drawLine(color, Offset(cx + s * 0.64f, cy - s * 0.48f), Offset(cx + s * 0.40f, cy - s * 0.24f), strokeW, StrokeCap.Round)
        }
        else -> {
            val star = Path().apply {
                for (i in 0 until 10) {
                    val rad = (-90f + i * 36f) * (PI / 180.0)
                    val rr = if (i % 2 == 0) s * 0.88f else s * 0.40f
                    val px = cx + (cos(rad) * rr).toFloat()
                    val py = cy + (sin(rad) * rr).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(star, color = color)
        }
    }
}
