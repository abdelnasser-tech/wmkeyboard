package com.wasimaster.wmkeyboard.core.theme

import com.wasimaster.wmkeyboard.theme.R

/**
 * The Yandex Keyboard look, as a built-in theme family (YWM Keyboard).
 *
 * The dark half is the user's own Yandex theme: black board and letter
 * keys, white characters and hints, red function and enter keys, no
 * outline. The light half is Yandex's day counterpart. Applying either half in
 * the Themes gallery also applies the Yandex layout preset (number row,
 * hints, toolbar, Yandex fade) — see `useTheme`.
 */
private val YandexLight = ThemeSpec(
    id = "builtin_yandex_light",
    name = "Yandex Light",
    dark = false,
    boardBackground = 0xFFEEEDF4,
    keyBackground = 0xFFFFFFFF,
    keyText = 0xFF1A1B20,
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
    // Bare strip/tool icons, no grey circle: the resting tool fill is
    // the board colour, as the dark half already has it (black on
    // black). The active fill below still marks a lit tool.
    toolCircleBackground = 0xFFEEEDF4,
    toolCircleActiveBackground = 0xFFC4C6C9,
    chipBackground = 0xFFDFE1E3,
    suggestionText = 0xB3000000,
    hintText = 0xFFB3B3B3,
    keyCornerRadiusDp = 6,
    keyBorderWidthDp = 0f,
    fontId = "default",
    // Yandex's board is tall with big letters. User's Yandex
    // keyboard_height_multiplier_portrait = 1.5. First pass (76/66,
    // fontScale 1.5) still measured short and small against Yandex on
    // the user's 1044px-wide screenshots at about 412dp logical width
    // (2.53 screenshot px per dp): letter cap height 63px vs 72 to
    // 80px, strip icons 40px (15.8dp) lower, number row top 38px
    // lower, Q row top 21px lower. The 16dp of added window height
    // must not all sit in the letter rows: the Q top is only 21px
    // (8.3dp) low, and it rises by four times the per-row increase,
    // so keys 78 (+2dp on each of four rows) plus number row 74
    // (+8dp) add the same 16dp, match the strip offset, and land
    // the Q top on Yandex instead of about 10px above it.
    // fontScale 1.8 (23sp base, so 41.4sp letters) puts the cap
    // height near 76px, mid Yandex range. Strip stays 48dp and the
    // editor panel stays 44dp via the preset. Theme overrides beat
    // the stored global key_height; they apply immediately and
    // leave with the theme.
    toolbarHeightDp = 48,
    keyHeightDp = 78,
    numberRowHeightDp = 74,
    keyGapScale = 1.15f,
    fontScale = 1.8f,
    hintFontScale = 1.2f,
    keyOverrides = mapOf(
        "SYMBOLS" to KeyOverride(label = "#1?"),
        "SYMBOLS_MORE" to KeyOverride(label = "=\\<"),
    ),
)

val YandexThemes: List<ThemeSpec> = listOf(
    ThemeSpec(
        id = "builtin_yandex",
        name = "Yandex",
        dark = true,
        boardBackground = 0xFF000000,
        keyBackground = 0xFF000000,
        keyText = 0xFFFFFFFF,
        modifierKeyBackground = 0xFFFF0000,
        modifierKeyText = 0xFF000000,
        enterKeyBackground = 0xFFFF0000,
        enterKeyText = 0xFF000000,
        pressedKeyBackground = 0xFF333333,
        accent = 0xFFFF0000,
        gestureTrailColor = 0xFFFFFFFF,
        popupBackground = 0xFF000000,
        popupText = 0xFFFFFFFF,
        toolbarIcon = 0xFFFFFFFF,
        toolCircleBackground = 0xFF000000,
        toolCircleActiveBackground = 0xFF1A1A1A,
        chipBackground = 0xFF1F1F22,
        suggestionPillBackground = 0x00000000,
        primarySuggestionPillBackground = 0x00000000,
        suggestionText = 0xFFFFFFFF,
        hintText = 0xFFFFFFFF,
        keyCornerRadiusDp = 6,
        keyBorderWidthDp = 0f,
        fontId = "default",
        // Night colours decoded from the user's Yandex theme:
        // bg FF000000, text FFFFFFFF, accent FFFF0000 (pure red).
        // Heights and letter size: see the light half.
        toolbarHeightDp = 48,
        keyHeightDp = 78,
        numberRowHeightDp = 74,
        keyGapScale = 1.15f,
        fontScale = 1.8f,
        hintFontScale = 1.2f,
        keyOverrides = mapOf(
            "SPACE" to KeyOverride(background = 0xFF000000, text = 0xFFFFFFFF, labelScale = 1.6f),
            "SYMBOLS" to KeyOverride(label = "#1?"),
            "SYMBOLS_MORE" to KeyOverride(label = "=\\<"),
        ),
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
