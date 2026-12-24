package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Focentra Premium Dark Forest-Green Palette
val ForestBgPrimary = Color(0xFF06120D)     // Primary background canvas
val ForestBgSecondary = Color(0xFF0A1B13)   // Secondary elevated background
val ForestDeep = Color(0xFF0B3323)          // Deep forest green hero/card wash
val ForestEmerald = Color(0xFF087D55)       // Signature emerald mid-tone
val ForestGlow = Color(0xFF0C5239)          // Restrained ambient atmospheric bloom

val VoidDark = ForestBgPrimary
val CardDark = Color(0xB80E2219)            // Translucent dark forest glass card
val CardElevatedDark = Color(0xD9122B20)    // Elevated frosted emerald glass card
val CardBorderDark = Color(0x1FFFFFFF)      // Subtle white 12% specular hairline border
val CardBorderStrongDark = Color(0x28FFFFFF)// Slightly stronger 16% hairline for hero cards
val TrackDark = Color(0xFF132C21)           // Recessed track surface

val EmeraldPrimary = Color(0xFF35DA86)      // Primary accent green
val EmeraldHighlight = Color(0xFF9AF5BB)    // Light mint green highlight
val EmeraldDeep = ForestEmerald
val EmeraldContainerDark = Color(0xFF0D2E20)

// Selective Focus / Timer Accent (orange reserved for important focus actions & timer)
val AmberFocus = Color(0xFFFF922E)          // Signature focus timer orange
val AmberHighlight = Color(0xFFFFC15E)      // Warm golden-amber highlight
val AmberContainerDark = Color(0xFF281A0E)

val TextPrimaryDark = Color(0xFFF5F8F5)     // Crisp primary text
val TextSecondaryDark = Color(0xFFA8B5AD)   // Balanced secondary text
val TextTertiaryDark = Color(0xFF74877C)    // Muted metadata text

val WarningGold = Color(0xFFF5C04F)
val WarningGoldContainer = Color(0xFF2A2110)
val DangerCoral = Color(0xFFFF6B6B)
val DangerCoralContainer = Color(0xFF2D1517)
val InfoMint = Color(0xFF5CE1B8)

// Focentra Light Palette (Optional Light Mode)
val BackgroundLight = Color(0xFFF3F8F5)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceElevatedLight = Color(0xFFE9F2EC)
val BorderLight = Color(0xFFCEDCD3)
val EmeraldPrimaryLight = Color(0xFF0B8A5B)
val EmeraldContainerLight = Color(0xFFD9F3E5)
val TextPrimaryLight = Color(0xFF06120D)
val TextSecondaryLight = Color(0xFF43594D)
val TrackLight = Color(0xFFD5E4DA)

// Subject Palette Choices
val SubjectColors = listOf(
    0xFF35DA86, // Emerald
    0xFF5CE1B8, // Mint Cyan
    0xFFFFC15E, // Warm Gold
    0xFF7DA8FF, // Soft Cobalt
    0xFFFF922E, // Focus Amber
    0xFFC792EA, // Lavender
    0xFF9AF5BB, // Light Green
    0xFFF06292  // Rose
)
