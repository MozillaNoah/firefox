/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import mozilla.components.browser.state.action.AwesomeBarAction.EngagementFinished
import mozilla.components.browser.state.state.searchEngines
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.search.HISTORY_SEARCH_ENGINE_ID
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState

/**
 * [Middleware] starting and ending the app wide search when the history search is shown and dismissed.
 *
 * @param appStore The [AppStore] holding the app wide search state.
 * @param browserStore The [BrowserStore] holding the search engines.
 * @param clearSearchQuery Clears the query of the search toolbar.
 */
class HistorySearchMiddleware(
    private val appStore: AppStore,
    private val browserStore: BrowserStore,
    private val clearSearchQuery: () -> Unit,
) : Middleware<HistoryState, HistoryAction> {

    override fun invoke(
        store: Store<HistoryState, HistoryAction>,
        next: (HistoryAction) -> Unit,
        action: HistoryAction,
    ) {
        next(action)

        when (action) {
            is HistoryAction.Init -> {
                // The search may have started or ended while the screen was not shown.
                val isSearchActive = appStore.state.searchState.isSearchActive
                if (isSearchActive && !store.state.isSearching) {
                    store.dispatch(HistoryAction.SearchClicked)
                } else if (!isSearchActive && store.state.isSearching) {
                    store.dispatch(HistoryAction.SearchDismissed)
                }
            }
            is HistoryAction.SearchClicked -> startSearch()
            is HistoryAction.SearchDismissed -> endSearch()
            else -> Unit
        }
    }

    private fun startSearch() {
        if (appStore.state.searchState.isSearchActive) return

        browserStore.state.search.searchEngines
            .firstOrNull { it.id == HISTORY_SEARCH_ENGINE_ID }
            ?.let { appStore.dispatch(AppAction.SearchAction.SearchEngineSelected(it, false)) }
        appStore.dispatch(AppAction.SearchAction.SearchStarted())
    }

    private fun endSearch() {
        appStore.dispatch(AppAction.SearchAction.SearchEnded)
        clearSearchQuery()
        browserStore.dispatch(EngagementFinished(abandoned = true))
    }
}
