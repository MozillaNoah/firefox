/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.store

import mozilla.components.lib.state.Action
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.RemoveTimeFrame

/** Actions dispatched to the [HistoryStore]. */
sealed interface HistoryAction : Action {

    /** The [HistoryStore] has been created. */
    data object Init : HistoryAction

    /** The end of the loaded history list has been reached. */
    data object LoadMoreRequested : HistoryAction

    /** The loading of history items from storage has started. */
    data object LoadStarted : HistoryAction

    /**
     * History items have been loaded from storage.
     *
     * @property items The loaded items.
     * @property nextOffset The storage offset of the next page to load.
     * @property isEndReached Whether all the history has been loaded.
     * @property replace Whether [items] replace the loaded items instead of being added to them.
     */
    data class ItemsLoaded(
        val items: List<History>,
        val nextOffset: Int,
        val isEndReached: Boolean,
        val replace: Boolean,
    ) : HistoryAction

    /** The user pulled to refresh the history list. */
    data object RefreshRequested : HistoryAction

    /** The history has been synced and reloaded after a [RefreshRequested]. */
    data object RefreshFinished : HistoryAction

    /** The number of recently closed tabs changed to [count]. */
    data class RecentlyClosedTabsCountChanged(val count: Int) : HistoryAction

    /** The user clicked on a history [item]. */
    data class ItemClicked(val item: History) : HistoryAction

    /** The user long clicked on a history [item]. */
    data class ItemLongClicked(val item: History) : HistoryAction

    /** The user clicked on the delete button of a history [item]. */
    data class DeleteItemClicked(val item: History) : HistoryAction

    /** The user clicked on the recently closed tabs entry. */
    data object RecentlyClosedClicked : HistoryAction

    /** The user clicked on the navigation icon of the toolbar. */
    data object NavigationIconClicked : HistoryAction

    /** The user pressed back while in multi-select mode. */
    data object BackPressed : HistoryAction

    /** The user clicked on the search icon of the toolbar. */
    data object SearchClicked : HistoryAction

    /** The history search has been dismissed. */
    data object SearchDismissed : HistoryAction

    /** The user clicked on the "Delete history" icon of the toolbar. */
    data object DeleteHistoryClicked : HistoryAction

    /** The user dismissed the dialog asking which time range of history to delete. */
    data object DeleteHistoryDialogDismissed : HistoryAction

    /**
     * The user confirmed deleting the history of [timeFrame].
     *
     * @property timeFrame The time range of history to delete, or null to delete everything.
     */
    data class DeleteTimeRangeConfirmed(val timeFrame: RemoveTimeFrame?) : HistoryAction

    /** The removal of history from storage has started. */
    data object DeletionStarted : HistoryAction

    /** The removal of history from storage has finished. */
    data object DeletionFinished : HistoryAction

    /** Actions of the toolbar in multi-select mode. */
    sealed interface SelectionAction : HistoryAction {
        /** The user clicked on the share icon. */
        data object ShareClicked : SelectionAction

        /** The user clicked on "Open in new tab". */
        data object OpenInNormalTabsClicked : SelectionAction

        /** The user clicked on "Open in private tab". */
        data object OpenInPrivateTabsClicked : SelectionAction

        /** The user clicked on "Delete". */
        data object DeleteClicked : SelectionAction
    }

    /** The user has been authorized to access private browsing after an [SelectionAction.OpenInPrivateTabsClicked]. */
    data object PrivateBrowsingAuthorized : HistoryAction
}
