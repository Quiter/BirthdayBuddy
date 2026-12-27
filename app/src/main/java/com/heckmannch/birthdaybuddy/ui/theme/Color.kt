package com.heckmannch.birthdaybuddy.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.heckmannch.birthdaybuddy.ui.util.requiresLightContent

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

// Anniversary Colors (Rose / Red palette tuned for WCAG 2.1 AA contrast on Light & Dark cards)
val AnniversarySubtleLightStart = Color(0xFFF7C6D5)
val AnniversarySubtleLightEnd = Color(0xFFFCE4EC)
val AnniversarySubtleDarkStart = Color(0xFF562436)
val AnniversarySubtleDarkEnd = Color(0xFF3B1A27)

val AnniversaryTodayLightStart = Color(0xFFE57388)
val AnniversaryTodayLightMid = Color(0xFFF06292)
val AnniversaryTodayLightEnd = Color(0xFFF48FB1)
val AnniversaryTodayDarkStart = Color(0xFFC2185B)
val AnniversaryTodayDarkMid = Color(0xFFAD1457)
val AnniversaryTodayDarkEnd = Color(0xFF880E4F)

val AnniversaryAccentLight = Color(0xFFC2185B)
val AnniversaryAccentDark = Color(0xFFF48FB1)

val AnniversarySubtleLightGradient = listOf(AnniversarySubtleLightStart, AnniversarySubtleLightEnd)
val AnniversarySubtleDarkGradient = listOf(AnniversarySubtleDarkStart, AnniversarySubtleDarkEnd)
val AnniversaryTodayLightGradient = listOf(
    AnniversaryTodayLightStart,
    AnniversaryTodayLightMid,
    AnniversaryTodayLightEnd
)
val AnniversaryTodayDarkGradient = listOf(
    AnniversaryTodayDarkStart,
    AnniversaryTodayDarkMid,
    AnniversaryTodayDarkEnd
)
val AnniversaryConfettiColors = listOf(
    AnniversaryTodayDarkStart,
    AnniversaryTodayLightMid,
    AnniversaryTodayLightEnd,
    Color.White
)

// Theme-adaptive blend factors for Name Day cards
private const val NameDaySubtleLightStartMix = 0.13f
private const val NameDaySubtleLightEndMix = 0.07f
private const val NameDayTodayLightStartMix = 0.30f
private const val NameDayTodayLightMidMix = 0.24f
private const val NameDayTodayLightEndMix = 0.18f

private const val NameDaySubtleDarkContainerStartMix = 0.55f
private const val NameDaySubtleDarkContainerEndMix = 0.35f
private const val NameDayTodayDarkContainerMidSurfaceMix = 0.18f
private const val NameDayTodayDarkContainerEndSurfaceMix = 0.30f

private const val NameDaySubtleDarkFallbackStartMix = 0.18f
private const val NameDaySubtleDarkFallbackEndMix = 0.12f
private const val NameDayTodayDarkFallbackStartMix = 0.34f
private const val NameDayTodayDarkFallbackMidMix = 0.28f
private const val NameDayTodayDarkFallbackEndMix = 0.22f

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
 * Rose-red accent color used for wedding anniversary detail headers, borders, and highlights.
 */
val anniversaryAccentColor: Color
    @Composable
    get() = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) AnniversaryAccentDark else AnniversaryAccentLight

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
 * Rose-red gradient used for wedding anniversary (`EventType.ANNIVERSARY`) cards.
 *
 * Uses a soft blush/rosewood tint for upcoming dates so anniversaries subtly stand out in the
 * combined home list, and switches to a richer celebratory rose-red sweep when [isToday] is `true`.
 */
@Composable
fun anniversaryCardGradient(isToday: Boolean): List<Color> =
    if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
        if (isToday) AnniversaryTodayDarkGradient else AnniversarySubtleDarkGradient
    } else {
        if (isToday) AnniversaryTodayLightGradient else AnniversarySubtleLightGradient
    }

/**
 * Subtle theme-adaptive gradient used for name day (`EventType.NAME_DAY`) cards.
 *
 * Automatically harmonizes with Material You dynamic colors and custom app themes while keeping
 * WCAG 2.1 AA legibility across Light, Dark, and AMOLED surfaces:
 * - Light mode: blends the saturated theme `primary` into light `surfaceContainer*` roles so
 *   upcoming dates have a delicate tint and today's cards have a richer pastel sweep while always
 *   preserving crisp dark text.
 * - Dark/AMOLED mode: uses the deep chromatic `primaryContainer` (with a safe surface-primary
 *   fallback for exceptionally bright custom seeds) so cards stay rich and theme-tinted instead
 *   of turning dusty gray, always preserving crisp light text.
 */
@Composable
fun nameDayCardGradient(isToday: Boolean): List<Color> {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    return if (isDark) {
        if (scheme.primaryContainer.requiresLightContent()) {
            if (isToday) {
                listOf(
                    scheme.primaryContainer,
                    lerp(scheme.primaryContainer, scheme.surfaceContainerHigh, NameDayTodayDarkContainerMidSurfaceMix),
                    lerp(scheme.primaryContainer, scheme.surfaceContainerLow, NameDayTodayDarkContainerEndSurfaceMix)
                )
            } else {
                listOf(
                    lerp(scheme.surfaceContainerHigh, scheme.primaryContainer, NameDaySubtleDarkContainerStartMix),
                    lerp(scheme.surfaceContainerLow, scheme.primaryContainer, NameDaySubtleDarkContainerEndMix)
                )
            }
        } else {
            if (isToday) {
                listOf(
                    lerp(scheme.surfaceContainerHigh, scheme.primary, NameDayTodayDarkFallbackStartMix),
                    lerp(scheme.surfaceContainer, scheme.primary, NameDayTodayDarkFallbackMidMix),
                    lerp(scheme.surfaceContainerLow, scheme.primary, NameDayTodayDarkFallbackEndMix)
                )
            } else {
                listOf(
                    lerp(scheme.surfaceContainerHigh, scheme.primary, NameDaySubtleDarkFallbackStartMix),
                    lerp(scheme.surfaceContainerLow, scheme.primary, NameDaySubtleDarkFallbackEndMix)
                )
            }
        }
    } else {
        if (isToday) {
            listOf(
                lerp(scheme.surfaceContainerHigh, scheme.primary, NameDayTodayLightStartMix),
                lerp(scheme.surfaceContainer, scheme.primary, NameDayTodayLightMidMix),
                lerp(scheme.surfaceContainerLow, scheme.primary, NameDayTodayLightEndMix)
            )
        } else {
            listOf(
                lerp(scheme.surfaceContainerHigh, scheme.primary, NameDaySubtleLightStartMix),
                lerp(scheme.surfaceContainerLow, scheme.primary, NameDaySubtleLightEndMix)
            )
        }
    }
}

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


