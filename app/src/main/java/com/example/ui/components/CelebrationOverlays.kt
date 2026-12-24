package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.AchievementEntity
import com.example.domain.AchievementTier
import com.example.domain.StreakMilestoneUtils
import com.example.domain.TimeUtils
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch

/**
 * Premium Achievement Unlocked overlay.
 * Dim background -> glowing badge enter (scale + slight rotation) -> particle burst
 * -> crisp details -> skip/dismiss button. Respects Reduced Motion & Confetti toggles.
 */
@Composable
fun AchievementUnlockOverlay(
    achievement: AchievementEntity,
    onDismiss: () -> Unit,
    onViewCenter: () -> Unit
) {
    val motion = LocalFocentraMotionConfig.current
    val tier = remember(achievement.tier) { AchievementTier.fromKey(achievement.tier) }
    val palette = remember(tier) { tierPaletteFor(tier, unlocked = true) }

    val dimAlpha = remember(achievement.code) { Animatable(if (motion.allowMotion) 0f else 1f) }
    val badgeScale = remember(achievement.code) { Animatable(if (motion.allowMotion) 0.35f else 1f) }
    val badgeRotation = remember(achievement.code) { Animatable(if (motion.allowMotion) -18f else 0f) }
    val cardAlpha = remember(achievement.code) { Animatable(if (motion.allowMotion) 0f else 1f) }

    LaunchedEffect(achievement.code) {
        if (motion.allowMotion) {
            launch { dimAlpha.animateTo(1f, tween(240)) }
            launch {
                badgeScale.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                )
            }
            launch {
                badgeRotation.animateTo(
                    0f,
                    spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow)
                )
            }
            launch { cardAlpha.animateTo(1f, tween(340, delayMillis = 120)) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.76f * dimAlpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("achievement_unlock_overlay"),
        contentAlignment = Alignment.Center
    ) {
        FocentraParticleBurst(
            triggerKey = "ach_${achievement.code}",
            colors = listOf(
                palette.rimLight,
                palette.faceLight,
                Color(0xFF4ADE80),
                Color(0xFFD7FF64),
                Color.White
            )
        )

        Surface(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .alpha(cardAlpha.value)
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(palette.rimLight.copy(alpha = 0.65f), palette.rimDark.copy(alpha = 0.35f))
                    ),
                    shape = RoundedCornerShape(28.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.glow.copy(alpha = 0.16f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "${tier.label.uppercase()} BADGE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = palette.labelColor
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = badgeScale.value
                        scaleY = badgeScale.value
                        rotationZ = badgeRotation.value
                    },
                    contentAlignment = Alignment.Center
                ) {
                    AchievementBadgeArt(
                        iconName = achievement.iconName,
                        tierKey = achievement.tier,
                        unlocked = true,
                        size = 124.dp,
                        showGlow = true
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Achievement Unlocked!",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = achievement.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = achievement.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                FocentraPrimaryButton(
                    text = "Collect Badge",
                    onClick = onDismiss,
                    testTag = "achievement_collect_btn"
                )
                Spacer(modifier = Modifier.height(8.dp))
                FocentraSecondaryButton(
                    text = "View All Badges",
                    onClick = onViewCenter,
                    testTag = "achievement_view_all_btn"
                )
            }
        }
    }
}

/**
 * Progressive Streak Milestone celebration overlay (3, 7, 14, 30, 50, 100 days).
 */
@Composable
fun StreakMilestoneOverlay(
    milestoneDays: Int,
    bestStreak: Int,
    onDismiss: () -> Unit
) {
    val motion = LocalFocentraMotionConfig.current
    val scale = remember(milestoneDays) { Animatable(if (motion.allowMotion) 0.55f else 1f) }
    val alpha = remember(milestoneDays) { Animatable(if (motion.allowMotion) 0f else 1f) }

    LaunchedEffect(milestoneDays) {
        if (motion.allowMotion) {
            launch { alpha.animateTo(1f, tween(260)) }
            launch {
                scale.animateTo(
                    1f,
                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.74f * alpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("streak_milestone_overlay"),
        contentAlignment = Alignment.Center
    ) {
        FocentraParticleBurst(
            triggerKey = "streak_$milestoneDays",
            colors = listOf(Color(0xFFFBBF24), Color(0xFFFB923C), Color(0xFFFDE047), Color(0xFF4ADE80), Color(0xFFF97316))
        )

        Surface(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 356.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                }
                .border(
                    width = 1.dp,
                    color = Color(0xFFFBBF24).copy(alpha = 0.5f),
                    shape = RoundedCornerShape(28.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FocentraAnimatedFlame(
                    streakDays = milestoneDays,
                    size = 82.dp,
                    isMilestoneHighlight = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "$milestoneDays",
                    style = MaterialTheme.typography.displayMedium.copy(fontFamily = MonoFontFamily),
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFDE047)
                )
                Text(
                    text = StreakMilestoneUtils.milestoneTitle(milestoneDays),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = StreakMilestoneUtils.milestoneMessage(milestoneDays),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Best streak: $bestStreak days",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(22.dp))
                FocentraPrimaryButton(
                    text = "Keep It Going",
                    onClick = onDismiss,
                    testTag = "streak_milestone_dismiss_btn"
                )
            }
        }
    }
}

/**
 * Daily Goal Completion celebration overlay. Triggered once per day when target is genuinely reached.
 */
@Composable
fun DailyGoalCompleteOverlay(
    studiedMinutes: Int,
    goalMinutes: Int,
    sessionsCompleted: Int,
    onDismiss: () -> Unit
) {
    val motion = LocalFocentraMotionConfig.current
    val pct = ((studiedMinutes.toFloat() / goalMinutes.coerceAtLeast(1)) * 100f).toInt().coerceAtLeast(100)
    val alpha = remember { Animatable(if (motion.allowMotion) 0f else 1f) }
    val ringProgress = remember { Animatable(if (motion.allowMotion) 0.1f else 1f) }
    val ext = FocentraThemeTokens.colors

    LaunchedEffect(Unit) {
        if (motion.allowMotion) {
            launch { alpha.animateTo(1f, tween(250)) }
            launch { ringProgress.animateTo(1f, tween(850, easing = FastOutSlowInEasing)) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f * alpha.value))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
            .testTag("daily_goal_complete_overlay"),
        contentAlignment = Alignment.Center
    ) {
        FocentraParticleBurst(
            triggerKey = "daily_goal_${studiedMinutes}_${goalMinutes}",
            colors = listOf(Color(0xFF4ADE80), Color(0xFFD7FF64), Color(0xFF34D399), Color(0xFFE5F3D8))
        )

        Surface(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 356.dp)
                .fillMaxWidth()
                .alpha(alpha.value)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(28.dp)
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                FocentraAnimatedProgressRing(
                    progress = ringProgress.value,
                    size = 112.dp,
                    strokeWidth = 10.dp,
                    progressColor = MaterialTheme.colorScheme.primary,
                    completeColor = ext.highlight
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.Bold,
                        color = ext.highlight
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Daily Goal Complete!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "You met today's study target with steady focus.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(vertical = 14.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = TimeUtils.formatDurationMinutes(studiedMinutes),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text("Studied", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$sessionsCompleted",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text("Sessions", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = TimeUtils.formatDurationMinutes(goalMinutes),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text("Goal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                FocentraPrimaryButton(
                    text = "Done",
                    onClick = onDismiss,
                    testTag = "daily_goal_dismiss_btn"
                )
            }
        }
    }
}
