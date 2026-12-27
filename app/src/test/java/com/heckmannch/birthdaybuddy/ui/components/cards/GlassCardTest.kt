package com.heckmannch.birthdaybuddy.ui.components.cards

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import com.google.common.truth.Truth.assertThat
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.ThemeAccent
import com.heckmannch.birthdaybuddy.domain.model.ThemeMode
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsItem
import com.heckmannch.birthdaybuddy.ui.model.BirthdayTier
import com.heckmannch.birthdaybuddy.ui.model.LabelManagementModel
import com.heckmannch.birthdaybuddy.ui.model.SampleData
import com.heckmannch.birthdaybuddy.ui.screens.labels.components.LabelCard
import com.heckmannch.birthdaybuddy.ui.theme.AnniversarySubtleDarkGradient
import com.heckmannch.birthdaybuddy.ui.theme.AnniversarySubtleLightGradient
import com.heckmannch.birthdaybuddy.ui.theme.AnniversaryTodayDarkGradient
import com.heckmannch.birthdaybuddy.ui.theme.AnniversaryTodayLightGradient
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayKidBlue
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayKidGradient
import com.heckmannch.birthdaybuddy.ui.theme.BirthdaySilverGradient
import com.heckmannch.birthdaybuddy.ui.theme.BirthdaySilverLightGradient
import com.heckmannch.birthdaybuddy.ui.theme.GlassDarkContentColor
import com.heckmannch.birthdaybuddy.ui.theme.GlassLightContentColor
import com.heckmannch.birthdaybuddy.ui.theme.LabelHiddenDarkStart
import com.heckmannch.birthdaybuddy.ui.theme.LabelHiddenLightStart
import com.heckmannch.birthdaybuddy.ui.theme.LabelIgnoredDarkStart
import com.heckmannch.birthdaybuddy.ui.theme.LabelIgnoredLightStart
import com.heckmannch.birthdaybuddy.ui.theme.anniversaryCardGradient
import com.heckmannch.birthdaybuddy.ui.theme.birthdaySilverCardGradient
import com.heckmannch.birthdaybuddy.ui.theme.defaultCardGradient
import com.heckmannch.birthdaybuddy.ui.theme.labelHiddenCardGradient
import com.heckmannch.birthdaybuddy.ui.theme.labelIgnoredCardGradient
import com.heckmannch.birthdaybuddy.ui.theme.nameDayCardGradient
import com.heckmannch.birthdaybuddy.ui.util.contrastRatio
import com.heckmannch.birthdaybuddy.ui.util.contrastingContent
import com.heckmannch.birthdaybuddy.ui.util.requiresLightContent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Unit tests for the centralized frosted glass card architecture in `ui.components.cards`
 * and its usage across Home ([ContactCard]), Labels ([LabelCard]), and Settings
 * ([SettingsItem]), as well as centralized color tokens in `Color.kt`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlassCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun contactCard_clickTriggersDetailCallback() {
        var clicked = false

        composeRule.setContent {
            BirthdayBuddyTheme {
                ContactCard(
                    contact = SampleData.contact1,
                    onClick = { clicked = true }
                )
            }
        }

        composeRule.onNodeWithText(SampleData.contact1.fullName).assertIsDisplayed()
        composeRule.onNodeWithText(SampleData.contact1.fullName).performClick()
        composeRule.waitForIdle()

        assertThat(clicked).isTrue()
    }

    @Test
    fun labelCard_clickSelectsLabelAndExpandButtonRevealsGranularControls() {
        var selectClicks = 0
        val label = LabelManagementModel(
            name = "Familie",
            isHiddenFromFilter = false,
            isIgnored = false,
            isSystem = false,
            notificationsEnabled = true,
            showInWidget = true
        )

        composeRule.setContent {
            BirthdayBuddyTheme {
                LabelCard(
                    label = label,
                    isActive = false,
                    contactsCount = 2,
                    onSelectLabel = { selectClicks++ },
                    onConfigChanged = { _, _, _, _, _, _ -> }
                )
            }
        }

        composeRule.onNodeWithText("Familie").assertIsDisplayed()
        composeRule.onNodeWithText("Granular controls").assertDoesNotExist()

        // Tapping the card selects the label without expanding it
        composeRule.onNodeWithText("Familie").performClick()
        composeRule.waitForIdle()

        assertThat(selectClicks).isEqualTo(1)
        composeRule.onNodeWithText("Granular controls").assertDoesNotExist()

        // Tapping the trailing expand arrow expands the card without re-triggering selection
        composeRule.onNodeWithContentDescription("Show details").performClick()
        composeRule.waitForIdle()

        assertThat(selectClicks).isEqualTo(1)
        composeRule.onNodeWithText("Granular controls").assertIsDisplayed()

        // Tapping the trailing collapse arrow collapses the card without re-triggering selection
        composeRule.onNodeWithContentDescription("Hide details").performClick()
        composeRule.waitForIdle()

        assertThat(selectClicks).isEqualTo(1)
        composeRule.onNodeWithText("Granular controls").assertDoesNotExist()
    }

    @Test
    fun labelCard_ignoredAndHiddenRenderStatusTags() {
        val ignoredLabel = LabelManagementModel(
            name = "Spam",
            isHiddenFromFilter = false,
            isIgnored = true,
            isSystem = false,
            notificationsEnabled = false,
            showInWidget = false
        )
        val hiddenLabel = LabelManagementModel(
            name = "Work",
            isHiddenFromFilter = true,
            isIgnored = false,
            isSystem = false,
            notificationsEnabled = false,
            showInWidget = false
        )

        composeRule.setContent {
            BirthdayBuddyTheme {
                androidx.compose.foundation.layout.Column {
                    LabelCard(
                        label = ignoredLabel,
                        isActive = false,
                        contactsCount = 0,
                        onSelectLabel = {},
                        onConfigChanged = { _, _, _, _, _, _ -> }
                    )
                    LabelCard(
                        label = hiddenLabel,
                        isActive = false,
                        contactsCount = 0,
                        onSelectLabel = {},
                        onConfigChanged = { _, _, _, _, _, _ -> }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Spam").assertIsDisplayed()
        composeRule.onNodeWithText("Ignore").assertIsDisplayed()
        composeRule.onNodeWithText("Work").assertIsDisplayed()
        composeRule.onNodeWithText("Hide").assertIsDisplayed()
    }

    @Test
    fun labelCard_togglingHideOnIgnoredLabel_keepsNotificationsAndWidgetDisabled() {
        var currentLabel by mutableStateOf(
            LabelManagementModel(
                name = "Spam",
                isHiddenFromFilter = false,
                isIgnored = true,
                isSystem = false,
                notificationsEnabled = false,
                showInWidget = false
            )
        )
        val emittedConfigs = mutableListOf<LabelManagementModel>()

        composeRule.setContent {
            BirthdayBuddyTheme {
                LabelCard(
                    label = currentLabel,
                    isActive = false,
                    contactsCount = 1,
                    onSelectLabel = {},
                    onConfigChanged = { name, hidden, ignored, isSystem, notifications, showInWidget ->
                        val updated = LabelManagementModel(
                            name = name,
                            isHiddenFromFilter = hidden,
                            isIgnored = ignored,
                            isSystem = isSystem,
                            notificationsEnabled = notifications,
                            showInWidget = showInWidget
                        )
                        emittedConfigs.add(updated)
                        currentLabel = updated
                    }
                )
            }
        }

        val hideChipMatcher = androidx.compose.ui.test.hasText("Hide") and
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                androidx.compose.ui.semantics.SemanticsProperties.Selected
            )

        // Expand granular controls
        composeRule.onNodeWithContentDescription("Show details").performClick()
        composeRule.waitForIdle()

        // Toggle Hide ON while label is ignored -> notifications and widget remain false
        composeRule.onNode(hideChipMatcher).performClick()
        composeRule.waitForIdle()

        // Toggle Hide OFF while label is still ignored -> notifications and widget MUST still remain false
        composeRule.onNode(hideChipMatcher).performClick()
        composeRule.waitForIdle()

        assertThat(emittedConfigs).hasSize(2)
        assertThat(emittedConfigs[0].isHiddenFromFilter).isTrue()
        assertThat(emittedConfigs[0].isIgnored).isTrue()
        assertThat(emittedConfigs[0].notificationsEnabled).isFalse()
        assertThat(emittedConfigs[0].showInWidget).isFalse()

        assertThat(emittedConfigs[1].isHiddenFromFilter).isFalse()
        assertThat(emittedConfigs[1].isIgnored).isTrue()
        assertThat(emittedConfigs[1].notificationsEnabled).isFalse()
        assertThat(emittedConfigs[1].showInWidget).isFalse()
    }

    @Test
    fun labelCard_togglingHideOnNonIgnoredLabel_preservesExistingNotificationsAndWidgetValues() {
        var currentLabel by mutableStateOf(
            LabelManagementModel(
                name = "Work",
                isHiddenFromFilter = false,
                isIgnored = false,
                isSystem = false,
                notificationsEnabled = false,
                showInWidget = true
            )
        )
        val emittedConfigs = mutableListOf<LabelManagementModel>()
        val hideChipMatcher = androidx.compose.ui.test.hasText("Hide") and
            androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(
                androidx.compose.ui.semantics.SemanticsProperties.Selected
            )

        composeRule.setContent {
            BirthdayBuddyTheme {
                LabelCard(
                    label = currentLabel,
                    isActive = false,
                    contactsCount = 4,
                    onSelectLabel = {},
                    onConfigChanged = { name, hidden, ignored, isSystem, notifications, showInWidget ->
                        val updated = LabelManagementModel(
                            name = name,
                            isHiddenFromFilter = hidden,
                            isIgnored = ignored,
                            isSystem = isSystem,
                            notificationsEnabled = notifications,
                            showInWidget = showInWidget
                        )
                        emittedConfigs.add(updated)
                        currentLabel = updated
                    }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Show details").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hideChipMatcher).performClick()
        composeRule.waitForIdle()

        assertThat(emittedConfigs).hasSize(1)
        assertThat(emittedConfigs[0].isHiddenFromFilter).isTrue()
        assertThat(emittedConfigs[0].notificationsEnabled).isFalse()
        assertThat(emittedConfigs[0].showInWidget).isTrue()
    }

    @Test
    fun settingsItemAndGlassCard_supportClickableNavigationAndExpansion() {
        var navigated = false
        var expanded by mutableStateOf(false)

        composeRule.setContent {
            BirthdayBuddyTheme {
                androidx.compose.foundation.layout.Column {
                    SettingsItem(
                        onClick = { navigated = true },
                        title = "Theme",
                        subtitle = "Customize look"
                    )
                    GlassCardLayout(
                        gradientColors = defaultCardGradient(),
                        onClick = { expanded = !expanded },
                        expanded = expanded,
                        expandedContent = {
                            Text("Expanded card content")
                        }
                    ) {
                        Text("Expandable card")
                    }
                }
            }
        }

        composeRule.onNodeWithText("Theme").performClick()
        composeRule.waitForIdle()
        assertThat(navigated).isTrue()

        composeRule.onNodeWithText("Expanded card content").assertDoesNotExist()
        composeRule.onNodeWithText("Expandable card").performClick()
        composeRule.waitForIdle()
        assertThat(expanded).isTrue()
        composeRule.onNodeWithText("Expanded card content").assertIsDisplayed()
    }

    @Test
    fun labelCardGradients_resolveLightAndDarkColorsFromColorKt() {
        var lightIgnored: List<Color> = emptyList()
        var lightHidden: List<Color> = emptyList()
        var darkIgnored: List<Color> = emptyList()
        var darkHidden: List<Color> = emptyList()

        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.LIGHT) {
                lightIgnored = labelIgnoredCardGradient()
                lightHidden = labelHiddenCardGradient()
            }
            BirthdayBuddyTheme(themeMode = ThemeMode.DARK) {
                darkIgnored = labelIgnoredCardGradient()
                darkHidden = labelHiddenCardGradient()
            }
        }

        assertThat(lightIgnored.first()).isEqualTo(LabelIgnoredLightStart)
        assertThat(lightHidden.first()).isEqualTo(LabelHiddenLightStart)
        assertThat(darkIgnored.first()).isEqualTo(LabelIgnoredDarkStart)
        assertThat(darkHidden.first()).isEqualTo(LabelHiddenDarkStart)
    }

    @Test
    fun birthdaySilverCardGradient_resolvesMetallicSilverForLightAndDarkThemes() {
        var lightSilver: List<Color> = emptyList()
        var darkSilver: List<Color> = emptyList()

        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.LIGHT) {
                lightSilver = birthdaySilverCardGradient()
            }
            BirthdayBuddyTheme(themeMode = ThemeMode.DARK) {
                darkSilver = birthdaySilverCardGradient()
            }
        }

        assertThat(lightSilver).isEqualTo(BirthdaySilverLightGradient)
        assertThat(darkSilver).isEqualTo(BirthdaySilverGradient)
    }

    @Test
    fun pastelBackgrounds_receiveDarkContentWithWcagAaContrast() {
        // Pastel colors whose linear relative luminance can fall below 0.5f (~0.38..0.48)
        // yet strongly favor dark text (> 8:1) over white text (~2:1).
        val pastels = listOf(
            Color(0xFF64B5F6), // Pastel sky blue (luminance ~0.42)
            Color(0xFF81C784), // Pastel mint green (luminance ~0.47)
            Color(0xFFCE93D8), // Pastel lavender (luminance ~0.39)
            Color(0xFFFFF59D), // Pastel lemon yellow
            LabelIgnoredLightStart,
            LabelHiddenLightStart
        )

        var resolvedStyles: List<GlassCardStyle> = emptyList()
        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.LIGHT) {
                val base = glassCardStyle()
                resolvedStyles = pastels.map { base.onFill(it) }
            }
        }

        pastels.zip(resolvedStyles).forEach { (pastel, style) ->
            assertThat(pastel.requiresLightContent()).isFalse()
            assertThat(pastel.contrastingContent()).isEqualTo(GlassDarkContentColor)
            assertThat(style.titleColor).isEqualTo(GlassDarkContentColor)
            assertThat(style.titleStyle.shadow).isNull()
            assertThat(pastel.contrastRatio(style.titleColor)).isAtLeast(4.5f)
        }
    }

    @Test
    fun birthdayKidRainbowGradient_receivesDarkTextWithWcagAaContrastAcrossAllStops() {
        var lightKidStyle: GlassCardStyle? = null
        var darkKidStyle: GlassCardStyle? = null
        val childToday = SampleData.contact3.copy(
            isToday = true,
            daysUntilNext = 0,
            nextAge = 5,
            birthdayTier = BirthdayTier.CHILD
        )

        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.LIGHT) {
                lightKidStyle = glassCardStyle().onCard(BirthdayKidGradient)
                BirthdayCard(
                    contact = childToday,
                    onClick = {}
                )
            }
            BirthdayBuddyTheme(themeMode = ThemeMode.DARK) {
                darkKidStyle = glassCardStyle().onCard(BirthdayKidGradient)
            }
        }

        val resolvedLight = checkNotNull(lightKidStyle)
        val resolvedDark = checkNotNull(darkKidStyle)

        assertThat(resolvedLight.titleColor).isEqualTo(GlassDarkContentColor)
        assertThat(resolvedLight.titleStyle.shadow).isNull()
        assertThat(resolvedDark.titleColor).isEqualTo(GlassDarkContentColor)
        assertThat(resolvedDark.titleStyle.shadow).isNull()

        BirthdayKidGradient.forEach { stop ->
            assertThat(stop.contrastRatio(resolvedLight.titleColor)).isAtLeast(4.5f)
            assertThat(stop.contrastRatio(resolvedDark.titleColor)).isAtLeast(4.5f)
        }

        val titleTextResults = mutableListOf<TextLayoutResult>()
        val titleNode = composeRule.onNodeWithText(childToday.fullName, useUnmergedTree = true)
            .fetchSemanticsNode()
        assertThat(titleNode.config[SemanticsActions.GetTextLayoutResult].action?.invoke(titleTextResults)).isTrue()
        assertThat(titleTextResults.single().layoutInput.style.color).isEqualTo(GlassDarkContentColor)
    }

    @Test
    fun darkBackgrounds_retainLightTextWithWcagAaContrast() {
        var darkDefaultGradient: List<Color> = emptyList()
        var darkIgnoredGradient: List<Color> = emptyList()
        var darkHiddenGradient: List<Color> = emptyList()
        var defaultStyle: GlassCardStyle? = null
        var ignoredStyle: GlassCardStyle? = null
        var hiddenStyle: GlassCardStyle? = null
        var navyStyle: GlassCardStyle? = null
        val deepNavy = Color(0xFF1A237E)

        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.DARK) {
                val base = glassCardStyle()
                darkDefaultGradient = defaultCardGradient()
                darkIgnoredGradient = labelIgnoredCardGradient()
                darkHiddenGradient = labelHiddenCardGradient()

                defaultStyle = base.onCard(darkDefaultGradient)
                ignoredStyle = base.onCard(darkIgnoredGradient)
                hiddenStyle = base.onCard(darkHiddenGradient)
                navyStyle = base.onFill(deepNavy)
            }
        }

        assertThat(deepNavy.requiresLightContent()).isTrue()
        assertThat(deepNavy.contrastingContent()).isEqualTo(GlassLightContentColor)
        assertThat(checkNotNull(navyStyle).titleColor).isEqualTo(GlassLightContentColor)
        assertThat(deepNavy.contrastRatio(GlassLightContentColor)).isAtLeast(4.5f)

        listOf(
            darkDefaultGradient to checkNotNull(defaultStyle),
            darkIgnoredGradient to checkNotNull(ignoredStyle),
            darkHiddenGradient to checkNotNull(hiddenStyle)
        ).forEach { (gradient, style) ->
            assertThat(style.titleColor).isEqualTo(GlassLightContentColor)
            assertThat(style.titleStyle.shadow).isNotNull()
            gradient.forEach { stop ->
                assertThat(stop.contrastRatio(style.titleColor)).isAtLeast(4.5f)
            }
        }
    }

    @Test
    fun glassCardStyle_resolvesSemiTransparentFlatFillsAndAllGradientStops() {
        var lightBase: GlassCardStyle? = null
        var darkBase: GlassCardStyle? = null

        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.LIGHT) {
                lightBase = glassCardStyle()
            }
            BirthdayBuddyTheme(themeMode = ThemeMode.DARK) {
                darkBase = glassCardStyle()
            }
        }

        val resolvedLightBase = checkNotNull(lightBase)
        val resolvedDarkBase = checkNotNull(darkBase)

        // Subtle black tint on a light card stays light after compositing over cardColor
        val subtleBlackOverlay = Color.Black.copy(alpha = 0.15f)
        val lightOverlayStyle = resolvedLightBase.onFill(subtleBlackOverlay)
        val compositedLightOverlay = subtleBlackOverlay.compositeOver(resolvedLightBase.cardColor)
        assertThat(lightOverlayStyle.titleColor).isEqualTo(GlassDarkContentColor)
        assertThat(compositedLightOverlay.contrastRatio(lightOverlayStyle.titleColor)).isAtLeast(4.5f)

        // flatFill(BirthdayKidBlue) composited over light cardColor gets dark content (>= 4.5:1)
        val flatKidFill = resolvedLightBase.flatFill(BirthdayKidBlue)
        val flatKidStyle = resolvedLightBase.onFill(flatKidFill)
        val compositedKidFill = flatKidFill.compositeOver(resolvedLightBase.cardColor)
        assertThat(flatKidStyle.titleColor).isEqualTo(GlassDarkContentColor)
        assertThat(compositedKidFill.contrastRatio(flatKidStyle.titleColor)).isAtLeast(4.5f)

        // Subtle white tint on a dark card stays dark after compositing over cardColor
        val subtleWhiteOverlay = Color.White.copy(alpha = 0.12f)
        val darkOverlayStyle = resolvedDarkBase.onFill(subtleWhiteOverlay)
        val compositedDarkOverlay = subtleWhiteOverlay.compositeOver(resolvedDarkBase.cardColor)
        assertThat(darkOverlayStyle.titleColor).isEqualTo(GlassLightContentColor)
        assertThat(compositedDarkOverlay.contrastRatio(darkOverlayStyle.titleColor)).isAtLeast(4.5f)

        // Multi-stop gradient with near-black start + grey stops: blend() alone would pick black text
        // (1.03:1 on 0xFF050505), whereas per-stop worst-case contrast keeps white text readable.
        val mixedStops = listOf(Color(0xFF050505), Color(0xFFB0B0B0), Color(0xFFB0B0B0))
        val mixedStyle = resolvedDarkBase.onCard(mixedStops)
        assertThat(mixedStyle.titleColor).isEqualTo(GlassLightContentColor)
    }

    @Test
    fun anniversaryCardGradient_resolvesRosePalettesWithWcagAaContrast() {
        var lightSubtle: List<Color> = emptyList()
        var lightToday: List<Color> = emptyList()
        var darkSubtle: List<Color> = emptyList()
        var darkToday: List<Color> = emptyList()
        var lightSubtleStyle: GlassCardStyle? = null
        var lightTodayStyle: GlassCardStyle? = null
        var darkSubtleStyle: GlassCardStyle? = null
        var darkTodayStyle: GlassCardStyle? = null

        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.LIGHT) {
                val base = glassCardStyle()
                lightSubtle = anniversaryCardGradient(isToday = false)
                lightToday = anniversaryCardGradient(isToday = true)
                lightSubtleStyle = base.onCard(lightSubtle)
                lightTodayStyle = base.onCard(lightToday)
            }
            BirthdayBuddyTheme(themeMode = ThemeMode.DARK) {
                val base = glassCardStyle()
                darkSubtle = anniversaryCardGradient(isToday = false)
                darkToday = anniversaryCardGradient(isToday = true)
                darkSubtleStyle = base.onCard(darkSubtle)
                darkTodayStyle = base.onCard(darkToday)
            }
        }

        assertThat(lightSubtle).isEqualTo(AnniversarySubtleLightGradient)
        assertThat(lightToday).isEqualTo(AnniversaryTodayLightGradient)
        assertThat(darkSubtle).isEqualTo(AnniversarySubtleDarkGradient)
        assertThat(darkToday).isEqualTo(AnniversaryTodayDarkGradient)

        // Light mode cards use dark text with WCAG AA contrast on every stop
        listOf(
            lightSubtle to checkNotNull(lightSubtleStyle),
            lightToday to checkNotNull(lightTodayStyle)
        ).forEach { (gradient, style) ->
            assertThat(style.titleColor).isEqualTo(GlassDarkContentColor)
            assertThat(style.titleStyle.shadow).isNull()
            gradient.forEach { stop ->
                assertThat(stop.contrastRatio(style.titleColor)).isAtLeast(4.5f)
            }
        }

        // Dark mode cards use light text with WCAG AA contrast on every stop
        listOf(
            darkSubtle to checkNotNull(darkSubtleStyle),
            darkToday to checkNotNull(darkTodayStyle)
        ).forEach { (gradient, style) ->
            assertThat(style.titleColor).isEqualTo(GlassLightContentColor)
            assertThat(style.titleStyle.shadow).isNotNull()
            gradient.forEach { stop ->
                assertThat(stop.contrastRatio(style.titleColor)).isAtLeast(4.5f)
            }
        }
    }

    @Test
    fun nameDayCardGradient_adaptsToThemeAccentAndMaintainsWcagAaContrast() {
        val accents = listOf(
            ThemeAccent.SYSTEM,
            ThemeAccent.BLUE,
            ThemeAccent.GREEN,
            ThemeAccent.RED,
            ThemeAccent.ORANGE,
            ThemeAccent.PINK,
            ThemeAccent.PURPLE
        )

        data class Sample(
            val defaultGrad: List<Color>,
            val subtleGrad: List<Color>,
            val todayGrad: List<Color>,
            val subtleStyle: GlassCardStyle,
            val todayStyle: GlassCardStyle,
            val isDark: Boolean
        )

        val samples = mutableListOf<Sample>()

        composeRule.setContent {
            accents.forEach { accent ->
                listOf(
                    Triple(ThemeMode.LIGHT, false, false),
                    Triple(ThemeMode.DARK, false, true),
                    Triple(ThemeMode.DARK, true, true)
                ).forEach { (mode, amoled, isDark) ->
                    BirthdayBuddyTheme(
                        themeMode = mode,
                        themeAmoled = amoled,
                        themeAccent = accent
                    ) {
                        val base = glassCardStyle()
                        val defaultGrad = defaultCardGradient()
                        val subtleGrad = nameDayCardGradient(isToday = false)
                        val todayGrad = nameDayCardGradient(isToday = true)
                        samples += Sample(
                            defaultGrad = defaultGrad,
                            subtleGrad = subtleGrad,
                            todayGrad = todayGrad,
                            subtleStyle = base.onCard(subtleGrad),
                            todayStyle = base.onCard(todayGrad),
                            isDark = isDark
                        )
                    }
                }
            }
        }

        assertThat(samples).hasSize(accents.size * 3)
        samples.forEach { sample ->
            // Subtle upcoming name day differs from both neutral default and celebratory today
            assertThat(sample.subtleGrad).isNotEqualTo(sample.defaultGrad)
            assertThat(sample.todayGrad).isNotEqualTo(sample.subtleGrad)

            val expectedContentColor = if (sample.isDark) GlassLightContentColor else GlassDarkContentColor
            listOf(
                sample.subtleGrad to sample.subtleStyle,
                sample.todayGrad to sample.todayStyle
            ).forEach { (gradient, style) ->
                assertThat(style.titleColor).isEqualTo(expectedContentColor)
                gradient.forEach { stop ->
                    assertThat(stop.contrastRatio(style.titleColor)).isAtLeast(4.5f)
                }
            }
        }
    }

    @Test
    fun contactCard_rendersAnniversaryAndNameDayEventsWithContrastingText() {
        val anniversaryToday = SampleData.contact1.copy(
            fullName = "Max & Erika",
            isToday = true,
            daysUntilNext = 0,
            nextAge = 5, // Even with 5 years (CHILD tier for birthdays), anniversary uses rose palette
            birthdayTier = BirthdayTier.CHILD,
            eventType = EventType.ANNIVERSARY
        )
        val nameDayUpcoming = SampleData.contact2.copy(
            fullName = "Lisa Namenstag",
            isToday = false,
            daysUntilNext = 4,
            nextAge = null,
            eventType = EventType.NAME_DAY
        )

        composeRule.setContent {
            BirthdayBuddyTheme(themeMode = ThemeMode.DARK) {
                androidx.compose.foundation.layout.Column {
                    ContactCard(contact = anniversaryToday, onClick = {})
                    ContactCard(contact = nameDayUpcoming, onClick = {})
                }
            }
        }

        // In dark mode, both anniversary today and subtle name day keep crisp light text
        // (proving a 5th anniversary does NOT fall into BirthdayTier.CHILD rainbow dark text)
        listOf(anniversaryToday.fullName, nameDayUpcoming.fullName).forEach { name ->
            val results = mutableListOf<TextLayoutResult>()
            val node = composeRule.onNodeWithText(name, useUnmergedTree = true).fetchSemanticsNode()
            assertThat(node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)).isTrue()
            assertThat(results.single().layoutInput.style.color).isEqualTo(GlassLightContentColor)
        }
    }
}
