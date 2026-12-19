package com.mzagorscak.spiza.ui.screens.recipes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.components.FallbackState
import com.mzagorscak.spiza.ui.components.FloatingActionButton
import com.mzagorscak.spiza.ui.components.IconButton
import com.mzagorscak.spiza.ui.components.IconButtonAppearance
import com.mzagorscak.spiza.ui.components.IconButtonSize
import com.mzagorscak.spiza.ui.components.IconButtonVariant
import com.mzagorscak.spiza.ui.components.LoadingIndicator
import com.mzagorscak.spiza.ui.components.LoadingIndicatorSize
import com.mzagorscak.spiza.ui.components.TextChip
import com.mzagorscak.spiza.ui.components.TextField
import com.mzagorscak.spiza.ui.components.TextFieldAppearance
import com.mzagorscak.spiza.ui.components.TextFieldVariant
import com.mzagorscak.spiza.ui.components.TopBar
import com.mzagorscak.spiza.ui.components.animatable.SettingsIconButton
import com.mzagorscak.spiza.ui.components.common.CTA
import com.mzagorscak.spiza.ui.model.PresentableRecipe
import com.mzagorscak.spiza.ui.screens.common.MainBottomBar
import com.mzagorscak.spiza.ui.screens.common.MainTab
import com.mzagorscak.spiza.ui.theme.TheAppTheme
import com.mzagorscak.spiza.ui.theme.padding100
import com.mzagorscak.spiza.ui.theme.padding200
import com.mzagorscak.spiza.ui.theme.padding300
import com.mzagorscak.spiza.ui.theme.padding400
import com.mzagorscak.spiza.ui.theme.roundedShape300
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.error_generic
import spiza.shared.generated.resources.ic_close
import spiza.shared.generated.resources.ic_link
import spiza.shared.generated.resources.ic_plus
import spiza.shared.generated.resources.recipes_add_recipe
import spiza.shared.generated.resources.recipes_create_household
import spiza.shared.generated.resources.recipes_empty_description
import spiza.shared.generated.resources.recipes_empty_title
import spiza.shared.generated.resources.recipes_filter_all
import spiza.shared.generated.resources.recipes_has_link
import spiza.shared.generated.resources.recipes_link_open_error
import spiza.shared.generated.resources.recipes_loading_error_description
import spiza.shared.generated.resources.recipes_loading_error_title
import spiza.shared.generated.resources.recipes_no_household_description
import spiza.shared.generated.resources.recipes_no_household_title
import spiza.shared.generated.resources.recipes_no_results_description
import spiza.shared.generated.resources.recipes_no_results_title
import spiza.shared.generated.resources.recipes_search_clear
import spiza.shared.generated.resources.recipes_search_placeholder
import spiza.shared.generated.resources.recipes_title
import spiza.shared.generated.resources.retry

private const val ERROR_LOTTIE_PATH = "files/lottie_error.json"
private const val SINGLE_LINE_COUNT = 1

private val FilterChipIconSize = 20.dp

// Keeps the last card clear of the floating action button.
private val RecipeListBottomPadding = 88.dp

@Composable
fun RecipesScreen(
    state: RecipesState,
    mainTabs: List<MainTab>,
    callbacks: RecipesScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage = when (state.snackbar) {
        RecipesState.Snackbar.RefreshFailed -> stringResource(Res.string.error_generic)
        RecipesState.Snackbar.LinkOpenFailed -> stringResource(Res.string.recipes_link_open_error)
        null -> null
    }
    LaunchedEffect(state.snackbar) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            callbacks.onErrorShown()
        }
    }

    Scaffold(
        topBar = {
            TopBar(
                title = state.householdName ?: stringResource(Res.string.recipes_title),
                trailingContent = {
                    SettingsIconButton(
                        onClick = callbacks.onSettingsClick,
                        tintColor = MaterialTheme.colorScheme.onPrimary,
                    )
                },
            )
        },
        bottomBar = {
            MainBottomBar(
                tabs = mainTabs,
                selectedTab = MainTab.Recipes,
                onTabClick = callbacks.onTabClick,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            val householdId = when (val body = state.body) {
                is RecipesState.Body.Content -> body.householdId
                is RecipesState.Body.Empty -> body.householdId
                else -> null
            }
            householdId?.let {
                FloatingActionButton(
                    icon = Res.drawable.ic_plus,
                    onClick = { callbacks.onAddRecipeClick(it) },
                    contentDescription = stringResource(Res.string.recipes_add_recipe),
                )
            }
        },
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            when (val body = state.body) {
                RecipesState.Body.Loading -> {
                    LoadingIndicator(
                        size = LoadingIndicatorSize.Large,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                RecipesState.Body.Error -> {
                    FallbackState(
                        title = stringResource(Res.string.recipes_loading_error_title),
                        description = stringResource(Res.string.recipes_loading_error_description),
                        lottiePath = ERROR_LOTTIE_PATH,
                        cta = CTA(
                            label = stringResource(Res.string.retry),
                            onClick = callbacks.onRetryClick,
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                RecipesState.Body.NoHousehold -> {
                    FallbackState(
                        title = stringResource(Res.string.recipes_no_household_title),
                        description = stringResource(Res.string.recipes_no_household_description),
                        cta = CTA(
                            label = stringResource(Res.string.recipes_create_household),
                            onClick = callbacks.onCreateHouseholdClick,
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                is RecipesState.Body.Empty -> {
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = callbacks.onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        // Scrollable so that the pull gesture also works on the empty state.
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState()),
                        ) {
                            FallbackState(
                                title = stringResource(Res.string.recipes_empty_title),
                                description = stringResource(Res.string.recipes_empty_description),
                                cta = CTA(
                                    label = stringResource(Res.string.recipes_add_recipe),
                                    onClick = { callbacks.onAddRecipeClick(body.householdId) },
                                ),
                            )
                        }
                    }
                }

                is RecipesState.Body.Content -> {
                    Column(modifier = Modifier.fillMaxSize()) {
                        SearchAndFilters(
                            query = state.query,
                            categoryFilter = state.categoryFilter,
                            onQueryChange = callbacks.onQueryChange,
                            onCategoryFilterChange = callbacks.onCategoryFilterChange,
                        )
                        PullToRefreshBox(
                            isRefreshing = state.isRefreshing,
                            onRefresh = callbacks.onRefresh,
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            if (body.recipes.isEmpty()) {
                                // Scrollable so that the pull gesture also works on the empty state.
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState()),
                                ) {
                                    FallbackState(
                                        title = stringResource(Res.string.recipes_no_results_title),
                                        description = stringResource(Res.string.recipes_no_results_description),
                                    )
                                }
                            } else {
                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(padding200),
                                    contentPadding = PaddingValues(
                                        start = padding400,
                                        end = padding400,
                                        bottom = RecipeListBottomPadding,
                                    ),
                                    modifier = Modifier.fillMaxSize(),
                                ) {
                                    items(
                                        items = body.recipes,
                                        key = PresentableRecipe::id,
                                    ) { recipe ->
                                        RecipeCard(
                                            recipe = recipe,
                                            onClick = { callbacks.onRecipeClick(body.householdId, recipe.id) },
                                            onLinkClick = callbacks.onLinkClick,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchAndFilters(
    query: String,
    categoryFilter: RecipeCategory?,
    onQueryChange: (String) -> Unit,
    onCategoryFilterChange: (RecipeCategory?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusManager = LocalFocusManager.current
    Column(
        verticalArrangement = Arrangement.spacedBy(padding200),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = padding400, vertical = padding200),
    ) {
        TextField(
            text = query,
            onTextChange = onQueryChange,
            appearance = TextFieldAppearance(
                variant = TextFieldVariant.Outlined,
                singleLine = true,
                placeholder = stringResource(Res.string.recipes_search_placeholder),
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        val clearDescription = stringResource(Res.string.recipes_search_clear)
                        IconButton(
                            resource = Res.drawable.ic_close,
                            onClick = { onQueryChange("") },
                            appearance = IconButtonAppearance(
                                variant = IconButtonVariant.IconBased,
                                size = IconButtonSize.Medium,
                                tintColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.semantics { contentDescription = clearDescription },
                        )
                    }
                } else {
                    null
                },
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                imeAction = ImeAction.Search,
            ),
            // The list already follows every keystroke: Search only hides the keyboard.
            onKeyboardAction = KeyboardActions(onSearch = { focusManager.clearFocus() }),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(padding200),
            modifier = Modifier.selectableGroup(),
        ) {
            RecipeFilterChip(
                text = stringResource(Res.string.recipes_filter_all),
                icon = null,
                isSelected = categoryFilter == null,
                onClick = { onCategoryFilterChange(null) },
            )
            RecipeCategoryOptions.forEach { category ->
                RecipeFilterChip(
                    text = stringResource(category.label),
                    icon = category.icon,
                    isSelected = categoryFilter == category,
                    onClick = { onCategoryFilterChange(category) },
                )
            }
        }
    }
}

@Composable
private fun RecipeFilterChip(
    text: String,
    icon: DrawableResource?,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    TextChip(
        text = text,
        onClick = onClick,
        isSelected = isSelected,
        leadingContent = icon?.let {
            {
                Icon(
                    painter = painterResource(it),
                    // The chip's text already names the category.
                    contentDescription = null,
                    modifier = Modifier.padding(start = padding100).size(FilterChipIconSize),
                )
            }
        },
        // TextChip fills the available width; wrap it to its content so the chips sit side by side.
        modifier = Modifier.width(IntrinsicSize.Max),
    )
}

@Composable
private fun RecipeCard(
    recipe: PresentableRecipe,
    onClick: () -> Unit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = recipe.category.contentColor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(padding300),
        modifier = modifier
            .fillMaxWidth()
            .clip(roundedShape300)
            .background(recipe.category.containerColor)
            .clickable(onClick = onClick)
            .padding(start = padding400, end = padding200, top = padding300, bottom = padding300),
    ) {
        Icon(
            painter = painterResource(recipe.category.icon),
            contentDescription = stringResource(recipe.category.label),
            tint = contentColor,
        )
        Column(
            verticalArrangement = Arrangement.spacedBy(padding100),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = recipe.name,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor,
                overflow = TextOverflow.Ellipsis,
                maxLines = SINGLE_LINE_COUNT,
            )
            recipe.notePreview?.let { note ->
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = SINGLE_LINE_COUNT,
                )
            }
        }
        recipe.link?.let { link ->
            val linkDescription = stringResource(Res.string.recipes_has_link)
            IconButton(
                resource = Res.drawable.ic_link,
                onClick = { onLinkClick(link) },
                appearance = IconButtonAppearance(
                    variant = IconButtonVariant.IconBased,
                    size = IconButtonSize.Medium,
                    tintColor = contentColor,
                ),
                modifier = Modifier.semantics { contentDescription = linkDescription },
            )
        }
    }
}

data class RecipesScreenCallbacks(
    val onSettingsClick: () -> Unit,
    val onTabClick: (MainTab) -> Unit,
    val onCreateHouseholdClick: () -> Unit,
    val onRefresh: () -> Unit,
    val onRetryClick: () -> Unit,
    val onQueryChange: (String) -> Unit,
    val onCategoryFilterChange: (RecipeCategory?) -> Unit,
    val onRecipeClick: (householdId: String, recipeId: String) -> Unit,
    val onAddRecipeClick: (householdId: String) -> Unit,
    val onLinkClick: (String) -> Unit,
    val onErrorShown: () -> Unit,
)

private val PreviewRecipes =
    listOf(
        PresentableRecipe(
            id = "1",
            name = "Pancakes",
            notePreview = "2 eggs, 250 ml milk, 150 g flour",
            link = null,
            category = RecipeCategory.Sweet,
        ),
        PresentableRecipe(
            id = "2",
            name = "Lasagne",
            notePreview = null,
            link = "https://example.com",
            category = RecipeCategory.Savory,
        ),
        PresentableRecipe(
            id = "3",
            name = "Risotto",
            notePreview = "Stir constantly and add the stock slowly",
            link = "https://example.com",
            category = RecipeCategory.Savory,
        ),
    )

private val PreviewContentState =
    RecipesState(
        householdName = "My Household",
        body = RecipesState.Body.Content(householdId = "household", recipes = PreviewRecipes),
    )

private val PreviewCallbacks =
    RecipesScreenCallbacks(
        onSettingsClick = {},
        onTabClick = {},
        onCreateHouseholdClick = {},
        onRefresh = {},
        onRetryClick = {},
        onQueryChange = {},
        onCategoryFilterChange = {},
        onRecipeClick = { _, _ -> },
        onAddRecipeClick = {},
        onLinkClick = {},
        onErrorShown = {},
    )

@Preview
@Composable
private fun RecipesScreenPreviewLightMode() {
    TheAppTheme {
        RecipesScreen(
            state = PreviewContentState,
            mainTabs = MainTab.entries,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipesScreenPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        RecipesScreen(
            state = PreviewContentState,
            mainTabs = MainTab.entries,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipesScreenEmptyPreview() {
    TheAppTheme {
        RecipesScreen(
            state = RecipesState(householdName = "My Household", body = RecipesState.Body.Empty(householdId = "household")),
            mainTabs = MainTab.entries,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipesScreenNoResultsPreview() {
    TheAppTheme {
        RecipesScreen(
            state = RecipesState(
                householdName = "My Household",
                query = "pizza",
                categoryFilter = RecipeCategory.Sweet,
                body = RecipesState.Body.Content(householdId = "household", recipes = emptyList()),
            ),
            mainTabs = MainTab.entries,
            callbacks = PreviewCallbacks,
        )
    }
}
