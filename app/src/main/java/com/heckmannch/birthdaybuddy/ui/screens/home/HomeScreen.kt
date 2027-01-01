package com.heckmannch.birthdaybuddy.ui.screens.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil3.ImageLoader
import coil3.imageLoader
import coil3.request.ImageRequest
import com.heckmannch.birthdaybuddy.R
import com.heckmannch.birthdaybuddy.ui.components.couples.ManualCoupleLinkDialog
import com.heckmannch.birthdaybuddy.ui.model.HomeUiState
import com.heckmannch.birthdaybuddy.ui.model.SampleData
import com.heckmannch.birthdaybuddy.ui.screens.home.components.list.BirthdayDatePickerDialog
import com.heckmannch.birthdaybuddy.ui.screens.home.components.list.getAvatarCacheKey
import com.heckmannch.birthdaybuddy.ui.theme.BirthdayBuddyTheme
import com.heckmannch.birthdaybuddy.ui.util.ContactActions
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val PREFETCH_AVATAR_LIMIT = 20

private data class AvatarPrefetchTarget(
    val lookupKey: String?,
    val imageUri: String,
)

/**
 * [HomeScreen] is the orchestrator and state-coordinating controller for the main dashboard.
 *
 * @param uiState The read-only state representation of the Home screen, providing lists of contacts,
 *   filtering, status information, and animation triggers.
 * @param onIntent Callback lambda used to dispatch user actions ([HomeIntent]) to the underlying ViewModel.
 * @param onNavigateToSettings Callback executed when the user initiates navigation to the app settings screen.
 * @param eventFlow A [SharedFlow] used to observe one-shot UI events (e.g. search focus, gift idea focus, scroll-to-top).
 * @param bottomBarHeight Padding reserved for the floating pill bar at the bottom of the list.
 * @param onDetailOpenChanged Callback invoked when a compact full-screen contact detail pane opens or closes.
 */
@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    onNavigateToSettings: () -> Unit,
    eventFlow: SharedFlow<HomeUiEvent>? = null,
    bottomBarHeight: Dp = 0.dp,
    onDetailOpenChanged: (Boolean) -> Unit = {},
) {
    val actualEventFlow = eventFlow ?: remember { MutableSharedFlow() }

    // Android platform CompositionLocals for focus, keyboard, and package/system services context.
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    // homeState stores local UI visual states: search focus states, snackbar queues, list scroll state, etc.
    val homeState = rememberHomeState()

    // contactActions acts as a wrapper around Android Intent mechanisms (calling, messaging, contacts app).
    val contactActions = remember(context) { ContactActions(context) }

    // Ensures lambdas capture the latest callback references without triggering recompositions.
    val currentOnIntent by rememberUpdatedState(onIntent)
    val currentOnNavigateToSettings by rememberUpdatedState(onNavigateToSettings)
    val scope = rememberCoroutineScope()

    // Preloaded resource strings for search placeholder and birthday permission feedback.
    val searchPlaceholder = stringResource(R.string.home_placeholder_search)
    val birthdayWritePermissionDeniedMessage by rememberUpdatedState(
        stringResource(R.string.birthday_write_permission_denied)
    )

    // Queued birthday update awaiting WRITE_CONTACTS runtime permission approval.
    var pendingBirthdayContactId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingBirthdayEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }

    // --- SECTION 1: Android Contact Permissions Handling ---
    // Permission requests handle Android's granular security model:
    // 1. READ_CONTACTS is requested to fetch the names and birthdates.
    // 2. WRITE_CONTACTS is requested optionally to support updates, link/unlink couples, etc.

    /**
     * Unified launcher to request contact permissions ([Manifest.permission.READ_CONTACTS] and
     * [Manifest.permission.WRITE_CONTACTS]).
     * Initiates contact synchronization once read permission is granted.
     */
    val isInspectionMode = LocalInspectionMode.current
    val permissionLauncher = if (!isInspectionMode) {
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val readGranted = permissions[Manifest.permission.READ_CONTACTS] == true
            if (readGranted) {
                currentOnIntent(HomeIntent.SyncContacts())
            }
        }
    } else {
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    }

    /**
     * Launcher requesting [Manifest.permission.WRITE_CONTACTS] on demand when saving a birthday
     * without write access. Dispatches the queued birthday update once granted, or displays a
     * localized snackbar error if denied.
     */
    val writeContactsPermissionLauncher = if (!isInspectionMode) {
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            val contactId = pendingBirthdayContactId
            val epochDay = pendingBirthdayEpochDay
            pendingBirthdayContactId = null
            pendingBirthdayEpochDay = null
            if (isGranted && contactId != null && epochDay != null) {
                currentOnIntent(
                    HomeIntent.UpdateBirthday(contactId, LocalDate.ofEpochDay(epochDay))
                )
            } else if (!isGranted) {
                scope.launch {
                    homeState.snackbarHostState.showSnackbar(birthdayWritePermissionDeniedMessage)
                }
            }
        }
    } else {
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    }

    val requestBirthdayUpdate: (String, LocalDate) -> Unit = remember(
        context,
        writeContactsPermissionLauncher,
    ) {
        { contactId, birthday ->
            val hasWritePermission = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_CONTACTS,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasWritePermission) {
                currentOnIntent(HomeIntent.UpdateBirthday(contactId, birthday))
            } else {
                pendingBirthdayContactId = contactId
                pendingBirthdayEpochDay = birthday.toEpochDay()
                writeContactsPermissionLauncher.launch(Manifest.permission.WRITE_CONTACTS)
            }
        }
    }

    // --- SECTION 2: UI Coordination, Focus, & Micro-Animations ---

    /**
     * Placeholder Text Micro-Animation:
     * Sets the search bar's hint/placeholder. Shows the friendly "Search..." prompt
     * directly without artificial delay to ensure immediate UI readiness.
     */
    LaunchedEffect(searchPlaceholder) {
        homeState.animatedPlaceholder = searchPlaceholder
    }


    // --- SECTION 3: Performance & Coil Image Prefetching ---

    /**
     * Image Prefetching Optimization:
     * Preloads profile picture avatars of contacts in memory using Coil's imageLoader.enqueue.
     * By asynchronously requesting images before they are laid out in the viewport, we avoid
     * frame drops and scrolling stutters, especially during FastScrollbar operations.
     * Specifying explicit memoryCacheKey and diskCacheKey matching ContactImage guarantees instant
     * retrieval from memory without redundant reads/decodes or disk/provider queries.
     */
    val prefetchTargets = remember(uiState.contacts) {
        val contacts = uiState.contacts ?: return@remember emptyList()
        buildList {
            for (index in 0 until minOf(contacts.size, PREFETCH_AVATAR_LIMIT)) {
                val contact = contacts[index]
                contact.imageUri?.takeIf { it.isNotBlank() }?.let { uri ->
                    add(AvatarPrefetchTarget(contact.lookupKey, uri))
                }
                contact.secondImageUri?.takeIf { it.isNotBlank() }?.let { secondUri ->
                    add(AvatarPrefetchTarget(contact.secondLookupKey, secondUri))
                }
            }
        }
    }
    LaunchedEffect(prefetchTargets) {
        prefetchAvatarImages(context, prefetchTargets)
    }

    // --- SECTION 4: Soft-Keyboard Interaction Coordination ---

    /**
     * Soft Keyboard Auto-Dismissal:
     * Detects when the user begins dragging/scrolling the birthday list and automatically hides the soft
     * keyboard while clearing text focus, maximizing readable viewport real estate.
     */
    val isListDragged by homeState.listState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(isListDragged) {
        if (isListDragged) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    // --- SECTION 5: Intent / Callback Action Bindings ---
    // Bundles all local action callbacks into a single [HomeActions] instance.
    // This reduces parameter count and resolves boilerplate prop-drilling in lower layout hierarchy sub-composables.
    val actions =
        remember(onIntent, contactActions, permissionLauncher, requestBirthdayUpdate, homeState) {
            HomeActions(
                // Search bar input queries and active state toggles
                onSearchQueryChange = { query -> onIntent(HomeIntent.SearchQueryChanged(query)) },
                onToggleSearch = { active -> onIntent(HomeIntent.SetSearchActive(active)) },

                // Label-based filtering selection
                onLabelSelected = { label -> onIntent(HomeIntent.LabelSelected(label)) },

                // Clearing query: clears query text, focus, and hides keyboard
                onClearSearch = {
                    onIntent(HomeIntent.SearchQueryChanged(""))
                    focusManager.clearFocus()
                    keyboardController?.hide()
                },

                // Navigation to app settings
                onNavigateToSettings = { currentOnNavigateToSettings() },

                // Adding a new system contact via implicit intent
                onAddContact = contactActions::addContact,

                // Contact read/write permission requests flow coordination
                onRequestPermission = {
                    contactActions.requestContactPermissions(
                        launcher = permissionLauncher,
                        hasAttemptedBefore = homeState.hasAttemptedContactPermission,
                    ) { homeState.hasAttemptedContactPermission = true }
                },

                // Gift idea lifecycle commands
                onAddGiftIdea = { lookupKey -> onIntent(HomeIntent.AddGiftIdea(lookupKey)) },
                onToggleGiftIdea = { lookupKey, idea, isChecked ->
                    onIntent(HomeIntent.ToggleGiftIdea(lookupKey, idea, isChecked))
                },
                onUpdateGiftIdeaText = { lookupKey, ideaId, newText ->
                    onIntent(HomeIntent.UpdateGiftIdeaText(lookupKey, ideaId, newText))
                },
                onDeleteGiftIdea = { lookupKey, ideaId ->
                    onIntent(HomeIntent.DeleteGiftIdea(lookupKey, ideaId))
                },

                // Birthday edit command
                onUpdateBirthday = requestBirthdayUpdate,
                onOpenBirthdayPicker = { key, year, month, day ->
                    onIntent(HomeIntent.OpenBirthdayPicker(key, year, month, day))
                },

                // Launching external dialers, messenger, and device contacts editor
                onOpenContact = contactActions::openContact,
                onEditContact = contactActions::editContact,
                onDial = contactActions::dialNumber,
                onSendSms = contactActions::sendSms,
                onOpenMessengerApp = contactActions::openMessengerApp,

                // User-pulled swipe refresh action
                onRefresh = { onIntent(HomeIntent.SyncContacts(showLoading = true)) },

                // Couple suggestion / relationship actions
                onUnlinkCouple = { lookupKey -> onIntent(HomeIntent.UnlinkCouple(lookupKey)) },
                onLinkAsCouple = { key1, key2 -> onIntent(HomeIntent.LinkAsCouple(key1, key2)) },
                onIgnoreCoupleSuggestion = { key1, key2 ->
                    onIntent(HomeIntent.IgnoreCoupleSuggestion(key1, key2))
                },
                onOpenCoupleLinkDialog = { lookupKey ->
                    onIntent(HomeIntent.OpenCoupleLinkDialog(lookupKey))
                },
            )
        }

    // --- SECTION 6: View Layer Invocation ---
    HomeScreenContent(
        uiState = uiState,
        homeState = homeState,
        actions = actions,
        events = actualEventFlow,
        onIntent = onIntent,
        bottomBarHeight = bottomBarHeight,
        onDetailOpenChanged = onDetailOpenChanged,
    )
}

@Composable
internal fun HomeScreenContent(
    uiState: HomeUiState,
    homeState: HomeState,
    actions: HomeActions,
    events: SharedFlow<HomeUiEvent>,
    onIntent: (HomeIntent) -> Unit,
    bottomBarHeight: Dp = 0.dp,
    onDetailOpenChanged: (Boolean) -> Unit = {},
) {
    if (uiState.pendingBirthdayEdit != null) {
        val edit = uiState.pendingBirthdayEdit
        BirthdayDatePickerDialog(
            initialDate = edit.initialDate,
            contactName = edit.contactName,
            onDismissRequest = {
                onIntent(HomeIntent.DismissBirthdayPicker)
            },
            onDateSelected = { date ->
                actions.onUpdateBirthday(edit.contactId, date)
            }
        )
    }

    if (uiState.pendingCoupleLink != null) {
        val pendingLink = uiState.pendingCoupleLink
        ManualCoupleLinkDialog(
            candidates = pendingLink.candidates,
            initialFirstLookupKey = pendingLink.firstContactLookupKey,
            onDismiss = { onIntent(HomeIntent.DismissCoupleLinkDialog) },
            onConfirm = { key1, key2 ->
                onIntent(HomeIntent.LinkAsCouple(key1, key2))
            },
        )
    }

    HomeContent(
        uiState = uiState,
        homeState = homeState,
        actions = actions,
        events = events,
        onIntent = onIntent,
        bottomBarHeight = bottomBarHeight,
        onDetailOpenChanged = onDetailOpenChanged,
    )
}

/**
 * Asynchronously enqueues avatar prefetch requests into Coil's [ImageLoader].
 *
 * Coil's [ImageLoader.enqueue] is non-blocking and automatically delegates image decoding and
 * caching to its own configured coroutine dispatchers, avoiding main-thread stutter during fast scrolling.
 */
private fun prefetchAvatarImages(
    context: Context,
    targets: List<AvatarPrefetchTarget>,
) {
    if (targets.isEmpty()) return
    // Limit prefetching to the top most relevant entries to prevent I/O pool starvation and memory cache bloat
    targets.forEach { target ->
        val cacheKey = getAvatarCacheKey(target.imageUri, target.lookupKey)
        val request = ImageRequest.Builder(context)
            .data(target.imageUri)
            .size(coil3.size.Size(256, 256))
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .build()
        context.imageLoader.enqueue(request)
    }
}

@Preview(showBackground = true)
@Composable
fun HomeScreenPreview() {
    BirthdayBuddyTheme {
        HomeScreenContent(
            uiState = SampleData.homeUiState,
            homeState = rememberHomeState(),
            actions = SampleData.homeActions,
            events = remember { MutableSharedFlow() },
            onIntent = {},
        )
    }
}
