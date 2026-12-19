package com.mzagorscak.spiza.ui.screens.mealPlan

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mzagorscak.spiza.ui.components.FallbackState
import com.mzagorscak.spiza.ui.components.IconButton
import com.mzagorscak.spiza.ui.components.IconButtonAppearance
import com.mzagorscak.spiza.ui.components.IconButtonSize
import com.mzagorscak.spiza.ui.components.IconButtonVariant
import com.mzagorscak.spiza.ui.components.TextField
import com.mzagorscak.spiza.ui.components.TextFieldAppearance
import com.mzagorscak.spiza.ui.components.TextFieldVariant
import com.mzagorscak.spiza.ui.screens.recipes.containerColor
import com.mzagorscak.spiza.ui.screens.recipes.contentColor
import com.mzagorscak.spiza.ui.screens.recipes.icon
import com.mzagorscak.spiza.ui.screens.recipes.label
import com.mzagorscak.spiza.ui.theme.padding200
import com.mzagorscak.spiza.ui.theme.padding300
import com.mzagorscak.spiza.ui.theme.padding400
import com.mzagorscak.spiza.ui.theme.roundedShape300
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.ic_close
import spiza.shared.generated.resources.meal_plan_picker_planned
import spiza.shared.generated.resources.meal_plan_picker_title
import spiza.shared.generated.resources.recipes_no_results_title
import spiza.shared.generated.resources.recipes_search_clear
import spiza.shared.generated.resources.recipes_search_placeholder

private const val SINGLE_LINE_COUNT = 1
private const val PLANNED_ALPHA = 0.5f

// Keeps the list tall enough to browse while the keyboard is open, without covering the whole plan.
private val PickerListMinHeight = 240.dp

/** Picks a recipe for one day: the accessible alternative to dragging. Recipes already on that day can not be picked again. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MealPlanRecipePicker(
    picker: MealPlanState.Picker,
    onQueryChange: (String) -> Unit,
    onRecipeClick: (recipeId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(padding300),
            modifier = Modifier.imePadding(),
        ) {
            Text(
                text = stringResource(Res.string.meal_plan_picker_title, picker.date.dayLabel()),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = padding400),
            )
            TextField(
                text = picker.query,
                onTextChange = onQueryChange,
                appearance = TextFieldAppearance(
                    variant = TextFieldVariant.Outlined,
                    singleLine = true,
                    placeholder = stringResource(Res.string.recipes_search_placeholder),
                    trailingIcon = if (picker.query.isNotEmpty()) {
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = padding400),
            )
            if (picker.recipes.isEmpty()) {
                FallbackState(
                    title = stringResource(Res.string.recipes_no_results_title),
                    modifier = Modifier.fillMaxWidth().heightIn(min = PickerListMinHeight),
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(padding200),
                    contentPadding = PaddingValues(start = padding400, end = padding400, bottom = padding400),
                    modifier = Modifier.heightIn(min = PickerListMinHeight),
                ) {
                    items(items = picker.recipes, key = { it.recipe.id }) { item ->
                        PickerRecipeRow(
                            item = item,
                            onClick = { onRecipeClick(item.recipe.id) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerRecipeRow(
    item: MealPlanState.PickerRecipe,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recipe = item.recipe
    val contentColor = recipe.category.contentColor
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(padding300),
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (item.isPlanned) PLANNED_ALPHA else 1f)
            .clip(roundedShape300)
            .background(recipe.category.containerColor)
            .clickable(enabled = item.isPlanned.not(), onClick = onClick)
            .padding(horizontal = padding400, vertical = padding300),
    ) {
        Icon(
            painter = painterResource(recipe.category.icon),
            contentDescription = stringResource(recipe.category.label),
            tint = contentColor,
        )
        Text(
            text = recipe.name,
            style = MaterialTheme.typography.bodyLarge,
            color = contentColor,
            overflow = TextOverflow.Ellipsis,
            maxLines = SINGLE_LINE_COUNT,
            modifier = Modifier.weight(1f),
        )
        if (item.isPlanned) {
            Text(
                text = stringResource(Res.string.meal_plan_picker_planned),
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}
