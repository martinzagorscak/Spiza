package com.mzagorscak.spiza.navigation

import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import com.mzagorscak.spiza.crash.CrashLogger
import com.mzagorscak.spiza.domain.model.AppUpdateStatus
import com.mzagorscak.spiza.domain.model.FeatureFlags
import com.mzagorscak.spiza.permissions.rememberPlatformPermissionsController
import com.mzagorscak.spiza.ui.appStore.rememberOpenAppStore
import com.mzagorscak.spiza.ui.components.LoadingIndicator
import com.mzagorscak.spiza.ui.components.LoadingIndicatorSize
import com.mzagorscak.spiza.ui.components.common.performHapticFeedback
import com.mzagorscak.spiza.ui.screens.appUpdate.AppUpdateScreen
import com.mzagorscak.spiza.ui.screens.appUpdate.AppUpdateScreenCallbacks
import com.mzagorscak.spiza.ui.screens.appUpdate.AppUpdateViewModel
import com.mzagorscak.spiza.ui.screens.common.MainTab
import com.mzagorscak.spiza.ui.screens.common.mainTabs
import com.mzagorscak.spiza.ui.screens.createHousehold.CreateHouseholdCallbacks
import com.mzagorscak.spiza.ui.screens.createHousehold.CreateHouseholdScreen
import com.mzagorscak.spiza.ui.screens.createHousehold.CreateHouseholdViewModel
import com.mzagorscak.spiza.ui.screens.createHousehold.HouseholdScenario
import com.mzagorscak.spiza.ui.screens.householdManagement.HouseholdManagementScreen
import com.mzagorscak.spiza.ui.screens.householdManagement.HouseholdManagementScreenCallbacks
import com.mzagorscak.spiza.ui.screens.householdManagement.HouseholdManagementViewModel
import com.mzagorscak.spiza.ui.screens.login.LoginCallbacks
import com.mzagorscak.spiza.ui.screens.login.LoginScreen
import com.mzagorscak.spiza.ui.screens.login.LoginViewModel
import com.mzagorscak.spiza.ui.screens.loyaltyCards.LoyaltyCardSharedTransition
import com.mzagorscak.spiza.ui.screens.loyaltyCards.LoyaltyCardsScreen
import com.mzagorscak.spiza.ui.screens.loyaltyCards.LoyaltyCardsScreenCallbacks
import com.mzagorscak.spiza.ui.screens.loyaltyCards.LoyaltyCardsViewModel
import com.mzagorscak.spiza.ui.screens.loyaltyCards.add.AddLoyaltyCardScreen
import com.mzagorscak.spiza.ui.screens.loyaltyCards.add.AddLoyaltyCardScreenCallbacks
import com.mzagorscak.spiza.ui.screens.loyaltyCards.add.AddLoyaltyCardState
import com.mzagorscak.spiza.ui.screens.loyaltyCards.add.AddLoyaltyCardViewModel
import com.mzagorscak.spiza.ui.screens.loyaltyCards.details.LoyaltyCardDetailsScreen
import com.mzagorscak.spiza.ui.screens.loyaltyCards.details.LoyaltyCardDetailsScreenCallbacks
import com.mzagorscak.spiza.ui.screens.loyaltyCards.details.LoyaltyCardDetailsViewModel
import com.mzagorscak.spiza.ui.screens.mealPlan.MealPlanScreen
import com.mzagorscak.spiza.ui.screens.mealPlan.MealPlanScreenCallbacks
import com.mzagorscak.spiza.ui.screens.mealPlan.MealPlanViewModel
import com.mzagorscak.spiza.ui.screens.onboarding.OnboardingScreen
import com.mzagorscak.spiza.ui.screens.onboarding.OnboardingScreenCallbacks
import com.mzagorscak.spiza.ui.screens.onboarding.OnboardingViewModel
import com.mzagorscak.spiza.ui.screens.recipes.RecipesScreen
import com.mzagorscak.spiza.ui.screens.recipes.RecipesScreenCallbacks
import com.mzagorscak.spiza.ui.screens.recipes.RecipesViewModel
import com.mzagorscak.spiza.ui.screens.recipes.details.RecipeDetailsScreen
import com.mzagorscak.spiza.ui.screens.recipes.details.RecipeDetailsScreenCallbacks
import com.mzagorscak.spiza.ui.screens.recipes.details.RecipeDetailsViewModel
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorScreen
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorScreenCallbacks
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorViewModel
import com.mzagorscak.spiza.ui.screens.settings.SettingsScreen
import com.mzagorscak.spiza.ui.screens.settings.SettingsScreenCallbacks
import com.mzagorscak.spiza.ui.screens.settings.SettingsViewModel
import com.mzagorscak.spiza.ui.screens.shoppingList.ShoppingListScreen
import com.mzagorscak.spiza.ui.screens.shoppingList.ShoppingListScreenCallbacks
import com.mzagorscak.spiza.ui.screens.shoppingList.ShoppingListViewModel
import com.mzagorscak.spiza.ui.screens.suggestionSaving.SuggestionSavingSettingViewModel
import com.mzagorscak.spiza.ui.screens.suggestionSaving.SuggestionSavingSettingsScreen
import com.mzagorscak.spiza.ui.screens.suggestionSaving.SuggestionSavingSettingsScreenCallbacks
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun AppNavigation(
    isSignedIn: Boolean,
    isOnboardingCompleted: Boolean,
    featureFlags: FeatureFlags?,
) {
    val startRoute = startRoute(isSignedIn = isSignedIn, isOnboardingCompleted = isOnboardingCompleted)
    val hapticFeedback = LocalHapticFeedback.current

    val backStack =
        rememberNavBackStack(
            configuration = SavedStateConfiguration { serializersModule = routeSerializersModule },
            startRoute,
        )

    // Auth and the onboarding flag are the source of truth for the root destination: reset the stack only when the root no longer
    // matches it, so a restored back stack (e.g. after a configuration change) is kept.
    LaunchedEffect(startRoute) {
        backStack.resetRootTo(startRoute)
    }

    val shortcutNavigationRequests = koinInject<ShortcutNavigationRequests>()
    val shortcutLoyaltyCardId by shortcutNavigationRequests.loyaltyCardId.collectAsStateWithLifecycle()
    // Declared after the root reset above so it runs after it. Signed out, a shortcut has nothing to open: drop it.
    LaunchedEffect(shortcutLoyaltyCardId, startRoute) {
        val cardId = shortcutLoyaltyCardId ?: return@LaunchedEffect
        if (startRoute != Route.Login) {
            backStack.clear()
            backStack.addAll(loyaltyCardShortcutBackStack(startRoute = startRoute, cardId = cardId))
        }
        shortcutNavigationRequests.consume(cardId)
    }

    // Declared after the effects above so it sees their result. Once the flags are resolved, every back stack change is checked, so no
    // entry point (a tab, a button, a stack restored after process death) can open a disabled feature: its routes are dropped,
    // which falls back to the shopping list below them. Until then the gated entries wait (see FeatureGate).
    LaunchedEffect(featureFlags, startRoute) {
        val flags = featureFlags ?: return@LaunchedEffect
        snapshotFlow { backStack.toList() }.collect {
            backStack.removeDisabledRoutes(featureFlags = flags, startRoute = startRoute)
        }
    }

    val appUpdateViewModel = koinViewModel<AppUpdateViewModel>()
    val appUpdateState by appUpdateViewModel.state().collectAsStateWithLifecycle()
    val openAppStore = rememberOpenAppStore(crashLogger = koinInject<CrashLogger>())
    val isUpdateRequired = appUpdateState.status == AppUpdateStatus.UpdateRequired
    // Also on returning from the background, so a version that became unsupported meanwhile is caught.
    LifecycleStartEffect(appUpdateViewModel) {
        appUpdateViewModel.onAppStarted()
        onStopOrDispose {}
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isUpdateRequired.not()) {
            AppNavDisplay(
                backStack = backStack,
                featureFlags = featureFlags,
                hapticFeedback = hapticFeedback,
            )
        }
        // Drawn above NavDisplay (also above Login) instead of being a Route, so navigation cannot bypass it.
        AppUpdateScreen(
            state = appUpdateState,
            callbacks = remember(openAppStore) {
                AppUpdateScreenCallbacks(
                    onUpdateClick = {
                        performHapticFeedback(hapticFeedback)
                        openAppStore()
                        appUpdateViewModel.onUpdateClick()
                    },
                    onDismissRecommended = {
                        performHapticFeedback(hapticFeedback)
                        appUpdateViewModel.onDismissRecommended()
                    },
                    onHideRecommended = appUpdateViewModel::onHideRecommended,
                )
            },
        )
    }
}

@Composable
private fun AppNavDisplay(
    backStack: NavBackStack<NavKey>,
    featureFlags: FeatureFlags?,
    hapticFeedback: HapticFeedback,
) {
    // NavDisplay remembers the NavEntries per back stack (rememberDecoratedNavEntries), so a plain value captured by an entry's
    // content would stay what it was when the entry was created (e.g. null before the flags resolved). Reading them through State
    // makes the entries recompose when the flags resolve.
    val currentFeatureFlags by rememberUpdatedState(featureFlags)
    val visibleTabs by remember { derivedStateOf { mainTabs(currentFeatureFlags) } }
    SharedTransitionLayout {
        NavDisplay(
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
            entryDecorators =
                listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
            entryProvider =
                entryProvider<NavKey> {
                    entry<Route.Login> {
                        val viewModel = koinViewModel<LoginViewModel>()
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        LoginScreen(
                            state = state,
                            callbacks = remember {
                                LoginCallbacks(
                                    onSignInWithGoogle = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.signInWithGoogle()
                                    },
                                    onLoginErrorShown = viewModel::onLoginErrorShown,
                                )
                            },
                        )
                    }
                    entry<Route.Onboarding> { key ->
                        val viewModel = koinViewModel<OnboardingViewModel>(parameters = { parametersOf(key.isReplay) })
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        OnboardingScreen(
                            state = state,
                            callbacks = remember(key) {
                                OnboardingScreenCallbacks(
                                    onBackClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.popIfTop(key)
                                    },
                                    onSkipClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onFinish()
                                    },
                                    onNextClick = { performHapticFeedback(hapticFeedback) },
                                    onGetStartedClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onFinish()
                                    },
                                    onFinished = {
                                        if (key.isReplay) {
                                            backStack.popIfTop(key)
                                        } else {
                                            // The flag is stored, so the start route also becomes the shopping list; moving on here
                                            // does not depend on the app state stream. Whichever reset runs second finds a matching
                                            // root and does nothing.
                                            backStack.resetRootTo(Route.ShoppingList)
                                        }
                                    },
                                    onErrorShown = viewModel::onErrorShown,
                                )
                            },
                        )
                    }
                    entry<Route.CreateHousehold> { key ->
                        val scenario = remember(key) {
                            if (key.householdId != null && key.householdName != null) {
                                HouseholdScenario.Edit(
                                    householdId = key.householdId,
                                    householdName = key.householdName,
                                    householdDescription = key.householdDescription.orEmpty(),
                                )
                            } else {
                                HouseholdScenario.Create
                            }
                        }
                        val viewModel = koinViewModel<CreateHouseholdViewModel>(parameters = { parametersOf(scenario) })
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        CreateHouseholdScreen(
                            state = state,
                            callbacks = remember(key) {
                                CreateHouseholdCallbacks(
                                    onBackClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.popIfTop(key)
                                    },
                                    onNameChange = viewModel::onNameChange,
                                    onDescriptionChange = viewModel::onDescriptionChange,
                                    onCreateClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.createHousehold()
                                    },
                                    onCreated = { backStack.popIfTop(key) },
                                )
                            },
                        )
                    }
                    entry<Route.ShoppingList> {
                        val viewModel = koinViewModel<ShoppingListViewModel>()
                        val headerState by viewModel.headerState().collectAsStateWithLifecycle()
                        val bodyState by viewModel.bodyState().collectAsStateWithLifecycle()
                        ShoppingListScreen(
                            headerState = headerState,
                            bodyState = bodyState,
                            mainTabs = visibleTabs,
                            callbacks = remember {
                                ShoppingListScreenCallbacks(
                                    onSettingsClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.Settings)
                                    },
                                    onTabClick = { tab ->
                                        performHapticFeedback(hapticFeedback)
                                        backStack.switchTab(tab)
                                    },
                                    onOtherHouseholdClick = viewModel::onHouseholdSelected,
                                    onCreateHouseholdClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.CreateHousehold())
                                    },
                                    onRetryClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.retry()
                                    },
                                    onAddItem = viewModel::onAddItem,
                                    onItemTextChange = viewModel::onItemTextChange,
                                    onItemCheckedChange = { itemId, isChecked ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onItemCheckedChange(itemId = itemId, isChecked = isChecked)
                                    },
                                    onItemMoved = viewModel::onItemMoved,
                                    onItemDelete = { itemId ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onItemDelete(itemId = itemId)
                                    },
                                    onCheckedItemsCollapse = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onCheckedItemsCollapse()
                                    },
                                    showClearCheckedItemsConfirmationDialog = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.showClearCheckedItemsConfirmationDialog()
                                    },
                                    onDismissDialog = viewModel::dismissDialog,
                                    clearCheckedItems = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.clearCheckedItems()
                                    },
                                    onWriteErrorShown = viewModel::onErrorShown,
                                    onLockToggle = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onLockToggle()
                                    },
                                )
                            },
                        )
                    }
                    entry<Route.Settings> {
                        val viewModel = koinViewModel<SettingsViewModel>()
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        SettingsScreen(
                            state = state,
                            callbacks = remember {
                                SettingsScreenCallbacks(
                                    onBackClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.popIfTop(Route.Settings)
                                    },
                                    onCreateJoinKeyClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.createJoinKey()
                                    },
                                    onRefreshJoinKeyClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.refreshJoinKey()
                                    },
                                    onThemeModeSelected = { themeMode ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onThemeModeSelected(mode = themeMode)
                                    },
                                    onLanguageSelected = { language ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onLanguageSelected(language = language)
                                    },
                                    onHouseholdManagementClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.HouseholdManagement)
                                    },
                                    onShoppingItemsSavingClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.SuggestionsSavingSettings)
                                    },
                                    onHowToUseClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.Onboarding(isReplay = true))
                                    },
                                    onSignOutClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onSignOut()
                                    },
                                    onDeleteAccountClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onDeleteAccount()
                                    },
                                    onErrorShown = viewModel::onErrorShown,
                                )
                            },
                        )
                    }
                    entry<Route.HouseholdManagement> {
                        val viewModel = koinViewModel<HouseholdManagementViewModel>()
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        val dialogInput by viewModel.dialogInput().collectAsStateWithLifecycle()
                        HouseholdManagementScreen(
                            state = state,
                            dialogInput = dialogInput,
                            callbacks = remember {
                                HouseholdManagementScreenCallbacks(
                                    onBackClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.popIfTop(Route.HouseholdManagement)
                                    },
                                    onCreateHousehold = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.CreateHousehold())
                                    },
                                    onEditHousehold = { household ->
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(
                                            Route.CreateHousehold(
                                                householdId = household.id,
                                                householdName = household.name,
                                                householdDescription = household.description,
                                            ),
                                        )
                                    },
                                    showAddMemberToHouseholdsDialog = { householdId ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.showAddMemberToHouseholdDialog(householdId = householdId)
                                    },
                                    onAddMember = { householdId ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.addMemberToHousehold(householdId = householdId)
                                    },
                                    showRemoveMemberFromHouseholdDialog = { household, member ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.showRemoveMemberFromHouseholdDialog(household = household, member = member)
                                    },
                                    onRemoveMember = { householdId, memberId, householdOwnerId ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.removeMemberFromHousehold(
                                            householdId = householdId,
                                            memberId = memberId,
                                            householdOwnerId = householdOwnerId,
                                        )
                                    },
                                    showDeleteHouseholdDialog = { household ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.showDeleteHouseholdDialog(household = household)
                                    },
                                    onDeleteHousehold = { householdId, householdOwnerId ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.deleteHousehold(
                                            householdId = householdId,
                                            householdOwnerId = householdOwnerId,
                                        )
                                    },
                                    onDialogJoinKeyInputChanged = viewModel::onDialogJoinKeyInputChanged,
                                    onDismissDialog = viewModel::dismissDialog,
                                    onUserNotFoundErrorShown = viewModel::onErrorShown,
                                    onRetryClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.retry()
                                    },
                                )
                            },
                        )
                    }
                    entry<Route.SuggestionsSavingSettings> {
                        val viewModel = koinViewModel<SuggestionSavingSettingViewModel>()
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        SuggestionSavingSettingsScreen(
                            state = state,
                            callbacks = remember {
                                SuggestionSavingSettingsScreenCallbacks(
                                    onBackClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.popIfTop(Route.SuggestionsSavingSettings)
                                    },
                                    onToggleSavingEnabled = { enabled ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onToggleSavingEnabled(enabled = enabled)
                                    },
                                    onSortingTypeChange = viewModel::setSortingType,
                                    onRemoveSuggestion = { suggestionId ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.removeSuggestion(suggestionId = suggestionId)
                                    },
                                    showRemoveAllSuggestionsConfirmationDialog = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.showRemoveAllSuggestionsConfirmationDialog()
                                    },
                                    showAddSuggestionDialog = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.showAddSuggestionDialog()
                                    },
                                    onDialogInputChanged = viewModel::onDialogInputChanged,
                                    onAddSuggestion = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.addSuggestion()
                                    },
                                    onDismissDialog = viewModel::dismissDialog,
                                    removeAllSuggestions = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.removeAllSuggestions()
                                    },
                                    onRetryClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.retry()
                                    },
                                    onErrorShown = viewModel::onErrorShown,
                                )
                            },
                        )
                    }
                    entry<Route.LoyaltyCards>(metadata = tabTransition) {
                        val viewModel = koinViewModel<LoyaltyCardsViewModel>()
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        LoyaltyCardsScreen(
                            state = state,
                            mainTabs = visibleTabs,
                            sharedTransition = LoyaltyCardSharedTransition(
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                            ),
                            callbacks = remember {
                                LoyaltyCardsScreenCallbacks(
                                    onSettingsClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.Settings)
                                    },
                                    onTabClick = { tab ->
                                        performHapticFeedback(hapticFeedback)
                                        backStack.switchTab(tab)
                                    },
                                    onAddLoyaltyCardClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.AddLoyaltyCard())
                                    },
                                    onCardClick = { cardId ->
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.LoyaltyCardDetails(cardId))
                                    },
                                    onToggleShortcut = { cardId ->
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onToggleShortcut(cardId = cardId)
                                    },
                                    onMessageShown = viewModel::onMessageShown,
                                )
                            },
                        )
                    }
                    entry<Route.LoyaltyCardDetails> { key ->
                        val viewModel = koinViewModel<LoyaltyCardDetailsViewModel>(parameters = { parametersOf(key.cardId) })
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        LoyaltyCardDetailsScreen(
                            state = state,
                            sharedTransition = LoyaltyCardSharedTransition(
                                sharedTransitionScope = this@SharedTransitionLayout,
                                animatedVisibilityScope = LocalNavAnimatedContentScope.current,
                            ),
                            callbacks = remember(key) {
                                LoyaltyCardDetailsScreenCallbacks(
                                    onBackClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.popIfTop(key)
                                    },
                                    onEditClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.add(Route.AddLoyaltyCard(cardId = key.cardId))
                                    },
                                    showDeleteConfirmationDialog = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.showDeleteConfirmationDialog()
                                    },
                                    onDeleteConfirm = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.deleteCard()
                                    },
                                    onDismissDialog = viewModel::dismissDialog,
                                    onDeleted = { backStack.popIfTop(key) },
                                    onErrorShown = viewModel::onErrorShown,
                                    onToggleShortcut = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onToggleShortcut()
                                    },
                                    onShortcutMessageShown = viewModel::onShortcutMessageShown,
                                )
                            },
                        )
                    }
                    entry<Route.AddLoyaltyCard> { key ->
                        val controller = rememberPlatformPermissionsController()
                        val viewModel = koinViewModel<AddLoyaltyCardViewModel>(parameters = { parametersOf(controller, key.cardId) })
                        val state by viewModel.state().collectAsStateWithLifecycle()
                        LaunchedEffect(controller) {
                            viewModel.checkPermission()
                        }
                        // The camera keeps running until a code is confirmed, so the user needs a signal that it is done.
                        LaunchedEffect(state.scanStatus) {
                            if (state.scanStatus == AddLoyaltyCardState.ScanStatus.Scanned &&
                                state.inputType == AddLoyaltyCardState.InputType.Camera
                            ) {
                                performHapticFeedback(hapticFeedback)
                            }
                        }
                        AddLoyaltyCardScreen(
                            state = state,
                            callbacks = remember(key) {
                                AddLoyaltyCardScreenCallbacks(
                                    onBackClick = {
                                        performHapticFeedback(hapticFeedback)
                                        backStack.popIfTop(key)
                                    },
                                    onCardNameChange = viewModel::onCardNameChange,
                                    onColorSelect = viewModel::onColorSelect,
                                    onInputTypeChange = viewModel::onInputTypeChange,
                                    onCodeChange = viewModel::onCodeChange,
                                    onFormatChange = viewModel::onFormatChange,
                                    onCodeScanned = viewModel::onCodeScanned,
                                    onPickImageClick = { performHapticFeedback(hapticFeedback) },
                                    onImageCodeDecoded = viewModel::onImageCodeDecoded,
                                    onScanAgainClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onScanAgainClick()
                                    },
                                    onSaveClick = {
                                        viewModel.onSaveClick()
                                        performHapticFeedback(hapticFeedback)
                                    },
                                    onSaved = { backStack.popIfTop(key) },
                                    onCardMissing = { backStack.popIfTop(key) },
                                    onErrorShown = viewModel::onErrorShown,
                                    onRetryLoadClick = {
                                        performHapticFeedback(hapticFeedback)
                                        viewModel.onRetryLoadClick()
                                    },
                                    onRequestPermission = viewModel::requestPermission,
                                    onOpenSettings = viewModel::openSettings,
                                )
                            },
                        )
                    }
                    entry<Route.Recipes>(metadata = tabTransition) { key ->
                        FeatureGate(route = key, featureFlags = currentFeatureFlags) {
                            val viewModel = koinViewModel<RecipesViewModel>()
                            val state by viewModel.state().collectAsStateWithLifecycle()
                            val uriHandler = LocalUriHandler.current
                            // Recipes are fetched, not listened to: fetch again when returning to the screen (or to the app),
                            // so changes made on other screens or by other members show up.
                            LifecycleStartEffect(viewModel) {
                                viewModel.onScreenVisible()
                                onStopOrDispose {}
                            }
                            RecipesScreen(
                                state = state,
                                mainTabs = visibleTabs,
                                callbacks = remember {
                                    RecipesScreenCallbacks(
                                        onSettingsClick = {
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.Settings)
                                        },
                                        onTabClick = { tab ->
                                            performHapticFeedback(hapticFeedback)
                                            backStack.switchTab(tab)
                                        },
                                        onCreateHouseholdClick = {
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.CreateHousehold())
                                        },
                                        onRefresh = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onRefresh()
                                        },
                                        onRetryClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onRetry()
                                        },
                                        onQueryChange = viewModel::onQueryChange,
                                        onCategoryFilterChange = { category ->
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onCategoryFilterChange(category)
                                        },
                                        onRecipeClick = { householdId, recipeId ->
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.RecipeDetails(householdId = householdId, recipeId = recipeId))
                                        },
                                        onAddRecipeClick = { householdId ->
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.RecipeEditor(householdId = householdId))
                                        },
                                        onLinkClick = { link ->
                                            performHapticFeedback(hapticFeedback)
                                            uriHandler.openLink(link = link, onFailure = viewModel::onLinkOpenFailed)
                                        },
                                        onErrorShown = viewModel::onErrorShown,
                                    )
                                },
                            )
                        }
                    }
                    entry<Route.MealPlan>(metadata = tabTransition) { key ->
                        FeatureGate(route = key, featureFlags = currentFeatureFlags) {
                            val viewModel = koinViewModel<MealPlanViewModel>()
                            val state by viewModel.state().collectAsStateWithLifecycle()
                            // Returning to the screen (or to the app) fetches the recipes again and moves on to a new week.
                            LifecycleStartEffect(viewModel) {
                                viewModel.onScreenVisible()
                                onStopOrDispose {}
                            }
                            MealPlanScreen(
                                state = state,
                                mainTabs = visibleTabs,
                                callbacks = remember {
                                    MealPlanScreenCallbacks(
                                        onSettingsClick = {
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.Settings)
                                        },
                                        onTabClick = { tab ->
                                            performHapticFeedback(hapticFeedback)
                                            backStack.switchTab(tab)
                                        },
                                        onCreateHouseholdClick = {
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.CreateHousehold())
                                        },
                                        onRetryClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onRetry()
                                        },
                                        onGoToRecipesClick = {
                                            performHapticFeedback(hapticFeedback)
                                            backStack.switchTab(MainTab.Recipes)
                                        },
                                        onRecipeClick = { householdId, recipeId ->
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.RecipeDetails(householdId = householdId, recipeId = recipeId))
                                        },
                                        onWeekSwitch = { performHapticFeedback(hapticFeedback) },
                                        onDragStart = { performHapticFeedback(hapticFeedback) },
                                        onRecipeDropped = { recipeId, date ->
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onRecipeDropped(recipeId = recipeId, date = date)
                                        },
                                        onEntryDropped = { entryId, date ->
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onEntryDropped(entryId = entryId, date = date)
                                        },
                                        onRemoveEntry = { entryId ->
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onRemoveEntry(entryId = entryId)
                                        },
                                        onAddClick = { date ->
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onAddClick(date = date)
                                        },
                                        onPickerQueryChange = viewModel::onPickerQueryChange,
                                        onPickerRecipeClick = { recipeId ->
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onPickerRecipeClick(recipeId = recipeId)
                                        },
                                        onPickerDismiss = viewModel::onPickerDismiss,
                                        onSnackbarShown = viewModel::onSnackbarShown,
                                    )
                                },
                            )
                        }
                    }
                    entry<Route.RecipeDetails> { key ->
                        FeatureGate(route = key, featureFlags = currentFeatureFlags) {
                            val viewModel = koinViewModel<RecipeDetailsViewModel>(
                                parameters = { parametersOf(key.householdId, key.recipeId) },
                            )
                            val state by viewModel.state().collectAsStateWithLifecycle()
                            val uriHandler = LocalUriHandler.current
                            // The recipe is fetched, not listened to: fetch again when returning to the screen (or to the app),
                            // so changes made on other screens or by other members show up.
                            LifecycleStartEffect(viewModel) {
                                viewModel.onScreenVisible()
                                onStopOrDispose {}
                            }
                            RecipeDetailsScreen(
                                state = state,
                                callbacks = remember(key) {
                                    RecipeDetailsScreenCallbacks(
                                        onBackClick = {
                                            performHapticFeedback(hapticFeedback)
                                            backStack.popIfTop(key)
                                        },
                                        onEditClick = {
                                            performHapticFeedback(hapticFeedback)
                                            backStack.add(Route.RecipeEditor(householdId = key.householdId, recipeId = key.recipeId))
                                        },
                                        onRetryClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onRetry()
                                        },
                                        onLinkClick = { link ->
                                            performHapticFeedback(hapticFeedback)
                                            uriHandler.openLink(link = link, onFailure = viewModel::onLinkOpenFailed)
                                        },
                                        onErrorShown = viewModel::onErrorShown,
                                    )
                                },
                            )
                        }
                    }
                    entry<Route.RecipeEditor> { key ->
                        FeatureGate(route = key, featureFlags = currentFeatureFlags) {
                            val viewModel = koinViewModel<RecipeEditorViewModel>(
                                parameters = { parametersOf(key.householdId, key.recipeId) },
                            )
                            val state by viewModel.state().collectAsStateWithLifecycle()
                            RecipeEditorScreen(
                                state = state,
                                callbacks = remember(key) {
                                    RecipeEditorScreenCallbacks(
                                        onBackClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onBackClick()
                                        },
                                        onNameChange = viewModel::onNameChange,
                                        onLinkChange = viewModel::onLinkChange,
                                        onNoteChange = viewModel::onNoteChange,
                                        onCategoryChange = { category ->
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onCategoryChange(category)
                                        },
                                        onSaveClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onSaveClick()
                                        },
                                        onDeleteClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onDeleteClick()
                                        },
                                        onDeleteConfirm = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onDeleteConfirm()
                                        },
                                        onDiscardConfirm = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onDiscardConfirm()
                                        },
                                        onDismissDialog = viewModel::onDismissDialog,
                                        onRetryClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onRetry()
                                        },
                                        onBackToListClick = {
                                            performHapticFeedback(hapticFeedback)
                                            viewModel.onBackToListClick()
                                        },
                                        onErrorShown = viewModel::onErrorShown,
                                        onNavigation = { navigation ->
                                            viewModel.onNavigationHandled()
                                            backStack.leaveRecipeEditor(editor = key, navigation = navigation)
                                        },
                                    )
                                },
                            )
                        }
                    }
                },
        )
    }
}

// A restored back stack can contain a feature's route before the flags are resolved: wait instead of showing a feature that may be
// disabled. A disabled route shows the same loader for the moment until the guard in AppNavigation removes it.
@Composable
private fun FeatureGate(
    route: Route,
    featureFlags: FeatureFlags?,
    content: @Composable () -> Unit,
) {
    if (featureFlags?.let { route.isEnabled(it) } == true) {
        content()
    } else {
        Box(
            modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center,
        ) {
            LoadingIndicator(size = LoadingIndicatorSize.Large)
        }
    }
}

// Switching tabs crossfades instead of using the push/pop slide, so the bottom bar stays in place.
private val tabTransition =
    NavDisplay.transitionSpec { fadeIn() togetherWith fadeOut() } +
        NavDisplay.popTransitionSpec { fadeIn() togetherWith fadeOut() } +
        NavDisplay.predictivePopTransitionSpec { fadeIn() togetherWith fadeOut() }

// Android throws when no app can open the link (wrapping ActivityNotFoundException); iOS ignores a link it cannot open.
private fun UriHandler.openLink(
    link: String,
    onFailure: (Throwable) -> Unit,
) {
    try {
        openUri(link)
    } catch (error: IllegalArgumentException) {
        onFailure(error)
    }
}
