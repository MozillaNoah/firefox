/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.button.RadioButton
import mozilla.components.compose.base.button.TextButton
import org.mozilla.fenix.R
import org.mozilla.fenix.library.history.RemoveTimeFrame
import org.mozilla.fenix.theme.FirefoxTheme

/** The options of the [DeleteHistoryDialog], in the order they are displayed. */
private enum class DeleteHistoryOption(val timeFrame: RemoveTimeFrame?, val label: Int, val testTag: String) {
    LastHour(
        timeFrame = RemoveTimeFrame.LastHour,
        label = R.string.delete_history_prompt_button_last_hour,
        testTag = HistoryTestTag.DELETE_DIALOG_LAST_HOUR,
    ),
    TodayAndYesterday(
        timeFrame = RemoveTimeFrame.TodayAndYesterday,
        label = R.string.delete_history_prompt_button_today_and_yesterday,
        testTag = HistoryTestTag.DELETE_DIALOG_TODAY_AND_YESTERDAY,
    ),
    Everything(
        timeFrame = null,
        label = R.string.delete_history_prompt_button_everything,
        testTag = HistoryTestTag.DELETE_DIALOG_EVERYTHING,
    ),
}

/**
 * A dialog asking which time range of history to delete.
 *
 * @param onConfirm Invoked with the time range of history to delete, or null to delete everything.
 * @param onDismiss Invoked when the dialog is dismissed without deleting history.
 */
@Composable
fun DeleteHistoryDialog(
    onConfirm: (RemoveTimeFrame?) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedOption by rememberSaveable { mutableStateOf(DeleteHistoryOption.LastHour) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(HistoryTestTag.DELETE_DIALOG),
        title = {
            Text(
                text = stringResource(R.string.delete_history_prompt_title),
                style = FirefoxTheme.typography.headline7,
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.delete_history_prompt_body_2),
                    style = FirefoxTheme.typography.body2,
                )

                Spacer(modifier = Modifier.height(FirefoxTheme.layout.space.static100))

                Column(modifier = Modifier.selectableGroup()) {
                    DeleteHistoryOption.entries.forEach { option ->
                        DeleteHistoryOptionRow(
                            label = stringResource(option.label),
                            isSelected = option == selectedOption,
                            onClick = { selectedOption = option },
                            modifier = Modifier.testTag(option.testTag),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                text = stringResource(R.string.delete_browsing_data_prompt_allow),
                onClick = { onConfirm(selectedOption.timeFrame) },
                modifier = Modifier.testTag(HistoryTestTag.DELETE_DIALOG_CONFIRM),
            )
        },
        dismissButton = {
            TextButton(
                text = stringResource(R.string.delete_browsing_data_prompt_cancel),
                onClick = onDismiss,
                modifier = Modifier.testTag(HistoryTestTag.DELETE_DIALOG_CANCEL),
            )
        },
    )
}

@Composable
private fun DeleteHistoryOptionRow(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .selectable(selected = isSelected, onClick = onClick, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = isSelected, onClick = onClick, modifier = Modifier.clearAndSetSemantics {})

        Spacer(modifier = Modifier.width(FirefoxTheme.layout.space.static200))

        Text(
            text = label,
            style = FirefoxTheme.typography.subtitle1,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@FlexibleWindowLightDarkPreview
@Composable
private fun DeleteHistoryDialogPreview() {
    FirefoxTheme {
        DeleteHistoryDialog(onConfirm = {}, onDismiss = {})
    }
}
