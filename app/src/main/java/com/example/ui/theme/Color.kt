package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Core Tube Mixer Dark Glassmorphic Palette (faithful to Stitch design)
val NavyBackground = Color(0xFF081425)
val SurfaceContainerLowest = Color(0xFF040E1F)
val SurfaceContainerLow = Color(0xFF111C2D)
val SurfaceContainer = Color(0xFF152031)
val SurfaceContainerHigh = Color(0xFF1F2A3C)
val SurfaceContainerHighest = Color(0xFF2A3548)
val SurfaceBright = Color(0xFF2F3A4C)

val PrimaryBlue = Color(0xFFBEC6E0)
val OnPrimaryBlue = Color(0xFF283044)
val PrimaryContainer = Color(0xFF0F172A)
val OnPrimaryContainer = Color(0xFF798098)
val PrimaryFixed = Color(0xFFDAE2FD)

val SecondaryCyan = Color(0xFF7BD0FF)
val OnSecondaryCyan = Color(0xFF00354A)
val SecondaryContainer = Color(0xFF00A6E0)
val OnSecondaryContainer = Color(0xFF00374D)
val SecondaryFixed = Color(0xFFC4E7FF)

val TertiaryPink = Color(0xFFFFB0CD)
val OnTertiaryPink = Color(0xFF640039)
val TertiaryContainer = Color(0xFF36001D)
val OnTertiaryContainer = Color(0xFFE24091)

val OnSurfaceText = Color(0xFFD8E3FB)
val OnSurfaceVariantText = Color(0xFFC6C6CD)
val OutlineColor = Color(0xFF909097)
val OutlineVariantColor = Color(0xFF45464D)

val ErrorRed = Color(0xFFFFB4AB)
val OnErrorRed = Color(0xFF690005)
val ErrorContainerRed = Color(0xFF93000A)
val OnErrorContainerRed = Color(0xFFFFDAD6)

val GlassBorderLight = Color(0x1AFFFFFF)
val GlassCardFill = Color(0x662A3548)
val GlassPanelFill = Color(0xB3152031)

enum class LabThemeStyle(
    val id: String,
    val displayName: String,
    val backgroundColor: Color,
    val blobOne: Color,
    val blobTwo: Color,
    val blobThree: Color,
) {
    CLASSIC_LAB(
        id = "Classic Lab",
        displayName = "Classic Lab",
        backgroundColor = Color(0xFF081425),
        blobOne = Color(0x337BD0FF),
        blobTwo = Color(0x26FFB0CD),
        blobThree = Color(0x26BEC6E0),
    ),
    NEON_CYBER(
        id = "Neon Cyber",
        displayName = "Neon Cyber",
        backgroundColor = Color(0xFF090B1E),
        blobOne = Color(0x3822D3EE),
        blobTwo = Color(0x33EC4899),
        blobThree = Color(0x28A855F7),
    ),
    DEEP_OCEAN(
        id = "Deep Ocean",
        displayName = "Deep Ocean",
        backgroundColor = Color(0xFF041824),
        blobOne = Color(0x3800A6E0),
        blobTwo = Color(0x2B10B981),
        blobThree = Color(0x287BD0FF),
    ),
    GALAXY_NOVA(
        id = "Galaxy Nova",
        displayName = "Galaxy Nova",
        backgroundColor = Color(0xFF100920),
        blobOne = Color(0x33A855F7),
        blobTwo = Color(0x2EF97316),
        blobThree = Color(0x2BFFB0CD),
    );

    companion object {
        fun fromId(raw: String): LabThemeStyle =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: CLASSIC_LAB
    }
}

enum class TubeSkinStyle(
    val id: String,
    val displayName: String,
) {
    GLASS("glass", "Crystal Glass"),
    METAL("metal", "Titanium"),
    NEON("neon", "Neon Rim");

    companion object {
        fun fromId(raw: String): TubeSkinStyle =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: GLASS
    }
}

enum class LiquidColor(
    val key: String,
    val color: Color,
    val highlightColor: Color,
    val displayName: String,
) {
    RED("red", Color(0xFFEF4444), Color(0xFFFCA5A5), "Red"),
    BLUE("blue", Color(0xFF3B82F6), Color(0xFF93C5FD), "Blue"),
    GREEN("green", Color(0xFF10B981), Color(0xFF6EE7B7), "Green"),
    YELLOW("yellow", Color(0xFFFBBF24), Color(0xFFFDE68A), "Yellow"),
    ORANGE("orange", Color(0xFFF97316), Color(0xFFFDBA74), "Orange"),
    PURPLE("purple", Color(0xFFA855F7), Color(0xFFD8B4FE), "Purple"),
    PINK("pink", Color(0xFFEC4899), Color(0xFFF9A8D4), "Pink"),
    CYAN("cyan", Color(0xFF22D3EE), Color(0xFFA5F3FC), "Cyan");

    companion object {
        fun fromKey(key: String): LiquidColor? = entries.firstOrNull { it.key == key }
    }
}
