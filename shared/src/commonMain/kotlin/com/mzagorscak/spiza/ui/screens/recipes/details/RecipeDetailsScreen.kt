package com.mzagorscak.spiza.ui.screens.recipes.details

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.ui.components.FallbackState
import com.mzagorscak.spiza.ui.components.IconButton
import com.mzagorscak.spiza.ui.components.IconButtonAppearance
import com.mzagorscak.spiza.ui.components.IconButtonSize
import com.mzagorscak.spiza.ui.components.IconButtonVariant
import com.mzagorscak.spiza.ui.components.LoadingIndicator
import com.mzagorscak.spiza.ui.components.LoadingIndicatorSize
import com.mzagorscak.spiza.ui.components.TopBar
import com.mzagorscak.spiza.ui.components.common.CTA
import com.mzagorscak.spiza.ui.model.PresentableRecipeDetails
import com.mzagorscak.spiza.ui.screens.recipes.containerColor
import com.mzagorscak.spiza.ui.screens.recipes.contentColor
import com.mzagorscak.spiza.ui.screens.recipes.icon
import com.mzagorscak.spiza.ui.screens.recipes.label
import com.mzagorscak.spiza.ui.theme.TheAppTheme
import com.mzagorscak.spiza.ui.theme.padding200
import com.mzagorscak.spiza.ui.theme.padding300
import com.mzagorscak.spiza.ui.theme.padding400
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.ic_back
import spiza.shared.generated.resources.ic_edit
import spiza.shared.generated.resources.ic_link
import spiza.shared.generated.resources.recipe_details_back_to_recipes
import spiza.shared.generated.resources.recipe_details_edit
import spiza.shared.generated.resources.recipe_details_link_section
import spiza.shared.generated.resources.recipe_details_loading_error_description
import spiza.shared.generated.resources.recipe_details_not_found_description
import spiza.shared.generated.resources.recipe_details_not_found_title
import spiza.shared.generated.resources.recipe_details_note_section
import spiza.shared.generated.resources.recipe_details_title
import spiza.shared.generated.resources.recipes_link_open_error
import spiza.shared.generated.resources.recipes_loading_error_title
import spiza.shared.generated.resources.retry

private const val ERROR_LOTTIE_PATH = "files/lottie_error.json"
private const val LINK_MAX_LINES = 2

private val CategoryIllustrationSize = 96.dp
private val CategoryIconSize = 56.dp

@Composable
fun RecipeDetailsScreen(
    state: RecipeDetailsState,
    callbacks: RecipeDetailsScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage = when (state.snackbar) {
        RecipeDetailsState.Snackbar.LinkOpenFailed -> stringResource(Res.string.recipes_link_open_error)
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
            val title = when (val body = state.body) {
                is RecipeDetailsState.Body.Content -> body.recipe.name
                else -> stringResource(Res.string.recipe_details_title)
            }
            TopBar(
                title = title,
                leadingContent = {
                    IconButton(
                        resource = Res.drawable.ic_back,
                        onClick = callbacks.onBackClick,
                        appearance = IconButtonAppearance(
                            variant = IconButtonVariant.IconBased,
                            size = IconButtonSize.Medium,
                            tintColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                },
                trailingContent = if (state.body is RecipeDetailsState.Body.Content) {
                    {
                        val editDescription = stringResource(Res.string.recipe_details_edit)
                        IconButton(
                            resource = Res.drawable.ic_edit,
                            onClick = callbacks.onEditClick,
                            appearance = IconButtonAppearance(
                                variant = IconButtonVariant.IconBased,
                                size = IconButtonSize.Medium,
                                tintColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                            modifier = Modifier.semantics { contentDescription = editDescription },
                        )
                    }
                } else {
                    null
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        modifier = modifier.fillMaxSize(),
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            when (val body = state.body) {
                RecipeDetailsState.Body.Loading -> {
                    LoadingIndicator(
                        size = LoadingIndicatorSize.Large,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                RecipeDetailsState.Body.Error -> {
                    FallbackState(
                        title = stringResource(Res.string.recipes_loading_error_title),
                        description = stringResource(Res.string.recipe_details_loading_error_description),
                        lottiePath = ERROR_LOTTIE_PATH,
                        cta = CTA(
                            label = stringResource(Res.string.retry),
                            onClick = callbacks.onRetryClick,
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                RecipeDetailsState.Body.NotFound -> {
                    FallbackState(
                        title = stringResource(Res.string.recipe_details_not_found_title),
                        description = stringResource(Res.string.recipe_details_not_found_description),
                        cta = CTA(
                            label = stringResource(Res.string.recipe_details_back_to_recipes),
                            onClick = callbacks.onBackClick,
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                is RecipeDetailsState.Body.Content -> {
                    RecipeDetailsContent(
                        recipe = body.recipe,
                        onLinkClick = callbacks.onLinkClick,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecipeDetailsContent(
    recipe: PresentableRecipeDetails,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = padding200),
    ) {
        CategoryIllustration(
            category = recipe.category,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(vertical = padding300),
        )
        recipe.link?.let { link ->
            DetailsSection(label = stringResource(Res.string.recipe_details_link_section)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(padding300),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onLinkClick(link.url) }
                        .padding(horizontal = padding400, vertical = padding300),
                ) {
                    Icon(
                        painter = painterResource(Res.drawable.ic_link),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = link.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = LINK_MAX_LINES,
                    )
                }
            }
        }
        if (recipe.link != null && recipe.note != null) {
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = padding200),
            )
        }
        recipe.note?.let { note ->
            DetailsSection(label = stringResource(Res.string.recipe_details_note_section)) {
                // Selectable so ingredients can be copied, e.g. into the shopping list.
                SelectionContainer {
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = padding400, vertical = padding300),
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryIllustration(
    category: RecipeCategory,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(CategoryIllustrationSize)
            .clip(CircleShape)
            .background(category.containerColor),
    ) {
        Icon(
            painter = painterResource(category.icon),
            contentDescription = stringResource(category.label),
            tint = category.contentColor,
            modifier = Modifier.size(CategoryIconSize),
        )
    }
}

@Composable
private fun DetailsSection(
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = padding400, end = padding400, top = padding300),
        )
        content()
    }
}

data class RecipeDetailsScreenCallbacks(
    val onBackClick: () -> Unit,
    val onEditClick: () -> Unit,
    val onRetryClick: () -> Unit,
    val onLinkClick: (String) -> Unit,
    val onErrorShown: () -> Unit,
)

private val PreviewState =
    RecipeDetailsState(
        body = RecipeDetailsState.Body.Content(
            recipe = PresentableRecipeDetails(
                name = "Risotto",
                link = PresentableRecipeDetails.Link(
                    url = "https://www.example.com/recipes/risotto-with-mushrooms",
                    label = "example.com/recipes/risotto-with-mushrooms",
                ),
                note = "300 g arborio rice\n1 l vegetable stock\n250 g mushrooms\n\nStir constantly and add the stock slowly.",
                category = RecipeCategory.Savory,
            ),
        ),
    )

private val PreviewCallbacks =
    RecipeDetailsScreenCallbacks(
        onBackClick = {},
        onEditClick = {},
        onRetryClick = {},
        onLinkClick = {},
        onErrorShown = {},
    )

@Preview
@Composable
private fun RecipeDetailsScreenPreviewLightMode() {
    TheAppTheme {
        RecipeDetailsScreen(
            state = PreviewState,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipeDetailsScreenPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        RecipeDetailsScreen(
            state = PreviewState,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipeDetailsScreenNotFoundPreview() {
    TheAppTheme {
        RecipeDetailsScreen(
            state = RecipeDetailsState(body = RecipeDetailsState.Body.NotFound),
            callbacks = PreviewCallbacks,
        )
    }
}
