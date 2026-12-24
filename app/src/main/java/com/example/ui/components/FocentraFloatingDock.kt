package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.FocentraThemeTokens

data class DockNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

/**
 * Floating translucent pill bottom dock with a raised warm-amber Focus button in the center.
 * Inspired by calm glassmorphic timer aesthetics while preserving clear Focentra labels & 48dp+ targets.
 */
@Composable
fun FocentraFloatingDock(
    leftItems: List<DockNavItem>,
    rightItems: List<DockNavItem>,
    centerItem: DockNavItem,
    currentRoute: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    val centerSelected = currentRoute == centerItem.route
    val centerElevation by animateDpAsState(
        targetValue = if (centerSelected) 12.dp else 8.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_fab_elevation"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(82.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Glass pill rail
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(32.dp),
                color = if (ext.isDark) ext.bgTop.copy(alpha = 0.88f) else ext.cardElevated.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, ext.cardBorderStrong),
                shadowElevation = 14.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    leftItems.forEach { tab ->
                        DockTabButton(
                            item = tab,
                            selected = currentRoute == tab.route,
                            onClick = { onSelect(tab.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Center gap for the raised amber Focus button
                    Spacer(modifier = Modifier.width(68.dp))
                    rightItems.forEach { tab ->
                        DockTabButton(
                            item = tab,
                            selected = currentRoute == tab.route,
                            onClick = { onSelect(tab.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Raised Warm-Amber Focus Action Button
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 2.dp)
                    .size(58.dp)
                    .shadow(
                        elevation = centerElevation,
                        shape = CircleShape,
                        ambientColor = ext.amberAccent.copy(alpha = 0.55f),
                        spotColor = ext.amberAccent.copy(alpha = 0.55f)
                    )
                    .clip(CircleShape)
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(ext.amberHighlight, ext.amberAccent)
                        )
                    )
                    .border(
                        width = if (centerSelected) 2.dp else 1.dp,
                        color = if (centerSelected) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.25f),
                        shape = CircleShape
                    )
                    .clickable { onSelect(centerItem.route) }
                    .testTag(centerItem.tag),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (centerSelected) centerItem.selectedIcon else centerItem.unselectedIcon,
                    contentDescription = centerItem.label,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun DockTabButton(
    item: DockNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    val iconColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "dock_icon_color"
    )
    val pillBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = if (ext.isDark) 0.16f else 0.14f) else Color.Transparent,
        label = "dock_pill_bg"
    )

    Column(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(pillBg)
            .clickable(onClick = onClick)
            .testTag(item.tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
            contentDescription = item.label,
            tint = iconColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = iconColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
