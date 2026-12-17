/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history

import mozilla.components.compose.browser.toolbar.store.BrowserToolbarAction.EnterEditMode
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarAction.ExitEditMode
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarState
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarStore
import mozilla.components.compose.browser.toolbar.store.Mode
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryAction.SearchDismissed
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.HistoryStore
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BrowserToolbarSyncToHistoryMiddlewareTest {
    private val historyActions = mutableListOf<HistoryAction>()
    private val recordActionsMiddleware =
        object : Middleware<HistoryState, HistoryAction> {
            override fun invoke(
                store: Store<HistoryState, HistoryAction>,
                next: (HistoryAction) -> Unit,
                action: HistoryAction,
            ) {
                historyActions.add(action)
                next(action)
            }
        }

    private fun createStores(isSearching: Boolean): Pair<HistoryStore, BrowserToolbarStore> {
        val historyStore =
            HistoryStore(
                initialState = HistoryState(isSearching = isSearching),
                middleware = listOf(recordActionsMiddleware),
            )
        historyActions.clear()
        val toolbarStore =
            BrowserToolbarStore(
                initialState = BrowserToolbarState(mode = Mode.EDIT),
                middleware = listOf(BrowserToolbarSyncToHistoryMiddleware(historyStore)),
            )
        return historyStore to toolbarStore
    }

    @Test
    fun `GIVEN in the process of searching in history WHEN the toolbar exits search mode THEN the search is dismissed`() {
        val (historyStore, toolbarStore) = createStores(isSearching = true)

        toolbarStore.dispatch(ExitEditMode)

        assertEquals(listOf<HistoryAction>(SearchDismissed), historyActions)
        assertFalse(historyStore.state.isSearching)
    }

    @Test
    fun `GIVEN not in the process of searching in history WHEN the toolbar exits search mode THEN the search mode is not changed`() {
        val (historyStore, toolbarStore) = createStores(isSearching = false)

        toolbarStore.dispatch(ExitEditMode)

        assertTrue(historyActions.isEmpty())
        assertFalse(historyStore.state.isSearching)
    }

    @Test
    fun `GIVEN in the process of searching in history WHEN the toolbar enters search mode THEN the search mode is not changed`() {
        val (historyStore, toolbarStore) = createStores(isSearching = true)

        toolbarStore.dispatch(EnterEditMode(false))

        assertTrue(historyActions.isEmpty())
        assertTrue(historyStore.state.isSearching)
    }
}
