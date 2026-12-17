/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.store

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState.Snackbar

/** The [Store] holding the [HistoryMetadataGroupState] of the search group screen. */
class HistoryMetadataGroupStore(
    initialState: HistoryMetadataGroupState,
    middleware: List<Middleware<HistoryMetadataGroupState, HistoryMetadataGroupAction>> = emptyList(),
) :
    Store<HistoryMetadataGroupState, HistoryMetadataGroupAction>(
        initialState,
        ::historyMetadataGroupReducer,
        middleware,
    )

internal fun historyMetadataGroupReducer(
    state: HistoryMetadataGroupState,
    action: HistoryMetadataGroupAction,
): HistoryMetadataGroupState =
    when (action) {
        is HistoryMetadataGroupAction.ItemClicked ->
            if (state.isInSelectionMode) {
                state.toggleSelection(action.item)
            } else {
                state
            }
        is HistoryMetadataGroupAction.ItemLongClicked -> state.copy(selectedItems = state.selectedItems + action.item)
        is HistoryMetadataGroupAction.DeleteItemClicked -> state.withPendingDeletion(setOf(action.item))
        is HistoryMetadataGroupAction.SelectionAction.DeleteClicked -> state.withPendingDeletion(state.selectedItems)
        is HistoryMetadataGroupAction.NavigationIconClicked,
        is HistoryMetadataGroupAction.BackPressed,
        is HistoryMetadataGroupAction.SelectionAction.ShareClicked,
        is HistoryMetadataGroupAction.SelectionAction.OpenInNormalTabsClicked,
        is HistoryMetadataGroupAction.PrivateBrowsingAuthorized -> state.copy(selectedItems = emptySet())
        is HistoryMetadataGroupAction.DeleteAllClicked -> state.copy(isDeleteAllDialogVisible = true)
        is HistoryMetadataGroupAction.DeleteAllDialogDismissed -> state.copy(isDeleteAllDialogVisible = false)
        is HistoryMetadataGroupAction.DeleteAllConfirmed ->
            state.copy(isDeleteAllDialogVisible = false, items = emptyList(), selectedItems = emptySet())
        is HistoryMetadataGroupAction.UndoDeletionClicked -> {
            val snackbar = state.snackbar
            if (snackbar is Snackbar.UndoDeletion) {
                state.copy(pendingDeletionItems = state.pendingDeletionItems - snackbar.items, snackbar = Snackbar.None)
            } else {
                state
            }
        }
        is HistoryMetadataGroupAction.SnackbarDismissed -> state.copy(snackbar = Snackbar.None)
        is HistoryMetadataGroupAction.ItemsDeleted ->
            state.copy(
                items = state.items - action.items,
                pendingDeletionItems = state.pendingDeletionItems - action.items,
            )
        is HistoryMetadataGroupAction.SelectionAction.OpenInPrivateTabsClicked -> state
    }

private fun HistoryMetadataGroupState.toggleSelection(item: History.Metadata) =
    if (item in selectedItems) {
        copy(selectedItems = selectedItems - item)
    } else {
        copy(selectedItems = selectedItems + item)
    }

private fun HistoryMetadataGroupState.withPendingDeletion(items: Set<History.Metadata>) =
    if (items.isEmpty()) {
        this
    } else {
        copy(
            pendingDeletionItems = pendingDeletionItems + items,
            selectedItems = selectedItems - items,
            snackbar = Snackbar.UndoDeletion(items),
        )
    }
