@file:OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)

package crow.evilo.appearance

import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

// Append enum entries instead of reordering them: Protobuf stores their numeric indices.
@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
enum class ThemePreset { TEAL, GREEN_APPLE, LAVENDER, MIDNIGHT_DUSK, MONOCHROME, DYNAMIC, CUSTOM }

@Serializable
enum class PageTransitionStyle { SLIDE, FADE, SLIDE_FADE }

@Serializable
data class CustomThemeColors(
    @ProtoNumber(1) val primary: Int = 0x006A6B,
    @ProtoNumber(2) val secondary: Int = 0x4B6462,
    @ProtoNumber(3) val tertiary: Int = 0x795A30,
) {
    fun isValid(): Boolean = primary in 0..0xFFFFFF && secondary in 0..0xFFFFFF && tertiary in 0..0xFFFFFF
}

data class AppearanceSettings(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val preset: ThemePreset = ThemePreset.TEAL,
    val customColors: CustomThemeColors = CustomThemeColors(),
    val pageTransition: PageTransitionStyle = PageTransitionStyle.SLIDE_FADE,
) {
    fun usesDarkTheme(systemDark: Boolean): Boolean = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
}

interface AppearanceSettingsRepository {
    val appearanceSettings: Flow<AppearanceSettings>
    suspend fun updateAppearanceSettings(update: (AppearanceSettings) -> AppearanceSettings): AppearanceSettings
}

fun parseThemeColor(value: String): Int? = value.trim().removePrefix("#")
    .takeIf { it.length == 6 && it.all { character -> character in '0'..'9' || character.lowercaseChar() in 'a'..'f' } }
    ?.toIntOrNull(16)

fun themeColorHex(value: Int): String = "#" + value.toString(16).padStart(6, '0').uppercase()
