/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata

import mozilla.components.lib.state.Action
import mozilla.components.lib.state.State
import mozilla.components.lib.state.Store
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.PendingDeletionHistory
import org.mozilla.fenix.library.historymetadata.view.HistoryMetadataGroupView

/**
 * The [Store] for holding the [HistoryMetadataGroupFragmentState] and applying [HistoryMetadataGroupFragmentAction]s.
 */
class HistoryMetadataGroupFragmentStore(initialState: HistoryMetadataGroupFragmentState) :
    Store<HistoryMetadataGroupFragmentState, HistoryMetadataGroupFragmentAction>(
        initialState,
        ::historyStateReducer,
    )

/**
 * Actions to dispatch through the [HistoryMetadataGroupFragmentStore] to modify the [HistoryMetadataGroupFragmentState]
 * through the [historyStateReducer].
 */
sealed class HistoryMetadataGroupFragmentAction : Action {
    data class UpdateHistoryItems(val items: List<History.Metadata>) : HistoryMetadataGroupFragmentAction()

    data class Select(val item: History.Metadata) : HistoryMetadataGroupFragmentAction()

    data class Deselect(val item: History.Metadata) : HistoryMetadataGroupFragmentAction()

    /**
     * Updates the set of items marked for removal from the [AppStore] to the [HistoryMetadataGroupFragmentStore], to be
     * hidden from the UI.
     */
    data class UpdatePendingDeletionItems(val pendingDeletionItems: Set<PendingDeletionHistory>) :
        HistoryMetadataGroupFragmentAction()

    object DeselectAll : HistoryMetadataGroupFragmentAction()

    data class Delete(val item: History.Metadata) : HistoryMetadataGroupFragmentAction()

    object DeleteAll : HistoryMetadataGroupFragmentAction()

    /** Updates the empty state of [HistoryMetadataGroupView]. */
    data class ChangeEmptyState(val isEmpty: Boolean) : HistoryMetadataGroupFragmentAction()
}

/**
 * The state for [HistoryMetadataGroupFragment].
 *
 * @property items The list of [History.Metadata] to display.
 * @property pendingDeletionItems The set of [PendingDeletionHistory] marked for removal.
 * @property isEmpty Whether or not the screen is empty.
 * @property selectedItems The items selected in multi-select mode.
 */
data class HistoryMetadataGroupFragmentState(
    val items: List<History.Metadata>,
    val pendingDeletionItems: Set<PendingDeletionHistory>,
    val isEmpty: Boolean,
    val selectedItems: Set<History.Metadata> = emptySet(),
) : State

/**
 * Reduces the history metadata state from the current state with the provided [action] to be performed.
 *
 * @param state The current history metadata state.
 * @param action The action to be performed on the state.
 * @return the new [HistoryMetadataGroupFragmentState] with the [action] executed.
 */
private fun historyStateReducer(
    state: HistoryMetadataGroupFragmentState,
    action: HistoryMetadataGroupFragmentAction,
): HistoryMetadataGroupFragmentState {
    return when (action) {
        is HistoryMetadataGroupFragmentAction.UpdateHistoryItems -> state.copy(items = action.items)
        is HistoryMetadataGroupFragmentAction.Select -> state.copy(selectedItems = state.selectedItems + action.item)
        is HistoryMetadataGroupFragmentAction.Deselect -> state.copy(selectedItems = state.selectedItems - action.item)
        is HistoryMetadataGroupFragmentAction.DeselectAll -> state.copy(selectedItems = emptySet())
        is HistoryMetadataGroupFragmentAction.Delete ->
            state.copy(items = state.items - action.item, selectedItems = state.selectedItems - action.item)
        is HistoryMetadataGroupFragmentAction.DeleteAll -> state.copy(items = emptyList(), selectedItems = emptySet())
        is HistoryMetadataGroupFragmentAction.UpdatePendingDeletionItems ->
            state.copy(pendingDeletionItems = action.pendingDeletionItems)
        is HistoryMetadataGroupFragmentAction.ChangeEmptyState -> state.copy(isEmpty = action.isEmpty)
    }
}
