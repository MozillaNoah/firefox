/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.middleware

import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.HistoryMetadataAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.storage.HistoryMetadataKey
import mozilla.components.concept.storage.HistoryStorage
import mozilla.components.lib.state.Middleware
import mozilla.components.support.test.middleware.CaptureActionsMiddleware
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupStore

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryMetadataGroupDeleteMiddlewareTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)

    private val historyStorage: HistoryStorage = mockk(relaxed = true)
    private val browserActions = CaptureActionsMiddleware<BrowserState, BrowserAction>()
    private val browserStore = BrowserStore(middleware = listOf(browserActions))
    private val groupActions = CaptureActionsMiddleware<HistoryMetadataGroupState, HistoryMetadataGroupAction>()
    private var groupDeletions = 0

    private val mozilla = metadata("https://mozilla.org")
    private val firefox = metadata("https://firefox.com")
    private val pocket = metadata("https://getpocket.com")

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `WHEN an item is deleted THEN it is removed from storage only after the undo delay`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.DeleteItemClicked(mozilla))
        dispatcher.scheduler.advanceTimeBy(UNDO_DELAY - 1)
        dispatcher.scheduler.runCurrent()

        coVerify(exactly = 0) { historyStorage.deleteVisitsFor(any()) }
        groupActions.assertNotDispatched(HistoryMetadataGroupAction.ItemsDeleted::class)
        assertEquals(listOf(firefox, pocket), store.state.visibleItems)

        dispatcher.scheduler.advanceTimeBy(1)
        dispatcher.scheduler.runCurrent()

        coVerify(exactly = 1) { historyStorage.deleteVisitsFor(mozilla.url) }
        coVerify(exactly = 1) { historyStorage.deleteVisitsFor(any()) }
        groupActions.assertLastAction(HistoryMetadataGroupAction.ItemsDeleted::class) {
            assertEquals(setOf(mozilla), it.items)
        }
        assertEquals(listOf(firefox, pocket), store.state.items)
        assertTrue(store.state.pendingDeletionItems.isEmpty())
        browserActions.assertNotDispatched(HistoryMetadataAction.DisbandSearchGroupAction::class)
        assertEquals(0, groupDeletions)
    }

    @Test
    fun `WHEN the deletion is undone before the undo delay THEN nothing is removed`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.DeleteItemClicked(mozilla))
        dispatcher.scheduler.advanceTimeBy(UNDO_DELAY / 2)
        store.dispatch(HistoryMetadataGroupAction.UndoDeletionClicked)
        advance()

        coVerify(exactly = 0) { historyStorage.deleteVisitsFor(any()) }
        groupActions.assertNotDispatched(HistoryMetadataGroupAction.ItemsDeleted::class)
        browserActions.assertNotDispatched(HistoryMetadataAction.DisbandSearchGroupAction::class)
        assertEquals(listOf(mozilla, firefox, pocket), store.state.visibleItems)
    }

    @Test
    fun `WHEN some selected items are deleted THEN they are removed and the group is not disbanded`() {
        val store =
            createStore(
                HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla, firefox, pocket), setOf(mozilla, pocket))
            )

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.DeleteClicked)
        advance()

        coVerify { historyStorage.deleteVisitsFor(mozilla.url) }
        coVerify { historyStorage.deleteVisitsFor(pocket.url) }
        coVerify(exactly = 0) { historyStorage.deleteVisitsFor(firefox.url) }
        groupActions.assertLastAction(HistoryMetadataGroupAction.ItemsDeleted::class) {
            assertEquals(setOf(mozilla, pocket), it.items)
        }
        assertEquals(listOf(firefox), store.state.items)
        browserActions.assertNotDispatched(HistoryMetadataAction.DisbandSearchGroupAction::class)
        assertEquals(0, groupDeletions)
    }

    @Test
    fun `WHEN all the items are selected and deleted THEN the search group is disbanded`() {
        val store =
            createStore(HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla, firefox), setOf(mozilla, firefox)))

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.DeleteClicked)
        advance()

        coVerify { historyStorage.deleteVisitsFor(mozilla.url) }
        coVerify { historyStorage.deleteVisitsFor(firefox.url) }
        assertTrue(store.state.items.isEmpty())
        browserActions.assertFirstAction(HistoryMetadataAction.DisbandSearchGroupAction::class) {
            assertEquals(SEARCH_TERM, it.searchTerm)
        }
        assertEquals(0, groupDeletions)
    }

    @Test
    fun `WHEN the remaining items are deleted one by one THEN the group is disbanded once the last one is removed`() {
        val store = createStore(HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla, firefox)))

        store.dispatch(HistoryMetadataGroupAction.DeleteItemClicked(mozilla))
        store.dispatch(HistoryMetadataGroupAction.DeleteItemClicked(firefox))
        advance()

        coVerify { historyStorage.deleteVisitsFor(mozilla.url) }
        coVerify { historyStorage.deleteVisitsFor(firefox.url) }
        assertTrue(store.state.items.isEmpty())
        browserActions.assertFirstAction(HistoryMetadataAction.DisbandSearchGroupAction::class) {
            assertEquals(SEARCH_TERM, it.searchTerm)
        }
    }

    @Test
    fun `WHEN the deletion of the group is confirmed THEN all its items are removed, it is disbanded and onGroupDeleted is called`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.DeleteAllClicked)
        store.dispatch(HistoryMetadataGroupAction.DeleteAllConfirmed)
        advance()

        coVerify { historyStorage.deleteVisitsFor(mozilla.url) }
        coVerify { historyStorage.deleteVisitsFor(firefox.url) }
        coVerify { historyStorage.deleteVisitsFor(pocket.url) }
        browserActions.assertFirstAction(HistoryMetadataAction.DisbandSearchGroupAction::class) {
            assertEquals(SEARCH_TERM, it.searchTerm)
        }
        assertEquals(1, groupDeletions)
        assertTrue(store.state.items.isEmpty())
    }

    @Test
    fun `WHEN the deletion of the group is confirmed THEN it is removed without waiting for the undo delay`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.DeleteAllConfirmed)
        dispatcher.scheduler.runCurrent()

        coVerify(exactly = 3) { historyStorage.deleteVisitsFor(any()) }
        assertEquals(1, groupDeletions)
    }

    private fun advance() = dispatcher.scheduler.advanceUntilIdle()

    private fun createStore(
        state: HistoryMetadataGroupState = HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla, firefox, pocket))
    ) =
        HistoryMetadataGroupStore(
            initialState = state,
            middleware =
                listOf<Middleware<HistoryMetadataGroupState, HistoryMetadataGroupAction>>(
                    groupActions,
                    HistoryMetadataGroupDeleteMiddleware(
                        historyStorage = historyStorage,
                        browserStore = browserStore,
                        onGroupDeleted = { groupDeletions++ },
                        undoDelay = UNDO_DELAY,
                        scope = scope,
                    ),
                ),
        )

    private fun metadata(url: String) =
        History.Metadata(
            title = url,
            url = url,
            visitedAt = 0,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(0),
            totalViewTime = 1,
            historyMetadataKey = HistoryMetadataKey(url, SEARCH_TERM, null),
        )

    private companion object {
        const val SEARCH_TERM = "mozilla"
        const val UNDO_DELAY = 1_000L
    }
}
