package com.heckmannch.birthdaybuddy.screenshot.playstore

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.window.core.layout.WindowSizeClass
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.provideRoborazziContext
import com.heckmannch.birthdaybuddy.domain.model.ThemeAccent
import com.heckmannch.birthdaybuddy.domain.model.ThemeMode
import com.heckmannch.birthdaybuddy.ui.components.layout.LocalWindowAdaptiveInfo
import com.heckmannch.birthdaybuddy.ui.components.layout.LocalWindowSizeClass
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import org.junit.Rule
import java.io.File

/**
 * Base class for reproducible Play Store screenshot generation via Roborazzi.
 *
 * Outputs PNGs into `<project-root>/playstore-screenshots/<subDir>/<fileName>.png`,
 * keeping marketing assets separated from unit regression snapshots.
 */
abstract class BasePlayStoreScreenshotTest {

    @get:Rule
    val composeRule = createComposeRule()

    protected val phoneWindowSize = WindowSizeClass(360, 720)
    protected val phoneFramedInnerWindowSize = WindowSizeClass(360, 805)
    protected val tabletWindowSize = WindowSizeClass(960, 600)
    protected val tabletFramedInnerWindowSize = WindowSizeClass(960, 572)

    protected fun setPlayStoreContent(
        windowSizeClass: WindowSizeClass,
        themeMode: ThemeMode = ThemeMode.LIGHT,
        themeAmoled: Boolean = false,
        themeAccent: ThemeAccent = ThemeAccent.PURPLE,
        simulatedStatusBarHeight: Dp = 0.dp,
        simulatedNavigationBarHeight: Dp = 0.dp,
        content: @Composable () -> Unit,
    ) {
        val adaptiveInfo = WindowAdaptiveInfo(
            windowSizeClass = windowSizeClass,
            windowPosture = Posture(),
        )
        composeRule.setContent {
            val view = LocalView.current
            val density = LocalDensity.current
            val topPx = with(density) { simulatedStatusBarHeight.roundToPx() }
            val bottomPx = with(density) { simulatedNavigationBarHeight.roundToPx() }

            if (topPx > 0 || bottomPx > 0) {
                DisposableEffect(view, topPx, bottomPx) {
                    val customInsets = WindowInsetsCompat.Builder()
                        .setInsets(
                            WindowInsetsCompat.Type.statusBars(),
                            Insets.of(0, topPx, 0, 0),
                        )
                        .setInsets(
                            WindowInsetsCompat.Type.navigationBars(),
                            Insets.of(0, 0, 0, bottomPx),
                        )
                        .build()
                    val rootView = view.rootView
                    ViewCompat.setOnApplyWindowInsetsListener(rootView) { _, _ -> customInsets }
                    ViewCompat.requestApplyInsets(rootView)
                    ViewCompat.dispatchApplyWindowInsets(view, customInsets)
                    onDispose {
                        ViewCompat.setOnApplyWindowInsetsListener(rootView, null)
                    }
                }
            }

            val rootFocusRequester = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                runCatching { rootFocusRequester.requestFocus() }
            }
            BirthdayBuddyTheme(
                themeMode = themeMode,
                themeAmoled = themeAmoled,
                themeAccent = themeAccent,
            ) {
                CompositionLocalProvider(
                    LocalInspectionMode provides true,
                    LocalWindowSizeClass provides windowSizeClass,
                    LocalWindowAdaptiveInfo provides adaptiveInfo,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .focusRequester(rootFocusRequester)
                            .focusable(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .focusProperties {
                                    onEnter = { cancelFocusChange() }
                                },
                        ) {
                            content()
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalRoborazziApi::class)
    protected fun capturePlayStoreScreenshot(
        folder: String,
        fileName: String,
    ) {
        composeRule.waitForIdle()
        val outputFile = File("../playstore-screenshots/$folder/$fileName.png")
        val taskType = provideRoborazziContext().options.taskType
        // Generated Play Store assets are gitignored; skip pixel comparison when they are absent
        // (e.g. on clean CI checkouts) while still exercising Compose rendering.
        if (!taskType.isRecording() && !outputFile.exists()) {
            return
        }
        outputFile.parentFile?.mkdirs()
        composeRule.onRoot().captureRoboImage(file = outputFile)
    }
}
