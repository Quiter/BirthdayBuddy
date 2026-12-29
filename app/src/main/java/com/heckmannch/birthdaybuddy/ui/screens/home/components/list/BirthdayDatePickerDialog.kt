package com.heckmannch.birthdaybuddy.ui.screens.home.components.list

import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.Dialog
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.util.NO_YEAR_MARKER
import com.heckmannch.birthdaybuddy.domain.util.hasYear
import com.heckmannch.birthdaybuddy.ui.components.AppSwitch
import com.heckmannch.birthdaybuddy.ui.theme.AlphaOnboardingCalendarDisabled
import com.heckmannch.birthdaybuddy.ui.theme.AlphaSurfaceContainerHigh
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.BorderWidthThin
import com.heckmannch.birthdaybuddy.ui.theme.ElevationHigh
import com.heckmannch.birthdaybuddy.ui.theme.SpacingExtraSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingLarge
import com.heckmannch.birthdaybuddy.ui.theme.SpacingNormal
import com.heckmannch.birthdaybuddy.ui.theme.SpacingSmall
import com.heckmannch.birthdaybuddy.ui.theme.WheelPickerItemHeight
import java.time.LocalDate
import java.time.Month
import java.time.Year
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private const val MIN_PICKER_YEAR = 1900

/**
 * Modular custom wheel-style birthday picker dialog supporting optional birth-year selection.
 *
 * Displays the resolved [contactName] above the dynamic date header when provided so the user
 * can always verify which contact's birthday is being modified.
 *
 * @param initialDate Initially selected birthday date, or `null` to default to today.
 * @param onDismissRequest Callback invoked when the dialog is dismissed.
 * @param onDateSelected Callback invoked with the confirmed [LocalDate] (using [NO_YEAR_MARKER]
 *   when year selection is disabled).
 * @param contactName Optional resolved display name of the target contact shown in the header.
 */
@Composable
fun BirthdayDatePickerDialog(
    initialDate: LocalDate?,
    onDismissRequest: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
    contactName: String? = null,
) {
    val today = remember { LocalDate.now() }
    val initialLocalDate = initialDate ?: today

    // Ensure the wheel range always covers the default [MIN_PICKER_YEAR..today.year] span
    // as well as any pre-existing contact birth year outside that span so selectedYear
    // can never fall outside the wheel's representable range.
    val minYear = remember(initialLocalDate) {
        if (initialLocalDate.hasYear) {
            minOf(MIN_PICKER_YEAR, initialLocalDate.year)
        } else {
            MIN_PICKER_YEAR
        }
    }
    val maxYear = remember(initialLocalDate, today) {
        if (initialLocalDate.hasYear) {
            maxOf(today.year, initialLocalDate.year)
        } else {
            today.year
        }
    }

    var includeYear by rememberSaveable(initialDate) {
        mutableStateOf(initialDate?.hasYear ?: false)
    }
    var selectedDay by rememberSaveable(initialDate) {
        mutableIntStateOf(initialLocalDate.dayOfMonth)
    }
    var selectedMonth by rememberSaveable(initialDate) {
        mutableIntStateOf(initialLocalDate.monthValue)
    }
    var selectedYear by rememberSaveable(initialDate) {
        val rawYear = if (initialLocalDate.hasYear) initialLocalDate.year else today.year
        mutableIntStateOf(rawYear.coerceIn(minYear, maxYear))
    }

    LaunchedEffect(minYear, maxYear) {
        val clampedYear = selectedYear.coerceIn(minYear, maxYear)
        if (selectedYear != clampedYear) {
            selectedYear = clampedYear
        }
    }

    val safeSelectedYear = selectedYear.coerceIn(minYear, maxYear)

    // Bestimme die maximale Anzahl an Tagen im Monat basierend auf Monat und Jahr (Schaltjahr-sicher)
    val maxDays = remember(selectedMonth, safeSelectedYear, includeYear) {
        val yearVal = if (includeYear) safeSelectedYear else NO_YEAR_MARKER
        val monthEnum = Month.of(selectedMonth)
        monthEnum.length(Year.isLeap(yearVal.toLong()))
    }

    // Falls der ausgewählte Tag die maximalen Tage übersteigt (z.B. Wechsel von Jan -> Feb), korrigieren
    LaunchedEffect(maxDays) {
        if (selectedDay > maxDays) {
            selectedDay = maxDays
        }
    }

    // Hole Locale beobachtbar über LocalConfiguration
    val configuration = LocalConfiguration.current
    val locale = remember(configuration) { configuration.locales[0] }

    // Dynamischer, lokalisierter Titel der aktuellen Selektion (z.B. "2. Juni" / "2. Juni 1989")
    val formattedDateText =
        remember(selectedDay, selectedMonth, safeSelectedYear, includeYear, locale) {
            val yearVal = if (includeYear) safeSelectedYear else NO_YEAR_MARKER
            val monthEnum = Month.of(selectedMonth)
            val maxDaysForMonth = monthEnum.length(Year.isLeap(yearVal.toLong()))
            val safeDay = selectedDay.coerceIn(1, maxDaysForMonth)

            val date = LocalDate.of(yearVal, selectedMonth, safeDay)
            if (includeYear) {
                val formatter = if (locale.language == "de") {
                    DateTimeFormatter.ofPattern("d. MMMM yyyy", locale)
                } else {
                    DateTimeFormatter.ofPattern("MMMM d, yyyy", locale)
                }
                date.format(formatter)
            } else {
                val formatter = if (locale.language == "de") {
                    DateTimeFormatter.ofPattern("d. MMMM", locale)
                } else {
                    DateTimeFormatter.ofPattern("MMMM d", locale)
                }
                date.format(formatter)
            }
        }

    // Lokalisierte Monatsnamen cachen
    val monthItems = remember(locale) {
        (1..12).map { Month.of(it).getDisplayName(TextStyle.SHORT, locale) }
    }

    Dialog(onDismissRequest = onDismissRequest) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = ElevationHigh,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpacingNormal)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(SpacingLarge)
            ) {
                if (!contactName.isNullOrBlank()) {
                    Text(
                        text = contactName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = SpacingExtraSmall)
                    )
                }

                // Dynamischer Header
                Text(
                    text = formattedDateText,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(bottom = SpacingLarge)
                )

                // Walzen-Bereich (Tag, Monat, optional Jahr)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = SpacingLarge),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tag-Walze
                    val dayItems = remember(maxDays) { (1..maxDays).map { "%02d".format(it) } }
                    WheelPicker(
                        items = dayItems,
                        selectedIndex = (selectedDay - 1).coerceIn(0, maxDays - 1),
                        onIndexSelected = { selectedDay = it + 1 },
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(SpacingSmall))

                    // Monat-Walze
                    WheelPicker(
                        items = monthItems,
                        selectedIndex = selectedMonth - 1,
                        onIndexSelected = { selectedMonth = it + 1 },
                        modifier = Modifier.weight(1.2f)
                    )

                    if (includeYear) {
                        val years = remember(minYear, maxYear) {
                            (minYear..maxYear).map { it.toString() }
                        }
                        Spacer(modifier = Modifier.width(SpacingSmall))

                        // Jahr-Walze
                        WheelPicker(
                            items = years,
                            selectedIndex = (safeSelectedYear - minYear).coerceIn(0, years.lastIndex),
                            onIndexSelected = { selectedYear = minYear + it },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Switch "Inklusive Jahr"
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = SpacingLarge),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.birthday_picker_include_year),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AppSwitch(
                        checked = includeYear,
                        onCheckedChange = { includeYear = it }
                    )
                }

                // Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismissRequest) {
                        Text(stringResource(R.string.gift_dialog_cancel))
                    }
                    Spacer(modifier = Modifier.width(SpacingSmall))
                    TextButton(
                        onClick = {
                            val finalYear = if (includeYear) safeSelectedYear else NO_YEAR_MARKER
                            val monthEnum = Month.of(selectedMonth)
                            val maxDaysForMonth = monthEnum.length(Year.isLeap(finalYear.toLong()))
                            val safeDay = selectedDay.coerceIn(1, maxDaysForMonth)

                            val finalDate = LocalDate.of(finalYear, selectedMonth, safeDay)
                            onDateSelected(finalDate)
                            onDismissRequest()
                        }
                    ) {
                        Text(stringResource(R.string.gift_dialog_save))
                    }
                }
            }
        }
    }
}

/**
 * Ein wiederverwendbarer Wheel-Picker, der butterweiches Scrollen mit mechanischer Haptik
 * und einer ansprechenden 3D-Zylinderoptik in Compose realisiert.
 */
@Composable
private fun WheelPicker(
    items: List<String>,
    selectedIndex: Int,
    onIndexSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    visibleItemsCount: Int = 3,
    itemHeight: Dp = WheelPickerItemHeight,
) {
    val lazyListState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = lazyListState)

    // Synchronisation von außen nach innen
    LaunchedEffect(selectedIndex) {
        if (selectedIndex in items.indices && selectedIndex != lazyListState.firstVisibleItemIndex) {
            lazyListState.scrollToItem(selectedIndex)
        }
    }

    // Synchronisation von innen nach außen
    val currentSelection by remember { derivedStateOf { lazyListState.firstVisibleItemIndex } }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(currentSelection) {
        if (currentSelection in items.indices && currentSelection != selectedIndex) {
            onIndexSelected(currentSelection)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Box(
        modifier = modifier.height(itemHeight * visibleItemsCount),
        contentAlignment = Alignment.Center
    ) {
        // Trennlinien über/unter dem ausgewählten Element in der Mitte
        val density = LocalDensity.current
        val offsetTranslationPx = remember(itemHeight, density) {
            with(density) { (itemHeight / 2).toPx() }
        }

        HorizontalDivider(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer { translationY = -offsetTranslationPx },
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = AlphaSurfaceContainerHigh),
            thickness = BorderWidthThin
        )
        HorizontalDivider(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer { translationY = offsetTranslationPx },
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = AlphaSurfaceContainerHigh),
            thickness = BorderWidthThin
        )

        LazyColumn(
            state = lazyListState,
            flingBehavior = flingBehavior,
            contentPadding = PaddingValues(vertical = itemHeight * ((visibleItemsCount - 1) / 2)),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            itemsIndexed(items, key = { index, _ -> index }) { index, item ->
                val isSelected = index == currentSelection
                // Visuelle Zylinder-Optik durch Größen- und Opazitätsverlauf
                val scale = if (isSelected) 1.15f else 0.85f
                val alpha = if (isSelected) 1f else AlphaOnboardingCalendarDisabled

                Box(
                    modifier = Modifier
                        .height(itemHeight)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = item,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                    )
                }
            }
        }
    }
}

@Preview
@Composable
private fun BirthdayDatePickerDialogPreview() {
    BirthdayBuddyTheme {
        BirthdayDatePickerDialog(
            initialDate = LocalDate.of(1990, 5, 15),
            contactName = "Anna Schmidt",
            onDismissRequest = {},
            onDateSelected = {}
        )
    }
}
