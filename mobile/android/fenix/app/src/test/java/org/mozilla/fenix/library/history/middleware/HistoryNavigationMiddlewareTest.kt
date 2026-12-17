/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import io.mockk.mockk
import io.mockk.verify
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.concept.storage.HistoryMetadataKey
import mozilla.components.feature.tabs.TabsUseCases
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppState
import org.mozilla.fenix.components.usecases.FenixBrowserUseCases
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.HistoryStore

class HistoryNavigationMiddlewareTest {

    private val fenixBrowserUseCases: FenixBrowserUseCases = mockk(relaxed = true)
    private val browserStore = BrowserStore(middleware = listOf(IgnoreEngineActionsMiddleware()))
    private val addTabUseCase = TabsUseCases(browserStore).addTab

    private var browserNavigations = 0
    private val searchGroupNavigations = mutableListOf<History.Group>()
    private var recentlyClosedNavigations = 0
    private val tabsTrayNavigations = mutableListOf<Boolean>()
    private var backNavigations = 0
    private val shares = mutableListOf<List<ShareData>>()
    private var authorizationRequests = 0

    private val mozilla = regular("https://mozilla.org")
    private val firefox = regular("https://firefox.com")
    private val group =
        History.Group(
            title = "mozilla",
            visitedAt = 0,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(0),
            items = listOf(metadata("https://a.org"), metadata("https://b.org")),
        )

    private fun createStore(
        state: HistoryState = HistoryState(items = listOf(mozilla, firefox, group)),
        appState: AppState = AppState(),
        isHomepageAsNewTabEnabled: Boolean = false,
    ) =
        HistoryStore(
            initialState = state,
            middleware =
                listOf(
                    HistoryNavigationMiddleware(
                        appStore = AppStore(appState),
                        fenixBrowserUseCases = fenixBrowserUseCases,
                        addTabUseCase = addTabUseCase,
                        isHomepageAsNewTabEnabled = { isHomepageAsNewTabEnabled },
                        navigateToBrowser = { browserNavigations++ },
                        navigateToSearchGroup = { searchGroupNavigations.add(it) },
                        navigateToRecentlyClosed = { recentlyClosedNavigations++ },
                        navigateToTabsTray = { tabsTrayNavigations.add(it) },
                        navigateBack = { backNavigations++ },
                        share = { shares.add(it) },
                        requirePrivateBrowsingAuthorization = { authorizationRequests++ },
                    )
                ),
        )

    @Test
    fun `WHEN a regular item is clicked THEN it is opened in a new tab and the browser is shown`() {
        val store = createStore()

        store.dispatch(HistoryAction.ItemClicked(mozilla))

        verify { fenixBrowserUseCases.loadUrlOrSearch(searchTermOrURL = mozilla.url, newTab = true, private = false) }
        assertEquals(1, browserNavigations)
    }

    @Test
    fun `GIVEN homepage as a new tab is enabled WHEN a regular item is clicked THEN it is opened in the current tab`() {
        val store = createStore(isHomepageAsNewTabEnabled = true)

        store.dispatch(HistoryAction.ItemClicked(mozilla))

        verify { fenixBrowserUseCases.loadUrlOrSearch(searchTermOrURL = mozilla.url, newTab = false, private = false) }
        assertEquals(1, browserNavigations)
    }

    @Test
    fun `GIVEN private browsing mode WHEN a regular item is clicked THEN it is opened in a private tab`() {
        val store = createStore(appState = AppState(mode = BrowsingMode.Private))

        store.dispatch(HistoryAction.ItemClicked(mozilla))

        verify { fenixBrowserUseCases.loadUrlOrSearch(searchTermOrURL = mozilla.url, newTab = true, private = true) }
        assertEquals(1, browserNavigations)
    }

    @Test
    fun `WHEN a group is clicked THEN its items are shown`() {
        val store = createStore()

        store.dispatch(HistoryAction.ItemClicked(group))

        assertEquals(listOf(group), searchGroupNavigations)
        assertEquals(0, browserNavigations)
        verify(exactly = 0) { fenixBrowserUseCases.loadUrlOrSearch(any(), any(), any()) }
    }

    @Test
    fun `GIVEN in selection mode WHEN items are clicked THEN nothing is opened`() {
        val store = createStore(HistoryState(items = listOf(mozilla, firefox, group), selectedItems = setOf(firefox)))

        store.dispatch(HistoryAction.ItemClicked(mozilla))
        store.dispatch(HistoryAction.ItemClicked(group))

        verify(exactly = 0) { fenixBrowserUseCases.loadUrlOrSearch(any(), any(), any()) }
        assertEquals(0, browserNavigations)
        assertTrue(searchGroupNavigations.isEmpty())
    }

    @Test
    fun `WHEN the recently closed tabs entry is clicked THEN the recently closed tabs are shown`() {
        val store = createStore()

        store.dispatch(HistoryAction.RecentlyClosedClicked)

        assertEquals(1, recentlyClosedNavigations)
    }

    @Test
    fun `GIVEN not in selection mode WHEN the navigation icon is clicked THEN navigate back`() {
        val store = createStore()

        store.dispatch(HistoryAction.NavigationIconClicked)

        assertEquals(1, backNavigations)
    }

    @Test
    fun `GIVEN in selection mode WHEN the navigation icon is clicked THEN do not navigate back`() {
        val store = createStore(HistoryState(items = listOf(mozilla), selectedItems = setOf(mozilla)))

        store.dispatch(HistoryAction.NavigationIconClicked)

        assertEquals(0, backNavigations)
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `WHEN the selection is shared THEN the selected pages are shared with groups expanded`() {
        val store = createStore(HistoryState(items = listOf(mozilla, group), selectedItems = setOf(mozilla, group)))

        store.dispatch(HistoryAction.SelectionAction.ShareClicked)

        assertEquals(
            listOf(
                listOf(
                    ShareData(url = mozilla.url, title = mozilla.title, private = false),
                    ShareData(url = group.items[0].url, title = group.items[0].title, private = false),
                    ShareData(url = group.items[1].url, title = group.items[1].title, private = false),
                )
            ),
            shares,
        )
    }

    @Test
    fun `GIVEN private browsing mode WHEN the selection is shared THEN the share data is private`() {
        val store =
            createStore(
                state = HistoryState(items = listOf(mozilla), selectedItems = setOf(mozilla)),
                appState = AppState(mode = BrowsingMode.Private),
            )

        store.dispatch(HistoryAction.SelectionAction.ShareClicked)

        assertEquals(listOf(listOf(ShareData(url = mozilla.url, title = mozilla.title, private = true))), shares)
    }

    @Test
    fun `WHEN the selection is opened in normal tabs THEN tabs are added and the normal tabs are shown`() {
        val store = createStore(HistoryState(items = listOf(mozilla, group), selectedItems = setOf(mozilla, group)))

        store.dispatch(HistoryAction.SelectionAction.OpenInNormalTabsClicked)

        assertEquals(
            listOf(mozilla.url, group.items[0].url, group.items[1].url),
            browserStore.state.tabs.map { it.content.url },
        )
        assertTrue(browserStore.state.tabs.none { it.content.private })
        assertEquals(listOf(false), tabsTrayNavigations)
    }

    @Test
    fun `GIVEN private browsing is locked WHEN the selection is opened in private tabs THEN authorization is required`() {
        val store =
            createStore(
                state = HistoryState(items = listOf(mozilla), selectedItems = setOf(mozilla)),
                appState = AppState(isPrivateScreenLocked = true),
            )

        store.dispatch(HistoryAction.SelectionAction.OpenInPrivateTabsClicked)

        assertEquals(1, authorizationRequests)
        assertTrue(browserStore.state.tabs.isEmpty())
        assertTrue(tabsTrayNavigations.isEmpty())
        assertEquals(setOf<History>(mozilla), store.state.selectedItems)
    }

    @Test
    fun `GIVEN private browsing is unlocked WHEN the selection is opened in private tabs THEN private tabs are added and shown`() {
        val store =
            createStore(
                state = HistoryState(items = listOf(mozilla, firefox), selectedItems = setOf(mozilla, firefox)),
                appState = AppState(isPrivateScreenLocked = false),
            )

        store.dispatch(HistoryAction.SelectionAction.OpenInPrivateTabsClicked)

        assertEquals(0, authorizationRequests)
        assertEquals(listOf(mozilla.url, firefox.url), browserStore.state.tabs.map { it.content.url })
        assertTrue(browserStore.state.tabs.all { it.content.private })
        assertEquals(listOf(true), tabsTrayNavigations)
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `WHEN private browsing is authorized THEN the selection is opened in private tabs`() {
        val store = createStore(HistoryState(items = listOf(mozilla, group), selectedItems = setOf(mozilla, group)))

        store.dispatch(HistoryAction.PrivateBrowsingAuthorized)

        assertEquals(
            listOf(mozilla.url, group.items[0].url, group.items[1].url),
            browserStore.state.tabs.map { it.content.url },
        )
        assertTrue(browserStore.state.tabs.all { it.content.private })
        assertEquals(listOf(true), tabsTrayNavigations)
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `GIVEN nothing is selected WHEN private browsing is authorized THEN nothing is opened`() {
        val store = createStore()

        store.dispatch(HistoryAction.PrivateBrowsingAuthorized)

        assertTrue(browserStore.state.tabs.isEmpty())
        assertTrue(tabsTrayNavigations.isEmpty())
    }

    /** Drops the [EngineAction]s of new tabs, which would otherwise require an engine. */
    private class IgnoreEngineActionsMiddleware : Middleware<BrowserState, BrowserAction> {
        override fun invoke(
            store: Store<BrowserState, BrowserAction>,
            next: (BrowserAction) -> Unit,
            action: BrowserAction,
        ) {
            if (action !is EngineAction) {
                next(action)
            }
        }
    }

    private fun regular(url: String) =
        History.Regular(
            title = url,
            url = url,
            visitedAt = 0,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(0),
        )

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
