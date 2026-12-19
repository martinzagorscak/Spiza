package com.mzagorscak.spiza.ui.screens.recipes.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.mzagorscak.spiza.domain.model.RecipeCategory
import com.mzagorscak.spiza.domain.model.RecipeLimits
import com.mzagorscak.spiza.domain.model.RecipeValidationError
import com.mzagorscak.spiza.ui.components.Button
import com.mzagorscak.spiza.ui.components.ButtonAppearance
import com.mzagorscak.spiza.ui.components.ButtonSize
import com.mzagorscak.spiza.ui.components.ButtonVariant
import com.mzagorscak.spiza.ui.components.FallbackState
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
import com.mzagorscak.spiza.ui.components.common.CTA
import com.mzagorscak.spiza.ui.screens.recipes.RecipeCategoryOptions
import com.mzagorscak.spiza.ui.screens.recipes.editor.RecipeEditorState.Body
import com.mzagorscak.spiza.ui.screens.recipes.icon
import com.mzagorscak.spiza.ui.screens.recipes.label
import com.mzagorscak.spiza.ui.theme.TheAppTheme
import com.mzagorscak.spiza.ui.theme.padding100
import com.mzagorscak.spiza.ui.theme.padding200
import com.mzagorscak.spiza.ui.theme.padding400
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.error_generic
import spiza.shared.generated.resources.ic_close
import spiza.shared.generated.resources.ic_trash
import spiza.shared.generated.resources.recipe_details_back_to_recipes
import spiza.shared.generated.resources.recipe_details_loading_error_description
import spiza.shared.generated.resources.recipe_details_not_found_description
import spiza.shared.generated.resources.recipe_details_not_found_title
import spiza.shared.generated.resources.recipe_editor_category_label
import spiza.shared.generated.resources.recipe_editor_delete
import spiza.shared.generated.resources.recipe_editor_delete_failed
import spiza.shared.generated.resources.recipe_editor_edit_title
import spiza.shared.generated.resources.recipe_editor_error_link_invalid
import spiza.shared.generated.resources.recipe_editor_error_link_or_note_required
import spiza.shared.generated.resources.recipe_editor_error_link_too_long
import spiza.shared.generated.resources.recipe_editor_error_name_blank
import spiza.shared.generated.resources.recipe_editor_error_name_too_long
import spiza.shared.generated.resources.recipe_editor_error_note_too_long
import spiza.shared.generated.resources.recipe_editor_link_hint
import spiza.shared.generated.resources.recipe_editor_link_label
import spiza.shared.generated.resources.recipe_editor_name_label
import spiza.shared.generated.resources.recipe_editor_new_title
import spiza.shared.generated.resources.recipe_editor_note_label
import spiza.shared.generated.resources.recipe_editor_note_placeholder
import spiza.shared.generated.resources.recipe_editor_save
import spiza.shared.generated.resources.recipes_loading_error_title
import spiza.shared.generated.resources.retry

private const val ERROR_LOTTIE_PATH = "files/lottie_error.json"
private const val NOTE_MIN_LINES = 5

// The note grows with its text: the form scrolls instead of the field.
private const val NOTE_MAX_LINES = Int.MAX_VALUE

// Fits the large button's height next to its label.
private val SaveProgressSize = 20.dp
private val CategoryChipIconSize = 20.dp

@Composable
fun RecipeEditorScreen(
    state: RecipeEditorState,
    callbacks: RecipeEditorScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(state.navigation) {
        state.navigation?.let(callbacks.onNavigation)
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbarMessage = when (state.snackbar) {
        RecipeEditorState.Snackbar.SaveFailed -> stringResource(Res.string.error_generic)
        RecipeEditorState.Snackbar.DeleteFailed -> stringResource(Res.string.recipe_editor_delete_failed)
        null -> null
    }
    LaunchedEffect(state.snackbar) {
        snackbarMessage?.let {
            snackbarHostState.showSnackbar(it)
            callbacks.onErrorShown()
        }
    }
    val form = state.body as? Body.Form
    val isBusy = form?.isBusy == true
    // System back asks before discarding changes. While a write runs it goes to the ViewModel too, which leaves right away:
    // the write finishes without the editor.
    NavigationBackHandler(
        state = rememberNavigationEventState(currentInfo = NavigationEventInfo.None),
        isBackEnabled = state.shouldConfirmDiscard || isBusy,
        onBackCompleted = callbacks.onBackClick,
    )

    Scaffold(
        topBar = {
            RecipeEditorTopBar(
                isEditing = state.isEditing,
                form = form,
                callbacks = callbacks,
            )
        },
        bottomBar = {
            form?.let {
                SaveBar(
                    isSaving = it.isSaving,
                    // Enabled only once a name and a link or note are filled in; the full validation runs on save.
                    isEnabled = it.isBusy.not() && it.canSave,
                    onSaveClick = callbacks.onSaveClick,
                )
            }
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
                Body.Loading -> {
                    LoadingIndicator(
                        size = LoadingIndicatorSize.Large,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                Body.Error -> {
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

                Body.NotFound -> {
                    FallbackState(
                        title = stringResource(Res.string.recipe_details_not_found_title),
                        description = stringResource(Res.string.recipe_details_not_found_description),
                        cta = CTA(
                            label = stringResource(Res.string.recipe_details_back_to_recipes),
                            onClick = callbacks.onBackToListClick,
                        ),
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                is Body.Form -> {
                    RecipeEditorForm(
                        form = body,
                        limits = state.limits,
                        callbacks = callbacks,
                    )
                }
            }
        }
    }

    state.dialog?.let { dialog ->
        RecipeEditorDialog(
            dialog = dialog,
            callbacks = callbacks,
        )
    }
}

@Composable
private fun RecipeEditorTopBar(
    isEditing: Boolean,
    form: Body.Form?,
    callbacks: RecipeEditorScreenCallbacks,
) {
    val isBusy = form?.isBusy == true
    TopBar(
        title = stringResource(if (isEditing) Res.string.recipe_editor_edit_title else Res.string.recipe_editor_new_title),
        leadingContent = {
            // Enabled while saving or deleting: leaving does not cancel the write.
            IconButton(
                resource = Res.drawable.ic_close,
                onClick = callbacks.onBackClick,
                appearance = IconButtonAppearance(
                    variant = IconButtonVariant.IconBased,
                    size = IconButtonSize.Medium,
                    tintColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        },
        trailingContent = if (isEditing && form != null) {
            {
                if (form.isDeleting) {
                    LoadingIndicator(
                        size = LoadingIndicatorSize.Small,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                } else {
                    val deleteDescription = stringResource(Res.string.recipe_editor_delete)
                    IconButton(
                        resource = Res.drawable.ic_trash,
                        onClick = callbacks.onDeleteClick,
                        isEnabled = isBusy.not(),
                        appearance = IconButtonAppearance(
                            variant = IconButtonVariant.IconBased,
                            size = IconButtonSize.Medium,
                            tintColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.semantics { contentDescription = deleteDescription },
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun RecipeEditorForm(
    form: Body.Form,
    limits: RecipeLimits,
    callbacks: RecipeEditorScreenCallbacks,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(padding200),
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(padding400),
    ) {
        TextField(
            text = form.name,
            onTextChange = callbacks.onNameChange,
            isError = form.nameError != null,
            appearance = TextFieldAppearance(
                variant = TextFieldVariant.Outlined,
                singleLine = true,
                readOnly = form.isBusy,
                label = stringResource(Res.string.recipe_editor_name_label),
                helperText = form.nameError?.message(limits),
                supportingText = "${form.name.length}/${limits.maxNameLength}",
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        CategorySelector(
            selected = form.category,
            isEnabled = form.isBusy.not(),
            onCategoryChange = callbacks.onCategoryChange,
        )
        TextField(
            text = form.link,
            onTextChange = callbacks.onLinkChange,
            isError = form.linkError != null,
            appearance = TextFieldAppearance(
                variant = TextFieldVariant.Outlined,
                singleLine = true,
                readOnly = form.isBusy,
                label = stringResource(Res.string.recipe_editor_link_label),
                // "Link or note required" is explained once, under the note; the link keeps its hint.
                helperText = form.linkError
                    ?.takeIf { it != RecipeValidationError.LinkOrNoteRequired }
                    ?.message(limits)
                    ?: stringResource(Res.string.recipe_editor_link_hint),
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        TextField(
            text = form.note,
            onTextChange = callbacks.onNoteChange,
            isError = form.noteError != null,
            appearance = TextFieldAppearance(
                variant = TextFieldVariant.Outlined,
                singleLine = false,
                readOnly = form.isBusy,
                minLines = NOTE_MIN_LINES,
                maxLines = NOTE_MAX_LINES,
                label = stringResource(Res.string.recipe_editor_note_label),
                placeholder = stringResource(Res.string.recipe_editor_note_placeholder),
                helperText = form.noteError?.message(limits),
                supportingText = "${form.note.length}/${limits.maxNoteLength}",
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun CategorySelector(
    selected: RecipeCategory,
    isEnabled: Boolean,
    onCategoryChange: (RecipeCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(padding100),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(Res.string.recipe_editor_category_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(padding200),
            modifier = Modifier.selectableGroup(),
        ) {
            RecipeCategoryOptions.forEach { category ->
                TextChip(
                    text = stringResource(category.label),
                    onClick = { onCategoryChange(category) },
                    enabled = isEnabled,
                    isSelected = category == selected,
                    leadingContent = {
                        Icon(
                            painter = painterResource(category.icon),
                            // The chip's text already names the category.
                            contentDescription = null,
                            modifier = Modifier.padding(start = padding100).size(CategoryChipIconSize),
                        )
                    },
                    // TextChip fills the available width; wrap it to its content so both options sit side by side.
                    modifier = Modifier.width(IntrinsicSize.Max),
                )
            }
        }
    }
}

// Outside the scrolling form and above the keyboard, so saving never needs scrolling past the note.
@Composable
private fun SaveBar(
    isSaving: Boolean,
    isEnabled: Boolean,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(padding400),
    ) {
        Button(
            label = stringResource(Res.string.recipe_editor_save),
            onClick = onSaveClick,
            isEnabled = isEnabled,
            appearance = ButtonAppearance(
                variant = ButtonVariant.Primary,
                size = ButtonSize.Large,
            ),
            leadingContent = if (isSaving) {
                {
                    LoadingIndicator(
                        size = LoadingIndicatorSize.Small,
                        color = LocalContentColor.current,
                        modifier = Modifier.size(SaveProgressSize),
                    )
                }
            } else {
                null
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun RecipeValidationError.message(limits: RecipeLimits): String =
    when (this) {
        RecipeValidationError.NameBlank -> stringResource(Res.string.recipe_editor_error_name_blank)
        RecipeValidationError.NameTooLong -> stringResource(Res.string.recipe_editor_error_name_too_long, limits.maxNameLength)
        RecipeValidationError.LinkInvalid -> stringResource(Res.string.recipe_editor_error_link_invalid)
        RecipeValidationError.LinkTooLong -> stringResource(Res.string.recipe_editor_error_link_too_long, limits.maxLinkLength)
        RecipeValidationError.NoteTooLong -> stringResource(Res.string.recipe_editor_error_note_too_long, limits.maxNoteLength)
        RecipeValidationError.LinkOrNoteRequired -> stringResource(Res.string.recipe_editor_error_link_or_note_required)
    }

data class RecipeEditorScreenCallbacks(
    val onBackClick: () -> Unit,
    val onNameChange: (String) -> Unit,
    val onLinkChange: (String) -> Unit,
    val onNoteChange: (String) -> Unit,
    val onCategoryChange: (RecipeCategory) -> Unit,
    val onSaveClick: () -> Unit,
    val onDeleteClick: () -> Unit,
    val onDeleteConfirm: () -> Unit,
    val onDiscardConfirm: () -> Unit,
    val onDismissDialog: () -> Unit,
    val onRetryClick: () -> Unit,
    val onBackToListClick: () -> Unit,
    val onErrorShown: () -> Unit,
    val onNavigation: (RecipeEditorState.Navigation) -> Unit,
)

private val PreviewLimits = RecipeLimits(maxNameLength = 100, maxLinkLength = 2048, maxNoteLength = 3000)

private val PreviewCreateState = RecipeEditorState(isEditing = false, limits = PreviewLimits)

private val PreviewEditWithErrorsState =
    RecipeEditorState(
        isEditing = true,
        limits = PreviewLimits,
        body = Body.Form(
            name = "",
            link = "not a link",
            note = "300 g arborio rice\n1 l vegetable stock",
            category = RecipeCategory.Sweet,
            nameError = RecipeValidationError.NameBlank,
            linkError = RecipeValidationError.LinkInvalid,
            hasChanges = true,
        ),
    )

private val PreviewCallbacks =
    RecipeEditorScreenCallbacks(
        onBackClick = {},
        onNameChange = {},
        onLinkChange = {},
        onNoteChange = {},
        onCategoryChange = {},
        onSaveClick = {},
        onDeleteClick = {},
        onDeleteConfirm = {},
        onDiscardConfirm = {},
        onDismissDialog = {},
        onRetryClick = {},
        onBackToListClick = {},
        onErrorShown = {},
        onNavigation = {},
    )

@Preview
@Composable
private fun RecipeEditorScreenCreatePreviewLightMode() {
    TheAppTheme {
        RecipeEditorScreen(
            state = PreviewCreateState,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipeEditorScreenCreatePreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        RecipeEditorScreen(
            state = PreviewCreateState,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipeEditorScreenEditWithErrorsPreviewLightMode() {
    TheAppTheme {
        RecipeEditorScreen(
            state = PreviewEditWithErrorsState,
            callbacks = PreviewCallbacks,
        )
    }
}

@Preview
@Composable
private fun RecipeEditorScreenEditWithErrorsPreviewDarkMode() {
    TheAppTheme(darkTheme = true) {
        RecipeEditorScreen(
            state = PreviewEditWithErrorsState,
            callbacks = PreviewCallbacks,
        )
    }
}
