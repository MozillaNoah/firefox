/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.middleware

import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import mozilla.components.browser.state.action.RecentlyClosedAction as BrowserRecentlyClosedAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.recover.RecoverableTab
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.browser.state.store.BrowserStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedStore

class RecentlyClosedDataMiddlewareTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)

    private val mozilla = TabState(id = "mozilla", url = "https://mozilla.org", title = "Mozilla")
    private val firefox = TabState(id = "firefox", url = "https://firefox.com", title = "Firefox")
    private val pocket = TabState(id = "pocket", url = "https://getpocket.com", title = "Pocket")

    private val browserStore = BrowserStore(BrowserState(closedTabs = listOf(mozilla, firefox, pocket)))

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `WHEN the store is created THEN the items are the closed tabs of the browser store`() {
        val store = createStore()
        advance()

        assertEquals(listOf(mozilla, firefox, pocket), store.state.items)
    }

    @Test
    fun `WHEN the closed tabs of the browser store change THEN the items are updated`() {
        val store = createStore()
        advance()

        val added = TabState(id = "new", url = "https://example.org")
        browserStore.dispatch(
            BrowserRecentlyClosedAction.AddClosedTabsAction(
                listOf(RecoverableTab(engineSessionState = null, state = added))
            )
        )
        advance()

        assertEquals(listOf(mozilla, firefox, pocket, added), store.state.items)

        browserStore.dispatch(BrowserRecentlyClosedAction.RemoveAllClosedTabAction)
        advance()

        assertTrue(store.state.items.isEmpty())
    }

    @Test
    fun `GIVEN selected items WHEN the closed tabs of the browser store change THEN the removed items are deselected`() {
        val store = createStore()
        advance()
        store.dispatch(RecentlyClosedAction.ItemLongClicked(mozilla))
        store.dispatch(RecentlyClosedAction.ItemClicked(firefox))

        browserStore.dispatch(BrowserRecentlyClosedAction.RemoveClosedTabAction(mozilla))
        advance()

        assertEquals(setOf(firefox), store.state.selectedTabs)
    }

    @Test
    fun `WHEN the delete icon of an item is clicked THEN it is removed from the closed tabs`() {
        val store = createStore()
        advance()

        store.dispatch(RecentlyClosedAction.DeleteItemClicked(firefox))
        advance()

        assertEquals(listOf(mozilla, pocket), browserStore.state.closedTabs)
        assertEquals(listOf(mozilla, pocket), store.state.items)
    }

    @Test
    fun `WHEN the selection is deleted THEN the selected tabs are removed from the closed tabs`() {
        val store = createStore()
        advance()
        store.dispatch(RecentlyClosedAction.ItemLongClicked(mozilla))
        store.dispatch(RecentlyClosedAction.ItemClicked(pocket))

        store.dispatch(RecentlyClosedAction.SelectionAction.DeleteClicked)
        advance()

        assertEquals(listOf(firefox), browserStore.state.closedTabs)
        assertEquals(listOf(firefox), store.state.items)
        assertTrue(store.state.selectedTabs.isEmpty())
    }

    @Test
    fun `WHEN other actions are dispatched THEN the closed tabs are unchanged`() {
        val store = createStore()
        advance()

        store.dispatch(RecentlyClosedAction.ItemLongClicked(mozilla))
        store.dispatch(RecentlyClosedAction.SelectionAction.ShareClicked)
        store.dispatch(RecentlyClosedAction.ItemClicked(firefox))
        store.dispatch(RecentlyClosedAction.BackPressed)
        advance()

        assertEquals(listOf(mozilla, firefox, pocket), browserStore.state.closedTabs)
    }

    private fun advance() = dispatcher.scheduler.advanceUntilIdle()

    private fun createStore(state: RecentlyClosedState = RecentlyClosedState()) =
        RecentlyClosedStore(
            initialState = state,
            middleware = listOf(RecentlyClosedDataMiddleware(browserStore = browserStore, scope = scope)),
        )
}
