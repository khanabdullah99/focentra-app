package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AchievementEntity
import com.example.domain.AchievementCategory
import com.example.domain.AchievementTier
import com.example.domain.TimeUtils
import com.example.ui.FocentraViewModel
import com.example.ui.components.AchievementBadgeArt
import com.example.ui.components.FocentraAnimatedCounter
import com.example.ui.components.FocentraAnimatedProgressRing
import com.example.ui.components.FocentraBackdrop
import com.example.ui.components.FocentraCard
import com.example.ui.components.FocentraChip
import com.example.ui.components.FocentraProgressBar
import com.example.ui.components.FocentraTopBar
import com.example.ui.components.SectionHeader
import com.example.ui.components.tierPaletteFor
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

@Composable
fun AchievementsScreen(
    vm: FocentraViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val achievements by vm.achievements.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val level = remember(prefs.totalXp) { TimeUtils.xpLevelInfo(prefs.totalXp) }

    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedBadge by remember { mutableStateOf<AchievementEntity?>(null) }

    val unlockedList = remember(achievements) {
        achievements.filter { it.unlockedAtMillis != null }
            .sortedByDescending { it.unlockedAtMillis ?: 0L }
    }
    val totalCount = achievements.size
    val unlockedCount = unlockedList.size
    val completionPct = if (totalCount > 0) ((unlockedCount * 100f) / totalCount).toInt() else 0

    val filtered = remember(achievements, selectedCategory) {
        val base = if (selectedCategory == "ALL") achievements
        else achievements.filter { it.category.equals(selectedCategory, ignoreCase = true) }
        base.sortedWith(
            compareByDescending<AchievementEntity> { it.unlockedAtMillis != null }
                .thenByDescending { (it.currentValue.toFloat() / it.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f) }
                .thenBy { it.targetValue }
        )
    }

    val chunkedRows = remember(filtered) { filtered.chunked(2) }

    selectedBadge?.let { ach ->
        AchievementDetailDialog(
            achievement = ach,
            onDismiss = { selectedBadge = null }
        )
    }

    FocentraBackdrop {
        Box(
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.fillMaxSize().widthIn(max = 600.dp)) {
                FocentraTopBar(
                    title = "Achievements",
                    subtitle = "Level ${level.levelNumber} • ${level.title}",
                    onBack = onBack
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Summary Header Card
                    item {
                        FocentraCard(elevated = true, highlightedBorder = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                FocentraAnimatedProgressRing(
                                    progress = if (totalCount > 0) unlockedCount.toFloat() / totalCount else 0f,
                                    size = 86.dp,
                                    strokeWidth = 8.dp,
                                    completeColor = FocentraThemeTokens.colors.highlight
                                ) {
                                    FocentraAnimatedCounter(
                                        value = completionPct,
                                        suffix = "%",
                                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Badge Collection",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FocentraAnimatedCounter(
                                            value = unlockedCount,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontFamily = MonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "/ $totalCount unlocked",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(bottom = 4.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    FocentraProgressBar(progress = level.progressToNext, height = 6.dp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${prefs.totalXp} XP • Next level at ${level.nextLevelXp}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Recently Unlocked strip
                    if (unlockedList.isNotEmpty()) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SectionHeader(title = "Recently Unlocked")
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(unlockedList.take(8), key = { "recent_${it.code}" }) { ach ->
                                        val tier = AchievementTier.fromKey(ach.tier)
                                        val pal = tierPaletteFor(tier, unlocked = true)
                                        FocentraCard(
                                            elevated = true,
                                            onClick = {
                                                vm.playUiTap()
                                                selectedBadge = ach
                                            },
                                            modifier = Modifier.width(126.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                AchievementBadgeArt(
                                                    iconName = ach.iconName,
                                                    tierKey = ach.tier,
                                                    unlocked = true,
                                                    size = 64.dp
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                                Text(
                                                    text = ach.title,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    textAlign = TextAlign.Center
                                                )
                                                Text(
                                                    text = tier.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = pal.labelColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Category filter chips
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FocentraChip(
                                label = "All",
                                selected = selectedCategory == "ALL",
                                onClick = {
                                    vm.playUiTap()
                                    selectedCategory = "ALL"
                                }
                            )
                            AchievementCategory.entries.forEach { cat ->
                                FocentraChip(
                                    label = cat.label,
                                    selected = selectedCategory == cat.key,
                                    onClick = {
                                        vm.playUiTap()
                                        selectedCategory = cat.key
                                    }
                                )
                            }
                        }
                    }

                    // Collectible 2-column grid
                    items(chunkedRows, key = { row -> row.joinToString("_") { it.code } }) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            rowItems.forEach { ach ->
                                AchievementGridCard(
                                    achievement = ach,
                                    onClick = {
                                        vm.playUiTap()
                                        selectedBadge = ach
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowItems.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AchievementGridCard(
    achievement: AchievementEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val unlocked = achievement.unlockedAtMillis != null
    val tier = remember(achievement.tier) { AchievementTier.fromKey(achievement.tier) }
    val palette = remember(tier, unlocked) { tierPaletteFor(tier, unlocked) }
    val prog = (achievement.currentValue.toFloat() / achievement.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)

    FocentraCard(
        elevated = unlocked,
        highlightedBorder = unlocked,
        onClick = onClick,
        modifier = modifier.testTag("ach_card_${achievement.code}")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tier.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.labelColor
                )
                if (!unlocked) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Locked",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            AchievementBadgeArt(
                iconName = achievement.iconName,
                tierKey = achievement.tier,
                unlocked = unlocked,
                size = 72.dp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = achievement.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (unlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            FocentraProgressBar(
                progress = prog,
                height = 5.dp,
                accentColor = if (unlocked) palette.glow else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (unlocked) "Unlocked" else "${achievement.currentValue.coerceAtMost(achievement.targetValue)} / ${achievement.targetValue}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = if (unlocked) palette.labelColor else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AchievementDetailDialog(
    achievement: AchievementEntity,
    onDismiss: () -> Unit
) {
    val unlocked = achievement.unlockedAtMillis != null
    val tier = AchievementTier.fromKey(achievement.tier)
    val category = AchievementCategory.fromKey(achievement.category)
    val palette = tierPaletteFor(tier, unlocked)
    val prog = (achievement.currentValue.toFloat() / achievement.targetValue.coerceAtLeast(1)).coerceIn(0f, 1f)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = if (unlocked) palette.glow.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(26.dp)
                )
                .testTag("achievement_detail_dialog"),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.glow.copy(alpha = if (unlocked) 0.16f else 0.08f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${tier.label} • ${category.label}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.labelColor
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(20.dp))
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                AchievementBadgeArt(
                    iconName = achievement.iconName,
                    tierKey = achievement.tier,
                    unlocked = unlocked,
                    size = 118.dp
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = achievement.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = achievement.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                FocentraProgressBar(
                    progress = prog,
                    height = 8.dp,
                    accentColor = if (unlocked) palette.glow else MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (unlocked) "Completed" else "Progress",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${achievement.currentValue} / ${achievement.targetValue}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (achievement.unlockedAtMillis != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = "Unlocked on ${TimeUtils.formatDate(achievement.unlockedAtMillis)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.labelColor,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}
