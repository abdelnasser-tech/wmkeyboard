package com.wasimaster.wmkeyboard.core.theme

import com.wasimaster.wmkeyboard.theme.R

/**
 * The Yandex Keyboard look, as a built-in theme family (YWM Keyboard).
 *
 * Colours and geometry are the values Yandex Keyboard's default day/night
 * theme resolves to: neutral grays, letter and function keys the same tone,
 * a 6 dp corner radius, and the blue enter key as the only saturated
 * surface. The light half is its day counterpart. Applying either half in
 * the Themes gallery also applies the Yandex layout preset (number row,
 * hints, toolbar, Yandex fade) — see `useTheme`.
 */
private val YandexLight = ThemeSpec(
    id = "builtin_yandex_light",
    name = "Yandex Light",
    dark = false,
    boardBackground = 0xFFEBEEF2,
    keyBackground = 0xFFFFFFFF,
    keyText = 0xFF000000,
    modifierKeyBackground = 0xFFDFE1E3,
    modifierKeyText = 0xFF000000,
    enterKeyBackground = 0xFF4E65FF,
    enterKeyText = 0xFFFFFFFF,
    pressedKeyBackground = 0xFFE5E5E5,
    accent = 0xFF4E65FF,
    gestureTrailColor = 0xFF4E65FF,
    popupBackground = 0xFFD6DBE0,
    popupText = 0xFF000000,
    toolbarIcon = 0xFF000000,
    toolCircleBackground = 0xFFDFE1E3,
    toolCircleActiveBackground = 0xFFC4C6C9,
    chipBackground = 0xFFDFE1E3,
    suggestionText = 0xB3000000,
    hintText = 0xFFB3B3B3,
    keyCornerRadiusDp = 6,
    keyBorderWidthDp = 0f,
    fontId = "default",
)

val YandexThemes: List<ThemeSpec> = listOf(
    ThemeSpec(
        id = "builtin_yandex",
        name = "Yandex",
        dark = true,
        boardBackground = 0xFF121212,
        keyBackground = 0xFF2D2D2D,
        keyText = 0xFFE7E7E7,
        modifierKeyBackground = 0xFF2D2D2D,
        modifierKeyText = 0xFFE7E7E7,
        enterKeyBackground = 0xFF4E65FF,
        enterKeyText = 0xFFFFFFFF,
        pressedKeyBackground = 0xFF474747,
        accent = 0xFF4E65FF,
        gestureTrailColor = 0xFF4E65FF,
        popupBackground = 0xFF2D2D2D,
        popupText = 0xFFE7E7E7,
        toolbarIcon = 0xFFE7E7E7,
        toolCircleBackground = 0xFF2D2D2D,
        toolCircleActiveBackground = 0xFF474747,
        chipBackground = 0xFF2D2D2D,
        suggestionText = 0xFFE7E7E7,
        hintText = 0xFFABABAB,
        keyCornerRadiusDp = 6,
        keyBorderWidthDp = 0f,
        fontId = "default",
        variants = listOf(YandexLight),
    ),
)

internal val YandexThemeNameRes: Map<String, Int> = mapOf(
    "builtin_yandex" to R.string.core_theme_builtin_yandex_label,
    "builtin_yandex_light" to R.string.core_theme_builtin_yandex_light_label,
)

internal val YandexThemeFamilyNameRes: Map<String, Int> = mapOf(
    "builtin_yandex" to R.string.core_theme_family_yandex_label,
)
