package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.AchievementTier
import com.example.domain.ArenaSocialConstants
import com.example.domain.SocialAchievementDef
import com.example.ui.theme.FocentraThemeTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders one of 12 original student vector avatars using Compose Canvas.
 * Zero network fetches, zero photo uploads, completely safe for students.
 */
@Composable
fun ArenaAvatarArt(
    avatarId: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier,
    ringSelected: Boolean = false
) {
    val option = ArenaSocialConstants.avatarFor(avatarId)
    val primary = Color(option.primaryHex)
    val secondary = Color(option.secondaryHex)
    val borderColor = if (ringSelected) MaterialTheme.colorScheme.primary else primary.copy(alpha = 0.45f)

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(primary.copy(alpha = 0.25f), secondary)))
            .border(if (ringSelected) 2.dp else 1.dp, borderColor, CircleShape)
            .semantics { contentDescription = "${option.label} avatar" },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size * 0.62f)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val stroke = Stroke(width = w * 0.09f, cap = StrokeCap.Round)

            when (option.symbol) {
                "leaf" -> {
                    val p = Path().apply {
                        moveTo(w * 0.2f, h * 0.82f)
                        quadraticTo(w * 0.15f, h * 0.22f, w * 0.82f, h * 0.16f)
                        quadraticTo(w * 0.82f, h * 0.78f, w * 0.2f, h * 0.82f)
                        close()
                    }
                    drawPath(p, color = primary.copy(alpha = 0.9f))
                    drawLine(secondary, Offset(w * 0.24f, h * 0.76f), Offset(w * 0.68f, h * 0.3f), strokeWidth = w * 0.07f, cap = StrokeCap.Round)
                }
                "owl" -> {
                    drawCircle(primary, radius = w * 0.32f, center = Offset(cx, cy + h * 0.06f), style = stroke)
                    drawCircle(primary, radius = w * 0.08f, center = Offset(cx - w * 0.13f, cy))
                    drawCircle(primary, radius = w * 0.08f, center = Offset(cx + w * 0.13f, cy))
                    drawLine(primary, Offset(cx - w * 0.24f, cy - h * 0.22f), Offset(cx - w * 0.12f, cy - h * 0.12f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                    drawLine(primary, Offset(cx + w * 0.24f, cy - h * 0.22f), Offset(cx + w * 0.12f, cy - h * 0.12f), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                }
                "flame" -> {
                    val p = Path().apply {
                        moveTo(cx, h * 0.08f)
                        cubicTo(w * 0.92f, h * 0.42f, w * 0.84f, h * 0.9f, cx, h * 0.92f)
                        cubicTo(w * 0.16f, h * 0.9f, w * 0.08f, h * 0.48f, cx, h * 0.08f)
                        close()
                    }
                    drawPath(p, color = primary)
                    drawCircle(secondary.copy(alpha = 0.7f), radius = w * 0.16f, center = Offset(cx, h * 0.68f))
                }
                "compass" -> {
                    drawCircle(primary, radius = w * 0.4f, style = stroke)
                    val needle = Path().apply {
                        moveTo(w * 0.72f, h * 0.28f)
                        lineTo(cx + w * 0.07f, cy + h * 0.07f)
                        lineTo(w * 0.28f, h * 0.72f)
                        lineTo(cx - w * 0.07f, cy - h * 0.07f)
                        close()
                    }
                    drawPath(needle, color = primary)
                }
                "gem" -> {
                    val p = Path().apply {
                        moveTo(w * 0.26f, h * 0.22f)
                        lineTo(w * 0.74f, h * 0.22f)
                        lineTo(w * 0.9f, h * 0.44f)
                        lineTo(cx, h * 0.88f)
                        lineTo(w * 0.1f, h * 0.44f)
                        close()
                    }
                    drawPath(p, color = primary)
                    drawLine(secondary, Offset(w * 0.1f, h * 0.44f), Offset(w * 0.9f, h * 0.44f), strokeWidth = w * 0.06f)
                }
                "sun" -> {
                    drawCircle(primary, radius = w * 0.22f)
                    for (i in 0 until 8) {
                        val angle = i * PI / 4.0
                        val sx = cx + (cos(angle) * w * 0.31f).toFloat()
                        val sy = cy + (sin(angle) * h * 0.31f).toFloat()
                        val ex = cx + (cos(angle) * w * 0.44f).toFloat()
                        val ey = cy + (sin(angle) * h * 0.44f).toFloat()
                        drawLine(primary, Offset(sx, sy), Offset(ex, ey), strokeWidth = w * 0.08f, cap = StrokeCap.Round)
                    }
                }
                "moon" -> {
                    drawCircle(primary, radius = w * 0.36f, center = Offset(cx, cy))
                    drawCircle(secondary, radius = w * 0.3f, center = Offset(cx + w * 0.16f, cy - h * 0.1f))
                }
                "book" -> {
                    drawRoundRect(primary, Offset(w * 0.14f, h * 0.22f), Size(w * 0.72f, h * 0.56f), CornerRadius(w * 0.1f), style = stroke)
                    drawLine(primary, Offset(cx, h * 0.22f), Offset(cx, h * 0.78f), strokeWidth = w * 0.07f)
                }
                "peak" -> {
                    val p = Path().apply {
                        moveTo(w * 0.1f, h * 0.8f)
                        lineTo(w * 0.42f, h * 0.24f)
                        lineTo(w * 0.62f, h * 0.56f)
                        lineTo(w * 0.74f, h * 0.38f)
                        lineTo(w * 0.92f, h * 0.8f)
                        close()
                    }
                    drawPath(p, color = primary)
                }
                "star" -> {
                    val p = Path()
                    for (i in 0 until 10) {
                        val r = if (i % 2 == 0) w * 0.44f else w * 0.19f
                        val angle = (i * PI / 5.0) - (PI / 2.0)
                        val px = cx + (cos(angle) * r).toFloat()
                        val py = cy + (sin(angle) * r).toFloat()
                        if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
                    }
                    p.close()
                    drawPath(p, color = primary)
                }
                "atom" -> {
                    drawCircle(primary, radius = w * 0.1f)
                    drawOval(primary, Offset(w * 0.1f, h * 0.33f), Size(w * 0.8f, h * 0.34f), style = Stroke(width = w * 0.07f))
                    drawOval(primary, Offset(w * 0.33f, h * 0.1f), Size(w * 0.34f, h * 0.8f), style = Stroke(width = w * 0.07f))
                }
                else -> { // crown
                    val p = Path().apply {
                        moveTo(w * 0.14f, h * 0.76f)
                        lineTo(w * 0.14f, h * 0.34f)
                        lineTo(w * 0.36f, h * 0.52f)
                        lineTo(cx, h * 0.2f)
                        lineTo(w * 0.64f, h * 0.52f)
                        lineTo(w * 0.86f, h * 0.34f)
                        lineTo(w * 0.86f, h * 0.76f)
                        close()
                    }
                    drawPath(p, color = primary)
                }
            }
        }
    }
}

@Composable
fun ArenaGroupAvatarArt(
    avatarKey: String,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val option = ArenaSocialConstants.avatarFor(avatarKey)
    val primary = Color(option.primaryHex)
    val secondary = Color(option.secondaryHex)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(primary.copy(alpha = 0.25f), secondary)))
            .border(1.dp, primary.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Groups,
            contentDescription = "Community emblem",
            tint = primary,
            modifier = Modifier.size(size * 0.55f)
        )
    }
}

@Composable
fun SocialBadgeIcon(
    def: SocialAchievementDef,
    unlocked: Boolean,
    size: Dp = 42.dp
) {
    val ext = FocentraThemeTokens.colors
    val tint = if (!unlocked) ext.textMuted else when (def.tier) {
        AchievementTier.BRONZE -> Color(0xFFD19363)
        AchievementTier.SILVER -> Color(0xFFB8C7CC)
        AchievementTier.GOLD -> ext.amberHighlight
        AchievementTier.PLATINUM -> MaterialTheme.colorScheme.primary
        AchievementTier.SPECIAL -> Color(0xFF8BE8B5)
    }
    val icon = when (def.iconKey) {
        "friends" -> Icons.Default.Group
        "room" -> Icons.Default.MeetingRoom
        "group" -> Icons.Default.Groups
        "heart" -> Icons.Default.Favorite
        "trophy" -> Icons.Default.EmojiEvents
        "target" -> Icons.Default.TrackChanges
        "crown" -> Icons.Default.WorkspacePremium
        "star" -> Icons.Default.Star
        else -> Icons.Default.MilitaryTech
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(14.dp))
            .background(if (unlocked) tint.copy(alpha = 0.16f) else ext.cardBorder.copy(alpha = 0.25f))
            .border(1.dp, if (unlocked) tint.copy(alpha = 0.48f) else ext.cardBorder, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = def.title, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}
