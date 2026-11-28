package com.heckmannch.birthdaybuddy.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.components.bars.FloatingPillBar
import com.heckmannch.birthdaybuddy.ui.components.bars.FloatingPillItem
import com.heckmannch.birthdaybuddy.ui.components.bars.LocalBackdropHaze
import com.heckmannch.birthdaybuddy.ui.components.layout.FloatingBarsLayout
import com.heckmannch.birthdaybuddy.ui.components.layout.LocalWindowSizeClass
import com.heckmannch.birthdaybuddy.ui.components.layout.isHeightCompact
import com.heckmannch.birthdaybuddy.ui.components.layout.isWidthCompact
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/**
 * The main tabs BirthdayBuddy pages between:
 * - LABELS: Left page (index 0)
 * - HOME: Middle page (index 1, default start page)
 * - SETTINGS: Right page (index 2)
 */
enum class MainPage(@param:StringRes val titleRes: Int, val icon: ImageVector) {
    LABELS(R.string.nav_tab_labels, Icons.AutoMirrored.Filled.Label),
    HOME(R.string.nav_tab_home, Icons.Default.Home),
    SETTINGS(R.string.nav_tab_settings, Icons.Default.Settings);

    companion object {
        /**
         * Returns the ordered list of main pages currently visible in the pager and navigation bar.
         *
         * When [labelsEnabled] is `false`, [LABELS] is omitted so neither the navigation tab nor
         * horizontal swiping to the Labels screen is exposed.
         */
        fun visiblePages(labelsEnabled: Boolean): List<MainPage> =
            if (labelsEnabled) entries else listOf(HOME, SETTINGS)
    }
}

/**
 * Turns the pager to [page] within [pages], sliding at most one page directly to keep transitions smooth.
 * Does nothing if [page] is not present in [pages].
 */
suspend fun PagerState.turnTo(
    page: MainPage,
    pages: List<MainPage> = MainPage.entries,
) {
    val targetIndex = pages.indexOf(page)
    if (targetIndex == -1) return
    val distance = targetIndex - currentPage
    if (abs(distance) > 1) scrollToPage(targetIndex - distance.sign)
    animateScrollToPage(targetIndex)
}

/**
 * Main pager scaffold providing horizontal swipe gestures and the floating glass pill bar.
 * Architecture matches Morphe Manager:
 * - Left: Labels (only when present in [pages])
 * - Center/Left: Home (start)
 * - Right: Settings
 */
@Composable
fun MainPagerScaffold(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    pages: List<MainPage> = MainPage.entries,
    navigationCovered: () -> Boolean = { false },
    swipeEnabled: Boolean = true,
    page: @Composable (page: MainPage, bottomBarHeight: Dp) -> Unit,
) {
    require(pages.isNotEmpty()) { "MainPagerScaffold requires at least one page." }

    val scope = rememberCoroutineScope()
    val current: () -> MainPage = {
        pages[pagerState.currentPage.coerceIn(0, pages.lastIndex)]
    }
    val select: (MainPage) -> Unit = { target ->
        scope.launch { pagerState.turnTo(target, pages) }
    }

    // Back gesture on side pages returns to HOME
    BackHandler(enabled = current() != MainPage.HOME) {
        select(MainPage.HOME)
    }

    val items = remember(pages) {
        pages.map { target ->
            MainNavItem(
                page = target,
                icon = target.icon,
                titleRes = target.titleRes,
            )
        }
    }

    val windowSizeClass = LocalWindowSizeClass.current
    val isLandscape = !windowSizeClass.isWidthCompact && windowSizeClass.isHeightCompact

    // Keep a Snapshot-backed reference to [pages] updated in the main composition pass so that
    // HorizontalPager (subcomposed lazily inside FloatingBarsLayout during measure) never observes
    // a new pagerState.pageCount paired with a stale [pages] list during Snapshot.apply().
    val latestPagesState = rememberUpdatedState(pages)

    val pager: @Composable (Modifier, Dp) -> Unit = { pagerModifier, bottomBarHeight ->
        Box(modifier = pagerModifier) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = swipeEnabled && !navigationCovered(),
                key = { index -> latestPagesState.value[index] },
            ) { index ->
                val currentPages = latestPagesState.value
                if (index in currentPages.indices) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        page(currentPages[index], bottomBarHeight)
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (isLandscape) {
            Row(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
                MainNavigationSidebar(
                    items = items,
                    current = current,
                    onSelect = select,
                    modifier = Modifier.statusBarsPadding(),
                )
                VerticalDivider(modifier = Modifier.statusBarsPadding().padding(vertical = 20.dp))
                pager(Modifier.weight(1f).fillMaxHeight(), 0.dp)
            }
        } else {
            val barHaze = rememberHazeState()
            FloatingBarsLayout(
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    AnimatedVisibility(
                        visible = !navigationCovered(),
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        val currentPage = current()
                        CompositionLocalProvider(LocalBackdropHaze provides barHaze) {
                            FloatingPillBar(
                                items = items.map { item ->
                                    FloatingPillItem(
                                        icon = item.icon,
                                        label = stringResource(item.titleRes),
                                        onClick = { select(item.page) },
                                        selected = item.page == currentPage,
                                    )
                                },
                            )
                        }
                    }
                },
            ) { _, bottomBarHeight ->
                pager(Modifier.fillMaxSize().hazeSource(barHaze), bottomBarHeight)
            }
        }
    }
}

private class MainNavItem(
    val page: MainPage,
    val icon: ImageVector,
    @param:StringRes val titleRes: Int,
)

@Composable
private fun MainNavigationSidebar(
    items: List<MainNavItem>,
    current: () -> MainPage,
    onSelect: (MainPage) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(180.dp)
            .fillMaxHeight()
            .padding(horizontal = 12.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        val currentPage = current()
        items.forEach { item ->
            val isSelected = item.page == currentPage
            androidx.compose.material3.NavigationRailItem(
                selected = isSelected,
                onClick = { onSelect(item.page) },
                icon = {
                    androidx.compose.material3.Icon(
                        imageVector = item.icon,
                        contentDescription = stringResource(item.titleRes),
                    )
                },
                label = { androidx.compose.material3.Text(stringResource(item.titleRes)) },
            )
        }
    }
}
