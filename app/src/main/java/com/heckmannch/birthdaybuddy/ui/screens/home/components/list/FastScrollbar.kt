package com.heckmannch.birthdaybuddy.ui.screens.home.components.list

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.model.ContactUiModel
import com.heckmannch.birthdaybuddy.ui.model.SampleData
import com.heckmannch.birthdaybuddy.ui.theme.AlphaScrollbarThumb
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.CardCornerRadiusLarge
import com.heckmannch.birthdaybuddy.ui.theme.CardCornerRadiusSmall
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeExtraLarge
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarArrowSize
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarBubbleDelayMs
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarBubbleElevation
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarEstimatedContactHeight
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarEstimatedHeaderHeight
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarFadeDurationMs
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarFadeOutDelayMs
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarThumbElevation
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarThumbHeight
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarThumbWidth
import com.heckmannch.birthdaybuddy.ui.theme.ScrollbarTouchTargetWidth
import com.heckmannch.birthdaybuddy.ui.theme.SpacingExtraSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingNone
import com.heckmannch.birthdaybuddy.ui.theme.SpacingTiny
import com.heckmannch.birthdaybuddy.ui.theme.WidgetCornerRadius
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

internal object ScrollbarDefaults {
    val BarWidth = ScrollbarTouchTargetWidth
    val ThumbSize = IconSizeExtraLarge
    const val BUBBLE_DELAY = ScrollbarBubbleDelayMs
    const val FADE_OUT_DELAY_MS = ScrollbarFadeOutDelayMs
    val EstimatedHeaderHeight = ScrollbarEstimatedHeaderHeight
    val EstimatedContactHeight = ScrollbarEstimatedContactHeight
    const val ALPHA_THUMB = AlphaScrollbarThumb
    val ThumbWidth = ScrollbarThumbWidth
    val ThumbHeight = ScrollbarThumbHeight
    val BubbleOffsetY = SpacingExtraSmall
    val BubbleOffsetX = SpacingExtraSmall
    val BubbleCornerLarge = CardCornerRadiusLarge
    val BubbleCornerSmall = CardCornerRadiusSmall
    val BubbleElevation = ScrollbarBubbleElevation
    val ThumbElevation = ScrollbarThumbElevation
    const val FADE_DURATION_MS = ScrollbarFadeDurationMs
}

/**
 * Representation of a vertical scroll section (e.g. Month or Letter).
 */
data class ScrollSection(
    val label: String,
    val startIndex: Int,
    val count: Int,
)

/**
 * Internal state holder and calculation engine for [FastScrollbar].
 * Encapsulates forward/inverse scroll mapping, section geometry, and gesture state.
 */
@Stable
internal class FastScrollState(
    val listState: LazyListState,
    var density: Density,
) {
    var isDragging by mutableStateOf(value = false)
    var dragOffsetPx by mutableFloatStateOf(0f)
    var hasUserScrolled by mutableStateOf(value = false)
    var isVisible by mutableStateOf(value = false)
    var showBubble by mutableStateOf(value = false)

    /**
     * Estimated header height in pixels using the current density.
     */
    val headerHeightPx: Float
        get() = with(density) { ScrollbarDefaults.EstimatedHeaderHeight.toPx() }

    /**
     * Estimated contact item height in pixels using the current density.
     */
    val contactHeightPx: Float
        get() = with(density) { ScrollbarDefaults.EstimatedContactHeight.toPx() }

    /**
     * Total expected height of the list content in pixels.
     */
    fun calculateTotalHeight(totalItems: Int, headerCount: Int): Float {
        return (headerCount * headerHeightPx) + (totalItems * contactHeightPx)
    }

    /**
     * Cumulative prefix height up to [index] using the linear height model.
     */
    fun cumulativeHeight(index: Int, headerCount: Int): Float {
        return if (index <= headerCount) {
            index * headerHeightPx
        } else {
            (headerCount * headerHeightPx) + ((index - headerCount) * contactHeightPx)
        }
    }

    /**
     * Returns the expected item height in pixels for the item at [index].
     */
    fun getItemHeightPx(index: Int, headerCount: Int): Float {
        return if (index < headerCount) headerHeightPx else contactHeightPx
    }

    /**
     * Groups contacts into scrollable sections based on the caller-provided [getLabel] mapper.
     */
    fun buildSections(
        contacts: List<ContactUiModel>,
        getLabel: (ContactUiModel) -> String,
        headerCount: Int,
    ): List<ScrollSection> {
        if (contacts.isEmpty()) return emptyList()
        val list = mutableListOf<ScrollSection>()

        var currentLabel = getLabel(contacts.first())
        var startIndex = headerCount
        var count = 1

        for (i in 1 until contacts.size) {
            val label = getLabel(contacts[i])
            if (label == currentLabel) {
                count++
            } else {
                list.add(ScrollSection(currentLabel, startIndex, count))
                currentLabel = label
                startIndex = headerCount + i
                count = 1
            }
        }
        list.add(ScrollSection(currentLabel, startIndex, count))
        return list
    }

    /**
     * FORWARD MAPPING: List position → Thumb position (LINEAR)
     *
     * scrollPercent = scrolledPx / maxScrollPx
     *   scrolledPx  = cumulativeHeight(firstIndex) + firstVisibleScrollOffset
     *   maxScrollPx = (totalHeight - viewportHeight) + afterContentPadding
     *
     * Purely linear based on stable expected item heights, avoiding jumpiness.
     */
    fun calculateScrollPercent(
        totalHeight: Float,
        totalItems: Int,
        headerCount: Int,
    ): Float {
        val viewportHeight = listState.layoutInfo.viewportSize.height.toFloat()
        if (viewportHeight <= 0f) return 0f

        val afterPad = listState.layoutInfo.afterContentPadding.toFloat()
        val maxScrollPx = (totalHeight - viewportHeight) + afterPad
        if (maxScrollPx <= 0f) return 0f

        val firstIndex = listState.firstVisibleItemIndex
            .coerceIn(0, ((totalItems + headerCount) - 1).coerceAtLeast(0))
        val firstOffset = listState.firstVisibleItemScrollOffset.toFloat()

        val scrolledPx = cumulativeHeight(firstIndex, headerCount) + firstOffset
        return (scrolledPx / maxScrollPx).coerceIn(0f, 1f)
    }

    /**
     * Computes the vertical thumb offset in Dp.
     */
    fun calculateThumbOffset(
        trackHeight: Dp,
        scrollPercent: Float,
    ): Dp {
        return if (isDragging) {
            with(density) { dragOffsetPx.toDp() }.coerceIn(SpacingNone, trackHeight)
        } else {
            trackHeight * scrollPercent
        }
    }

    /**
     * INVERSE MAPPING: Thumb drag position → List position (SECTION-BASED)
     *
     * Slices the track into equal proportions per section so that each section is
     * easily accessible during drag.
     */
    fun updateScrollPosition(
        y: Float,
        trackHeightPx: Float,
        sections: List<ScrollSection>,
        totalItems: Int,
        headerCount: Int,
    ) {
        if (sections.isEmpty()) return
        val percent = (y / trackHeightPx).coerceIn(0f, 1f)

        // Special case: thumb at the very top → scroll to index 0 so that all
        // header items (e.g. LabelFilterBar at index 0) become visible again.
        // Without this, the section-based mapping would resolve to
        // section.startIndex = headerCount (≥ 1) and skip the header entirely.
        if (percent == 0f) {
            listState.requestScrollToItem(0, 0)
            return
        }

        val sectionFloat = percent * sections.size.toFloat()
        val sectionIndex = sectionFloat.toInt().coerceIn(0, sections.size - 1)
        val sectionProgress = (sectionFloat - sectionIndex).coerceIn(0f, 1f)
        val (_, startIndex, count) = sections[sectionIndex]

        val targetFloatIndex =
            startIndex.toFloat() + (sectionProgress * count.toFloat())
        val targetIndex = targetFloatIndex.toInt()
            .coerceIn(0, ((totalItems + headerCount) - 1).coerceAtLeast(0))
        val fractional = (targetFloatIndex - targetIndex).coerceIn(0f, 1f)
        val itemSizePx = getItemHeightPx(targetIndex, headerCount)
        val offsetPx = (fractional * itemSizePx).toInt()

        listState.requestScrollToItem(targetIndex, offsetPx)
    }

    /**
     * Resolves the active section label for the bubble based on the current thumb offset.
     */
    fun calculateCurrentLabel(
        thumbOffset: Dp,
        trackHeight: Dp,
        sections: List<ScrollSection>,
    ): String {
        if (sections.isEmpty()) return ""
        val percent = if (trackHeight > SpacingNone) {
            (thumbOffset / trackHeight).coerceIn(0f, 1f)
        } else 0f
        val sectionIndex = (percent * sections.size).toInt()
            .coerceIn(0, sections.size - 1)
        return sections.getOrNull(sectionIndex)?.label ?: ""
    }

    /**
     * Resets scroll flags on list/filter updates.
     */
    fun resetOnContactsChange() {
        hasUserScrolled = false
        dragOffsetPx = 0f
        isVisible = false
        showBubble = false
    }
}

/**
 * Creates and remembers a [FastScrollState] instance for [FastScrollbar].
 */
@Composable
internal fun rememberFastScrollState(
    listState: LazyListState,
    density: Density,
): FastScrollState {
    val state = remember(listState) {
        FastScrollState(listState = listState, density = density)
    }
    state.density = density
    return state
}

/**
 * FastScrollbar displays a custom, draggable scroll bar overlay on a list.
 *
 * ### File Structure
 * This composable is split across two files in the same package:
 * - `FastScrollbar.kt` (this file): public API, [ScrollSection] data class, all state
 *   management, geometry calculations, drag-gesture handling and thumb UI.
 * - `ScrollbarBubble.kt`: the isolated animated label bubble ([ScrollbarBubble]), extracted
 *   for readability. It is `internal` so it remains package-private.
 *
 * ### CRITICAL INSTRUCTIONS FOR AI CODING AGENTS (LLMs):
 * 1. **Core Purpose**: Enables fast vertical scrolling and visual tracking in lists using
 *    alphabetical or monthly groupings.
 * 2. **Dynamic Bubble Labeling**:
 *    - The bubble displays either the month (e.g. "January") if the list is sorted
 *      chronologically, or the first letter of the name (e.g. "A") if sorted alphabetically.
 *    - This is controlled by the caller-provided `getLabel` lambda mapper.
 * 3. **Section-Based Proportional Mapping (Drag only)**:
 *    - To prevent large sections from hogging all visual track space, the scrollbar track is
 *      partitioned equally among unique sections (represented by [ScrollSection]) ONLY when
 *      translating a thumb drag position to a list scroll position.
 *    - Each section (e.g. month or letter) occupies equal vertical height on the track
 *      regardless of the number of contacts in it.
 * 4. **Stable Linear Model for Thumb Position — List → Thumb (IMPORTANT)**:
 *    - The thumb position when the user scrolls the list manually MUST use a purely linear
 *      model based on `expectedItemHeights` prefix sums.
 *    - Formula: `scrollPercent = scrolledPx / maxScrollPx`
 *    - `scrolledPx = cumulativeHeights[firstVisibleIndex] + firstVisibleScrollOffset`
 *    - `maxScrollPx = totalHeight - viewportHeight + afterContentPadding`
 *    - The `afterContentPadding` (from [LazyListState.layoutInfo]) is CRITICAL: the
 *      LazyColumn's bottom contentPadding (`80.dp + navBarPadding`) extends the scroll range
 *      beyond what items alone contribute. Omitting it causes `maxScrollPx` to be too small
 *      (or negative for short filtered lists), making the thumb jump to the bottom.
 *    - Do NOT use section-based calculations for this forward mapping (List → Thumb).
 *      Doing so causes a "rubber ruler" effect where the thumb jumps back on manual scroll.
 *    - The section-based mapping is used ONLY for the inverse direction (Thumb Drag → List).
 * 5. **Fractional requestScrollToItem Gestures**:
 *    - Scrolling during drags is initiated with `listState.requestScrollToItem(index, offsetPx)`.
 *    - It calculates the fractional position (index and pixel offset) continuously.
 *    - Do NOT spawn asynchronous coroutine jobs (`scope.launch { listState.scrollToItem() }`)
 *      on drag events, as it creates race conditions and stuttering.
 * 6. **Visibility Rules**:
 *    - The scrollbar is only active/needed when the list contains at least 3 scrollable items
 *      off-screen (`totalItemsCount > visibleItemsCount + 2`).
 *    - It becomes visible ONLY after the user has manually scrolled the list (`hasUserScrolled`).
 *    - **Pull-To-Refresh Exclusion**: Ignore list drags when the list is at the very top
 *      (index 0, offset 0) to avoid showing the scrollbar during refresh gestures.
 *    - **Top-of-List Reset**: Reset `hasUserScrolled` to `false` (and hide the scrollbar)
 *      as soon as the list is scrolled completely back to the top (index 0, offset 0).
 *      This ensures UI elements at the very top of the LazyColumn (e.g. leading header banners) are
 *      fully visible and not obscured by the scrollbar.
 *    - **Tab / Filter Switches**: Automatically reset `hasUserScrolled` to `false` AND
 *      `dragOffsetPx` to `0f` when `contacts` change, so programmatic list resets do not
 *      trigger visibility and the thumb always starts at the correct (top) position.
 * 7. **Header Items (IMPORTANT)**:
 *    - Leading non-contact header items (such as the optional [CoupleSuggestionBanner] when
 *      `selectedLabel == ContactLabels.LABEL_ANNIVERSARY && coupleSuggestion != null`) are
 *      rendered as leading items inside the [BirthdayList] `LazyColumn` (not as a separate
 *      sticky overlay). This means:
 *      a) They scroll away when the user scrolls down, and reappear when scrolling back up.
 *      b) The `headerCount` parameter MUST match the number of leading non-contact items
 *         (`1` when the couple-suggestion banner is shown, `0` otherwise). The caller
 *         ([HomeListDetailDisplay]) is responsible for computing and passing the correct value
 *         in lockstep with [BirthdayList].
 *      c) The linear height model allocates `headerCount` slots of
 *         `ScrollbarEstimatedHeaderHeight` (56 dp) each before the contact items
 *         (`ScrollbarEstimatedContactHeight` / 80 dp), so the estimation stays accurate.
 *      d) Do NOT move leading header items out of the `LazyColumn` into a sticky overlay
 *         without updating the `headerCount` accounting, or the scrollbar thumb will jump.
 *
 * @param contentPadding Scaffold or container padding values to constrain the scrollbar
 *                      within the visible list area (e.g. below top app bar and above navigation bar).
 */
@Composable
fun FastScrollbar(
    listState: LazyListState,
    contacts: List<ContactUiModel>,
    getLabel: (ContactUiModel) -> String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(SpacingNone),
    headerCount: Int = 0,
    onSetFastScrolling: (Boolean) -> Unit = {},
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val currentOnSetFastScrolling by rememberUpdatedState(onSetFastScrolling)
    val scrollbarContentDescription = stringResource(R.string.scrollbar_content_description)

    val totalItems = contacts.size
    val state = rememberFastScrollState(listState = listState, density = density)

    // Ensure onSetFastScrolling(false) is called when leaving composition during an active drag
    DisposableEffect(state) {
        onDispose {
            if (state.isDragging) {
                state.isDragging = false
                currentOnSetFastScrolling(false)
            }
        }
    }

    // Dynamic visibility threshold: list must be longer than the viewport + 2 items
    val isNeeded by remember(listState, totalItems) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val visibleCount = layoutInfo.visibleItemsInfo.size
            (totalItems > 0) && (visibleCount != 0) && (layoutInfo.totalItemsCount > (visibleCount + 2))
        }
    }

    // Group contacts into scrollable sections based on label (Month or Letter)
    val sections = remember(contacts, getLabel, headerCount) {
        state.buildSections(contacts, getLabel, headerCount)
    }

    // Stable expected height model: header ~56dp, contact ~80dp (O(1) time & space)
    val totalHeight = state.calculateTotalHeight(totalItems, headerCount)

    // Visibility: Show only after the user has manually scrolled the list (ignoring pull-to-refresh)
    val isListDragged by listState.interactionSource.collectIsDraggedAsState()

    val isAtTop by remember(listState) {
        derivedStateOf {
            (listState.firstVisibleItemIndex == 0) && (listState.firstVisibleItemScrollOffset == 0)
        }
    }

    LaunchedEffect(isListDragged, isAtTop, listState.isScrollInProgress) {
        if (isListDragged && !isAtTop) {
            state.hasUserScrolled = true
        }
        // Hide the scrollbar (and reset the user-scrolled flag) as soon as the list
        // is back at the very top. This makes the LabelFilterBar and other top items
        // fully visible again, and restores the pull-to-refresh exclusion guard.
        if (!listState.isScrollInProgress && isAtTop) {
            state.hasUserScrolled = false
        }
    }

    // Reset visibility state on new search, tab switch, or list updates.
    // Also reset dragOffsetPx so the thumb always starts at the top after a programmatic
    // list reset — without this, the thumb would remain at the old position the first time
    // the user drags again (because onDragStart re-anchors to the touch point, not the thumb).
    LaunchedEffect(contacts) {
        if (state.isDragging) {
            state.isDragging = false
            currentOnSetFastScrolling(false)
        }
        state.resetOnContactsChange()
    }

    LaunchedEffect(isNeeded) {
        if (!isNeeded && state.isDragging) {
            state.isDragging = false
            currentOnSetFastScrolling(false)
        }
    }

    // NOTE: hasUserScrolled = true for thumb drags is set directly in onDragStart
    // (no LaunchedEffect needed; the gesture callback is synchronous).

    LaunchedEffect(listState.isScrollInProgress, state.isDragging, state.hasUserScrolled, isNeeded) {
        if (isNeeded && state.hasUserScrolled && (listState.isScrollInProgress || state.isDragging)) {
            state.isVisible = true
        } else {
            if (state.isVisible) {
                delay(ScrollbarDefaults.FADE_OUT_DELAY_MS.milliseconds)
                state.isVisible = false
            }
        }
    }

    val alphaState = animateFloatAsState(
        targetValue = if (isNeeded && state.isVisible) 1f else 0f,
        animationSpec = tween(durationMillis = ScrollbarDefaults.FADE_DURATION_MS),
        label = "Scrollbar Alpha",
    )

    // Bubble visibility logic
    LaunchedEffect(state.isDragging) {
        if (state.isDragging) {
            state.showBubble = true
        } else {
            delay(ScrollbarDefaults.BUBBLE_DELAY.milliseconds)
            state.showBubble = false
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .width(ScrollbarDefaults.BarWidth)
            .padding(
                top = contentPadding.calculateTopPadding(),
                bottom = contentPadding.calculateBottomPadding(),
            )
            .testTag("fast_scrollbar"),
    ) {
        val viewHeight = maxHeight
        val trackHeight = viewHeight - ScrollbarDefaults.ThumbHeight
        val trackHeightPx = with(density) { trackHeight.toPx() }
        val thumbHeightPx = with(density) { ScrollbarDefaults.ThumbHeight.toPx() }

        // ─────────────────────────────────────────────────────────────────────
        // FORWARD MAPPING: List position → Thumb position (LINEAR)
        //
        // scrollPercent = scrolledPx / maxScrollPx
        //   scrolledPx  = cumulativeHeight(firstIndex) + firstVisibleScrollOffset
        //   maxScrollPx = (totalHeight - viewportHeight) + afterContentPadding
        //
        // afterContentPadding (= LazyColumn bottom contentPadding in px) is CRITICAL:
        // it extends the scrollable range beyond the item heights. Without it,
        // maxScrollPx is too small (or negative for short filtered lists), causing
        // scrollPercent to be coerced to 1.0 and the thumb to jump to the bottom.
        //
        // This is purely based on the stable expectedItemHeights model and is
        // therefore independent of visible items or section boundaries. No jumping.
        // ─────────────────────────────────────────────────────────────────────
        val scrollPercent by remember(totalHeight, totalItems, headerCount) {
            derivedStateOf {
                state.calculateScrollPercent(totalHeight, totalItems, headerCount)
            }
        }

        // Thumb offset: use dragOffsetPx during drag, derive from scrollPercent otherwise
        val thumbOffset by remember(trackHeight, scrollPercent) {
            derivedStateOf {
                state.calculateThumbOffset(trackHeight, scrollPercent)
            }
        }

        // ─────────────────────────────────────────────────────────────────────
        // INVERSE MAPPING: Thumb drag position → List position (SECTION-BASED)
        //
        // The track is divided into equal slices — one per section — so that
        // every section (month / letter) is reachable with the same drag distance
        // regardless of how many contacts it contains.
        // ─────────────────────────────────────────────────────────────────────
        val currentLabel by remember(sections, trackHeight) {
            derivedStateOf {
                state.calculateCurrentLabel(thumbOffset, trackHeight, sections)
            }
        }

        // Haptic feedback when crossing a section boundary during drag
        var lastLabelForHaptic by remember { mutableStateOf("") }
        LaunchedEffect(currentLabel) {
            if (state.isDragging && currentLabel.isNotEmpty() && (currentLabel != lastLabelForHaptic)) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                lastLabelForHaptic = currentLabel
            }
        }

        ScrollbarBubble(
            visible = isNeeded && state.showBubble && currentLabel.isNotEmpty(),
            label = currentLabel,
        ) { thumbOffset }

        // Interactive touch track: only attach pointerInput when visible and needed to prevent ghost touches
        val dragModifier = if (isNeeded && state.isVisible) {
            Modifier.pointerInput(trackHeightPx, sections, headerCount, totalItems) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        if (!state.isVisible) return@detectVerticalDragGestures
                        state.isDragging = true
                        state.hasUserScrolled = true
                        currentOnSetFastScrolling(true)
                        state.dragOffsetPx =
                            (offset.y - (thumbHeightPx / 2f)).coerceIn(0f, trackHeightPx)
                        state.updateScrollPosition(
                            state.dragOffsetPx,
                            trackHeightPx,
                            sections,
                            totalItems,
                            headerCount,
                        )
                    },
                    onDragEnd = {
                        state.isDragging = false
                        currentOnSetFastScrolling(false)
                    },
                    onDragCancel = {
                        state.isDragging = false
                        currentOnSetFastScrolling(false)
                    },
                ) { change, dragAmount ->
                    if (!state.isDragging) return@detectVerticalDragGestures
                    state.dragOffsetPx = (state.dragOffsetPx + dragAmount).coerceIn(0f, trackHeightPx)
                    state.updateScrollPosition(
                        state.dragOffsetPx,
                        trackHeightPx,
                        sections,
                        totalItems,
                        headerCount,
                    )
                    change.consume()
                }
            }
        } else {
            Modifier
        }

        if (isNeeded && (state.isVisible || (alphaState.value > 0f))) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(ScrollbarDefaults.ThumbSize)
                    .fillMaxHeight()
                    .graphicsLayer { alpha = alphaState.value }
                    .then(dragModifier),
            ) {
                // Visual scrollbar thumb
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = SpacingExtraSmall)
                        .width(ScrollbarDefaults.ThumbWidth)
                        .height(ScrollbarDefaults.ThumbHeight)
                        .graphicsLayer { translationY = thumbOffset.toPx() }
                        .semantics { contentDescription = scrollbarContentDescription }
                        .testTag("fast_scrollbar_thumb"),
                    shape = RoundedCornerShape(WidgetCornerRadius),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = ScrollbarDefaults.ALPHA_THUMB),
                    tonalElevation = ScrollbarDefaults.ThumbElevation,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowUp,
                            contentDescription = null,
                            modifier = Modifier.size(ScrollbarArrowSize),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.height(SpacingTiny))
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(ScrollbarArrowSize),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun FastScrollbarPreview() {
    BirthdayBuddyTheme {
        FastScrollbar(
            listState = rememberLazyListState(),
            contacts = SampleData.sampleContacts,
            getLabel = ContactUiModel::monthName,
        )
    }
}

