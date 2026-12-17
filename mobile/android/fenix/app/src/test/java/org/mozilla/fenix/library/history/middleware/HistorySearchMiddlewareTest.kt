/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import io.mockk.mockk
import mozilla.components.browser.state.action.AwesomeBarAction.EngagementFinished
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.search.SearchEngine
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.SearchState as BrowserSearchState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.support.test.middleware.CaptureActionsMiddleware
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.appstate.AppState
import org.mozilla.fenix.components.appstate.search.SearchState
import org.mozilla.fenix.components.search.HISTORY_SEARCH_ENGINE_ID
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.HistoryStore

class HistorySearchMiddlewareTest {

    private val historySearchEngine =
        SearchEngine(HISTORY_SEARCH_ENGINE_ID, "History", mockk(relaxed = true), type = SearchEngine.Type.APPLICATION)
    private val otherSearchEngine =
        SearchEngine("tabs", "Tabs", mockk(relaxed = true), type = SearchEngine.Type.APPLICATION)

    private val appActions = CaptureActionsMiddleware<AppState, AppAction>()
    private val browserActions = CaptureActionsMiddleware<BrowserState, BrowserAction>()
    private val browserStore =
        BrowserStore(
            initialState =
                BrowserState(
                    search =
                        BrowserSearchState(applicationSearchEngines = listOf(otherSearchEngine, historySearchEngine))
                ),
            middleware = listOf(browserActions),
        )
    private var clearSearchQueryCalls = 0

    private fun createStores(
        isAppSearchActive: Boolean = false,
        isSearching: Boolean = false,
    ): Pair<AppStore, HistoryStore> {
        val appStore =
            AppStore(
                initialState = AppState(searchState = SearchState.EMPTY.copy(isSearchActive = isAppSearchActive)),
                middlewares = listOf(appActions),
            )
        val historyStore =
            HistoryStore(
                initialState = HistoryState(isSearching = isSearching),
                middleware =
                    listOf(
                        HistorySearchMiddleware(
                            appStore = appStore,
                            browserStore = browserStore,
                            clearSearchQuery = { clearSearchQueryCalls++ },
                        )
                    ),
            )
        return appStore to historyStore
    }

    @Test
    fun `WHEN the search is clicked THEN the history search engine is selected and the search is started`() {
        val (appStore, historyStore) = createStores()

        historyStore.dispatch(HistoryAction.SearchClicked)

        assertTrue(historyStore.state.isSearching)
        assertTrue(appStore.state.searchState.isSearchActive)
        assertEquals(historySearchEngine, appStore.state.searchState.selectedSearchEngine?.searchEngine)
        assertEquals(false, appStore.state.searchState.selectedSearchEngine?.isUserSelected)
        appActions.assertFirstAction(AppAction.SearchAction.SearchStarted::class)
    }

    @Test
    fun `GIVEN the search is already active WHEN the search is clicked THEN the search is not started again`() {
        val (appStore, historyStore) = createStores(isAppSearchActive = true, isSearching = true)
        appActions.reset()

        historyStore.dispatch(HistoryAction.SearchClicked)

        appActions.assertNoActionDispatched()
        assertTrue(appStore.state.searchState.isSearchActive)
        assertEquals(null, appStore.state.searchState.selectedSearchEngine)
    }

    @Test
    fun `WHEN the search is dismissed THEN the search is ended, the query cleared and the engagement abandoned`() {
        val (appStore, historyStore) = createStores(isAppSearchActive = true, isSearching = true)

        historyStore.dispatch(HistoryAction.SearchDismissed)

        assertFalse(historyStore.state.isSearching)
        assertFalse(appStore.state.searchState.isSearchActive)
        appActions.assertFirstAction(AppAction.SearchAction.SearchEnded::class)
        assertEquals(1, clearSearchQueryCalls)
        browserActions.assertFirstAction(EngagementFinished::class) { assertTrue(it.abandoned) }
    }

    @Test
    fun `GIVEN the search is active WHEN the screen is created while not searching THEN the search is restored`() {
        val (appStore, historyStore) = createStores(isAppSearchActive = true, isSearching = false)

        assertTrue(historyStore.state.isSearching)
        assertTrue(appStore.state.searchState.isSearchActive)
        appActions.assertNoActionDispatched()
        assertEquals(0, clearSearchQueryCalls)
    }

    @Test
    fun `GIVEN the search is not active WHEN the screen is created while searching THEN the search is dismissed`() {
        val (appStore, historyStore) = createStores(isAppSearchActive = false, isSearching = true)

        assertFalse(historyStore.state.isSearching)
        assertFalse(appStore.state.searchState.isSearchActive)
        assertEquals(1, clearSearchQueryCalls)
        browserActions.assertFirstAction(EngagementFinished::class) { assertTrue(it.abandoned) }
    }

    @Test
    fun `GIVEN the search state matches WHEN the screen is created THEN the search is unchanged`() {
        val (appStore, historyStore) = createStores(isAppSearchActive = false, isSearching = false)

        assertFalse(historyStore.state.isSearching)
        assertFalse(appStore.state.searchState.isSearchActive)
        appActions.assertNoActionDispatched()
        browserActions.assertNotDispatched(EngagementFinished::class)
        assertEquals(0, clearSearchQueryCalls)
    }
}
