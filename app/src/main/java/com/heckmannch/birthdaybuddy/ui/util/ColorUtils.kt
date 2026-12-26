package com.heckmannch.birthdaybuddy.ui.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.toColorInt
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

private const val WcagContrastOffset = 0.05f

/**
 * Converts this [Color] to HSV components: hue in `0f..360f` degrees, saturation and value in
 * `0f..1f`.
 *
 * Achromatic colors (grays, black, white) have no inherent hue and report `0f`, so callers
 * editing an existing HSV state should preserve their current hue when saturation is `0f`.
 */
fun Color.toHsv(): Triple<Float, Float, Float> {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(toArgb(), hsv)
    return Triple(hsv[0], hsv[1], hsv[2])
}

/**
 * Formats this [Color] as an uppercase hexadecimal string using [Locale.ROOT].
 *
 * @param includeHash Prepends `#` when `true` (default). Pass `false` for input fields that draw
 *   their own `#` prefix.
 * @param includeAlpha Formats as 8-digit `AARRGGBB` instead of 6-digit `RRGGBB` when `true`.
 */
fun Color.toHexString(
    includeHash: Boolean = true,
    includeAlpha: Boolean = false,
): String {
    val argb = toArgb()
    val prefix = if (includeHash) "#" else ""
    return if (includeAlpha) {
        String.format(Locale.ROOT, "%s%08X", prefix, argb)
    } else {
        String.format(Locale.ROOT, "%s%06X", prefix, argb and 0xFFFFFF)
    }
}

/**
 * Parses a 6-digit (`RRGGBB`) or 8-digit (`AARRGGBB`) hexadecimal string with optional leading `#`
 * into a Compose [Color], returning `null` for blank or malformed values.
 */
fun String?.toColorOrNull(): Color? {
    val clean = this?.trim()?.removePrefix("#").orEmpty()
    if ((clean.length != 6 && clean.length != 8) || !clean.all { it.isHexDigit() }) {
        return null
    }
    return runCatching { Color("#$clean".toColorInt()) }.getOrNull()
}

/**
 * Darkens this [Color] by mixing it toward black by [factor] (`0f..1f`), preserving alpha.
 */
fun Color.darken(factor: Float): Color {
    val clamped = factor.coerceIn(0f, 1f)
    return Color(
        red = red * (1f - clamped),
        green = green * (1f - clamped),
        blue = blue * (1f - clamped),
        alpha = alpha,
    )
}

/**
 * Computes the WCAG 2.1 contrast ratio `(max(L1, L2) + 0.05f) / (min(L1, L2) + 0.05f)` between
 * this [Color] and [other] using relative sRGB luminances (`1f` to `21f`).
 *
 * Semi-transparent colors should be composited over their backing surface via `compositeOver`
 * before measuring contrast.
 */
fun Color.contrastRatio(other: Color): Float {
    val l1 = luminance()
    val l2 = other.luminance()
    return (max(l1, l2) + WcagContrastOffset) / (min(l1, l2) + WcagContrastOffset)
}

/**
 * Returns `true` when [lightContent] achieves a higher WCAG 2.1 contrast ratio against this
 * background color than [darkContent].
 */
fun Color.requiresLightContent(
    lightContent: Color = Color.White,
    darkContent: Color = Color.Black,
): Boolean = contrastRatio(lightContent) > contrastRatio(darkContent)

/**
 * Returns `true` when [lightContent] achieves a higher worst-case (minimum) WCAG 2.1 contrast
 * ratio across all stops in this gradient color list than [darkContent], ensuring no region of a
 * multi-stop gradient becomes unreadable.
 */
fun List<Color>.requiresLightContent(
    lightContent: Color = Color.White,
    darkContent: Color = Color.Black,
): Boolean {
    if (isEmpty()) return false
    val minLightContrast = minOf { it.contrastRatio(lightContent) }
    val minDarkContrast = minOf { it.contrastRatio(darkContent) }
    return minLightContrast > minDarkContrast
}

/**
 * Returns whichever of [lightContent] or [darkContent] achieves the higher WCAG 2.1 contrast
 * ratio against this background color.
 */
fun Color.contrastingContent(
    lightContent: Color = Color.White,
    darkContent: Color = Color.Black,
): Color = if (requiresLightContent(lightContent, darkContent)) lightContent else darkContent

private fun Char.isHexDigit(): Boolean = isDigit() || uppercaseChar() in 'A'..'F'
