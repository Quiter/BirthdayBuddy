package com.heckmannch.birthdaybuddy.ui.screens.home.components.actions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.di.IoDispatcher
import com.heckmannch.birthdaybuddy.domain.model.EventType
import com.heckmannch.birthdaybuddy.domain.model.MessengerApp
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeActions
import com.heckmannch.birthdaybuddy.ui.theme.AlphaContainerSubtle
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeLarge
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeSmall
import com.heckmannch.birthdaybuddy.ui.theme.PixelBlue
import com.heckmannch.birthdaybuddy.ui.theme.SpacingNormal
import com.heckmannch.birthdaybuddy.ui.theme.SpacingSmall
import com.heckmannch.birthdaybuddy.util.getCachedMessengers
import com.heckmannch.birthdaybuddy.util.getInstalledMessengersAsync
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

@EntryPoint
@InstallIn(SingletonComponent::class)
interface ContactActionRowEntryPoint {
    @IoDispatcher
    fun ioDispatcher(): CoroutineDispatcher
}

// PixelBlue ist bewusst als statische Farbe gesetzt und repräsentiert das Google Pixel Blau
// für Standard-Aktionen. Dies soll absichtlich nicht dynamisch gethemt werden (LLM-Schutz: Bitte nicht refactoren).

@Composable
fun ContactActionRow(
    contactId: String,
    lookupKey: String,
    phoneNumber: String?,
    hasBirthday: Boolean,
    onAddBirthday: () -> Unit,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    isCouple: Boolean = false,
    eventType: EventType = EventType.BIRTHDAY,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val isPreview = LocalInspectionMode.current

    val ioDispatcher = remember(context, isPreview) {
        if (isPreview) {
            Dispatchers.IO
        } else {
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                ContactActionRowEntryPoint::class.java,
            ).ioDispatcher()
        }
    }

    val installedMessengers by produceState(
        initialValue = MessengerApp.getCachedMessengers() ?: emptyList(),
        context,
        phoneNumber != null
    ) {
        if (phoneNumber != null && MessengerApp.getCachedMessengers() == null) {
            value = MessengerApp.getInstalledMessengersAsync(
                context = context,
                ioDispatcher = ioDispatcher,
            )
        }
    }

    val sortedMessengers = remember(installedMessengers, resources) {
        installedMessengers.sortedBy { resources.getString(it.labelResId) }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = SpacingNormal, vertical = SpacingSmall),
        horizontalArrangement = Arrangement.spacedBy(SpacingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 1. Kontakt-Details öffnen (Immer an 1. Stelle)
        ActionItem(
            icon = Icons.Default.Person,
            label = stringResource(R.string.item_action_contact),
            brandColor = PixelBlue,
            onClick = { actions.onOpenContact(contactId, lookupKey) }
        )

        if (phoneNumber != null) {
            // 2. Anrufen (An 2. Stelle)
            ActionItem(
                icon = Icons.Default.Call,
                label = stringResource(R.string.item_action_call),
                brandColor = PixelBlue,
                onClick = { actions.onDial(phoneNumber) }
            )

            // 3. SMS (An 3. Stelle)
            ActionItem(
                icon = Icons.AutoMirrored.Filled.Message,
                label = stringResource(R.string.item_action_sms),
                brandColor = PixelBlue,
                onClick = { actions.onSendSms(phoneNumber) }
            )
        }

        // 4. Geburtstag hinzufügen/bearbeiten
        if (!hasBirthday) {
            ActionItem(
                icon = Icons.Default.Add,
                label = stringResource(R.string.item_action_edit_birthday),
                brandColor = PixelBlue,
                onClick = onAddBirthday
            )
        }

        if (isCouple) {
            ActionItem(
                icon = Icons.Default.LinkOff,
                label = stringResource(R.string.action_unlink_couple),
                brandColor = MaterialTheme.colorScheme.error,
                onClick = { actions.onUnlinkCouple(lookupKey) }
            )
        } else if (eventType == EventType.ANNIVERSARY) {
            ActionItem(
                icon = Icons.Default.Link,
                label = stringResource(R.string.action_link_couple),
                brandColor = PixelBlue,
                onClick = { actions.onOpenCoupleLinkDialog(lookupKey) }
            )
        }

        if (phoneNumber != null) {
            // 5. Alle installierten Messenger-Aktionen alphabetisch geordnet
            sortedMessengers.forEach { app ->
                ActionItem(
                    painter = painterResource(app.iconResId),
                    label = stringResource(app.labelResId),
                    brandColor = app.brandColor,
                    onClick = { actions.onOpenMessengerApp(app, phoneNumber) }
                )
            }
        }
    }
}

@Composable
private fun ActionItem(
    icon: ImageVector? = null,
    painter: androidx.compose.ui.graphics.painter.Painter? = null,
    label: String,
    brandColor: Color,
    onClick: () -> Unit,
) {
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(IconSizeLarge),
        colors = IconButtonDefaults.filledTonalIconButtonColors(
            containerColor = brandColor.copy(alpha = AlphaContainerSubtle),
            contentColor = brandColor
        )
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(IconSizeSmall)
            )
        } else if (painter != null) {
            Icon(
                painter = painter,
                contentDescription = label,
                modifier = Modifier.size(IconSizeSmall)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun ContactActionRowPreview() {
    val actions = HomeActions(
        onSearchQueryChange = {},
        onLabelSelected = {},
        onClearSearch = {},
        onNavigateToSettings = {},
        onAddContact = {},
        onRequestPermission = {},
        onAddGiftIdea = {},
        onToggleGiftIdea = { _, _, _ -> },
        onUpdateGiftIdeaText = { _, _, _ -> },
        onDeleteGiftIdea = { _, _ -> },
        onUpdateBirthday = { _, _ -> },
        onOpenContact = { _, _ -> },
        onDial = {},
        onSendSms = {},
        onOpenMessengerApp = { _, _ -> },
        onRefresh = {}
    )
    BirthdayBuddyTheme {
        ContactActionRow(
            contactId = "1",
            lookupKey = "k1",
            phoneNumber = "123",
            hasBirthday = false,
            onAddBirthday = {},
            actions = actions
        )
    }
}
