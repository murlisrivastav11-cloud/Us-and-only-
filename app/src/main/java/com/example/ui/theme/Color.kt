package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Deep midnight / obsidian dark palette
val ObsidianBg = Color(0xFF070914)
val MidnightNavy = Color(0xFF0E1226)
val DeepCardSurface = Color(0xFF151A33)
val ElevatedCardSurface = Color(0xFF1D2342)
val DarkOutline = Color(0xFF2D3559)

// Luminous signature accents: Purple, Rose Pink, Electric Blue
val ElectricViolet = Color(0xFFA855F7)
val SoftViolet = Color(0xFFC084FC)
val RosePink = Color(0xFFF43F8E)
val SoftPink = Color(0xFFFB71A8)
val ElectricBlue = Color(0xFF38BDF8)
val DeepIndigoAccent = Color(0xFF6366F1)

// Semantic status
val OnlineEmerald = Color(0xFF34D399)
val WarningAmber = Color(0xFFFBBF24)
val ErrorCoral = Color(0xFFF87171)

// Light mode refined palette
val LightLavenderBg = Color(0xFFF7F5FC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFEDE9F8)
val LightTextPrimary = Color(0xFF121426)
val LightTextSecondary = Color(0xFF525875)
val LightOutline = Color(0xFFD5CEE8)
val LightVioletPrimary = Color(0xFF7C3AED)
val LightPinkSecondary = Color(0xFFDB2777)
val LightBlueTertiary = Color(0xFF0284C7)

// Signature gradients
val BrandGradient = Brush.linearGradient(
    colors = listOf(ElectricViolet, RosePink, ElectricBlue)
)

val PrimaryButtonGradient = Brush.horizontalGradient(
    colors = listOf(ElectricViolet, RosePink)
)

val SentBubbleGradient = Brush.linearGradient(
    colors = listOf(Color(0xFF7C3AED), Color(0xFFDB2777))
)

val HeroGlowGradient = Brush.verticalGradient(
    colors = listOf(Color(0x00070914), Color(0xCC070914), ObsidianBg)
)
