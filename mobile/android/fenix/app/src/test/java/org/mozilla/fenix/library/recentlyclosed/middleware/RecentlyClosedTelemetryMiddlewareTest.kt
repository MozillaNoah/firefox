/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.middleware

import kotlin.test.assertNotNull
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.support.test.robolectric.testContext
import mozilla.telemetry.glean.private.EventMetricType
import mozilla.telemetry.glean.private.NoExtras
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mozilla.fenix.GleanMetrics.RecentlyClosedTabs
import org.mozilla.fenix.helpers.FenixGleanTestRule
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedStore
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecentlyClosedTelemetryMiddlewareTest {
    @get:Rule val gleanTestRule = FenixGleanTestRule(testContext)

    private val mozilla = TabState(id = "mozilla", url = "https://mozilla.org", title = "Mozilla")
    private val firefox = TabState(id = "firefox", url = "https://firefox.com", title = "Firefox")

    private val selecting = RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla))

    @Test
    fun `GIVEN not in selection mode WHEN an item is clicked THEN the opening is recorded`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.ItemClicked(mozilla))

        assertRecorded(RecentlyClosedTabs.openTab)
    }

    @Test
    fun `GIVEN in selection mode WHEN an item is clicked THEN no opening is recorded`() {
        val store = createStore(selecting)

        store.dispatch(RecentlyClosedAction.ItemClicked(firefox))

        assertNull(RecentlyClosedTabs.openTab.testGetValue())
    }

    @Test
    fun `WHEN the delete icon of an item is clicked THEN the deletion is recorded`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.DeleteItemClicked(mozilla))

        assertRecorded(RecentlyClosedTabs.deleteTab)
    }

    @Test
    fun `WHEN show full history is clicked THEN it is recorded`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.ShowFullHistoryClicked)

        assertRecorded(RecentlyClosedTabs.showFullHistory)
    }

    @Test
    fun `WHEN the close icon is clicked THEN it is recorded`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.CloseClicked)

        assertRecorded(RecentlyClosedTabs.menuClose)
    }

    @Test
    fun `GIVEN not in selection mode WHEN the navigation icon is clicked or back is pressed THEN closing is recorded`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.NavigationIconClicked)
        store.dispatch(RecentlyClosedAction.BackPressed)

        assertRecorded(RecentlyClosedTabs.closed, count = 2)
        assertNull(RecentlyClosedTabs.exitMultiselect.testGetValue())
    }

    @Test
    fun `GIVEN in selection mode WHEN the navigation icon is clicked THEN leaving multi-select is recorded instead of closing`() {
        val store = createStore(selecting)

        store.dispatch(RecentlyClosedAction.NavigationIconClicked)

        assertNull(RecentlyClosedTabs.closed.testGetValue())
        assertRecorded(RecentlyClosedTabs.exitMultiselect)
    }

    @Test
    fun `GIVEN in selection mode WHEN back is pressed THEN leaving multi-select is recorded instead of closing`() {
        val store = createStore(selecting)

        store.dispatch(RecentlyClosedAction.BackPressed)

        assertNull(RecentlyClosedTabs.closed.testGetValue())
        assertRecorded(RecentlyClosedTabs.exitMultiselect)
    }

    @Test
    fun `WHEN the first item is selected THEN entering multi-select is recorded once`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.ItemLongClicked(mozilla))
        store.dispatch(RecentlyClosedAction.ItemLongClicked(firefox))

        assertRecorded(RecentlyClosedTabs.enterMultiselect)
    }

    @Test
    fun `WHEN the last selected item is deselected THEN leaving multi-select is recorded`() {
        val store = createStore(RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla, firefox)))

        store.dispatch(RecentlyClosedAction.ItemClicked(mozilla))
        assertNull(RecentlyClosedTabs.exitMultiselect.testGetValue())

        store.dispatch(RecentlyClosedAction.ItemClicked(firefox))
        assertRecorded(RecentlyClosedTabs.exitMultiselect)
    }

    @Test
    fun `WHEN the selection is shared THEN sharing is recorded without leaving multi-select`() {
        val store = createStore(selecting)

        store.dispatch(RecentlyClosedAction.SelectionAction.ShareClicked)

        assertRecorded(RecentlyClosedTabs.menuShare)
        assertNull(RecentlyClosedTabs.exitMultiselect.testGetValue())
    }

    @Test
    fun `WHEN the selection is opened in normal tabs THEN it is recorded without leaving multi-select`() {
        val store = createStore(selecting)

        store.dispatch(RecentlyClosedAction.SelectionAction.OpenInNormalTabsClicked)

        assertRecorded(RecentlyClosedTabs.menuOpenInNormalTab)
        assertNull(RecentlyClosedTabs.exitMultiselect.testGetValue())
    }

    @Test
    fun `WHEN the selection is opened in private tabs THEN it is recorded once authorized without leaving multi-select`() {
        val store = createStore(selecting)

        store.dispatch(RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked)
        assertNull(RecentlyClosedTabs.menuOpenInPrivateTab.testGetValue())

        store.dispatch(RecentlyClosedAction.PrivateBrowsingAuthorized)

        assertRecorded(RecentlyClosedTabs.menuOpenInPrivateTab)
        assertNull(RecentlyClosedTabs.exitMultiselect.testGetValue())
    }

    @Test
    fun `GIVEN nothing is selected WHEN private browsing is authorized THEN nothing is recorded`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.PrivateBrowsingAuthorized)

        assertNull(RecentlyClosedTabs.menuOpenInPrivateTab.testGetValue())
    }

    @Test
    fun `WHEN the selection is deleted THEN it is recorded without leaving multi-select`() {
        val store = createStore(selecting)

        store.dispatch(RecentlyClosedAction.SelectionAction.DeleteClicked)

        assertRecorded(RecentlyClosedTabs.menuDelete)
        assertNull(RecentlyClosedTabs.exitMultiselect.testGetValue())
    }

    private fun assertRecorded(metric: EventMetricType<NoExtras>, count: Int = 1) {
        assertEquals(count, assertNotNull(metric.testGetValue()).size)
    }

    private fun createStore(state: RecentlyClosedState = RecentlyClosedState(listOf(mozilla, firefox))) =
        RecentlyClosedStore(initialState = state, middleware = listOf(RecentlyClosedTelemetryMiddleware()))
}
