/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.action.HistoryMetadataAction
import mozilla.components.browser.state.action.RecentlyClosedAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.recover.RecoverableTab
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.storage.HistoryMetadataKey
import mozilla.components.concept.storage.HistoryStorage
import mozilla.components.support.test.middleware.CaptureActionsMiddleware
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.components.history.HistoryDB
import org.mozilla.fenix.components.history.PagedHistoryProvider
import org.mozilla.fenix.components.history.toHistory
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.RemoveTimeFrame
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.HistoryStore

class HistoryDataMiddlewareTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)

    private val historyProvider = FakePagedHistoryProvider()
    private val historyStorage: HistoryStorage = mockk(relaxed = true)
    private val browserActions = CaptureActionsMiddleware<BrowserState, BrowserAction>()
    private var browserStore = createBrowserStore()
    private var syncCount = 0
    private var onSync: () -> Unit = {}

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `WHEN the store is created THEN the first page is loaded`() {
        historyProvider.history = regulars(3)

        val store = createStore()
        assertTrue(store.state.pagination.isLoading)
        advance()

        assertEquals(historyProvider.history.take(2).map { it.toHistory() }, store.state.items)
        assertEquals(
            HistoryState.Pagination(nextOffset = 2, isLoading = false, isEndReached = false),
            store.state.pagination,
        )
        assertEquals(listOf(0 to 2), historyProvider.requests)
    }

    @Test
    fun `GIVEN items are already loaded WHEN the store is created THEN all the loaded items are reloaded`() {
        historyProvider.history = regulars(5)
        val loaded = historyProvider.history.take(4).map { it.toHistory() }

        val store = createStore(HistoryState(items = loaded, pagination = HistoryState.Pagination(nextOffset = 4)))
        advance()

        assertEquals(listOf(0 to 4), historyProvider.requests)
        assertEquals(loaded, store.state.items)
        assertEquals(4, store.state.pagination.nextOffset)
    }

    @Test
    fun `WHEN more items are requested THEN the next page is appended until the end is reached`() {
        historyProvider.history = regulars(3)
        val store = createStore()
        advance()

        store.dispatch(HistoryAction.LoadMoreRequested)
        advance()

        assertEquals(historyProvider.history.map { it.toHistory() }, store.state.items)
        assertEquals(
            HistoryState.Pagination(nextOffset = 4, isLoading = false, isEndReached = false),
            store.state.pagination,
        )

        store.dispatch(HistoryAction.LoadMoreRequested)
        advance()

        assertEquals(3, store.state.items.size)
        assertEquals(
            HistoryState.Pagination(nextOffset = 6, isLoading = false, isEndReached = true),
            store.state.pagination,
        )

        store.dispatch(HistoryAction.LoadMoreRequested)
        advance()

        assertEquals(listOf(0 to 2, 2 to 2, 4 to 2), historyProvider.requests)
    }

    @Test
    fun `GIVEN a page is loading WHEN more items are requested THEN no other page is loaded`() {
        historyProvider.history = regulars(5)
        val store = createStore()

        store.dispatch(HistoryAction.LoadMoreRequested)
        advance()

        assertEquals(listOf(0 to 2), historyProvider.requests)
        assertEquals(2, store.state.items.size)
    }

    @Test
    fun `GIVEN there is no history WHEN the store is created THEN the end is reached and the list is empty`() {
        val store = createStore()
        advance()

        assertTrue(store.state.items.isEmpty())
        assertTrue(store.state.pagination.isEndReached)
        assertTrue(store.state.isEmpty)
    }

    @Test
    fun `WHEN a refresh is requested THEN the history is synced and reloaded`() {
        historyProvider.history = regulars(3)
        val store = createStore()
        advance()
        val synced = regular("https://synced.org", visitedAt = 10_000)
        onSync = { historyProvider.history = listOf(synced) + historyProvider.history }

        store.dispatch(HistoryAction.RefreshRequested)
        assertTrue(store.state.isRefreshing)
        advance()

        assertEquals(1, syncCount)
        assertFalse(store.state.isRefreshing)
        assertEquals(historyProvider.history.take(2).map { it.toHistory() }, store.state.items)
        assertEquals(synced.toHistory(), store.state.items.first())
        assertEquals(listOf(0 to 2, 0 to 2), historyProvider.requests)
    }

    @Test
    fun `WHEN the delete button of a regular item is clicked THEN its visits are deleted and the history reloaded`() {
        historyProvider.history = regulars(3)
        coEvery { historyStorage.deleteVisitsFor(any()) } answers
            {
                val url = firstArg<String>()
                historyProvider.history = historyProvider.history.filterNot { it is HistoryDB.Regular && it.url == url }
            }
        val store = createStore()
        advance()
        val deleted = store.state.items.first() as History.Regular

        store.dispatch(HistoryAction.DeleteItemClicked(deleted))
        assertTrue(store.state.isDeletingItems)
        advance()

        coVerify(exactly = 1) { historyStorage.deleteVisitsFor(deleted.url) }
        assertFalse(store.state.isDeletingItems)
        assertEquals(historyProvider.history.take(2).map { it.toHistory() }, store.state.items)
        assertFalse(store.state.items.contains(deleted))
        assertEquals(listOf(0 to 2, 0 to 2), historyProvider.requests)
    }

    @Test
    fun `WHEN the delete button of a group is clicked THEN the group is deleted and disbanded`() {
        historyProvider.history = listOf(groupDB()) + regulars(1)
        val store = createStore()
        advance()
        val groupItem = store.state.items.first() as History.Group

        store.dispatch(HistoryAction.DeleteItemClicked(groupItem))
        advance()

        assertEquals(listOf(groupItem), historyProvider.deletedGroups)
        browserActions.assertFirstAction(HistoryMetadataAction.DisbandSearchGroupAction::class) {
            assertEquals(SEARCH_TERM, it.searchTerm)
        }
        coVerify(exactly = 0) { historyStorage.deleteVisitsFor(any()) }
        assertFalse(store.state.items.contains(groupItem))
        assertFalse(store.state.isDeletingItems)
    }

    @Test
    fun `WHEN the selected items are deleted THEN all of them are deleted`() {
        historyProvider.history = listOf(groupDB()) + regulars(3)
        val store = createStore()
        advance()
        store.dispatch(HistoryAction.LoadMoreRequested)
        advance()
        val (group, first, second) = store.state.items
        store.dispatch(HistoryAction.ItemLongClicked(group))
        store.dispatch(HistoryAction.ItemClicked(second))

        store.dispatch(HistoryAction.SelectionAction.DeleteClicked)
        advance()

        assertEquals(listOf(group), historyProvider.deletedGroups)
        coVerify(exactly = 1) { historyStorage.deleteVisitsFor((second as History.Regular).url) }
        coVerify(exactly = 0) { historyStorage.deleteVisitsFor((first as History.Regular).url) }
        assertTrue(store.state.selectedItems.isEmpty())
        assertFalse(store.state.isDeletingItems)
    }

    @Test
    fun `GIVEN nothing is selected WHEN the selected items are deleted THEN nothing is deleted`() {
        historyProvider.history = regulars(2)
        val store = createStore()
        advance()

        store.dispatch(HistoryAction.SelectionAction.DeleteClicked)
        assertFalse(store.state.isDeletingItems)
        advance()

        coVerify(exactly = 0) { historyStorage.deleteVisitsFor(any()) }
        assertEquals(listOf(0 to 2), historyProvider.requests)
    }

    @Test
    fun `WHEN deleting all the history is confirmed THEN everything is deleted and the first page reloaded`() {
        historyProvider.history = regulars(3)
        coEvery { historyStorage.deleteEverything() } answers { historyProvider.history = emptyList() }
        browserStore = createBrowserStore(closedTabs = 2)
        val store = createStore()
        advance()

        store.dispatch(HistoryAction.DeleteTimeRangeConfirmed(null))
        assertTrue(store.state.isDeletingItems)
        advance()

        coVerify(exactly = 1) { historyStorage.deleteEverything() }
        coVerify(exactly = 0) { historyStorage.deleteVisitsBetween(any(), any()) }
        browserActions.assertFirstAction(RecentlyClosedAction.RemoveAllClosedTabAction::class)
        browserActions.assertFirstAction(EngineAction.PurgeHistoryAction::class)
        assertTrue(browserStore.state.closedTabs.isEmpty())
        assertEquals(0, store.state.recentlyClosedTabsCount)
        assertFalse(store.state.isDeletingItems)
        assertTrue(store.state.isEmpty)
        assertEquals(listOf(0 to 2, 0 to 2), historyProvider.requests)
    }

    @Test
    fun `WHEN deleting a time range of history is confirmed THEN the visits in that range are deleted`() {
        historyProvider.history = regulars(3)
        val startTime = slot<Long>()
        val endTime = slot<Long>()
        coEvery { historyStorage.deleteVisitsBetween(capture(startTime), capture(endTime)) } answers {}
        val store = createStore()
        advance()
        val expectedStart = RemoveTimeFrame.LastHour.toLongRange().first

        store.dispatch(HistoryAction.DeleteTimeRangeConfirmed(RemoveTimeFrame.LastHour))
        advance()

        coVerify(exactly = 0) { historyStorage.deleteEverything() }
        assertTrue(startTime.captured >= expectedStart)
        assertTrue(startTime.captured - expectedStart < 60_000)
        assertEquals(Long.MAX_VALUE, endTime.captured)
        browserActions.assertFirstAction(RecentlyClosedAction.RemoveAllClosedTabAction::class)
        browserActions.assertFirstAction(EngineAction.PurgeHistoryAction::class)
        assertFalse(store.state.isDeletingItems)
        assertEquals(listOf(0 to 2, 0 to 2), historyProvider.requests)
    }

    @Test
    fun `WHEN the recently closed tabs change THEN their count is updated`() {
        browserStore = createBrowserStore(closedTabs = 2)
        val store = createStore()
        advance()

        assertEquals(2, store.state.recentlyClosedTabsCount)

        browserStore.dispatch(
            RecentlyClosedAction.AddClosedTabsAction(
                listOf(RecoverableTab(engineSessionState = null, state = TabState(id = "new", url = "https://a.org")))
            )
        )
        advance()

        assertEquals(3, store.state.recentlyClosedTabsCount)

        browserStore.dispatch(RecentlyClosedAction.RemoveAllClosedTabAction)
        advance()

        assertEquals(0, store.state.recentlyClosedTabsCount)
    }

    private fun advance() = dispatcher.scheduler.advanceUntilIdle()

    private fun createStore(state: HistoryState = HistoryState()) =
        HistoryStore(
            initialState = state,
            middleware =
                listOf(
                    HistoryDataMiddleware(
                        historyProvider = historyProvider,
                        historyStorage = historyStorage,
                        browserStore = browserStore,
                        syncHistory = {
                            syncCount++
                            onSync()
                        },
                        scope = scope,
                        pageSize = PAGE_SIZE,
                    )
                ),
        )

    private fun createBrowserStore(closedTabs: Int = 0) =
        BrowserStore(
            initialState =
                BrowserState(
                    closedTabs = List(closedTabs) { TabState(id = "closed$it", url = "https://closed$it.org") }
                ),
            middleware = listOf(browserActions),
        )

    private fun regular(url: String, visitedAt: Long) = HistoryDB.Regular(title = url, url = url, visitedAt = visitedAt)

    private fun regulars(count: Int) = List(count) { regular("https://site$it.org", visitedAt = 1000L - it) }

    private fun groupDB() =
        HistoryDB.Group(
            title = SEARCH_TERM,
            visitedAt = 2000,
            items =
                listOf("https://a.org", "https://b.org").map { url ->
                    HistoryDB.Metadata(
                        title = url,
                        url = url,
                        visitedAt = 2000,
                        totalViewTime = 1,
                        historyMetadataKey = HistoryMetadataKey(url, SEARCH_TERM, null),
                    )
                },
        )

    private class FakePagedHistoryProvider : PagedHistoryProvider {
        var history: List<HistoryDB> = emptyList()
        val requests = mutableListOf<Pair<Int, Int>>()
        val deletedGroups = mutableListOf<History.Group>()

        override suspend fun getHistory(offset: Int, numberOfItems: Int): List<HistoryDB> {
            requests.add(offset to numberOfItems)
            return history.drop(offset).take(numberOfItems)
        }

        override suspend fun deleteMetadataSearchGroup(group: History.Group) {
            deletedGroups.add(group)
            history = history.filterNot { it is HistoryDB.Group && it.title == group.title }
        }
    }

    private companion object {
        const val PAGE_SIZE = 2
        const val SEARCH_TERM = "mozilla"
    }
}
