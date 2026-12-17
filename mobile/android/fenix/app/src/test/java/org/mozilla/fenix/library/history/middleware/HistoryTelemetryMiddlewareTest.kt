/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import java.util.Calendar
import kotlin.test.assertNotNull
import mozilla.components.concept.storage.HistoryMetadataKey
import mozilla.components.support.test.robolectric.testContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.GleanMetrics.History as GleanHistory
import org.mozilla.fenix.helpers.FenixGleanTestRule
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.history.RemoveTimeFrame
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.HistoryStore
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryTelemetryMiddlewareTest {
    @get:Rule val gleanTestRule = FenixGleanTestRule(testContext)

    private val timestamp = Calendar.getInstance().apply { set(2026, Calendar.AUGUST, 26) }.timeInMillis
    private val regular =
        History.Regular(
            title = "title",
            url = "url",
            visitedAt = timestamp,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(timestamp),
        )
    private val otherRegular = regular.copy(url = "other url")
    private val group =
        History.Group(
            title = "group",
            visitedAt = 0,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(0),
            items = listOf(metadata("https://a.org"), metadata("https://b.org")),
        )

    private fun createStore(
        state: HistoryState = HistoryState(),
        isInPrivateMode: Boolean = false,
    ) = HistoryStore(initialState = state, middleware = listOf(HistoryTelemetryMiddleware { isInPrivateMode }))

    @Test
    fun `GIVEN no items selected WHEN regular history item clicked THEN telemetry recorded`() {
        val store = createStore(HistoryState(items = listOf(regular)))

        store.dispatch(HistoryAction.ItemClicked(regular))

        val extra = assertNotNull(GleanHistory.openedItem.testGetValue()).single().extra
        assertEquals("2026-08-26", extra?.get("time_group"))
        assertEquals("false", extra?.get("is_remote"))
        assertEquals("false", extra?.get("is_private"))
    }

    @Test
    fun `GIVEN private mode WHEN remote history item clicked THEN telemetry recorded as private and remote`() {
        val remote = regular.copy(isRemote = true)
        val store = createStore(HistoryState(items = listOf(remote)), isInPrivateMode = true)

        store.dispatch(HistoryAction.ItemClicked(remote))

        val extra = assertNotNull(GleanHistory.openedItem.testGetValue()).single().extra
        assertEquals("true", extra?.get("is_remote"))
        assertEquals("true", extra?.get("is_private"))
    }

    @Test
    fun `GIVEN items selected WHEN regular history item clicked THEN no telemetry recorded`() {
        val store = createStore(HistoryState(items = listOf(regular), selectedItems = setOf(regular)))

        store.dispatch(HistoryAction.ItemClicked(regular))

        assertNull(GleanHistory.openedItem.testGetValue())
    }

    @Test
    fun `WHEN group history item clicked THEN record telemetry`() {
        val store = createStore(HistoryState(items = listOf(group)))

        store.dispatch(HistoryAction.ItemClicked(group))

        assertEquals(1, assertNotNull(GleanHistory.searchTermGroupTapped.testGetValue()).size)
    }

    @Test
    fun `GIVEN items selected WHEN group history item clicked THEN no telemetry recorded`() {
        val store = createStore(HistoryState(items = listOf(regular, group), selectedItems = setOf(regular)))

        store.dispatch(HistoryAction.ItemClicked(group))

        assertNull(GleanHistory.searchTermGroupTapped.testGetValue())
    }

    @Test
    fun `WHEN the delete button of a history item is clicked THEN record telemetry`() {
        val store = createStore(HistoryState(items = listOf(regular)))

        store.dispatch(HistoryAction.DeleteItemClicked(regular))

        assertEquals(1, assertNotNull(GleanHistory.removed.testGetValue()).size)
    }

    @Test
    fun `WHEN the selected history items are deleted THEN record telemetry for each of them`() {
        val store =
            createStore(
                HistoryState(items = listOf(regular, otherRegular), selectedItems = setOf(regular, otherRegular))
            )

        store.dispatch(HistoryAction.SelectionAction.DeleteClicked)

        assertEquals(2, assertNotNull(GleanHistory.removed.testGetValue()).size)
    }

    @Test
    fun `WHEN the selected history items are shared THEN record telemetry`() {
        val store = createStore(HistoryState(items = listOf(regular), selectedItems = setOf(regular)))

        store.dispatch(HistoryAction.SelectionAction.ShareClicked)

        assertEquals(1, assertNotNull(GleanHistory.shared.testGetValue()).size)
    }

    @Test
    fun `WHEN the selected history items are opened in normal tabs THEN record telemetry for each page`() {
        val store = createStore(HistoryState(items = listOf(regular, group), selectedItems = setOf(regular, group)))

        store.dispatch(HistoryAction.SelectionAction.OpenInNormalTabsClicked)

        assertEquals(3, assertNotNull(GleanHistory.openedItemsInNewTabs.testGetValue()).size)
    }

    @Test
    fun `WHEN opening the selected history items in private tabs is requested THEN no telemetry recorded until authorized`() {
        val store = createStore(HistoryState(items = listOf(regular, group), selectedItems = setOf(regular, group)))

        store.dispatch(HistoryAction.SelectionAction.OpenInPrivateTabsClicked)

        assertNull(GleanHistory.openedItemsInNewTabs.testGetValue())
    }

    @Test
    fun `WHEN the selected history items are opened in private tabs THEN record telemetry for each page`() {
        val store = createStore(HistoryState(items = listOf(regular, group), selectedItems = setOf(regular, group)))

        store.dispatch(HistoryAction.PrivateBrowsingAuthorized)

        assertEquals(3, assertNotNull(GleanHistory.openedItemsInNewTabs.testGetValue()).size)
    }

    @Test
    fun `WHEN the delete history dialog is opened THEN record telemetry`() {
        val store = createStore()

        store.dispatch(HistoryAction.DeleteHistoryClicked)

        assertEquals(1, assertNotNull(GleanHistory.removePromptOpened.testGetValue()).size)
    }

    @Test
    fun `WHEN the delete history dialog is dismissed THEN record telemetry`() {
        val store = createStore(HistoryState(isDeleteDialogVisible = true))

        store.dispatch(HistoryAction.DeleteHistoryDialogDismissed)

        assertEquals(1, assertNotNull(GleanHistory.removePromptCancelled.testGetValue()).size)
    }

    @Test
    fun `WHEN history time range of last hour deleted THEN record telemetry`() {
        val store = createStore()

        store.dispatch(HistoryAction.DeleteTimeRangeConfirmed(RemoveTimeFrame.LastHour))

        assertNotNull(GleanHistory.removedLastHour.testGetValue())
        assertNull(GleanHistory.removedTodayAndYesterday.testGetValue())
        assertNull(GleanHistory.removedAll.testGetValue())
    }

    @Test
    fun `WHEN history time range of today and yesterday deleted THEN record telemetry`() {
        val store = createStore()

        store.dispatch(HistoryAction.DeleteTimeRangeConfirmed(RemoveTimeFrame.TodayAndYesterday))

        assertNotNull(GleanHistory.removedTodayAndYesterday.testGetValue())
        assertNull(GleanHistory.removedLastHour.testGetValue())
        assertNull(GleanHistory.removedAll.testGetValue())
    }

    @Test
    fun `WHEN history time range deleted with no range specified THEN record telemetry`() {
        val store = createStore()

        store.dispatch(HistoryAction.DeleteTimeRangeConfirmed(null))

        assertNotNull(GleanHistory.removedAll.testGetValue())
        assertNull(GleanHistory.removedLastHour.testGetValue())
        assertNull(GleanHistory.removedTodayAndYesterday.testGetValue())
    }

    private fun metadata(url: String) =
        History.Metadata(
            title = url,
            url = url,
            visitedAt = 0,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(0),
            totalViewTime = 1,
            historyMetadataKey = HistoryMetadataKey(url, "group", null),
        )
}
