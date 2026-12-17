/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.store

import mozilla.components.lib.state.State
import org.mozilla.fenix.library.history.History

/**
 * The state of the screen showing the history items of a search group.
 *
 * @property searchTerm The search term of the group, used as the title of the screen.
 * @property items The history items of the group.
 * @property selectedItems The items selected in multi-select mode. Multi-select mode is active when not empty.
 * @property pendingDeletionItems The items being deleted, hidden while their deletion can be undone.
 * @property isDeleteAllDialogVisible Whether the dialog confirming the deletion of the whole group is shown.
 * @property snackbar The snackbar shown on the screen.
 */
data class HistoryMetadataGroupState(
    val searchTerm: String,
    val items: List<History.Metadata>,
    val selectedItems: Set<History.Metadata> = emptySet(),
    val pendingDeletionItems: Set<History.Metadata> = emptySet(),
    val isDeleteAllDialogVisible: Boolean = false,
    val snackbar: Snackbar = Snackbar.None,
) : State {

    /** A snackbar shown on the search group screen. */
    sealed interface Snackbar {
        /** No snackbar is shown. */
        data object None : Snackbar

        /** The deletion of [items] can be undone. */
        data class UndoDeletion(val items: Set<History.Metadata>) : Snackbar
    }

    /** The items shown in the list: all the items except the ones being deleted. */
    val visibleItems: List<History.Metadata>
        get() = items.filterNot { it in pendingDeletionItems }

    /** Whether multi-select mode is active. */
    val isInSelectionMode: Boolean
        get() = selectedItems.isNotEmpty()
}
