package com.wasimaster.wmkeyboard.core.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the Yandex glyph/height parity numbers measured 2026-12-24 on the
 * user's 1044x2048 screenshots (about 412dp logical width, 2.53 screenshot
 * px per dp), sides identified by strip icons: Yandex letter cap height
 * 72 to 80px against YWM 63px at the old 76/66, fontScale 1.5 preset.
 * Yandex is the larger side.
 *
 * fontScale 1.8 scales the measured 63px to about 76px, mid Yandex range.
 * Keys 78 plus number row 74 add 16dp (about 40px) of board height over
 * 76/66, matching the measured 38 to 40px strip/number-row offset, while
 * the Q row top rises only 8dp (about 20px), matching its measured 21px
 * offset. Do not retune these without a fresh slide re-measure; a value
 * change here is a parity regression until measured otherwise.
 */
class YandexGlyphParityTest {

    @Test
    fun `both Yandex halves carry the measured glyph and height values`() {
        val halves = YandexThemes.flatMap { listOf(it) + it.variants }
        assertEquals(
            listOf("builtin_yandex", "builtin_yandex_light"),
            halves.map { it.id },
        )
        for (half in halves) {
            assertEquals("${half.id} toolbar", 48, half.toolbarHeightDp)
            assertEquals("${half.id} key height", 78, half.keyHeightDp)
            assertEquals("${half.id} number row height", 74, half.numberRowHeightDp)
            assertEquals("${half.id} font scale", 1.8f, half.fontScale)
            assertEquals("${half.id} hint font scale", 1.2f, half.hintFontScale)
            // Four letter rows plus the number row: the total board height
            // the strip offset was measured against.
            assertEquals("${half.id} board rows total", 386, 4 * half.keyHeightDp!! + half.numberRowHeightDp!!)
            // No grey circle behind strip/tool icons on either half:
            // the resting tool fill is the board colour itself.
            assertEquals("${half.id} tool circle is board", half.boardBackground, half.toolCircleBackground)
        }
    }
}
