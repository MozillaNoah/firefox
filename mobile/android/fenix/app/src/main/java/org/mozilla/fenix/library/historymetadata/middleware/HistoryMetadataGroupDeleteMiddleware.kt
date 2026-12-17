/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.middleware

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import mozilla.components.browser.state.action.HistoryMetadataAction
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.compose.base.snackbar.SnackbarTimeout
import mozilla.components.concept.storage.HistoryStorage
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState

/**
 * [Middleware] removing the history items of a search group from storage. The removal of single items is delayed so
 * that it can be undone.
 *
 * @param historyStorage The storage history is removed from.
 * @param browserStore The [BrowserStore] holding the search groups, disbanded once all their items are removed.
 * @param onGroupDeleted Invoked once the whole group has been removed.
 * @param undoDelay How long the removal of single items can be undone for.
 * @param scope The [CoroutineScope] history is removed in. It outlives the screen, so that leaving the screen does not
 *   cancel a pending removal.
 */
class HistoryMetadataGroupDeleteMiddleware(
    private val historyStorage: HistoryStorage,
    private val browserStore: BrowserStore,
    private val onGroupDeleted: () -> Unit,
    private val undoDelay: Long = SnackbarTimeout.Action.value,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main),
) : Middleware<HistoryMetadataGroupState, HistoryMetadataGroupAction> {

    private var undoableDeletion: Job? = null

    override fun invoke(
        store: Store<HistoryMetadataGroupState, HistoryMetadataGroupAction>,
        next: (HistoryMetadataGroupAction) -> Unit,
        action: HistoryMetadataGroupAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is HistoryMetadataGroupAction.DeleteItemClicked,
            is HistoryMetadataGroupAction.SelectionAction.DeleteClicked -> {
                val snackbar = store.state.snackbar
                if (snackbar is HistoryMetadataGroupState.Snackbar.UndoDeletion) {
                    scheduleDeletion(store, snackbar.items)
                }
            }
            is HistoryMetadataGroupAction.UndoDeletionClicked -> undoableDeletion?.cancel()
            is HistoryMetadataGroupAction.DeleteAllConfirmed -> {
                undoableDeletion?.cancel()
                deleteGroup(preReductionState)
            }
            else -> Unit
        }
    }

    private fun scheduleDeletion(
        store: Store<HistoryMetadataGroupState, HistoryMetadataGroupAction>,
        items: Set<History.Metadata>,
    ) {
        undoableDeletion = scope.launch {
            delay(undoDelay)
            items.forEach { historyStorage.deleteVisitsFor(it.url) }
            val isGroupEmpty = store.state.items.all { it in items }
            store.dispatch(HistoryMetadataGroupAction.ItemsDeleted(items))
            if (isGroupEmpty) {
                browserStore.dispatch(
                    HistoryMetadataAction.DisbandSearchGroupAction(searchTerm = store.state.searchTerm)
                )
            }
        }
    }

    private fun deleteGroup(state: HistoryMetadataGroupState) {
        scope.launch {
            state.items.forEach { historyStorage.deleteVisitsFor(it.url) }
            browserStore.dispatch(HistoryMetadataAction.DisbandSearchGroupAction(searchTerm = state.searchTerm))
            onGroupDeleted()
        }
    }
}
