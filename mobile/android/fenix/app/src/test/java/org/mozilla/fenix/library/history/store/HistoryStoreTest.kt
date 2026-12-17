/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.store

import java.util.Calendar
import mozilla.components.concept.storage.HistoryMetadataKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.history.RemoveTimeFrame

class HistoryStoreTest {

    private val today = noonOf(day = 10)
    private val yesterday = noonOf(day = 9)

    private val mozilla = regular("https://mozilla.org", today)
    private val firefox = regular("https://firefox.com", today - 1000)
    private val pocket = regular("https://getpocket.com", yesterday)
    private val group =
        History.Group(
            title = "mozilla",
            visitedAt = today - 2000,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(today - 2000),
            items = listOf(metadata("https://a.org", today - 2000), metadata("https://b.org", today - 3000)),
        )

    @Test
    fun `WHEN a load starts THEN the pagination is loading`() {
        val state = historyReducer(HistoryState(), HistoryAction.LoadStarted)

        assertTrue(state.pagination.isLoading)
    }

    @Test
    fun `WHEN items are loaded replacing the loaded items THEN only the new items are shown and pagination is updated`() {
        val initial = HistoryState(items = listOf(pocket), pagination = HistoryState.Pagination(isLoading = true))

        val state =
            historyReducer(
                initial,
                HistoryAction.ItemsLoaded(
                    items = listOf(firefox, mozilla),
                    nextOffset = 25,
                    isEndReached = false,
                    replace = true,
                ),
            )

        assertEquals(listOf(mozilla, firefox), state.items)
        assertEquals(
            HistoryState.Pagination(nextOffset = 25, isLoading = false, isEndReached = false),
            state.pagination,
        )
    }

    @Test
    fun `WHEN items are loaded without replacing THEN they are appended, deduplicated and sorted by most recent`() {
        val initial =
            HistoryState(items = listOf(mozilla, pocket), pagination = HistoryState.Pagination(nextOffset = 2))

        val state =
            historyReducer(
                initial,
                HistoryAction.ItemsLoaded(
                    items = listOf(pocket.copy(title = "Duplicate"), firefox),
                    nextOffset = 4,
                    isEndReached = true,
                    replace = false,
                ),
            )

        assertEquals(listOf(mozilla, firefox, pocket), state.items)
        assertEquals(HistoryState.Pagination(nextOffset = 4, isLoading = false, isEndReached = true), state.pagination)
    }

    @Test
    fun `WHEN items are loaded THEN selected items that are no longer loaded are deselected`() {
        val initial = HistoryState(items = listOf(mozilla, firefox), selectedItems = setOf(mozilla, firefox))

        val state =
            historyReducer(
                initial,
                HistoryAction.ItemsLoaded(
                    items = listOf(mozilla),
                    nextOffset = 25,
                    isEndReached = true,
                    replace = true,
                ),
            )

        assertEquals(setOf(mozilla), state.selectedItems)
    }

    @Test
    fun `GIVEN not in selection mode WHEN an item is clicked THEN the selection is unchanged`() {
        val initial = HistoryState(items = listOf(mozilla, firefox))

        val state = historyReducer(initial, HistoryAction.ItemClicked(mozilla))

        assertTrue(state.selectedItems.isEmpty())
        assertFalse(state.isInSelectionMode)
    }

    @Test
    fun `WHEN an item is long clicked THEN it is selected`() {
        val initial = HistoryState(items = listOf(mozilla, firefox))

        val state = historyReducer(initial, HistoryAction.ItemLongClicked(mozilla))

        assertEquals(setOf(mozilla), state.selectedItems)
        assertTrue(state.isInSelectionMode)
    }

    @Test
    fun `GIVEN in selection mode WHEN items are clicked THEN their selection is toggled`() {
        val initial = HistoryState(items = listOf(mozilla, firefox), selectedItems = setOf(mozilla))

        val withFirefox = historyReducer(initial, HistoryAction.ItemClicked(firefox))
        assertEquals(setOf(mozilla, firefox), withFirefox.selectedItems)

        val withoutMozilla = historyReducer(withFirefox, HistoryAction.ItemClicked(mozilla))
        assertEquals(setOf(firefox), withoutMozilla.selectedItems)

        val withoutAny = historyReducer(withoutMozilla, HistoryAction.ItemClicked(firefox))
        assertTrue(withoutAny.selectedItems.isEmpty())
    }

    @Test
    fun `WHEN leaving selection mode, sharing or opening the selection THEN the selection is cleared`() {
        val initial = HistoryState(items = listOf(mozilla, firefox), selectedItems = setOf(mozilla, firefox))
        val actions =
            listOf(
                HistoryAction.BackPressed,
                HistoryAction.NavigationIconClicked,
                HistoryAction.SelectionAction.ShareClicked,
                HistoryAction.SelectionAction.OpenInNormalTabsClicked,
                HistoryAction.PrivateBrowsingAuthorized,
            )

        actions.forEach { action ->
            val state = historyReducer(initial, action)

            assertTrue("$action should clear the selection", state.selectedItems.isEmpty())
            assertEquals(initial.items, state.items)
        }
    }

    @Test
    fun `WHEN opening the selection in private tabs is requested THEN the selection is kept until authorized`() {
        val initial = HistoryState(items = listOf(mozilla, firefox), selectedItems = setOf(mozilla))

        val state = historyReducer(initial, HistoryAction.SelectionAction.OpenInPrivateTabsClicked)

        assertEquals(initial, state)
    }

    @Test
    fun `WHEN the delete button of an item is clicked THEN the item is removed and deselected`() {
        val initial = HistoryState(items = listOf(mozilla, firefox, pocket), selectedItems = setOf(firefox, pocket))

        val state = historyReducer(initial, HistoryAction.DeleteItemClicked(firefox))

        assertEquals(listOf(mozilla, pocket), state.items)
        assertEquals(setOf(pocket), state.selectedItems)
    }

    @Test
    fun `WHEN the selected items are deleted THEN they are removed and the selection is cleared`() {
        val initial = HistoryState(items = listOf(mozilla, firefox, pocket), selectedItems = setOf(mozilla, pocket))

        val state = historyReducer(initial, HistoryAction.SelectionAction.DeleteClicked)

        assertEquals(listOf(firefox), state.items)
        assertTrue(state.selectedItems.isEmpty())
    }

    @Test
    fun `WHEN the delete history dialog is shown and dismissed THEN its visibility is updated`() {
        val shown = historyReducer(HistoryState(), HistoryAction.DeleteHistoryClicked)
        assertTrue(shown.isDeleteDialogVisible)

        assertFalse(historyReducer(shown, HistoryAction.DeleteHistoryDialogDismissed).isDeleteDialogVisible)
        assertFalse(historyReducer(shown, HistoryAction.DeleteTimeRangeConfirmed(null)).isDeleteDialogVisible)
        assertFalse(
            historyReducer(shown, HistoryAction.DeleteTimeRangeConfirmed(RemoveTimeFrame.LastHour))
                .isDeleteDialogVisible
        )
    }

    @Test
    fun `WHEN the search is shown and dismissed THEN isSearching is updated`() {
        val searching = historyReducer(HistoryState(), HistoryAction.SearchClicked)
        assertTrue(searching.isSearching)

        assertFalse(historyReducer(searching, HistoryAction.SearchDismissed).isSearching)
    }

    @Test
    fun `WHEN a refresh is requested and finished THEN isRefreshing is updated`() {
        val refreshing = historyReducer(HistoryState(), HistoryAction.RefreshRequested)
        assertTrue(refreshing.isRefreshing)

        assertFalse(historyReducer(refreshing, HistoryAction.RefreshFinished).isRefreshing)
    }

    @Test
    fun `WHEN a deletion starts and finishes THEN isDeletingItems is updated`() {
        val deleting = historyReducer(HistoryState(), HistoryAction.DeletionStarted)
        assertTrue(deleting.isDeletingItems)

        assertFalse(historyReducer(deleting, HistoryAction.DeletionFinished).isDeletingItems)
    }

    @Test
    fun `WHEN the recently closed tabs count changes THEN it is updated`() {
        val state = historyReducer(HistoryState(), HistoryAction.RecentlyClosedTabsCountChanged(3))

        assertEquals(3, state.recentlyClosedTabsCount)
    }

    @Test
    fun `WHEN actions handled by middleware are dispatched THEN the state is unchanged`() {
        val initial = HistoryState(items = listOf(mozilla), selectedItems = setOf(mozilla))

        listOf(HistoryAction.Init, HistoryAction.LoadMoreRequested, HistoryAction.RecentlyClosedClicked).forEach {
            assertEquals(initial, historyReducer(initial, it))
        }
    }

    @Test
    fun `WHEN items are visited on different days THEN the list has a header per day`() {
        val state = HistoryState(items = listOf(mozilla, firefox, group, pocket))

        assertEquals(
            listOf(
                HistoryListEntry.Header(mozilla.historyTimeGroup),
                HistoryListEntry.Item(mozilla),
                HistoryListEntry.Item(firefox),
                HistoryListEntry.Item(group),
                HistoryListEntry.Header(pocket.historyTimeGroup),
                HistoryListEntry.Item(pocket),
            ),
            state.listEntries,
        )
        assertEquals(state.listEntries.size, state.listEntries.map { it.key }.toSet().size)
    }

    @Test
    fun `WHEN there are no items THEN the list is empty only once all the history is loaded`() {
        assertFalse(HistoryState().isEmpty)
        assertTrue(HistoryState(pagination = HistoryState.Pagination(isEndReached = true)).isEmpty)
        assertFalse(
            HistoryState(items = listOf(mozilla), pagination = HistoryState.Pagination(isEndReached = true)).isEmpty
        )
        assertTrue(HistoryState().listEntries.isEmpty())
    }

    @Test
    fun `WHEN there is history or recently closed tabs THEN deleting history is enabled`() {
        val endReached = HistoryState.Pagination(isEndReached = true)

        assertFalse(HistoryState(pagination = endReached).isDeleteHistoryEnabled)
        assertTrue(HistoryState(pagination = endReached, recentlyClosedTabsCount = 1).isDeleteHistoryEnabled)
        assertTrue(HistoryState(items = listOf(mozilla), pagination = endReached).isDeleteHistoryEnabled)
        assertTrue(HistoryState().isDeleteHistoryEnabled)
    }

    @Test
    fun `WHEN groups are selected THEN the selected pages are their items`() {
        val state = HistoryState(items = listOf(mozilla, group), selectedItems = setOf(mozilla, group))

        assertEquals(listOf(mozilla) + group.items, state.selectedPages)
    }

    @Test
    fun `WHEN getting the key and url of items THEN they identify the item`() {
        assertEquals("regular:${mozilla.visitedAt}:${mozilla.url}", mozilla.key)
        assertEquals("metadata:${group.items[0].visitedAt}:${group.items[0].url}", group.items[0].key)
        assertEquals("group:mozilla", group.key)
        assertEquals(mozilla.url, (mozilla as History).url)
        assertEquals(group.items[0].url, (group.items[0] as History).url)
        assertEquals(null, (group as History).url)
    }

    @Test
    fun `WHEN the store is created THEN it starts with the initial state`() {
        val initial = HistoryState(items = listOf(mozilla))

        assertEquals(initial, HistoryStore(initialState = initial).state)
    }

    private fun noonOf(day: Int): Long =
        Calendar.getInstance()
            .apply {
                clear()
                set(2026, Calendar.JANUARY, day, 12, 0)
            }
            .timeInMillis

    private fun regular(url: String, visitedAt: Long) =
        History.Regular(
            title = url,
            url = url,
            visitedAt = visitedAt,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(visitedAt),
        )

    private fun metadata(url: String, visitedAt: Long) =
        History.Metadata(
            title = url,
            url = url,
            visitedAt = visitedAt,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(visitedAt),
            totalViewTime = 1,
            historyMetadataKey = HistoryMetadataKey(url, "mozilla", null),
        )
}
