/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.middleware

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
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupStore
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HistoryMetadataGroupTelemetryMiddlewareTest {
    @get:Rule val gleanTestRule = FenixGleanTestRule(testContext)

    private val mozilla = metadata("https://mozilla.org")
    private val firefox = metadata("https://firefox.com")

    private fun createStore(
        state: HistoryMetadataGroupState = HistoryMetadataGroupState("mozilla", listOf(mozilla, firefox))
    ) = HistoryMetadataGroupStore(initialState = state, middleware = listOf(HistoryMetadataGroupTelemetryMiddleware()))

    @Test
    fun `GIVEN not in selection mode WHEN an item is clicked THEN the opening is recorded`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.ItemClicked(mozilla))

        assertEquals(1, assertNotNull(GleanHistory.searchTermGroupOpenTab.testGetValue()).size)
    }

    @Test
    fun `GIVEN in selection mode WHEN an item is clicked THEN nothing is recorded`() {
        val store = createStore(HistoryMetadataGroupState("mozilla", listOf(mozilla, firefox), setOf(firefox)))

        store.dispatch(HistoryMetadataGroupAction.ItemClicked(mozilla))
        store.dispatch(HistoryMetadataGroupAction.ItemClicked(mozilla))

        assertNull(GleanHistory.searchTermGroupOpenTab.testGetValue())
    }

    @Test
    fun `WHEN items are deleted THEN a removal is recorded for each item`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.ItemsDeleted(setOf(mozilla, firefox)))

        assertEquals(2, assertNotNull(GleanHistory.searchTermGroupRemoveTab.testGetValue()).size)
        assertNull(GleanHistory.searchTermGroupRemoveAll.testGetValue())
    }

    @Test
    fun `WHEN items are pending deletion THEN nothing is recorded until they are deleted`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.DeleteItemClicked(mozilla))
        store.dispatch(HistoryMetadataGroupAction.UndoDeletionClicked)

        assertNull(GleanHistory.searchTermGroupRemoveTab.testGetValue())
    }

    @Test
    fun `WHEN the deletion of the group is confirmed THEN the removal of the group is recorded`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.DeleteAllClicked)
        store.dispatch(HistoryMetadataGroupAction.DeleteAllConfirmed)

        assertEquals(1, assertNotNull(GleanHistory.searchTermGroupRemoveAll.testGetValue()).size)
        assertNull(GleanHistory.searchTermGroupRemoveTab.testGetValue())
    }

    private fun metadata(url: String) =
        History.Metadata(
            title = url,
            url = url,
            visitedAt = 0,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(0),
            totalViewTime = 1,
            historyMetadataKey = HistoryMetadataKey(url, "mozilla", null),
        )
}
