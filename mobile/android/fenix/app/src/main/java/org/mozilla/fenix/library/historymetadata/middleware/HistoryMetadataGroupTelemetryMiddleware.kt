/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.middleware

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import mozilla.telemetry.glean.private.NoExtras
import org.mozilla.fenix.GleanMetrics.History as GleanHistory
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState

/** A [Middleware] recording telemetry for the [HistoryMetadataGroupAction]s of the search group screen. */
class HistoryMetadataGroupTelemetryMiddleware : Middleware<HistoryMetadataGroupState, HistoryMetadataGroupAction> {

    override fun invoke(
        store: Store<HistoryMetadataGroupState, HistoryMetadataGroupAction>,
        next: (HistoryMetadataGroupAction) -> Unit,
        action: HistoryMetadataGroupAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is HistoryMetadataGroupAction.ItemClicked ->
                if (!preReductionState.isInSelectionMode) {
                    GleanHistory.searchTermGroupOpenTab.record(NoExtras())
                }
            is HistoryMetadataGroupAction.ItemsDeleted ->
                repeat(action.items.size) { GleanHistory.searchTermGroupRemoveTab.record(NoExtras()) }
            is HistoryMetadataGroupAction.DeleteAllConfirmed -> GleanHistory.searchTermGroupRemoveAll.record(NoExtras())
            else -> Unit
        }
    }
}
