package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val NexoraShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "Follow System"),
    DARK("dark", "Dark Mode"),
    LIGHT("light", "Light Mode");

    companion object {
        fun fromId(id: String): ThemeMode = entries.firstOrNull { it.id == id } ?: DARK
    }
}

@Composable
fun NexoraCallTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPreset: AccentPreset = AccentPreset.CYAN,
    fontScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = accentPreset.darkPrimary,
            onPrimary = Color(0xFF04131D),
            primaryContainer = accentPreset.darkContainer,
            onPrimaryContainer = Color(0xFFE0FAFF),
            secondary = SignalEmerald,
            onSecondary = Color(0xFF031F16),
            secondaryContainer = EmeraldContainerDark,
            onSecondaryContainer = Color(0xFFA7F3D0),
            tertiary = AmberWarning,
            onTertiary = Color(0xFF2B1B00),
            error = CoralError,
            onError = Color(0xFFFFFFFF),
            errorContainer = CoralContainerDark,
            onErrorContainer = Color(0xFFFECDD3),
            background = ObsidianBg,
            onBackground = ObsidianTextPrimary,
            surface = ObsidianSurface,
            onSurface = ObsidianTextPrimary,
            surfaceVariant = ObsidianSurfaceVariant,
            onSurfaceVariant = ObsidianTextSecondary,
            surfaceContainerLowest = Color(0xFF050A12),
            surfaceContainerLow = ObsidianSurface,
            surfaceContainer = Color(0xFF121D31),
            surfaceContainerHigh = ObsidianSurfaceVariant,
            surfaceContainerHighest = ObsidianElevated,
            outline = ObsidianOutline,
            outlineVariant = ObsidianOutlineVariant,
        )
    } else {
        lightColorScheme(
            primary = accentPreset.lightPrimary,
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = accentPreset.lightContainer,
            onPrimaryContainer = Color(0xFF083344),
            secondary = SignalEmeraldDark,
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = EmeraldContainerLight,
            onSecondaryContainer = Color(0xFF064E3B),
            tertiary = AmberWarning,
            onTertiary = Color(0xFF2B1B00),
            error = CoralError,
            onError = Color(0xFFFFFFFF),
            errorContainer = CoralContainerLight,
            onErrorContainer = Color(0xFF881337),
            background = CloudBg,
            onBackground = CloudTextPrimary,
            surface = CloudSurface,
            onSurface = CloudTextPrimary,
            surfaceVariant = CloudSurfaceVariant,
            onSurfaceVariant = CloudTextSecondary,
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF9FBFE),
            surfaceContainer = Color(0xFFF0F5FB),
            surfaceContainerHigh = CloudSurfaceVariant,
            surfaceContainerHighest = CloudElevated,
            outline = CloudOutline,
            outlineVariant = CloudOutlineVariant,
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildNexoraTypography(fontScale),
        shapes = NexoraShapes,
        content = content,
    )
}
