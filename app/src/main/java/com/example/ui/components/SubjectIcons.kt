package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Biotech
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class SubjectIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

val SubjectIconOptions = listOf(
    SubjectIconOption("book", "General", Icons.Default.Book),
    SubjectIconOption("calculate", "Math", Icons.Default.Calculate),
    SubjectIconOption("science", "Science", Icons.Default.Science),
    SubjectIconOption("biotech", "Biology", Icons.Default.Biotech),
    SubjectIconOption("history", "History", Icons.Default.HistoryEdu),
    SubjectIconOption("language", "Language", Icons.Default.Translate),
    SubjectIconOption("code", "CS", Icons.Default.Code),
    SubjectIconOption("palette", "Art", Icons.Default.Palette),
    SubjectIconOption("music", "Music", Icons.Default.MusicNote),
    SubjectIconOption("public", "Geography", Icons.Default.Public),
    SubjectIconOption("psychology", "Mind", Icons.Default.Psychology),
    SubjectIconOption("architecture", "Design", Icons.Default.Architecture)
)

fun subjectIconForKey(key: String): ImageVector {
    return SubjectIconOptions.find { it.key == key }?.icon ?: Icons.Default.Book
}

@Composable
fun SubjectIconBadge(
    iconKey: String,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp
) {
    val corner = (size.value * 0.28f).dp
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(corner))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.32f), RoundedCornerShape(corner)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = subjectIconForKey(iconKey),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(iconSize)
        )
    }
}
