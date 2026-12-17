/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.store

import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.support.test.middleware.CaptureActionsMiddleware
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentlyClosedStoreTest {

    private val mozilla = TabState(id = "mozilla", url = "https://mozilla.org", title = "Mozilla")
    private val firefox = TabState(id = "firefox", url = "https://firefox.com", title = "Firefox")
    private val pocket = TabState(id = "pocket", url = "https://getpocket.com", title = "Pocket")
    private val initial = RecentlyClosedState(items = listOf(mozilla, firefox, pocket))

    @Test
    fun `GIVEN nothing is selected THEN selection mode is inactive`() {
        assertFalse(initial.isInSelectionMode)
        assertTrue(initial.copy(selectedTabs = setOf(mozilla)).isInSelectionMode)
    }

    @Test
    fun `WHEN the items change THEN they are replaced and the selection keeps only the remaining items`() {
        val selecting = initial.copy(selectedTabs = setOf(mozilla, firefox))

        val state = recentlyClosedReducer(selecting, RecentlyClosedAction.ItemsChanged(listOf(firefox, pocket)))

        assertEquals(listOf(firefox, pocket), state.items)
        assertEquals(setOf(firefox), state.selectedTabs)
    }

    @Test
    fun `GIVEN the selected items are all removed WHEN the items change THEN selection mode is left`() {
        val selecting = initial.copy(selectedTabs = setOf(mozilla))

        val state = recentlyClosedReducer(selecting, RecentlyClosedAction.ItemsChanged(listOf(pocket)))

        assertTrue(state.selectedTabs.isEmpty())
        assertFalse(state.isInSelectionMode)
    }

    @Test
    fun `GIVEN not in selection mode WHEN an item is clicked THEN the state is unchanged`() {
        val state = recentlyClosedReducer(initial, RecentlyClosedAction.ItemClicked(mozilla))

        assertSame(initial, state)
    }

    @Test
    fun `GIVEN in selection mode WHEN items are clicked THEN their selection is toggled`() {
        val selecting = initial.copy(selectedTabs = setOf(mozilla))

        val added = recentlyClosedReducer(selecting, RecentlyClosedAction.ItemClicked(firefox))
        assertEquals(setOf(mozilla, firefox), added.selectedTabs)

        val removed = recentlyClosedReducer(added, RecentlyClosedAction.ItemClicked(mozilla))
        assertEquals(setOf(firefox), removed.selectedTabs)

        val none = recentlyClosedReducer(removed, RecentlyClosedAction.ItemClicked(firefox))
        assertTrue(none.selectedTabs.isEmpty())
        assertFalse(none.isInSelectionMode)
    }

    @Test
    fun `WHEN an item is long clicked THEN it is selected`() {
        val state = recentlyClosedReducer(initial, RecentlyClosedAction.ItemLongClicked(mozilla))
        assertEquals(setOf(mozilla), state.selectedTabs)
        assertTrue(state.isInSelectionMode)

        val again = recentlyClosedReducer(state, RecentlyClosedAction.ItemLongClicked(mozilla))
        assertEquals(setOf(mozilla), again.selectedTabs)

        val other = recentlyClosedReducer(again, RecentlyClosedAction.ItemLongClicked(firefox))
        assertEquals(setOf(mozilla, firefox), other.selectedTabs)
    }

    @Test
    fun `WHEN actions leaving selection mode are dispatched THEN the selection is cleared`() {
        val selecting = initial.copy(selectedTabs = setOf(mozilla, firefox))

        listOf(
                RecentlyClosedAction.NavigationIconClicked,
                RecentlyClosedAction.BackPressed,
                RecentlyClosedAction.SelectionAction.ShareClicked,
                RecentlyClosedAction.SelectionAction.OpenInNormalTabsClicked,
                RecentlyClosedAction.SelectionAction.DeleteClicked,
                RecentlyClosedAction.PrivateBrowsingAuthorized,
            )
            .forEach { action ->
                val state = recentlyClosedReducer(selecting, action)
                assertTrue("$action should clear the selection", state.selectedTabs.isEmpty())
                assertFalse(state.isInSelectionMode)
                assertEquals(selecting.items, state.items)
            }
    }

    @Test
    fun `WHEN the selection is opened in private tabs THEN the selection is kept until authorized`() {
        val selecting = initial.copy(selectedTabs = setOf(mozilla))

        val state = recentlyClosedReducer(selecting, RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked)

        assertSame(selecting, state)
    }

    @Test
    fun `WHEN actions handled by middlewares only are dispatched THEN the state is unchanged`() {
        val selecting = initial.copy(selectedTabs = setOf(mozilla))

        listOf(
                RecentlyClosedAction.Init,
                RecentlyClosedAction.DeleteItemClicked(firefox),
                RecentlyClosedAction.ShowFullHistoryClicked,
                RecentlyClosedAction.CloseClicked,
            )
            .forEach { action ->
                assertSame("$action should not change the state", selecting, recentlyClosedReducer(selecting, action))
            }
    }

    @Test
    fun `WHEN the store dispatches actions THEN the reducer is applied`() {
        val store = RecentlyClosedStore(initial)

        store.dispatch(RecentlyClosedAction.ItemLongClicked(firefox))
        store.dispatch(RecentlyClosedAction.ItemClicked(pocket))

        assertEquals(setOf(firefox, pocket), store.state.selectedTabs)

        store.dispatch(RecentlyClosedAction.BackPressed)

        assertFalse(store.state.isInSelectionMode)
    }

    @Test
    fun `WHEN the store is created THEN Init is dispatched`() {
        val actions = CaptureActionsMiddleware<RecentlyClosedState, RecentlyClosedAction>()

        RecentlyClosedStore(middleware = listOf(actions))

        actions.assertFirstAction(RecentlyClosedAction.Init::class)
    }
}
