package com.mzagorscak.spiza.domain.di

import com.mzagorscak.spiza.domain.constraints.ConstraintsManager
import com.mzagorscak.spiza.domain.constraints.ConstraintsManagerImpl
import com.mzagorscak.spiza.domain.time.DateProvider
import com.mzagorscak.spiza.domain.time.SystemDateProvider
import com.mzagorscak.spiza.domain.usecase.AddArticleItemUseCase
import com.mzagorscak.spiza.domain.usecase.AddArticleItemUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.AddLoyaltyCardUseCase
import com.mzagorscak.spiza.domain.usecase.AddLoyaltyCardUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.AddMemberToHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.AddMemberToHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.AddOrUpdateSuggestionUseCase
import com.mzagorscak.spiza.domain.usecase.AddOrUpdateSuggestionUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.AddRecipeToMealPlanUseCase
import com.mzagorscak.spiza.domain.usecase.AddRecipeToMealPlanUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.AddRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.AddRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanAddItemToHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.CanAddItemToHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanAddMemberToHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.CanAddMemberToHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanEnterLoyaltyCardCodeUseCase
import com.mzagorscak.spiza.domain.usecase.CanEnterLoyaltyCardCodeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanSaveRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.CanSaveRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanUseAppShortcutsUseCase
import com.mzagorscak.spiza.domain.usecase.CanUseAppShortcutsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanUserCreateHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.CanUserCreateHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CanUserJoinHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.CanUserJoinHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CheckPermissionUseCase
import com.mzagorscak.spiza.domain.usecase.CheckPermissionUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ClearCheckedItemsUseCase
import com.mzagorscak.spiza.domain.usecase.ClearCheckedItemsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CreateHouseholdJoinKeyUseCase
import com.mzagorscak.spiza.domain.usecase.CreateHouseholdJoinKeyUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.CreateHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.CreateHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteAccountUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteAccountUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteAllSuggestionsUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteAllSuggestionsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteArticleItemUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteArticleItemUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteLoyaltyCardUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteLoyaltyCardUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeletePastMealPlanEntriesUseCase
import com.mzagorscak.spiza.domain.usecase.DeletePastMealPlanEntriesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DeleteSuggestionUseCase
import com.mzagorscak.spiza.domain.usecase.DeleteSuggestionUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DetectLoyaltyCardFormatUseCase
import com.mzagorscak.spiza.domain.usecase.DetectLoyaltyCardFormatUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.DismissRecommendedUpdateUseCase
import com.mzagorscak.spiza.domain.usecase.DismissRecommendedUpdateUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.FilterRecipesUseCase
import com.mzagorscak.spiza.domain.usecase.FilterRecipesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetAppUpdateStatusUseCase
import com.mzagorscak.spiza.domain.usecase.GetAppUpdateStatusUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetCurrentAppLanguageUseCase
import com.mzagorscak.spiza.domain.usecase.GetCurrentAppLanguageUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetCurrentThemeModeUseCase
import com.mzagorscak.spiza.domain.usecase.GetCurrentThemeModeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetCurrentUserProfileUseCase
import com.mzagorscak.spiza.domain.usecase.GetCurrentUserProfileUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetFeatureFlagsUseCase
import com.mzagorscak.spiza.domain.usecase.GetFeatureFlagsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetHouseholdJoinKeyUseCase
import com.mzagorscak.spiza.domain.usecase.GetHouseholdJoinKeyUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetLoyaltyCardByIdUseCase
import com.mzagorscak.spiza.domain.usecase.GetLoyaltyCardByIdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetLoyaltyCardShortcutLimitUseCase
import com.mzagorscak.spiza.domain.usecase.GetLoyaltyCardShortcutLimitUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetMealPlanDayLimitUseCase
import com.mzagorscak.spiza.domain.usecase.GetMealPlanDayLimitUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetMealPlanPeriodUseCase
import com.mzagorscak.spiza.domain.usecase.GetMealPlanPeriodUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetOnboardingCompletedUseCase
import com.mzagorscak.spiza.domain.usecase.GetOnboardingCompletedUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetRecipeLimitsUseCase
import com.mzagorscak.spiza.domain.usecase.GetRecipeLimitsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.GetRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetRecipesUseCase
import com.mzagorscak.spiza.domain.usecase.GetRecipesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.GetUsersUseCase
import com.mzagorscak.spiza.domain.usecase.GetUsersUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.MoveArticleItemUseCase
import com.mzagorscak.spiza.domain.usecase.MoveArticleItemUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.MoveMealPlanEntryUseCase
import com.mzagorscak.spiza.domain.usecase.MoveMealPlanEntryUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.NormalizeScannedLoyaltyCardCodeUseCase
import com.mzagorscak.spiza.domain.usecase.NormalizeScannedLoyaltyCardCodeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveAppLanguageUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveAppLanguageUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveArticleItemsUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveArticleItemsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveDayChangesUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveDayChangesUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdSelectionUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdSelectionUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdsUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveHouseholdsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveLoyaltyCardByIdUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveLoyaltyCardByIdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveLoyaltyCardsUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveLoyaltyCardsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveMealPlanUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveMealPlanUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveOnboardingCompletedUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveOnboardingCompletedUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveShoppingListLockedUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveShoppingListLockedUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveSuggestionsSavingEnabledUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveSuggestionsSavingEnabledUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveSuggestionsUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveSuggestionsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveThemeModeUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveThemeModeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ObserveUserProfileUseCase
import com.mzagorscak.spiza.domain.usecase.ObserveUserProfileUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.OpenAppSettingsUseCase
import com.mzagorscak.spiza.domain.usecase.OpenAppSettingsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.RefreshHouseholdJoinKeyUseCase
import com.mzagorscak.spiza.domain.usecase.RefreshHouseholdJoinKeyUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.RemoveMealPlanEntryUseCase
import com.mzagorscak.spiza.domain.usecase.RemoveMealPlanEntryUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.RemoveMemberFromHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.RemoveMemberFromHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.RequestPermissionUseCase
import com.mzagorscak.spiza.domain.usecase.RequestPermissionUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SetAppLanguageUseCase
import com.mzagorscak.spiza.domain.usecase.SetAppLanguageUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SetArticleItemCheckedUseCase
import com.mzagorscak.spiza.domain.usecase.SetArticleItemCheckedUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SetOnboardingCompletedUseCase
import com.mzagorscak.spiza.domain.usecase.SetOnboardingCompletedUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SetSelectedHouseholdIdUseCase
import com.mzagorscak.spiza.domain.usecase.SetSelectedHouseholdIdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SetSuggestionsSavingEnabledUseCase
import com.mzagorscak.spiza.domain.usecase.SetSuggestionsSavingEnabledUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SetThemeModeUseCase
import com.mzagorscak.spiza.domain.usecase.SetThemeModeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SignInUseCase
import com.mzagorscak.spiza.domain.usecase.SignInUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SignOutUseCase
import com.mzagorscak.spiza.domain.usecase.SignOutUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.SyncLoyaltyCardShortcutsUseCase
import com.mzagorscak.spiza.domain.usecase.SyncLoyaltyCardShortcutsUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ToggleLoyaltyCardShortcutUseCase
import com.mzagorscak.spiza.domain.usecase.ToggleLoyaltyCardShortcutUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ToggleShoppingListLockedUseCase
import com.mzagorscak.spiza.domain.usecase.ToggleShoppingListLockedUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.UpdateArticleItemTextUseCase
import com.mzagorscak.spiza.domain.usecase.UpdateArticleItemTextUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.UpdateHouseholdUseCase
import com.mzagorscak.spiza.domain.usecase.UpdateHouseholdUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.UpdateLoyaltyCardUseCase
import com.mzagorscak.spiza.domain.usecase.UpdateLoyaltyCardUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.UpdateRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.UpdateRecipeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ValidateLoyaltyCardCodeUseCase
import com.mzagorscak.spiza.domain.usecase.ValidateLoyaltyCardCodeUseCaseImpl
import com.mzagorscak.spiza.domain.usecase.ValidateRecipeUseCase
import com.mzagorscak.spiza.domain.usecase.ValidateRecipeUseCaseImpl
import org.koin.dsl.module

val domainModule =
    module {
        single<ConstraintsManager> { ConstraintsManagerImpl }
        single<DateProvider> { SystemDateProvider() }

        // Settings Use Cases
        single<GetCurrentUserProfileUseCase> { GetCurrentUserProfileUseCaseImpl(repository = get()) }
        single<ObserveUserProfileUseCase> { ObserveUserProfileUseCaseImpl(repository = get()) }
        single<GetUsersUseCase> { GetUsersUseCaseImpl(repository = get()) }
        single<ObserveThemeModeUseCase> { ObserveThemeModeUseCaseImpl(repository = get()) }
        single<GetCurrentThemeModeUseCase> { GetCurrentThemeModeUseCaseImpl(repository = get()) }
        single<SetThemeModeUseCase> { SetThemeModeUseCaseImpl(repository = get()) }
        single<ObserveAppLanguageUseCase> { ObserveAppLanguageUseCaseImpl(repository = get()) }
        single<GetCurrentAppLanguageUseCase> { GetCurrentAppLanguageUseCaseImpl(repository = get()) }
        single<SetAppLanguageUseCase> { SetAppLanguageUseCaseImpl(repository = get()) }
        single<ObserveSuggestionsSavingEnabledUseCase> { ObserveSuggestionsSavingEnabledUseCaseImpl(repository = get()) }
        single<SetSuggestionsSavingEnabledUseCase> { SetSuggestionsSavingEnabledUseCaseImpl(repository = get()) }
        single<ObserveShoppingListLockedUseCase> { ObserveShoppingListLockedUseCaseImpl(repository = get()) }
        single<ToggleShoppingListLockedUseCase> { ToggleShoppingListLockedUseCaseImpl(repository = get()) }
        single<SignInUseCase> { SignInUseCaseImpl(repository = get()) }
        single<SignOutUseCase> { SignOutUseCaseImpl(repository = get()) }

        // Household Management Use Cases
        single<CreateHouseholdJoinKeyUseCase> { CreateHouseholdJoinKeyUseCaseImpl(repository = get()) }
        single<GetHouseholdJoinKeyUseCase> { GetHouseholdJoinKeyUseCaseImpl(repository = get()) }
        single<RefreshHouseholdJoinKeyUseCase> { RefreshHouseholdJoinKeyUseCaseImpl(repository = get()) }
        single<AddMemberToHouseholdUseCase> { AddMemberToHouseholdUseCaseImpl(repository = get()) }
        single<RemoveMemberFromHouseholdUseCase> { RemoveMemberFromHouseholdUseCaseImpl(repository = get()) }
        single<DeleteHouseholdUseCase> { DeleteHouseholdUseCaseImpl(repository = get()) }
        single<ObserveHouseholdsUseCase> { ObserveHouseholdsUseCaseImpl(repository = get()) }
        single<CreateHouseholdUseCase> { CreateHouseholdUseCaseImpl(repository = get()) }
        single<UpdateHouseholdUseCase> { UpdateHouseholdUseCaseImpl(repository = get()) }
        single<ObserveHouseholdSelectionUseCase> {
            ObserveHouseholdSelectionUseCaseImpl(householdRepository = get(), settingsRepository = get())
        }
        single<SetSelectedHouseholdIdUseCase> { SetSelectedHouseholdIdUseCaseImpl(repository = get()) }

        // Household Items Use Cases
        single<ObserveArticleItemsUseCase> { ObserveArticleItemsUseCaseImpl(repository = get()) }
        single<AddArticleItemUseCase> { AddArticleItemUseCaseImpl(repository = get()) }
        single<UpdateArticleItemTextUseCase> { UpdateArticleItemTextUseCaseImpl(repository = get()) }
        single<SetArticleItemCheckedUseCase> { SetArticleItemCheckedUseCaseImpl(repository = get()) }
        single<MoveArticleItemUseCase> { MoveArticleItemUseCaseImpl(repository = get()) }
        single<DeleteArticleItemUseCase> { DeleteArticleItemUseCaseImpl(repository = get()) }
        single<ClearCheckedItemsUseCase> { ClearCheckedItemsUseCaseImpl(repository = get()) }

        // Household Verification Use Cases
        single<CanUserCreateHouseholdUseCase> { CanUserCreateHouseholdUseCaseImpl(constraintsManager = get()) }
        single<CanUserJoinHouseholdUseCase> { CanUserJoinHouseholdUseCaseImpl(repository = get(), constraintsManager = get()) }
        single<CanAddItemToHouseholdUseCase> { CanAddItemToHouseholdUseCaseImpl(constraintsManager = get()) }
        single<CanAddMemberToHouseholdUseCase> { CanAddMemberToHouseholdUseCaseImpl(constraintsManager = get()) }

        // Suggestion Use Cases
        single<ObserveSuggestionsUseCase> { ObserveSuggestionsUseCaseImpl(repository = get()) }
        single<AddOrUpdateSuggestionUseCase> { AddOrUpdateSuggestionUseCaseImpl(repository = get()) }
        single<DeleteSuggestionUseCase> { DeleteSuggestionUseCaseImpl(repository = get()) }
        single<DeleteAllSuggestionsUseCase> { DeleteAllSuggestionsUseCaseImpl(repository = get()) }

        // Permission Use Cases
        // PermissionRepository is bound to a screen's PermissionsController, so these are factories that forward
        // their parameters to it: resolve them with `get { parametersOf(controller) }`.
        factory<CheckPermissionUseCase> { params -> CheckPermissionUseCaseImpl(repository = get { params }) }
        factory<RequestPermissionUseCase> { params -> RequestPermissionUseCaseImpl(repository = get { params }) }
        factory<OpenAppSettingsUseCase> { params -> OpenAppSettingsUseCaseImpl(repository = get { params }) }

        // Loyalty Card Use Cases
        single<ObserveLoyaltyCardsUseCase> { ObserveLoyaltyCardsUseCaseImpl(repository = get()) }
        single<ObserveLoyaltyCardByIdUseCase> { ObserveLoyaltyCardByIdUseCaseImpl(repository = get()) }
        single<GetLoyaltyCardByIdUseCase> { GetLoyaltyCardByIdUseCaseImpl(repository = get()) }
        single<AddLoyaltyCardUseCase> { AddLoyaltyCardUseCaseImpl(repository = get()) }
        single<UpdateLoyaltyCardUseCase> { UpdateLoyaltyCardUseCaseImpl(repository = get()) }
        single<DeleteLoyaltyCardUseCase> { DeleteLoyaltyCardUseCaseImpl(repository = get()) }
        single<ValidateLoyaltyCardCodeUseCase> { ValidateLoyaltyCardCodeUseCaseImpl() }
        single<CanEnterLoyaltyCardCodeUseCase> { CanEnterLoyaltyCardCodeUseCaseImpl() }
        single<DetectLoyaltyCardFormatUseCase> { DetectLoyaltyCardFormatUseCaseImpl() }
        single<NormalizeScannedLoyaltyCardCodeUseCase> { NormalizeScannedLoyaltyCardCodeUseCaseImpl() }
        single<ToggleLoyaltyCardShortcutUseCase> {
            ToggleLoyaltyCardShortcutUseCaseImpl(repository = get(), constraintsManager = get())
        }
        single<CanUseAppShortcutsUseCase> { CanUseAppShortcutsUseCaseImpl(repository = get()) }
        single<GetLoyaltyCardShortcutLimitUseCase> { GetLoyaltyCardShortcutLimitUseCaseImpl(constraintsManager = get()) }
        single<SyncLoyaltyCardShortcutsUseCase> {
            SyncLoyaltyCardShortcutsUseCaseImpl(
                loyaltyCardRepository = get(),
                settingsRepository = get(),
                appShortcutsRepository = get(),
            )
        }

        // Recipe Use Cases
        single<GetRecipesUseCase> { GetRecipesUseCaseImpl(repository = get()) }
        single<GetRecipeUseCase> { GetRecipeUseCaseImpl(repository = get()) }
        single<FilterRecipesUseCase> { FilterRecipesUseCaseImpl() }
        single<GetRecipeLimitsUseCase> { GetRecipeLimitsUseCaseImpl(constraintsManager = get()) }
        single<ValidateRecipeUseCase> { ValidateRecipeUseCaseImpl(constraintsManager = get()) }
        single<CanSaveRecipeUseCase> { CanSaveRecipeUseCaseImpl() }
        single<AddRecipeUseCase> { AddRecipeUseCaseImpl(repository = get(), validateRecipe = get()) }
        single<UpdateRecipeUseCase> { UpdateRecipeUseCaseImpl(repository = get(), validateRecipe = get()) }
        single<DeleteRecipeUseCase> { DeleteRecipeUseCaseImpl(repository = get()) }

        // Meal Plan Use Cases
        single<GetMealPlanPeriodUseCase> { GetMealPlanPeriodUseCaseImpl(dateProvider = get()) }
        single<ObserveDayChangesUseCase> { ObserveDayChangesUseCaseImpl(dateProvider = get()) }
        single<GetMealPlanDayLimitUseCase> { GetMealPlanDayLimitUseCaseImpl(constraintsManager = get()) }
        single<ObserveMealPlanUseCase> { ObserveMealPlanUseCaseImpl(mealPlanRepository = get(), recipeRepository = get()) }
        single<AddRecipeToMealPlanUseCase> { AddRecipeToMealPlanUseCaseImpl(repository = get(), dateProvider = get()) }
        single<MoveMealPlanEntryUseCase> { MoveMealPlanEntryUseCaseImpl(repository = get(), dateProvider = get()) }
        single<RemoveMealPlanEntryUseCase> { RemoveMealPlanEntryUseCaseImpl(repository = get(), dateProvider = get()) }
        single<DeletePastMealPlanEntriesUseCase> { DeletePastMealPlanEntriesUseCaseImpl(repository = get()) }

        // App Update Use Cases
        single<GetAppUpdateStatusUseCase> { GetAppUpdateStatusUseCaseImpl(repository = get()) }
        single<DismissRecommendedUpdateUseCase> { DismissRecommendedUpdateUseCaseImpl(repository = get()) }

        // Feature Flag Use Cases
        single<GetFeatureFlagsUseCase> { GetFeatureFlagsUseCaseImpl(repository = get()) }

        // Onboarding Use Cases
        single<ObserveOnboardingCompletedUseCase> { ObserveOnboardingCompletedUseCaseImpl(repository = get()) }
        single<GetOnboardingCompletedUseCase> { GetOnboardingCompletedUseCaseImpl(repository = get()) }
        single<SetOnboardingCompletedUseCase> { SetOnboardingCompletedUseCaseImpl(repository = get()) }

        // Account Use Cases
        single<DeleteAccountUseCase> { DeleteAccountUseCaseImpl(repository = get()) }
    }
