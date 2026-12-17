/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.middleware

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import mozilla.telemetry.glean.private.NoExtras
import org.mozilla.fenix.GleanMetrics.RecentlyClosedTabs
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState

/** A [Middleware] recording telemetry for the [RecentlyClosedAction]s of the Recently closed tabs screen. */
class RecentlyClosedTelemetryMiddleware : Middleware<RecentlyClosedState, RecentlyClosedAction> {

    override fun invoke(
        store: Store<RecentlyClosedState, RecentlyClosedAction>,
        next: (RecentlyClosedAction) -> Unit,
        action: RecentlyClosedAction,
    ) {
        val wasInSelectionMode = store.state.isInSelectionMode
        next(action)
        val isInSelectionMode = store.state.isInSelectionMode

        recordAction(action, wasInSelectionMode)

        // Leaving multi-select mode by opening, sharing or deleting tabs is recorded by the action itself.
        if (!wasInSelectionMode && isInSelectionMode) {
            RecentlyClosedTabs.enterMultiselect.record(NoExtras())
        } else if (wasInSelectionMode && !isInSelectionMode && action.exitsSelectionMode()) {
            RecentlyClosedTabs.exitMultiselect.record(NoExtras())
        }
    }

    private fun recordAction(action: RecentlyClosedAction, wasInSelectionMode: Boolean) {
        when (action) {
            is RecentlyClosedAction.ItemClicked ->
                if (!wasInSelectionMode) {
                    RecentlyClosedTabs.openTab.record(NoExtras())
                }
            is RecentlyClosedAction.DeleteItemClicked -> RecentlyClosedTabs.deleteTab.record(NoExtras())
            is RecentlyClosedAction.ShowFullHistoryClicked -> RecentlyClosedTabs.showFullHistory.record(NoExtras())
            is RecentlyClosedAction.CloseClicked -> RecentlyClosedTabs.menuClose.record(NoExtras())
            is RecentlyClosedAction.NavigationIconClicked,
            is RecentlyClosedAction.BackPressed ->
                if (!wasInSelectionMode) {
                    RecentlyClosedTabs.closed.record(NoExtras())
                }
            is RecentlyClosedAction.SelectionAction.ShareClicked -> RecentlyClosedTabs.menuShare.record(NoExtras())
            is RecentlyClosedAction.SelectionAction.OpenInNormalTabsClicked ->
                RecentlyClosedTabs.menuOpenInNormalTab.record(NoExtras())
            is RecentlyClosedAction.PrivateBrowsingAuthorized ->
                if (wasInSelectionMode) {
                    RecentlyClosedTabs.menuOpenInPrivateTab.record(NoExtras())
                }
            is RecentlyClosedAction.SelectionAction.DeleteClicked -> RecentlyClosedTabs.menuDelete.record(NoExtras())
            else -> Unit
        }
    }

    private fun RecentlyClosedAction.exitsSelectionMode() =
        this is RecentlyClosedAction.ItemClicked ||
            this is RecentlyClosedAction.BackPressed ||
            this is RecentlyClosedAction.NavigationIconClicked
}
