package com.heckmannch.birthdaybuddy.ui.screens.settings.subscreens.sync

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.VisibleForTesting
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.components.couples.ManualCoupleLinkDialog
import com.heckmannch.birthdaybuddy.ui.components.settings.FoldingVisibility
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsFooter
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsGroup
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsItem
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsNotice
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSection
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSemanticTone
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSubpageScaffold
import com.heckmannch.birthdaybuddy.ui.components.settings.SettingsSwitchItem
import com.heckmannch.birthdaybuddy.ui.components.settings.SurfaceCard
import com.heckmannch.birthdaybuddy.ui.model.CoupleSuggestionUiModel
import com.heckmannch.birthdaybuddy.ui.screens.home.components.list.ContactImage
import com.heckmannch.birthdaybuddy.ui.theme.AlphaSettingsSubtitleMuted
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.theme.BorderWidthThick
import com.heckmannch.birthdaybuddy.ui.theme.ContactImageSizeSmall
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeMedium
import com.heckmannch.birthdaybuddy.ui.theme.IconSizeSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingMedium
import com.heckmannch.birthdaybuddy.ui.theme.SpacingNormal
import com.heckmannch.birthdaybuddy.ui.theme.SpacingSmall
import com.heckmannch.birthdaybuddy.ui.theme.SpacingTiny

private enum class PendingContactsAction {
    SYNC,
    CHECK_COUPLES,
}

/**
 * Entry point for the Contacts & Couples settings subpage.
 */
@Composable
fun SyncSettingsScreen(
    viewModel: SyncViewModel = hiltViewModel(),
    showBackButton: Boolean = true,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val syncSuccessMessage = stringResource(R.string.sync_success)
    val syncErrorMessage = stringResource(R.string.sync_error)
    val recheckNoneMessage = stringResource(R.string.couples_recheck_none_found)
    val coupleLinkedMessage = stringResource(R.string.couples_linked_success)
    val coupleUnlinkedMessage = stringResource(R.string.couples_unlinked_success)

    var pendingAction by remember { mutableStateOf<PendingContactsAction?>(null) }

    LaunchedEffect(
        viewModel,
        syncSuccessMessage,
        syncErrorMessage,
        recheckNoneMessage,
        coupleLinkedMessage,
        coupleUnlinkedMessage,
    ) {
        viewModel.events.collect { event ->
            when (event) {
                is SyncEvent.Success -> {
                    snackbarHostState.showSnackbar(syncSuccessMessage)
                }

                is SyncEvent.Error -> {
                    val message = event.message?.let { "$syncErrorMessage: $it" } ?: syncErrorMessage
                    snackbarHostState.showSnackbar(message)
                }

                is SyncEvent.CouplesChecked -> {
                    val message = if (event.foundCount > 0) {
                        resources.getQuantityString(
                            R.plurals.couples_recheck_found,
                            event.foundCount,
                            event.foundCount,
                        )
                    } else {
                        recheckNoneMessage
                    }
                    snackbarHostState.showSnackbar(message)
                }

                is SyncEvent.CoupleLinked -> {
                    snackbarHostState.showSnackbar(coupleLinkedMessage)
                }

                is SyncEvent.CoupleUnlinked -> {
                    snackbarHostState.showSnackbar(coupleUnlinkedMessage)
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val readGranted = permissions[Manifest.permission.READ_CONTACTS] == true
        val actionToRun = pendingAction
        pendingAction = null
        if (readGranted) {
            when (actionToRun) {
                PendingContactsAction.CHECK_COUPLES -> viewModel.checkForNewCouples()
                PendingContactsAction.SYNC, null -> viewModel.syncContacts()
            }
        }
    }

    val runWithContactsPermission: (PendingContactsAction, () -> Unit) -> Unit = { action, block ->
        if (!uiState.isSyncing && !uiState.isCheckingCouples) {
            when (PackageManager.PERMISSION_GRANTED) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) -> {
                    block()
                }

                else -> {
                    pendingAction = action
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_CONTACTS,
                            Manifest.permission.WRITE_CONTACTS,
                        )
                    )
                }
            }
        }
    }

    SyncSettingsScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSyncClick = {
            runWithContactsPermission(PendingContactsAction.SYNC, viewModel::syncContacts)
        },
        onAutoCoupleCheckChanged = viewModel::setAutoCoupleCheckEnabled,
        onCheckCouplesNowClick = {
            runWithContactsPermission(PendingContactsAction.CHECK_COUPLES, viewModel::checkForNewCouples)
        },
        onLinkCouple = viewModel::linkAsCouple,
        onIgnoreCoupleSuggestion = viewModel::ignoreCoupleSuggestion,
        onUnlinkCouple = viewModel::unlinkCouple,
        onOpenManualLinkDialog = viewModel::openManualLinkDialog,
        onDismissManualLinkDialog = viewModel::dismissManualLinkDialog,
        showBackButton = showBackButton,
        onNavigateBack = onNavigateBack,
    )
}

/**
 * Stateless UI content for Contacts & Couples settings in Morphe expressive style.
 */
@VisibleForTesting(otherwise = VisibleForTesting.PRIVATE)
@Composable
internal fun SyncSettingsScreenContent(
    uiState: SyncUiState,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSyncClick: () -> Unit = {},
    onAutoCoupleCheckChanged: (Boolean) -> Unit = {},
    onCheckCouplesNowClick: () -> Unit = {},
    onLinkCouple: (String, String) -> Unit = { _, _ -> },
    onIgnoreCoupleSuggestion: (String, String) -> Unit = { _, _ -> },
    onUnlinkCouple: (String) -> Unit = {},
    onOpenManualLinkDialog: () -> Unit = {},
    onDismissManualLinkDialog: () -> Unit = {},
    showBackButton: Boolean = true,
    onNavigateBack: () -> Unit = {},
) {
    val isBusy = uiState.isSyncing || uiState.isCheckingCouples

    SettingsSubpageScaffold(
        title = stringResource(R.string.settings_sync_title),
        showBackButton = showBackButton,
        onNavigateBack = onNavigateBack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) {
        // Section 1: Contact Synchronization
        SettingsSection(title = stringResource(R.string.sync_section_contacts)) {
            SettingsGroup {
                SettingsItem(
                    onClick = onSyncClick,
                    title = stringResource(R.string.sync_button_title),
                    subtitle = stringResource(R.string.sync_button_desc),
                    icon = Icons.Rounded.Sync,
                    enabled = !isBusy,
                    statusContent = if (uiState.isSyncing) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(IconSizeMedium),
                                strokeWidth = BorderWidthThick,
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }

        SettingsNotice(
            title = stringResource(R.string.sync_explanation_title),
            message = stringResource(R.string.sync_explanation_desc),
            icon = Icons.Rounded.Info,
            tone = SettingsSemanticTone.Neutral,
        )

        // Section 2: Couple Detection (Periodic + On-Demand Check)
        SettingsSection(title = stringResource(R.string.couples_section_detection)) {
            SettingsGroup {
                SettingsSwitchItem(
                    title = stringResource(R.string.couples_auto_check_title),
                    subtitle = stringResource(R.string.couples_auto_check_desc),
                    icon = Icons.Rounded.AutoAwesome,
                    checked = uiState.autoCoupleCheckEnabled,
                    onCheckedChange = onAutoCoupleCheckChanged,
                )
                SettingsItem(
                    onClick = onCheckCouplesNowClick,
                    title = stringResource(R.string.couples_recheck_title),
                    subtitle = uiState.lastCoupleCheckText?.let { formatted ->
                        stringResource(R.string.couples_recheck_last_checked, formatted)
                    } ?: stringResource(R.string.couples_recheck_desc),
                    icon = Icons.Rounded.PersonSearch,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("couples_recheck_button"),
                    statusContent = if (uiState.isCheckingCouples) {
                        {
                            CircularProgressIndicator(
                                modifier = Modifier.size(IconSizeMedium),
                                strokeWidth = BorderWidthThick,
                            )
                        }
                    } else {
                        null
                    },
                )
            }
        }

        // Section 3: Detected Couple Suggestions (visible when suggestions exist)
        FoldingVisibility(visible = uiState.suggestedCouples.isNotEmpty()) {
            SettingsSection(title = stringResource(R.string.couples_section_suggestions)) {
                SettingsGroup {
                    uiState.suggestedCouples.forEach { suggestion ->
                        SuggestedCoupleRow(
                            suggestion = suggestion,
                            onLink = {
                                onLinkCouple(suggestion.firstLookupKey, suggestion.secondLookupKey)
                            },
                            onIgnore = {
                                onIgnoreCoupleSuggestion(
                                    suggestion.firstLookupKey,
                                    suggestion.secondLookupKey,
                                )
                            },
                        )
                    }
                }
            }
        }

        // Section 4: Manual Couple Management & Linked Couples
        SettingsSection(title = stringResource(R.string.couples_section_manage)) {
            SettingsGroup {
                SettingsItem(
                    onClick = onOpenManualLinkDialog,
                    title = stringResource(R.string.couples_manual_link_title),
                    subtitle = stringResource(R.string.couples_manual_link_desc),
                    icon = Icons.Rounded.Link,
                    modifier = Modifier.testTag("couples_manual_link_button"),
                )
            }
            SettingsFooter(text = stringResource(R.string.couples_manage_footer))
        }

        FoldingVisibility(visible = uiState.linkedCouples.isNotEmpty()) {
            SettingsSection(title = stringResource(R.string.couples_section_linked)) {
                SettingsGroup {
                    uiState.linkedCouples.forEach { couple ->
                        LinkedCoupleRow(
                            couple = couple,
                            onUnlink = { onUnlinkCouple(couple.firstLookupKey) },
                        )
                    }
                }
            }
        }
    }

    if (uiState.isManualLinkDialogOpen) {
        ManualCoupleLinkDialog(
            candidates = uiState.linkCandidates,
            initialFirstLookupKey = null,
            onDismiss = onDismissManualLinkDialog,
            onConfirm = onLinkCouple,
        )
    }
}

@Composable
private fun SuggestedCoupleRow(
    suggestion: CoupleSuggestionUiModel,
    onLink: () -> Unit,
    onIgnore: () -> Unit,
) {
    SurfaceCard(
        contentPadding = PaddingValues(horizontal = SpacingNormal, vertical = SpacingMedium),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(SpacingSmall),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpacingMedium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ContactImage(
                    imageUri = suggestion.firstImageUri,
                    fullName = suggestion.firstName,
                    initials = suggestion.firstInitials,
                    lookupKey = suggestion.firstLookupKey,
                    secondImageUri = suggestion.secondImageUri,
                    secondInitials = suggestion.secondInitials,
                    secondFullName = suggestion.secondName,
                    secondLookupKey = suggestion.secondLookupKey,
                    size = ContactImageSizeSmall,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(SpacingTiny),
                ) {
                    Text(
                        text = "${suggestion.firstName} & ${suggestion.secondName}",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.couples_suggestion_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                            alpha = AlphaSettingsSubtitleMuted,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SpacingSmall, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onIgnore) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.couples_suggestion_ignore),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(IconSizeMedium),
                    )
                }
                FilledTonalButton(onClick = onLink) {
                    Text(stringResource(R.string.couples_suggestion_link))
                }
            }
        }
    }
}

@Composable
private fun LinkedCoupleRow(
    couple: LinkedCoupleUiModel,
    onUnlink: () -> Unit,
) {
    SurfaceCard(
        contentPadding = PaddingValues(horizontal = SpacingNormal, vertical = SpacingMedium),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SpacingMedium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ContactImage(
                imageUri = couple.firstImageUri,
                fullName = couple.firstName,
                initials = couple.firstInitials,
                lookupKey = couple.firstLookupKey,
                secondImageUri = couple.secondImageUri,
                secondInitials = couple.secondInitials,
                secondFullName = couple.secondName,
                secondLookupKey = couple.secondLookupKey,
                size = ContactImageSizeSmall,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SpacingTiny),
            ) {
                Text(
                    text = couple.mergedName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = couple.anniversaryDateText?.let { dateText ->
                    stringResource(R.string.couple_manual_dialog_anniversary_label, dateText)
                } ?: "${couple.firstName} & ${couple.secondName}"
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = AlphaSettingsSubtitleMuted,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onUnlink) {
                Icon(
                    imageVector = Icons.Rounded.LinkOff,
                    contentDescription = stringResource(R.string.action_unlink_couple),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(IconSizeSmall),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SyncSettingsPreview() {
    BirthdayBuddyTheme {
        SyncSettingsScreenContent(
            uiState = SyncUiState(
                autoCoupleCheckEnabled = true,
                suggestedCouples = listOf(
                    CoupleSuggestionUiModel(
                        firstLookupKey = "k1",
                        firstName = "Max Mustermann",
                        firstImageUri = null,
                        firstInitials = "MM",
                        secondLookupKey = "k2",
                        secondName = "Erika Mustermann",
                        secondImageUri = null,
                        secondInitials = "EM",
                    )
                ),
                linkedCouples = listOf(
                    LinkedCoupleUiModel(
                        firstLookupKey = "k3",
                        firstName = "Anna Schmidt",
                        firstImageUri = null,
                        firstInitials = "AS",
                        secondLookupKey = "k4",
                        secondName = "Tom Schmidt",
                        secondImageUri = null,
                        secondInitials = "TS",
                        mergedName = "Anna & Tom Schmidt",
                        anniversaryDateText = "12.08.2018",
                    )
                ),
            ),
            snackbarHostState = remember { SnackbarHostState() },
            showBackButton = true,
            onNavigateBack = {},
        )
    }
}
