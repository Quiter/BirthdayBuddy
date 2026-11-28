package com.heckmannch.birthdaybuddy.ui.screens.home.components.list

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.components.cards.GlassCardStyle
import com.heckmannch.birthdaybuddy.ui.components.cards.glassCardStyle
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.GlassCardSubtitleIconSize
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeNormal
import com.heckmannch.birthdaybuddy.ui.theme.SpacingExtraSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingMedium
import com.heckmannch.birthdaybuddy.ui.theme.SpacingNormal
import com.heckmannch.birthdaybuddy.ui.theme.SpacingSmall
import com.heckmannch.birthdaybuddy.ui.theme.defaultCardGradient

/**
 * Displays the birthday status of a person in a contact list item.
 *
 * Shows the upcoming age (if available) and the remaining time until the next birthday:
 * - If [daysUntilNext] is `null` (no birthday date configured), displays an add button triggering [onEditBirthday].
 * - If [isToday] is `true`, displays "Today" alongside a cake icon.
 * - Otherwise, displays the remaining days until the next birthday.
 *
 * Uses [style] from the enclosing frosted glass card so typography, shadows, spacing, and
 * contrast-adapted colors always match the contact item's title and subtitle across all themes
 * and birthday tiers.
 *
 * @param isToday `true` if the person's birthday is today, `false` otherwise.
 * @param nextAge The upcoming age the person will turn on their next birthday, or `null` if the birth year is unknown.
 * @param daysUntilNext The number of days remaining until the next birthday, or `null` if no birthday date is set.
 * @param modifier The [Modifier] to be applied to the layout.
 * @param style The resolved [GlassCardStyle] of the parent card used to align text and icon formatting.
 * @param onEditBirthday Callback invoked when the user taps the add/edit birthday button.
 */
@Composable
fun BirthdayStatus(
    isToday: Boolean,
    nextAge: Int?,
    daysUntilNext: Long?,
    modifier: Modifier = Modifier,
    style: GlassCardStyle = glassCardStyle().onCard(defaultCardGradient()),
    onEditBirthday: () -> Unit,
) {
    if (daysUntilNext == null) {
        IconButton(
            onClick = onEditBirthday,
            modifier = modifier.padding(end = SpacingMedium),
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = stringResource(R.string.item_action_edit_birthday),
                tint = style.titleColor,
                modifier = Modifier.size(IconSizeNormal),
            )
        }
    } else {
        val subtitleColor = if (isToday) style.titleColor else style.subtitleColor

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(style.textSpacing),
            modifier = modifier
                .padding(end = SpacingSmall)
                .semantics(mergeDescendants = true) {},
        ) {
            if (nextAge != null) {
                Text(
                    text = stringResource(R.string.widget_turns_age, nextAge),
                    style = style.titleStyle,
                    color = style.titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (isToday) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(SpacingExtraSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Default.Cake,
                        contentDescription = null,
                        tint = subtitleColor,
                        modifier = Modifier.size(GlassCardSubtitleIconSize),
                    )
                    Text(
                        text = stringResource(R.string.item_today),
                        style = style.subtitleStyle,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = pluralStringResource(
                        R.plurals.item_days_left,
                        daysUntilNext.toInt(),
                        daysUntilNext.toInt(),
                    ),
                    style = style.subtitleStyle,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BirthdayStatusPreview() {
    BirthdayBuddyTheme {
        Column(
            modifier = Modifier.padding(SpacingNormal),
            horizontalAlignment = Alignment.End,
        ) {
            // Missing Date / Action button
            BirthdayStatus(
                isToday = false,
                nextAge = null,
                daysUntilNext = null,
                onEditBirthday = {},
            )
            Spacer(modifier = Modifier.padding(bottom = SpacingNormal))

            // Birthday Today with age
            BirthdayStatus(
                isToday = true,
                nextAge = 25,
                daysUntilNext = 0,
                onEditBirthday = {},
            )
            Spacer(modifier = Modifier.padding(bottom = SpacingNormal))

            // Birthday Today without age
            BirthdayStatus(
                isToday = true,
                nextAge = null,
                daysUntilNext = 0,
                onEditBirthday = {},
            )
            Spacer(modifier = Modifier.padding(bottom = SpacingNormal))

            // Upcoming Birthday
            BirthdayStatus(
                isToday = false,
                nextAge = 30,
                daysUntilNext = 5,
                onEditBirthday = {},
            )
        }
    }
}

