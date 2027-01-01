package com.heckmannch.birthdaybuddy.ui.components.couples

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.domain.model.Contact
import com.heckmannch.birthdaybuddy.domain.util.hasYear
import com.heckmannch.birthdaybuddy.ui.screens.home.components.list.ContactImage
import com.heckmannch.birthdaybuddy.ui.theme.AlphaBorderSubtle
import com.heckmannch.birthdaybuddy.ui.theme.AlphaContainerSubtle
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.BorderWidthThin
import com.heckmannch.birthdaybuddy.ui.theme.ContactImageSizeSmall
import com.heckmannch.birthdaybuddy.ui.theme.CornerRadiusMedium
import com.heckmannch.birthdaybuddy.ui.theme.CouplePickerListMaxHeight
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeExtraSmall
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeMedium
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingExtraSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingMedium
import com.heckmannch.birthdaybuddy.ui.theme.SpacingSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingTiny
import com.heckmannch.birthdaybuddy.util.getInitials
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * UI representation of a contact selectable in [ManualCoupleLinkDialog].
 *
 * @property lookupKey Stable system contact lookup key.
 * @property fullName Contact display name.
 * @property initials Precomputed monogram initials for avatar fallback.
 * @property imageUri Optional contact photo URI.
 * @property anniversaryDateText Formatted wedding anniversary date, or `null` if none is stored.
 * @property anniversaryMonthDay Canonical `MM-DD` string used to rank matching anniversary dates first.
 * @property lastName Trailing surname token used to rank matching family names near the top.
 */
@Immutable
data class CoupleCandidateUiModel(
    val lookupKey: String,
    val fullName: String,
    val initials: String,
    val imageUri: String?,
    val anniversaryDateText: String? = null,
    val anniversaryMonthDay: String? = null,
    val lastName: String? = null,
)

/**
 * Converts a list of domain [Contact] models into unlinked [CoupleCandidateUiModel] entries
 * suitable for [ManualCoupleLinkDialog]. Already-linked contacts are excluded unless their
 * `lookupKey` matches [includeLookupKey].
 */
fun List<Contact>.toCoupleCandidates(
    locale: Locale = Locale.getDefault(),
    includeLookupKey: String? = null,
): List<CoupleCandidateUiModel> {
    val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val dayMonthPattern = if (locale.language == Locale.GERMAN.language) "d. MMM" else "MMM d"
    val dayMonthFormatter = DateTimeFormatter.ofPattern(dayMonthPattern, locale)

    return asSequence()
        .filter { it.spouseLookupKey == null || it.lookupKey == includeLookupKey }
        .map { contact ->
            val anniv = contact.anniversary
            val formattedAnniv = anniv?.let { date ->
                if (date.hasYear) date.format(dateFormatter) else date.format(dayMonthFormatter)
            }
            val monthDay = anniv?.let { String.format(Locale.ROOT, "%02d-%02d", it.monthValue, it.dayOfMonth) }
            val trimmedName = contact.fullName.trim()
            val lastName = trimmedName.substringAfterLast(' ', missingDelimiterValue = "")
                .takeIf { it.isNotBlank() && trimmedName.contains(' ') }

            CoupleCandidateUiModel(
                lookupKey = contact.lookupKey,
                fullName = contact.fullName,
                initials = contact.fullName.getInitials(),
                imageUri = contact.imageUri,
                anniversaryDateText = formattedAnniv,
                anniversaryMonthDay = monthDay,
                lastName = lastName,
            )
        }
        .toList()
}

/**
 * Reusable Material 3 dialog for manually linking two contacts as a couple.
 *
 * Supports two modes:
 * - **Two-contact selection** (`initialFirstLookupKey == null`, e.g. from Settings): user selects
 *   both partners sequentially.
 * - **Partner selection** (`initialFirstLookupKey != null`, e.g. from an unlinked anniversary card
 *   on Home): partner 1 is pre-selected and locked, and candidates sharing the same anniversary
 *   date or last name are automatically ranked at the top.
 */
@Composable
fun ManualCoupleLinkDialog(
    candidates: List<CoupleCandidateUiModel>,
    initialFirstLookupKey: String? = null,
    onDismiss: () -> Unit,
    onConfirm: (firstLookupKey: String, secondLookupKey: String) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    var firstKey by rememberSaveable(initialFirstLookupKey) { mutableStateOf(initialFirstLookupKey) }
    var secondKey by rememberSaveable(initialFirstLookupKey) { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val candidatesByKey = remember(candidates) { candidates.associateBy { it.lookupKey } }
    val firstContact = firstKey?.let(candidatesByKey::get)
    val secondContact = secondKey?.let(candidatesByKey::get)

    val filteredCandidates = remember(candidates, firstContact, searchQuery) {
        val query = searchQuery.trim()
        candidates
            .asSequence()
            .filter { candidate ->
                candidate.lookupKey != firstContact?.lookupKey &&
                    (query.isEmpty() || candidate.fullName.contains(query, ignoreCase = true))
            }
            .sortedWith(candidateComparator(firstContact))
            .toList()
    }

    val bothSelectedWithoutAnniversary = firstContact != null &&
        secondContact != null &&
        firstContact.anniversaryDateText == null &&
        secondContact.anniversaryDateText == null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(SpacingTiny)) {
                Text(
                    text = stringResource(R.string.couple_manual_dialog_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = if (firstContact == null) {
                        stringResource(R.string.couple_manual_dialog_step1_hint)
                    } else {
                        stringResource(R.string.couple_manual_dialog_step2_hint, firstContact.fullName)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(SpacingSmall),
            ) {
                if (firstContact != null) {
                    SelectedPartnersSummary(
                        firstContact = firstContact,
                        secondContact = secondContact,
                        canClearFirst = initialFirstLookupKey == null,
                        onClearFirst = {
                            firstKey = null
                            secondKey = null
                        },
                        onClearSecond = { secondKey = null },
                    )
                }

                if (bothSelectedWithoutAnniversary) {
                    Text(
                        text = stringResource(R.string.couple_manual_dialog_no_anniversary_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(stringResource(R.string.couple_manual_dialog_search_placeholder))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(IconSizeMedium),
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_clear_search),
                                    modifier = Modifier.size(IconSizeSmall),
                                )
                            }
                        }
                    } else {
                        null
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("couple_picker_search"),
                )

                if (filteredCandidates.isEmpty()) {
                    Text(
                        text = stringResource(R.string.couple_manual_dialog_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = SpacingMedium),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = CouplePickerListMaxHeight)
                            .testTag("couple_picker_list"),
                        verticalArrangement = Arrangement.spacedBy(SpacingExtraSmall),
                    ) {
                        items(
                            items = filteredCandidates,
                            key = { it.lookupKey },
                        ) { candidate ->
                            val isSelected = candidate.lookupKey == secondKey
                            val isSameAnniversary = firstContact?.anniversaryMonthDay != null &&
                                firstContact.anniversaryMonthDay == candidate.anniversaryMonthDay

                            CandidateRow(
                                candidate = candidate,
                                isSelected = isSelected,
                                isSameAnniversary = isSameAnniversary,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    if (firstKey == null) {
                                        firstKey = candidate.lookupKey
                                        searchQuery = ""
                                    } else {
                                        secondKey = if (secondKey == candidate.lookupKey) {
                                            null
                                        } else {
                                            candidate.lookupKey
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val key1 = firstKey
                    val key2 = secondKey
                    if (key1 != null && key2 != null) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onConfirm(key1, key2)
                    }
                },
                enabled = firstContact != null && secondContact != null,
                modifier = Modifier.testTag("couple_picker_confirm"),
            ) {
                Text(stringResource(R.string.couple_manual_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.dialog_cancel))
            }
        },
    )
}

@Composable
private fun SelectedPartnersSummary(
    firstContact: CoupleCandidateUiModel,
    secondContact: CoupleCandidateUiModel?,
    canClearFirst: Boolean,
    onClearFirst: () -> Unit,
    onClearSecond: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CornerRadiusMedium),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = AlphaContainerSubtle),
        border = BorderStroke(
            width = BorderWidthThin,
            color = MaterialTheme.colorScheme.primary.copy(alpha = AlphaBorderSubtle),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(SpacingSmall),
            verticalArrangement = Arrangement.spacedBy(SpacingExtraSmall),
        ) {
            SelectedPartnerRow(
                contact = firstContact,
                onClear = if (canClearFirst) onClearFirst else null,
            )
            if (secondContact != null) {
                SelectedPartnerRow(
                    contact = secondContact,
                    onClear = onClearSecond,
                )
            }
        }
    }
}

@Composable
private fun SelectedPartnerRow(
    contact: CoupleCandidateUiModel,
    onClear: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(SpacingSmall),
    ) {
        ContactImage(
            imageUri = contact.imageUri,
            fullName = contact.fullName,
            initials = contact.initials,
            lookupKey = contact.lookupKey,
            size = ContactImageSizeSmall,
        )
        Text(
            text = contact.fullName,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (onClear != null) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(IconSizeMedium),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.couple_manual_dialog_remove_selection),
                    modifier = Modifier.size(IconSizeExtraSmall),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun CandidateRow(
    candidate: CoupleCandidateUiModel,
    isSelected: Boolean,
    isSameAnniversary: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = AlphaContainerSubtle)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val shape = RoundedCornerShape(CornerRadiusMedium)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag("couple_candidate_${candidate.lookupKey}"),
        shape = shape,
        color = containerColor,
        border = if (isSelected) {
            BorderStroke(BorderWidthThin, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SpacingSmall, vertical = SpacingSmall),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(SpacingSmall),
        ) {
            ContactImage(
                imageUri = candidate.imageUri,
                fullName = candidate.fullName,
                initials = candidate.initials,
                lookupKey = candidate.lookupKey,
                size = ContactImageSizeSmall,
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SpacingTiny),
            ) {
                Text(
                    text = candidate.fullName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = when {
                    isSameAnniversary && candidate.anniversaryDateText != null -> stringResource(
                        R.string.couple_manual_dialog_same_anniversary,
                        candidate.anniversaryDateText,
                    )
                    candidate.anniversaryDateText != null -> stringResource(
                        R.string.couple_manual_dialog_anniversary_label,
                        candidate.anniversaryDateText,
                    )
                    else -> null
                }
                if (subtitle != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(SpacingExtraSmall),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(IconSizeExtraSmall),
                            tint = if (isSameAnniversary) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isSameAnniversary) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(IconSizeMedium),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun candidateComparator(
    firstContact: CoupleCandidateUiModel?,
): Comparator<CoupleCandidateUiModel> {
    return compareBy<CoupleCandidateUiModel>(
        { candidate ->
            // Priority 0: exact same anniversary month/day as firstContact
            val sameAnniv = firstContact?.anniversaryMonthDay != null &&
                firstContact.anniversaryMonthDay == candidate.anniversaryMonthDay
            if (sameAnniv) 0 else 1
        },
        { candidate ->
            // Priority 1: same last name as firstContact
            val firstLastName = firstContact?.lastName
            val sameLastName = !firstLastName.isNullOrBlank() &&
                firstLastName.equals(candidate.lastName, ignoreCase = true)
            if (sameLastName) 0 else 1
        },
        { candidate ->
            // Priority 2: has any wedding anniversary saved
            if (candidate.anniversaryDateText != null) 0 else 1
        },
        { candidate -> candidate.fullName.lowercase(Locale.ROOT) },
    )
}

@Preview(showBackground = true)
@Composable
private fun ManualCoupleLinkDialogPreview() {
    BirthdayBuddyTheme {
        ManualCoupleLinkDialog(
            candidates = listOf(
                CoupleCandidateUiModel(
                    lookupKey = "k1",
                    fullName = "Max Mustermann",
                    initials = "MM",
                    imageUri = null,
                    anniversaryDateText = "15.06.2015",
                    anniversaryMonthDay = "06-15",
                    lastName = "Mustermann",
                ),
                CoupleCandidateUiModel(
                    lookupKey = "k2",
                    fullName = "Erika Mustermann",
                    initials = "EM",
                    imageUri = null,
                    anniversaryDateText = "15.06.2015",
                    anniversaryMonthDay = "06-15",
                    lastName = "Mustermann",
                ),
                CoupleCandidateUiModel(
                    lookupKey = "k3",
                    fullName = "Anna Schmidt",
                    initials = "AS",
                    imageUri = null,
                ),
            ),
            initialFirstLookupKey = "k1",
            onDismiss = {},
            onConfirm = { _, _ -> },
        )
    }
}
