package com.mzagorscak.spiza.ui.screens.recipes.editor

import androidx.compose.runtime.Composable
import com.mzagorscak.spiza.ui.components.Dialog
import com.mzagorscak.spiza.ui.components.common.CTA
import org.jetbrains.compose.resources.stringResource
import spiza.shared.generated.resources.Res
import spiza.shared.generated.resources.cancel
import spiza.shared.generated.resources.delete
import spiza.shared.generated.resources.ok
import spiza.shared.generated.resources.recipe_editor_delete_dialog_description
import spiza.shared.generated.resources.recipe_editor_delete_dialog_title_template
import spiza.shared.generated.resources.recipe_editor_deleted_meanwhile_description
import spiza.shared.generated.resources.recipe_editor_deleted_meanwhile_title
import spiza.shared.generated.resources.recipe_editor_discard
import spiza.shared.generated.resources.recipe_editor_discard_dialog_description
import spiza.shared.generated.resources.recipe_editor_discard_dialog_title
import spiza.shared.generated.resources.recipe_editor_keep_editing
import spiza.shared.generated.resources.recipe_editor_limit_reached_description
import spiza.shared.generated.resources.recipe_editor_limit_reached_title

@Composable
internal fun RecipeEditorDialog(
    dialog: RecipeEditorState.Dialog,
    callbacks: RecipeEditorScreenCallbacks,
) {
    when (dialog) {
        is RecipeEditorState.Dialog.DeleteConfirmation -> {
            Dialog(
                title = stringResource(Res.string.recipe_editor_delete_dialog_title_template, dialog.name),
                description = stringResource(Res.string.recipe_editor_delete_dialog_description),
                dismissCTA = CTA(
                    label = stringResource(Res.string.cancel),
                    onClick = callbacks.onDismissDialog,
                ),
                confirmCTA = CTA(
                    label = stringResource(Res.string.delete),
                    onClick = callbacks.onDeleteConfirm,
                ),
                isConfirmDestructive = true,
            )
        }

        RecipeEditorState.Dialog.DiscardChanges -> {
            Dialog(
                title = stringResource(Res.string.recipe_editor_discard_dialog_title),
                description = stringResource(Res.string.recipe_editor_discard_dialog_description),
                dismissCTA = CTA(
                    label = stringResource(Res.string.recipe_editor_keep_editing),
                    onClick = callbacks.onDismissDialog,
                ),
                confirmCTA = CTA(
                    label = stringResource(Res.string.recipe_editor_discard),
                    onClick = callbacks.onDiscardConfirm,
                ),
                isConfirmDestructive = true,
            )
        }

        is RecipeEditorState.Dialog.LimitReached -> {
            Dialog(
                title = stringResource(Res.string.recipe_editor_limit_reached_title),
                description = stringResource(Res.string.recipe_editor_limit_reached_description, dialog.limit),
                confirmCTA = CTA(
                    label = stringResource(Res.string.ok),
                    onClick = callbacks.onDismissDialog,
                ),
            )
        }

        // Dismissing it any way leaves to the list: the recipe is gone, so there is nothing left to edit.
        RecipeEditorState.Dialog.DeletedMeanwhile -> {
            Dialog(
                title = stringResource(Res.string.recipe_editor_deleted_meanwhile_title),
                description = stringResource(Res.string.recipe_editor_deleted_meanwhile_description),
                confirmCTA = CTA(
                    label = stringResource(Res.string.ok),
                    onClick = callbacks.onDismissDialog,
                ),
            )
        }
    }
}
