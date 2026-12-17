/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.store

import mozilla.components.lib.state.Action
import org.mozilla.fenix.library.history.History

/** Actions dispatched to the [HistoryMetadataGroupStore]. */
sealed interface HistoryMetadataGroupAction : Action {

    /** The user clicked on a history [item]. */
    data class ItemClicked(val item: History.Metadata) : HistoryMetadataGroupAction

    /** The user long clicked on a history [item]. */
    data class ItemLongClicked(val item: History.Metadata) : HistoryMetadataGroupAction

    /** The user clicked on the delete button of a history [item]. */
    data class DeleteItemClicked(val item: History.Metadata) : HistoryMetadataGroupAction

    /** The user clicked on the navigation icon of the toolbar. */
    data object NavigationIconClicked : HistoryMetadataGroupAction

    /** The user pressed back while in multi-select mode. */
    data object BackPressed : HistoryMetadataGroupAction

    /** The user clicked on the "Delete history" icon of the toolbar. */
    data object DeleteAllClicked : HistoryMetadataGroupAction

    /** The user dismissed the dialog confirming the deletion of the whole group. */
    data object DeleteAllDialogDismissed : HistoryMetadataGroupAction

    /** The user confirmed the deletion of the whole group. */
    data object DeleteAllConfirmed : HistoryMetadataGroupAction

    /** The user undid the deletion of the items of the [HistoryMetadataGroupState.Snackbar.UndoDeletion] snackbar. */
    data object UndoDeletionClicked : HistoryMetadataGroupAction

    /** The snackbar has been dismissed. */
    data object SnackbarDismissed : HistoryMetadataGroupAction

    /** The pending deletion of [items] has been committed to storage. */
    data class ItemsDeleted(val items: Set<History.Metadata>) : HistoryMetadataGroupAction

    /** Actions of the toolbar in multi-select mode. */
    sealed interface SelectionAction : HistoryMetadataGroupAction {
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
    data object PrivateBrowsingAuthorized : HistoryMetadataGroupAction
}
