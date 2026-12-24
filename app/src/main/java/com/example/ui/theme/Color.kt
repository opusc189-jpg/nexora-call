package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Obsidian Signal — Primary Dark Surfaces
val ObsidianBg = Color(0xFF080E1A)
val ObsidianSurface = Color(0xFF0E1729)
val ObsidianSurfaceVariant = Color(0xFF162238)
val ObsidianElevated = Color(0xFF1D2D48)
val ObsidianOutline = Color(0xFF283A5A)
val ObsidianOutlineVariant = Color(0xFF1B2A44)
val ObsidianTextPrimary = Color(0xFFEAF1FA)
val ObsidianTextSecondary = Color(0xFF94A6C2)

// Crisp Cloud — Light Surfaces
val CloudBg = Color(0xFFF3F7FC)
val CloudSurface = Color(0xFFFFFFFF)
val CloudSurfaceVariant = Color(0xFFE8EEF7)
val CloudElevated = Color(0xFFDDE7F3)
val CloudOutline = Color(0xFFCBD7E6)
val CloudOutlineVariant = Color(0xFFE2E9F3)
val CloudTextPrimary = Color(0xFF0D1726)
val CloudTextSecondary = Color(0xFF4F627D)

// Signature Accents
val CyanPrimary = Color(0xFF22D3EE)
val CyanPrimaryDark = Color(0xFF0891B2)
val CyanContainerDark = Color(0xFF0A3342)
val CyanContainerLight = Color(0xFFCFFAFE)

val SignalEmerald = Color(0xFF10B981)
val SignalEmeraldDark = Color(0xFF047857)
val EmeraldContainerDark = Color(0xFF063226)
val EmeraldContainerLight = Color(0xFFD1FAE5)

val CoralError = Color(0xFFF43F5E)
val CoralContainerDark = Color(0xFF3F121D)
val CoralContainerLight = Color(0xFFFFE4E6)

val AmberWarning = Color(0xFFF59E0B)

// Alternate User-Selectable Accent Presets
enum class AccentPreset(
    val id: String,
    val label: String,
    val darkPrimary: Color,
    val lightPrimary: Color,
    val darkContainer: Color,
    val lightContainer: Color,
) {
    CYAN("cyan", "Electric Cyan", Color(0xFF22D3EE), Color(0xFF0891B2), Color(0xFF0A3342), Color(0xFFCFFAFE)),
    EMERALD("emerald", "Signal Emerald", Color(0xFF34D399), Color(0xFF059669), Color(0xFF083529), Color(0xFFD1FAE5)),
    INDIGO("indigo", "Cobalt Pulse", Color(0xFF818CF8), Color(0xFF4F46E5), Color(0xFF1E2252), Color(0xFFE0E7FF)),
    ROSE("rose", "Coral Signal", Color(0xFFFB7185), Color(0xFFE11D48), Color(0xFF471323), Color(0xFFFFE4E6)),
    AMBER("amber", "Solar Amber", Color(0xFFFBBF24), Color(0xFFD97706), Color(0xFF3D2A05), Color(0xFFFEF3C7)),
    VIOLET("violet", "Prism Violet", Color(0xFFC084FC), Color(0xFF9333EA), Color(0xFF2F124C), Color(0xFFF3E8FF));

    companion object {
        fun fromId(id: String): AccentPreset = entries.firstOrNull { it.id == id } ?: CYAN
    }
}
