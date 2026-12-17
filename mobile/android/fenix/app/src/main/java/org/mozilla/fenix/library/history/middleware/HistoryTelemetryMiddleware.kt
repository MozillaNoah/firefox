/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import mozilla.telemetry.glean.private.NoExtras
import org.mozilla.fenix.GleanMetrics.History as GleanHistory
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.RemoveTimeFrame
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState

/**
 * A [Middleware] for recording telemetry based on the [HistoryAction]s dispatched to the History screen.
 *
 * @param isInPrivateMode Whether the app is currently in private browsing mode.
 */
class HistoryTelemetryMiddleware(private val isInPrivateMode: () -> Boolean) : Middleware<HistoryState, HistoryAction> {

    override fun invoke(
        store: Store<HistoryState, HistoryAction>,
        next: (HistoryAction) -> Unit,
        action: HistoryAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is HistoryAction.ItemClicked ->
                if (!preReductionState.isInSelectionMode) {
                    recordItemOpened(action.item)
                }
            is HistoryAction.DeleteItemClicked -> GleanHistory.removed.record(NoExtras())
            is HistoryAction.SelectionAction.DeleteClicked ->
                repeat(preReductionState.selectedItems.size) { GleanHistory.removed.record(NoExtras()) }
            is HistoryAction.SelectionAction.ShareClicked -> GleanHistory.shared.record(NoExtras())
            is HistoryAction.SelectionAction.OpenInNormalTabsClicked ->
                repeat(preReductionState.selectedPages.size) { GleanHistory.openedItemsInNewTabs.record(NoExtras()) }
            is HistoryAction.PrivateBrowsingAuthorized ->
                repeat(preReductionState.selectedPages.size) { GleanHistory.openedItemsInNewTabs.record(NoExtras()) }
            is HistoryAction.DeleteHistoryClicked -> GleanHistory.removePromptOpened.record(NoExtras())
            is HistoryAction.DeleteHistoryDialogDismissed -> GleanHistory.removePromptCancelled.record(NoExtras())
            is HistoryAction.DeleteTimeRangeConfirmed ->
                when (action.timeFrame) {
                    RemoveTimeFrame.LastHour -> GleanHistory.removedLastHour.record(NoExtras())
                    RemoveTimeFrame.TodayAndYesterday -> GleanHistory.removedTodayAndYesterday.record(NoExtras())
                    null -> GleanHistory.removedAll.record(NoExtras())
                }
            else -> Unit
        }
    }

    private fun recordItemOpened(item: History) {
        when (item) {
            is History.Regular ->
                GleanHistory.openedItem.record(
                    GleanHistory.OpenedItemExtra(
                        isRemote = item.isRemote,
                        timeGroup = item.historyTimeGroup.toIsoDateString(),
                        isPrivate = isInPrivateMode(),
                    )
                )
            is History.Group -> GleanHistory.searchTermGroupTapped.record(NoExtras())
            is History.Metadata -> Unit
        }
    }
}
