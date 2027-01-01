package com.heckmannch.birthdaybuddy.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeIntent
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeScreen
import com.heckmannch.birthdaybuddy.ui.screens.home.HomeViewModel
import com.heckmannch.birthdaybuddy.ui.screens.onboarding.OnboardingScreen
import com.heckmannch.birthdaybuddy.ui.screens.onboarding.OnboardingViewModel
import com.heckmannch.birthdaybuddy.ui.screens.settings.SettingsScreen
import com.heckmannch.birthdaybuddy.ui.screens.settings.SettingsTab
import kotlinx.coroutines.launch

/**
 * Zentrale Navigations-Komponente der App.
 *
 * Verwaltet den NavDisplay (Navigation 3) mit allen Routen, Screen-zu-Screen-Transitions
 * und ViewModel-Verknüpfungen. Die Route-Definitionen selbst befinden sich in NavRoutes.kt.
 *
 * ViewModels wie HomeViewModel und OnboardingViewModel werden via hiltViewModel() direkt
 * in ihren jeweiligen NavEntry-Blöcken instanziiert und über rememberViewModelStoreNavEntryDecorator()
 * an den Lifecycle des Eintrags gebunden.
 *
 * @param backStack Der gemeinsame Back-Stack, der von der Activity gehalten wird.
 * @param modifier Der [Modifier], der auf das NavDisplay angewendet werden soll.
 * @param labelsEnabled Ob das Label-Management aktiviert ist; bei `false` wird der Labels-Tab
 *                      samt Pager-Seite ausgeblendet.
 * @param action Die aktuelle [AppAction] für Deep-Links und Steuerungs-Aktionen.
 * @param onActionHandled Callback zur Quittierung und Bereinigung verarbeiteter Aktionen.
 */
@Composable
fun AppNavHost(
    backStack: MutableList<NavKey>,
    modifier: Modifier = Modifier,
    labelsEnabled: Boolean = true,
    action: AppAction? = null,
    onActionHandled: () -> Unit = {},
) {
    val onNavigateBack: () -> Unit = {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        }
    }

    // Globale Navigations-Aktionen behandeln (z.B. Benachrichtigungseinstellungen direkt öffnen oder zu Home wechseln)
    LaunchedEffect(action) {
        if (action == null) return@LaunchedEffect
        handleGlobalAppAction(
            action = action,
            backStack = backStack,
            onActionHandled = onActionHandled,
        )
    }

    NavDisplay(
        backStack = backStack,
        modifier = modifier,
        onBack = onNavigateBack,
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator()
        ),
        transitionSpec = forwardTransitionSpec(),
        popTransitionSpec = popTransitionSpec(),
        // Override default predictive back gesture scale/fade animation to use the same
        // horizontal slide transition with parallax as standard back (pop) navigation.
        predictivePopTransitionSpec = { popTransitionSpec().invoke(this) },
        entryProvider = entryProvider {
            entry<Onboarding> {
                val onboardingViewModel: OnboardingViewModel = hiltViewModel()
                OnboardingScreen(
                    viewModel = onboardingViewModel,
                ) {
                    backStack.clear()
                    backStack.add(Home)
                }
            }

            entry<Home> {
                val homeViewModel: HomeViewModel = hiltViewModel()
                val uiState by homeViewModel.uiState.collectAsStateWithLifecycle()

                // Inaktivitäts-Check: Filter nach 5 Minuten bei Wiederaufnahme zurücksetzen
                LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                    homeViewModel.onIntent(HomeIntent.AppResumed)
                }

                val visiblePages = remember(labelsEnabled) {
                    MainPage.visiblePages(labelsEnabled)
                }
                val pagerState = rememberPagerState(
                    initialPage = visiblePages.indexOf(MainPage.HOME)
                ) {
                    visiblePages.size
                }

                // Aktionen für den Home-Screen verarbeiten (z.B. Widget / App Shortcuts / AppFunctions)
                LaunchedEffect(action) {
                    if (action == null) return@LaunchedEffect
                    handleHomeAppAction(
                        action = action,
                        ensureHomePage = {
                            val homeIndex = visiblePages.indexOf(MainPage.HOME)
                            if (homeIndex != -1 && pagerState.currentPage != homeIndex) {
                                pagerState.animateScrollToPage(homeIndex)
                            }
                        },
                        onIntent = homeViewModel::onIntent,
                        onActionHandled = onActionHandled,
                    )
                }

                val scope = rememberCoroutineScope()
                val context = LocalContext.current
                val contactActions = remember(context) {
                    com.heckmannch.birthdaybuddy.ui.util.ContactActions(context)
                }
                val labelActions = remember(homeViewModel, contactActions, scope, pagerState, visiblePages) {
                    com.heckmannch.birthdaybuddy.ui.screens.home.HomeActions(
                        onSearchQueryChange = { homeViewModel.onIntent(HomeIntent.SearchQueryChanged(it)) },
                        onToggleSearch = { homeViewModel.onIntent(HomeIntent.SetSearchActive(it)) },
                        onLabelSelected = { homeViewModel.onIntent(HomeIntent.LabelSelected(it)) },
                        onClearSearch = { homeViewModel.onIntent(HomeIntent.SearchQueryChanged("")) },
                        onNavigateToSettings = {
                            scope.launch { pagerState.turnTo(MainPage.SETTINGS, visiblePages) }
                        },
                        onAddContact = contactActions::addContact,
                        onRequestPermission = {},
                        onAddGiftIdea = { homeViewModel.onIntent(HomeIntent.AddGiftIdea(it)) },
                        onToggleGiftIdea = { key, idea, checked ->
                            homeViewModel.onIntent(HomeIntent.ToggleGiftIdea(key, idea, checked))
                        },
                        onUpdateGiftIdeaText = { key, id, text ->
                            homeViewModel.onIntent(HomeIntent.UpdateGiftIdeaText(key, id, text))
                        },
                        onDeleteGiftIdea = { key, id ->
                            homeViewModel.onIntent(HomeIntent.DeleteGiftIdea(key, id))
                        },
                        onUpdateBirthday = { id, bday ->
                            homeViewModel.onIntent(HomeIntent.UpdateBirthday(id, bday))
                        },
                        onOpenBirthdayPicker = { key, y, m, d ->
                            homeViewModel.onIntent(HomeIntent.OpenBirthdayPicker(key, y, m, d))
                        },
                        onOpenContact = contactActions::openContact,
                        onEditContact = contactActions::editContact,
                        onDial = contactActions::dialNumber,
                        onSendSms = contactActions::sendSms,
                        onOpenMessengerApp = contactActions::openMessengerApp,
                        onRefresh = { homeViewModel.onIntent(HomeIntent.SyncContacts(showLoading = true)) },
                        onUnlinkCouple = { homeViewModel.onIntent(HomeIntent.UnlinkCouple(it)) },
                        onLinkAsCouple = { k1, k2 -> homeViewModel.onIntent(HomeIntent.LinkAsCouple(k1, k2)) },
                        onIgnoreCoupleSuggestion = { k1, k2 ->
                            homeViewModel.onIntent(HomeIntent.IgnoreCoupleSuggestion(k1, k2))
                        },
                        onOpenCoupleLinkDialog = {
                            homeViewModel.onIntent(HomeIntent.OpenCoupleLinkDialog(it))
                        },
                    )
                }

                var isHomeDetailOpen by remember { mutableStateOf(false) }
                var isSettingsSubscreenOpen by remember { mutableStateOf(false) }

                MainPagerScaffold(
                    pagerState = pagerState,
                    pages = visiblePages,
                    navigationCovered = {
                        val activePage = visiblePages.getOrNull(pagerState.currentPage)
                        (activePage == MainPage.HOME && isHomeDetailOpen) ||
                            (activePage == MainPage.SETTINGS && isSettingsSubscreenOpen)
                    },
                ) { page, bottomBarHeight ->
                    when (page) {
                        MainPage.LABELS -> {
                            com.heckmannch.birthdaybuddy.ui.screens.labels.LabelsScreen(
                                uiState = uiState,
                                actions = labelActions,
                                bottomBarHeight = bottomBarHeight,
                            )
                        }

                        MainPage.HOME -> {
                            HomeScreen(
                                uiState = uiState,
                                onIntent = homeViewModel::onIntent,
                                eventFlow = homeViewModel.eventFlow,
                                onNavigateToSettings = {
                                    scope.launch { pagerState.turnTo(MainPage.SETTINGS, visiblePages) }
                                },
                                bottomBarHeight = bottomBarHeight,
                                onDetailOpenChanged = { isHomeDetailOpen = it },
                            )
                        }

                        MainPage.SETTINGS -> {
                            SettingsScreen(
                                initialTab = null,
                                onNavigateBack = {
                                    scope.launch { pagerState.turnTo(MainPage.HOME, visiblePages) }
                                },
                                showBackButton = false,
                                bottomBarHeight = if (isSettingsSubscreenOpen) 0.dp else bottomBarHeight,
                                onSubscreenChanged = { isSettingsSubscreenOpen = it },
                            )
                        }
                    }
                }
            }

            entry<Settings> { key ->
                SettingsScreen(
                    initialTab = key.initialTab,
                    onNavigateBack = onNavigateBack
                )
            }
        }
    )
}

/**
 * Wendet eine globale [AppAction] auf den [backStack] an.
 *
 * Solange [Onboarding] aktiv ist (`backStack.lastOrNull() == Onboarding`), werden eingehende
 * Deep-Links ignoriert und quittiert, damit externe Intents das Onboarding nicht umgehen können.
 */
internal fun handleGlobalAppAction(
    action: AppAction,
    backStack: MutableList<NavKey>,
    onActionHandled: () -> Unit,
) {
    if (backStack.lastOrNull() == Onboarding) {
        onActionHandled()
        return
    }
    when (action) {
        AppAction.NavigateToNotifications -> {
            val targetKey = Settings(initialTab = SettingsTab.NOTIFICATIONS)
            if (!backStack.contains(targetKey)) {
                backStack.add(targetKey)
            }
            onActionHandled()
        }
        AppAction.OpenSearch,
        AppAction.ScrollToTop,
        AppAction.OpenAddContact,
        is AppAction.OpenBirthdayPicker -> {
            if (backStack.lastOrNull() != Home) {
                backStack.clear()
                backStack.add(Home)
            }
        }
    }
}

/**
 * Verarbeitet eine [AppAction] im [Home]-Kontext.
 *
 * Bei Aktionen, die eine sichtbare Interaktion auf dem Home-Tab erfordern ([AppAction.ScrollToTop],
 * [AppAction.OpenSearch], [AppAction.OpenBirthdayPicker]), wird zunächst [ensureHomePage] aufgerufen,
 * um den Pager von anderen Tabs ([MainPage.LABELS], [MainPage.SETTINGS]) zurück auf [MainPage.HOME]
 * zu bewegen, bevor der entsprechende [HomeIntent] ausgelöst wird.
 */
internal suspend fun handleHomeAppAction(
    action: AppAction,
    ensureHomePage: suspend () -> Unit,
    onIntent: (HomeIntent) -> Unit,
    onActionHandled: () -> Unit,
) {
    when (action) {
        AppAction.ScrollToTop -> {
            ensureHomePage()
            onIntent(HomeIntent.TriggerScrollToTop)
            onActionHandled()
        }
        AppAction.OpenSearch -> {
            ensureHomePage()
            onIntent(HomeIntent.TriggerSearchFocus)
            onActionHandled()
        }
        AppAction.OpenAddContact -> {
            onIntent(HomeIntent.SyncContacts())
            onActionHandled()
        }
        is AppAction.OpenBirthdayPicker -> {
            ensureHomePage()
            onIntent(
                HomeIntent.OpenBirthdayPicker(
                    contactLookupKey = action.contactLookupKey,
                    year = action.year,
                    month = action.month,
                    day = action.day,
                )
            )
            onActionHandled()
        }
        AppAction.NavigateToNotifications -> {
            // Bereits auf globaler Navigationsebene behandelt
        }
    }
}


// ---------------------------------------------------------------------------
// Screen Transitions & Animation Constants
// ---------------------------------------------------------------------------

private const val TRANSITION_DURATION_MS = 400
private const val FADE_DURATION_MS = 300
private const val PARALLAX_FACTOR = 4
private const val POP_TARGET_Z_INDEX = -1f

/**
 * Standard Vorwärts-Transition: Der neue Screen schiebt sich von rechts herein
 * und überdeckt den alten Screen, während dieser leicht nach links verschoben (Parallax)
 * und ausgeblendet wird.
 */
private fun forwardTransitionSpec(): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform =
    {
        val enter = slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(FADE_DURATION_MS))
        val exit = slideOutHorizontally(
            targetOffsetX = { -it / PARALLAX_FACTOR },
            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(FADE_DURATION_MS))
        enter togetherWith exit
    }

/**
 * Standard Pop- & Predictive-Back-Transition: Der aktuelle Screen gleitet nach rechts heraus,
 * während der darunterliegende Screen mit leichtem Parallax-Effekt von links hineingleitet
 * und eingeblendet wird.
 */
private fun popTransitionSpec(): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform =
    {
        val enter = slideInHorizontally(
            initialOffsetX = { -it / PARALLAX_FACTOR },
            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(FADE_DURATION_MS))
        val exit = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(TRANSITION_DURATION_MS, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(FADE_DURATION_MS))
        (enter togetherWith exit).apply {
            targetContentZIndex = POP_TARGET_Z_INDEX
        }
    }

