package com.heckmannch.birthdaybuddy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.hct.Hct

// Action / Brand Colors
val PixelBlue = Color(0xFF1A73E8)

// Birthday Colors
val BirthdayGold = Color(0xFFFFD700)
val BirthdayGoldEnd = Color(0xFFFFB700)
val BirthdayGoldLight = Color(0xFFC67C00)
val BirthdaySilver = Color(0xFFD6DCE2)
val BirthdaySilverMid = Color(0xFFC2CCD6)
val BirthdaySilverEnd = Color(0xFFCFD7DF)
val BirthdaySilverLightStart = Color(0xFFC8D0D8)
val BirthdaySilverLightMid = Color(0xFFAEB9C4)
val BirthdaySilverLightEnd = Color(0xFFBAC4CE)
val BirthdaySilverLight = Color(0xFF546E7A)
val BirthdayKidBlue = Color(0xFF4285F4)
val BirthdayKidPink = Color(0xFFF06292)
val BirthdayKidAmber = Color(0xFFFFB300)
val BirthdayKidGreen = Color(0xFF4CAF50)

val KidColors = listOf(
    BirthdayKidBlue,
    BirthdayKidPink,
    BirthdayKidAmber,
    BirthdayKidGreen
)

// Glass Card Base Colors
val GlassLightContentColor = Color.White
val GlassDarkContentColor = Color.Black
val GlassHighlightColor = Color.White
val GlassShadowColor = Color.Black

// Birthday Card Gradients
val BirthdayGoldGradient = listOf(BirthdayGold, BirthdayGoldEnd)
val BirthdaySilverGradient = listOf(BirthdaySilver, BirthdaySilverMid, BirthdaySilverEnd)
val BirthdaySilverLightGradient = listOf(BirthdaySilverLightStart, BirthdaySilverLightMid, BirthdaySilverLightEnd)
val BirthdayKidGradient = KidColors

// HCT tone and chroma caps for user-configurable event card gradients (WCAG 2.1 AA guaranteed)
private const val EventSubtleLightStartChromaRatio = 0.42
private const val EventSubtleLightStartChromaMax = 26.0
private const val EventSubtleLightStartTone = 89.0
private const val EventSubtleLightEndChromaRatio = 0.24
private const val EventSubtleLightEndChromaMax = 16.0
private const val EventSubtleLightEndTone = 94.0

private const val EventTodayLightStartChromaRatio = 0.85
private const val EventTodayLightStartChromaMax = 58.0
private const val EventTodayLightStartTone = 72.0
private const val EventTodayLightMidChromaRatio = 0.90
private const val EventTodayLightMidChromaMax = 62.0
private const val EventTodayLightMidTone = 77.0
private const val EventTodayLightEndChromaRatio = 0.72
private const val EventTodayLightEndChromaMax = 48.0
private const val EventTodayLightEndTone = 84.0

private const val EventSubtleDarkStartChromaRatio = 0.45
private const val EventSubtleDarkStartChromaMax = 28.0
private const val EventSubtleDarkStartTone = 22.0
private const val EventSubtleDarkEndChromaRatio = 0.30
private const val EventSubtleDarkEndChromaMax = 18.0
private const val EventSubtleDarkEndTone = 15.0

private const val EventTodayDarkStartChromaRatio = 0.95
private const val EventTodayDarkStartChromaMax = 68.0
private const val EventTodayDarkStartTone = 40.0
private const val EventTodayDarkMidChromaRatio = 0.90
private const val EventTodayDarkMidChromaMax = 62.0
private const val EventTodayDarkMidTone = 34.0
private const val EventTodayDarkEndChromaRatio = 0.80
private const val EventTodayDarkEndChromaMax = 54.0
private const val EventTodayDarkEndTone = 26.0

private const val EventAccentLightChromaMax = 66.0
private const val EventAccentLightTone = 42.0
private const val EventAccentDarkChromaMax = 56.0
private const val EventAccentDarkTone = 78.0

private const val EventConfettiDeepTone = 44.0
private const val EventConfettiDeepChromaMax = 72.0
private const val EventConfettiMidTone = 62.0
private const val EventConfettiMidChromaMax = 68.0
private const val EventConfettiLightTone = 80.0
private const val EventConfettiLightChromaMax = 52.0

// Label Card Status Colors (Light & Dark tuned for WCAG contrast with GlassCardStyle)
val LabelIgnoredLightStart = Color(0xFFFFB4AB)
val LabelIgnoredLightEnd = Color(0xFFFFDAD6)
val LabelIgnoredDarkStart = Color(0xFFB71C1C)
val LabelIgnoredDarkEnd = Color(0xFF7F1D1D)

val LabelHiddenLightStart = Color(0xFFBDBDBD)
val LabelHiddenLightEnd = Color(0xFFD6D6D6)
val LabelHiddenDarkStart = Color(0xFF424242)
val LabelHiddenDarkEnd = Color(0xFF2E2E2E)

val birthdayGoldColor: Color
    @Composable
    get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) BirthdayGold else BirthdayGoldLight

val birthdaySilverColor: Color
    @Composable
    get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) BirthdaySilver else BirthdaySilverLight

/**
 * Default neutral frosted glass card gradient used across Home, Labels, and Settings.
 */
@Composable
fun defaultCardGradient(): List<Color> = listOf(
    MaterialTheme.colorScheme.surfaceContainerHigh,
    MaterialTheme.colorScheme.surfaceContainerLow
)

/**
 * Metallic silver gradient used for non-milestone and half-milestone birthdays occurring today.
 * Tuned separately for dark and light surfaces so the metallic sheen stays luminous across the
 * full card width and clearly distinct from [defaultCardGradient].
 */
@Composable
fun birthdaySilverCardGradient(): List<Color> =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        BirthdaySilverGradient
    } else {
        BirthdaySilverLightGradient
    }

/**
 * Generates a frosted glass card gradient derived from any user-configured [seedColor] using
 * Material 3's perceptual HCT color space.
 *
 * Preserves the hue and proportional chroma of [seedColor] while enforcing perceptually uniform
 * tones so every stop maintains WCAG 2.1 AA contrast across Light, Dark, and AMOLED surfaces:
 * - Upcoming dates (`isToday == false`): soft 2-stop diagonal tint subtly distinct from neutral cards.
 * - Today (`isToday == true`): richer 3-stop celebratory gradient sweep.
 */
fun buildEventCardGradient(
    seedColor: Color,
    isToday: Boolean,
    isDark: Boolean,
): List<Color> {
    val hct = Hct.fromInt(seedColor.toArgb())
    val hue = hct.hue
    val chroma = hct.chroma

    return if (isDark) {
        if (isToday) {
            listOf(
                hctColor(hue, minOf(chroma * EventTodayDarkStartChromaRatio, EventTodayDarkStartChromaMax), EventTodayDarkStartTone),
                hctColor(hue, minOf(chroma * EventTodayDarkMidChromaRatio, EventTodayDarkMidChromaMax), EventTodayDarkMidTone),
                hctColor(hue, minOf(chroma * EventTodayDarkEndChromaRatio, EventTodayDarkEndChromaMax), EventTodayDarkEndTone),
            )
        } else {
            listOf(
                hctColor(hue, minOf(chroma * EventSubtleDarkStartChromaRatio, EventSubtleDarkStartChromaMax), EventSubtleDarkStartTone),
                hctColor(hue, minOf(chroma * EventSubtleDarkEndChromaRatio, EventSubtleDarkEndChromaMax), EventSubtleDarkEndTone),
            )
        }
    } else {
        if (isToday) {
            listOf(
                hctColor(hue, minOf(chroma * EventTodayLightStartChromaRatio, EventTodayLightStartChromaMax), EventTodayLightStartTone),
                hctColor(hue, minOf(chroma * EventTodayLightMidChromaRatio, EventTodayLightMidChromaMax), EventTodayLightMidTone),
                hctColor(hue, minOf(chroma * EventTodayLightEndChromaRatio, EventTodayLightEndChromaMax), EventTodayLightEndTone),
            )
        } else {
            listOf(
                hctColor(hue, minOf(chroma * EventSubtleLightStartChromaRatio, EventSubtleLightStartChromaMax), EventSubtleLightStartTone),
                hctColor(hue, minOf(chroma * EventSubtleLightEndChromaRatio, EventSubtleLightEndChromaMax), EventSubtleLightEndTone),
            )
        }
    }
}

/**
 * Theme-aware frosted glass card gradient derived from a non-birthday event's [seedColor].
 */
@Composable
fun eventCardGradient(seedColor: Color, isToday: Boolean): List<Color> {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return buildEventCardGradient(seedColor = seedColor, isToday = isToday, isDark = isDark)
}

/**
 * Theme-aware accent color derived from a non-birthday event's [seedColor] for detail pane
 * header tints, card borders, and highlighted labels.
 */
@Composable
fun eventAccentColor(seedColor: Color): Color {
    val hct = Hct.fromInt(seedColor.toArgb())
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    return if (isDark) {
        hctColor(hct.hue, minOf(hct.chroma, EventAccentDarkChromaMax), EventAccentDarkTone)
    } else {
        hctColor(hct.hue, minOf(hct.chroma, EventAccentLightChromaMax), EventAccentLightTone)
    }
}

/**
 * Harmonious 4-color confetti palette derived from a non-birthday event's [seedColor].
 */
fun eventConfettiColors(seedColor: Color): List<Color> {
    val hct = Hct.fromInt(seedColor.toArgb())
    return listOf(
        hctColor(hct.hue, minOf(hct.chroma, EventConfettiDeepChromaMax), EventConfettiDeepTone),
        hctColor(hct.hue, minOf(hct.chroma, EventConfettiMidChromaMax), EventConfettiMidTone),
        hctColor(hct.hue, minOf(hct.chroma, EventConfettiLightChromaMax), EventConfettiLightTone),
        Color.White,
    )
}

private fun hctColor(hue: Double, chroma: Double, tone: Double): Color =
    Color(Hct.from(hue, chroma, tone).toInt())

/**
 * Gradient used for ignored label cards (red).
 */
@Composable
fun labelIgnoredCardGradient(): List<Color> =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        listOf(LabelIgnoredDarkStart, LabelIgnoredDarkEnd)
    } else {
        listOf(LabelIgnoredLightStart, LabelIgnoredLightEnd)
    }

/**
 * Gradient used for hidden label cards (gray).
 */
@Composable
fun labelHiddenCardGradient(): List<Color> =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        listOf(LabelHiddenDarkStart, LabelHiddenDarkEnd)
    } else {
        listOf(LabelHiddenLightStart, LabelHiddenLightEnd)
    }

/**
 * Gradient used for active/selected label cards when neither ignored nor hidden.
 */
@Composable
fun labelActiveCardGradient(): List<Color> = listOf(
    MaterialTheme.colorScheme.primaryContainer,
    MaterialTheme.colorScheme.secondaryContainer
)


