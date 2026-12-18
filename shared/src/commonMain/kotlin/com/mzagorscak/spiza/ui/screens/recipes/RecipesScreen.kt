package com.mzagorscak.spiza.ui.screens.recipes

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.mzagorscak.spiza.ui.components.FallbackState
import com.mzagorscak.spiza.ui.components.FloatingActionButton
import com.mzagorscak.spiza.ui.components.IconButton
import com.mzagorscak.spiza.ui.components.IconButtonAppearance
import com.mzagorscak.spiza.ui.components.IconButtonSize
import com.mzagorscak.spiza.ui.components.IconButtonVariant
import com.mzagorscak.spiza.ui.components.LoadingIndicator
import com.mzagorscak.spiza.ui.components.LoadingIndicatorSize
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
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.error_generic
import spiza.shared.generated.resources.ic_link
import spiza.shared.generated.resources.ic_plus
import spiza.shared.generated.resources.recipes_add_recipe
import spiza.shared.generated.resources.recipes_create_household
import spiza.shared.generated.resources.recipes_empty_description
import spiza.shared.generated.resources.recipes_empty_title
import spiza.shared.generated.resources.recipes_has_link
import spiza.shared.generated.resources.recipes_link_open_error
import spiza.shared.generated.resources.recipes_loading_error_description
import spiza.shared.generated.resources.recipes_loading_error_title
import spiza.shared.generated.resources.recipes_no_household_description
import spiza.shared.generated.resources.recipes_no_household_title
import spiza.shared.generated.resources.recipes_title
import spiza.shared.generated.resources.retry

private const val ERROR_LOTTIE_PATH = "files/lottie_error.json"
private const val SINGLE_LINE_COUNT = 1

@Composable
fun RecipesScreen(
    state: RecipesState,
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
                    PullToRefreshBox(
                        isRefreshing = state.isRefreshing,
                        onRefresh = callbacks.onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        LazyColumn(modifier = Modifier.fillMaxSize()) {
                            items(
                                items = body.recipes,
                                key = PresentableRecipe::id,
                            ) { recipe ->
                                RecipeRow(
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

@Composable
private fun RecipeRow(
    recipe: PresentableRecipe,
    onClick: () -> Unit,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = padding400, vertical = padding300),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(padding100),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = recipe.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = SINGLE_LINE_COUNT,
                )
                recipe.notePreview?.let { note ->
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        tintColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier
                        .padding(start = padding200)
                        .semantics { contentDescription = linkDescription },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

data class RecipesScreenCallbacks(
    val onSettingsClick: () -> Unit,
    val onTabClick: (MainTab) -> Unit,
    val onCreateHouseholdClick: () -> Unit,
    val onRefresh: () -> Unit,
    val onRetryClick: () -> Unit,
    val onRecipeClick: (householdId: String, recipeId: String) -> Unit,
    val onAddRecipeClick: (householdId: String) -> Unit,
    val onLinkClick: (String) -> Unit,
    val onErrorShown: () -> Unit,
)

private val PreviewRecipes =
    listOf(
        PresentableRecipe(id = "1", name = "Pancakes", notePreview = "2 eggs, 250 ml milk, 150 g flour", link = null),
        PresentableRecipe(id = "2", name = "Lasagne", notePreview = null, link = "https://example.com"),
        PresentableRecipe(
            id = "3",
            name = "Risotto",
            notePreview = "Stir constantly and add the stock slowly",
            link = "https://example.com",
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
            callbacks = PreviewCallbacks,
        )
    }
}
