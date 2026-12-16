/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.view

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.button.TextButton
import mozilla.components.concept.storage.HistoryMetadataKey
import mozilla.components.lib.state.ext.observeAsComposableState
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.library.LibraryEmptyMessage
import org.mozilla.fenix.library.LibraryMultiSelectActions
import org.mozilla.fenix.library.LibrarySiteListItem
import org.mozilla.fenix.library.LibraryTopBar
import org.mozilla.fenix.library.LibraryTopBarIconButton
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.history.PendingDeletionHistory
import org.mozilla.fenix.library.historymetadata.HistoryMetadataGroupFragmentState
import org.mozilla.fenix.library.historymetadata.HistoryMetadataGroupFragmentStore
import org.mozilla.fenix.library.historymetadata.interactor.HistoryMetadataGroupInteractor
import org.mozilla.fenix.library.onSelectableItemClick
import org.mozilla.fenix.library.onSelectableItemLongClick
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * The History search group screen, listing the history metadata items of a search group.
 *
 * @param title Title of the search group.
 * @param store [HistoryMetadataGroupFragmentStore] holding the state of the screen.
 * @param interactor [HistoryMetadataGroupInteractor] handling interactions with the screen.
 * @param showDeleteAllDialog Whether the dialog confirming the deletion of the whole group is displayed.
 * @param onDeleteAllDialogDismissed Invoked when the deletion confirmation dialog is dismissed.
 * @param onNavigateUp Invoked when the navigation icon of the top bar is clicked.
 * @param onOpenInNewTabsClick Invoked when the "Open in new tab" menu item is clicked.
 * @param onOpenInPrivateTabsClick Invoked when the "Open in private tab" menu item is clicked.
 */
@Suppress("LongParameterList")
@Composable
internal fun HistoryMetadataGroupScreen(
    title: String,
    store: HistoryMetadataGroupFragmentStore,
    interactor: HistoryMetadataGroupInteractor,
    showDeleteAllDialog: Boolean,
    onDeleteAllDialogDismissed: () -> Unit,
    onNavigateUp: () -> Unit,
    onOpenInNewTabsClick: () -> Unit,
    onOpenInPrivateTabsClick: () -> Unit,
) {
    val state by store.observeAsComposableState { it }

    HistoryMetadataGroupContent(
        title = title,
        state = state,
        interactor = interactor,
        onNavigateUp = onNavigateUp,
        onOpenInNewTabsClick = onOpenInNewTabsClick,
        onOpenInPrivateTabsClick = onOpenInPrivateTabsClick,
    )

    if (showDeleteAllDialog) {
        DeleteAllConfirmationDialog(
            groupName = title,
            onConfirm = {
                onDeleteAllDialogDismissed()
                interactor.onDeleteAllConfirmed()
            },
            onDismiss = onDeleteAllDialogDismissed,
        )
    }
}

@Composable
private fun HistoryMetadataGroupContent(
    title: String,
    state: HistoryMetadataGroupFragmentState,
    interactor: HistoryMetadataGroupInteractor,
    onNavigateUp: () -> Unit,
    onOpenInNewTabsClick: () -> Unit,
    onOpenInPrivateTabsClick: () -> Unit,
) {
    val selectedItems = state.items.filter { it.selected }.toSet()
    val visibleItems = state.items.filterNot { it.isPendingDeletion(state.pendingDeletionItems) }

    Scaffold(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        topBar = {
            LibraryTopBar(
                title = title,
                selectedCount = selectedItems.size,
                onNavigateUp = onNavigateUp,
            ) {
                if (selectedItems.isEmpty()) {
                    LibraryTopBarIconButton(
                        onClick = interactor::onDeleteAll,
                        contentDescription = stringResource(R.string.history_delete_all),
                        iconPainter = painterResource(iconsR.drawable.mozac_ic_delete_24),
                        modifier = Modifier.testTag(HistoryMetadataGroupTestTag.DELETE_BUTTON),
                    )
                } else {
                    LibraryMultiSelectActions(
                        onShareClick = { interactor.onShareMenuItem(selectedItems) },
                        onOpenInNewTabsClick = onOpenInNewTabsClick,
                        onOpenInPrivateTabsClick = onOpenInPrivateTabsClick,
                        onDeleteClick = { interactor.onDelete(selectedItems) },
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0.dp),
    ) { paddingValues ->
        if (visibleItems.isEmpty()) {
            LibraryEmptyMessage(
                text = stringResource(R.string.history_empty_message),
                modifier = Modifier.padding(paddingValues).testTag(HistoryMetadataGroupTestTag.EMPTY_VIEW),
            )
        } else {
            LazyColumn(
                modifier = Modifier.padding(paddingValues).fillMaxSize().testTag(HistoryMetadataGroupTestTag.LIST),
                contentPadding = PaddingValues(vertical = FirefoxTheme.layout.space.static100),
            ) {
                items(items = visibleItems, key = { it.visitedAt }) { item ->
                    LibrarySiteListItem(
                        title = item.title,
                        url = item.url,
                        description = URLStringUtils.toLosslessDisplayUrl(item.url),
                        isSelected = item.selected,
                        isInSelectionMode = selectedItems.isNotEmpty(),
                        onClick = {
                            onSelectableItemClick(
                                item = item,
                                selectedItems = selectedItems,
                                open = interactor::open,
                                select = interactor::select,
                                deselect = interactor::deselect,
                            )
                        },
                        onLongClick = {
                            onSelectableItemLongClick(
                                item = item,
                                selectedItems = selectedItems,
                                select = interactor::select,
                                deselect = interactor::deselect,
                            )
                        },
                        onDeleteClick = { interactor.onDelete(setOf(item)) },
                    )
                }
            }
        }
    }
}

private fun History.Metadata.isPendingDeletion(pendingDeletionItems: Set<PendingDeletionHistory>) =
    pendingDeletionItems.any {
        it is PendingDeletionHistory.MetaData && it.key == historyMetadataKey && it.visitedAt == visitedAt
    }

@Composable
private fun DeleteAllConfirmationDialog(
    groupName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        text = {
            Text(
                text = stringResource(R.string.delete_all_history_group_prompt_message, groupName),
                style = FirefoxTheme.typography.body2,
            )
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                text = stringResource(R.string.delete_history_group_prompt_allow),
                onClick = onConfirm,
            )
        },
        dismissButton = {
            TextButton(
                text = stringResource(R.string.delete_history_group_prompt_cancel),
                onClick = onDismiss,
            )
        },
    )
}

private val previewItems =
    List(3) {
        History.Metadata(
            position = it,
            title = "Firefox result $it",
            url = "https://www.example$it.com/firefox",
            visitedAt = it.toLong(),
            historyTimeGroup = HistoryItemTimeGroup(timestamp = 0L),
            totalViewTime = 0,
            historyMetadataKey = HistoryMetadataKey(url = "https://www.example$it.com/firefox"),
            selected = it == 0,
        )
    }

private object PreviewHistoryMetadataGroupInteractor : HistoryMetadataGroupInteractor {
    override fun onBackPressed(items: Set<History.Metadata>) = false

    override fun onDelete(items: Set<History.Metadata>) = Unit

    override fun onDeleteAll() = Unit

    override fun onDeleteAllConfirmed() = Unit

    override fun onShareMenuItem(items: Set<History.Metadata>) = Unit

    override fun open(item: History.Metadata) = Unit

    override fun select(item: History.Metadata) = Unit

    override fun deselect(item: History.Metadata) = Unit
}

@FlexibleWindowLightDarkPreview
@Composable
private fun HistoryMetadataGroupScreenPreview() {
    FirefoxTheme {
        HistoryMetadataGroupContent(
            title = "firefox",
            state =
                HistoryMetadataGroupFragmentState(
                    items = previewItems.map { it.copy(selected = false) },
                    pendingDeletionItems = emptySet(),
                    isEmpty = false,
                ),
            interactor = PreviewHistoryMetadataGroupInteractor,
            onNavigateUp = {},
            onOpenInNewTabsClick = {},
            onOpenInPrivateTabsClick = {},
        )
    }
}

@FlexibleWindowLightDarkPreview
@Composable
private fun HistoryMetadataGroupScreenSelectionPreview() {
    FirefoxTheme {
        HistoryMetadataGroupContent(
            title = "firefox",
            state =
                HistoryMetadataGroupFragmentState(
                    items = previewItems,
                    pendingDeletionItems = emptySet(),
                    isEmpty = false,
                ),
            interactor = PreviewHistoryMetadataGroupInteractor,
            onNavigateUp = {},
            onOpenInNewTabsClick = {},
            onOpenInPrivateTabsClick = {},
        )
    }
}

@FlexibleWindowLightDarkPreview
@Composable
private fun DeleteAllConfirmationDialogPreview() {
    FirefoxTheme {
        DeleteAllConfirmationDialog(groupName = "firefox", onConfirm = {}, onDismiss = {})
    }
}
