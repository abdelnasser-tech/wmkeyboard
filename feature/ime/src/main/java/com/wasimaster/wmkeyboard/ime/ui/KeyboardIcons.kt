package com.wasimaster.wmkeyboard.ime.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Key glyphs neither Material icon set has, drawn by hand in the Material
 * Symbols outlined style. The shift arrows used to live here too; Symbols has
 * them now (`SymbolIcons.Shift` and friends).
 */
object KeyboardIcons {

    private const val VIEWPORT = 24f

    /**
     * ⌦ — backspace pointing the other way, for the forward-delete key. The
     * material set has no forward-delete glyph, and mirroring its backspace
     * with an RTL modifier was not an option: the icon is auto-mirrored, so it
     * would flip back the moment the layout direction did.
     */
    /**
     * "Pass" in a rounded square, the way Samsung Keyboard's Samsung Pass
     * tile reads (YWM Keyboard). Drawn by hand as letter strokes — no
     * Samsung asset — so it tints and scales like every other tool glyph.
     */
    val SamsungPass: ImageVector by lazy {
        ImageVector.Builder(
            name = "SamsungPass",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // Rounded square.
                moveTo(7f, 4.5f)
                horizontalLineTo(17f)
                quadTo(20.5f, 4.5f, 20.5f, 8f)
                verticalLineTo(16f)
                quadTo(20.5f, 19.5f, 17f, 19.5f)
                horizontalLineTo(7f)
                quadTo(3.5f, 19.5f, 3.5f, 16f)
                verticalLineTo(8f)
                quadTo(3.5f, 4.5f, 7f, 4.5f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.15f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                // P
                moveTo(6.2f, 15.2f); verticalLineTo(8.8f); horizontalLineTo(8.4f)
                verticalLineTo(12f); horizontalLineTo(6.2f)
                // a
                moveTo(10f, 15.2f); verticalLineTo(11.4f); horizontalLineTo(12.6f)
                verticalLineTo(15.2f)
                moveTo(10f, 13.3f); horizontalLineTo(12.6f)
                // s
                moveTo(15.8f, 11.4f); horizontalLineTo(14.2f); verticalLineTo(13.3f)
                horizontalLineTo(15.8f); verticalLineTo(15.2f); horizontalLineTo(14.2f)
                // s
                moveTo(18.6f, 11.4f); horizontalLineTo(17f); verticalLineTo(13.3f)
                horizontalLineTo(18.6f); verticalLineTo(15.2f); horizontalLineTo(17f)
            }
        }.build()
    }

    val ForwardDelete: ImageVector by lazy {
        ImageVector.Builder(
            name = "ForwardDelete",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).apply {
            // Body: a rounded slab tapering to a point on the leading edge.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(3.2f, 5.2f)
                horizontalLineTo(15.4f)
                lineTo(21.2f, 12f)
                lineTo(15.4f, 18.8f)
                horizontalLineTo(3.2f)
                close()
            }
            // The × inside, centred in the square part of the slab.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(6.8f, 9.2f)
                lineTo(12.4f, 14.8f)
                moveTo(12.4f, 9.2f)
                lineTo(6.8f, 14.8f)
            }
        }.build()
    }

    /**
     * The tie (⁀) of the No space key: one arc joining what is on either side
     * of it. The character itself sits at the top of its line, so drawn as
     * text it read as a corner hint (issue #863); this one is centred, and its
     * stroke is heavier than its neighbours' because it is the only line the
     * key has. It is its own mirror image.
     */
    val NoSpace: ImageVector by lazy {
        ImageVector.Builder(
            name = "NoSpace",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                // The curve only reaches halfway to its control point, so the
                // arc runs from y 9 to y 15.
                moveTo(3.5f, 15f)
                quadTo(12f, 3f, 20.5f, 15f)
            }
        }.build()
    }

    /**
     * The tie with a chevron after it, for No space after the next key. After
     * is the way the text runs, so it mirrors with the layout direction.
     */
    val NoSpaceNext: ImageVector by lazy {
        ImageVector.Builder(
            name = "NoSpaceNext",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
            autoMirror = true,
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(2.5f, 15f)
                quadTo(8.1f, 3f, 13.7f, 15f)
                moveTo(18f, 8.5f)
                lineTo(21.5f, 12f)
                lineTo(18f, 15.5f)
            }
        }.build()
    }

    /**
     * The zero-width non-joiner, Persian's half-space: a dashed bar with a
     * triangle either side pointing away from it, the letters held apart, the
     * way Gboard draws the key (#1737). The layouts spell the key `◌│◌`, which
     * drew as two stray circles. It is its own mirror image.
     */
    val ZeroWidthNonJoiner: ImageVector by lazy {
        ImageVector.Builder(
            name = "ZeroWidthNonJoiner",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).apply {
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.6f, 7.8f)
                lineTo(3.4f, 12f)
                lineTo(8.6f, 16.2f)
                close()
                moveTo(15.4f, 7.8f)
                lineTo(20.6f, 12f)
                lineTo(15.4f, 16.2f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 4.6f)
                verticalLineTo(7.4f)
                moveTo(12f, 10.6f)
                verticalLineTo(13.4f)
                moveTo(12f, 16.6f)
                verticalLineTo(19.4f)
            }
        }.build()
    }

    /**
     * Incognito glyph (hat + glasses), for the toolbar indicator — the
     * material set has no incognito icon and the 🕶 emoji ignored theming.
     */
    val Incognito: ImageVector by lazy {
        ImageVector.Builder(
            name = "Incognito",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).apply {
            // Hat crown.
            path(fill = SolidColor(Color.Black)) {
                moveTo(8.1f, 9.4f)
                lineTo(9.1f, 4.6f)
                quadTo(9.3f, 3.8f, 10.1f, 3.8f)
                horizontalLineTo(13.9f)
                quadTo(14.7f, 3.8f, 14.9f, 4.6f)
                lineTo(15.9f, 9.4f)
                close()
            }
            // Brim.
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.6f, 10.4f)
                horizontalLineTo(20.4f)
                verticalLineTo(11.9f)
                horizontalLineTo(3.6f)
                close()
            }
            // Glasses: two lenses joined by a short bridge.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(10.6f, 16.9f)
                arcTo(2.55f, 2.55f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.59f, 16.85f)
                moveTo(18.7f, 16.9f)
                arcTo(2.55f, 2.55f, 0f, isMoreThanHalf = true, isPositiveArc = true, 18.69f, 16.85f)
                moveTo(10.8f, 16.3f)
                quadTo(12f, 15.6f, 13.2f, 16.3f)
            }
        }.build()
    }

    /**
     * Yandex's Selection mode glyph: a T inside a dotted box (YWM
     * Keyboard). Material's FormatShapes is an A in a solid box, which
     * read as a different button beside Yandex's editor row. Drawn by
     * hand — no Yandex asset — so it tints like every other tool glyph.
     */
    val SelectMode: ImageVector by lazy {
        ImageVector.Builder(
            name = "SelectMode",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = VIEWPORT,
            viewportHeight = VIEWPORT,
        ).apply {
            // Dotted box: four dashed sides, corners left open the way
            // Yandex's selection rectangle reads.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.7f,
                strokeLineCap = StrokeCap.Round,
            ) {
                // Top and bottom.
                moveTo(6.5f, 4.5f); horizontalLineTo(9.5f)
                moveTo(14.5f, 4.5f); horizontalLineTo(17.5f)
                moveTo(6.5f, 19.5f); horizontalLineTo(9.5f)
                moveTo(14.5f, 19.5f); horizontalLineTo(17.5f)
                // Left and right.
                moveTo(4.5f, 6.5f); verticalLineTo(9.5f)
                moveTo(4.5f, 14.5f); verticalLineTo(17.5f)
                moveTo(19.5f, 6.5f); verticalLineTo(9.5f)
                moveTo(19.5f, 14.5f); verticalLineTo(17.5f)
            }
            // The T.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(8.5f, 8.5f); horizontalLineTo(15.5f)
                moveTo(12f, 8.5f); verticalLineTo(16f)
            }
        }.build()
    }
}
