/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.middleware

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mozilla.components.browser.state.action.RecentlyClosedAction.RemoveClosedTabAction
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import mozilla.components.lib.state.ext.flow
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState

/**
 * [Middleware] keeping the recently closed tabs in sync with the [BrowserStore] and removing them from it.
 *
 * @param browserStore The [BrowserStore] holding the recently closed tabs.
 * @param scope The [CoroutineScope] the recently closed tabs are observed in.
 */
class RecentlyClosedDataMiddleware(
    private val browserStore: BrowserStore,
    private val scope: CoroutineScope,
) : Middleware<RecentlyClosedState, RecentlyClosedAction> {

    override fun invoke(
        store: Store<RecentlyClosedState, RecentlyClosedAction>,
        next: (RecentlyClosedAction) -> Unit,
        action: RecentlyClosedAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is RecentlyClosedAction.Init ->
                scope.launch {
                    browserStore
                        .flow()
                        .map { it.closedTabs }
                        .distinctUntilChanged()
                        .collect { store.dispatch(RecentlyClosedAction.ItemsChanged(it)) }
                }
            is RecentlyClosedAction.DeleteItemClicked -> browserStore.dispatch(RemoveClosedTabAction(action.tab))
            is RecentlyClosedAction.SelectionAction.DeleteClicked ->
                preReductionState.selectedTabs.forEach { browserStore.dispatch(RemoveClosedTabAction(it)) }
            else -> Unit
        }
    }
}
