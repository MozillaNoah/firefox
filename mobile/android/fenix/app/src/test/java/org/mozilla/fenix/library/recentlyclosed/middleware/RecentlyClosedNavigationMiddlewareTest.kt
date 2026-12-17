/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.middleware

import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.createTab
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.EngineSessionState
import mozilla.components.concept.engine.EngineSessionStateStorage
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.feature.recentlyclosed.RecentlyClosedTabsStorage
import mozilla.components.feature.tabs.TabsUseCases
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.appstate.AppState
import org.mozilla.fenix.components.usecases.FenixBrowserUseCases
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedStore

class RecentlyClosedNavigationMiddlewareTest {

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)

    private val mozilla = TabState(id = "mozilla", url = "https://mozilla.org", title = "Mozilla")
    private val firefox = TabState(id = "firefox", url = "https://firefox.com", title = "Firefox", private = true)
    private val otherTab = createTab(url = "https://example.org", id = "other")

    private val browserStore =
        BrowserStore(
            initialState =
                BrowserState(
                    tabs = listOf(otherTab),
                    selectedTabId = otherTab.id,
                    closedTabs = listOf(mozilla, firefox),
                ),
            middleware = listOf(IgnoreEngineActionsMiddleware()),
        )
    private val tabsUseCases = TabsUseCases(browserStore)
    private val restoreTabUseCase =
        TabsUseCases.RestoreUseCase(
            store = browserStore,
            selectTab = tabsUseCases.selectTab,
            mainDispatcher = dispatcher,
            ioDispatcher = dispatcher,
        )
    private val engineStateStorage = FakeEngineSessionStateStorage()
    private val recentlyClosedTabsStorage: RecentlyClosedTabsStorage = mockk {
        every { engineStateStorage() } returns engineStateStorage
    }
    private val fenixBrowserUseCases: FenixBrowserUseCases = mockk(relaxed = true)

    private var browserNavigations = 0
    private var historyNavigations = 0
    private val tabsTrayNavigations = mutableListOf<Boolean>()
    private var backNavigations = 0
    private var closes = 0
    private val shares = mutableListOf<List<ShareData>>()
    private var authorizationRequests = 0

    @After
    fun tearDown() {
        scope.cancel()
    }

    @Test
    fun `GIVEN normal browsing mode WHEN an item is clicked THEN the tab is restored, removed from closed tabs and the browser is shown`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.ItemClicked(mozilla))
        advance()

        assertEquals(listOf(otherTab.id, mozilla.id), browserStore.state.tabs.map { it.id })
        assertEquals(mozilla.id, browserStore.state.selectedTabId)
        assertEquals(mozilla.url, browserStore.state.tabs.last().content.url)
        assertEquals(listOf(mozilla.id), engineStateStorage.reads)
        assertEquals(listOf(firefox), browserStore.state.closedTabs)
        assertEquals(1, browserNavigations)
        verify(exactly = 0) { fenixBrowserUseCases.loadUrlOrSearch(any(), any(), any()) }
    }

    @Test
    fun `GIVEN private browsing mode WHEN an item is clicked THEN its URL is opened in a new private tab and kept in closed tabs`() {
        val store = createStore(appState = AppState(mode = BrowsingMode.Private))

        store.dispatch(RecentlyClosedAction.ItemClicked(mozilla))
        advance()

        verify { fenixBrowserUseCases.loadUrlOrSearch(searchTermOrURL = mozilla.url, newTab = true, private = true) }
        assertEquals(listOf(mozilla, firefox), browserStore.state.closedTabs)
        assertEquals(listOf(otherTab), browserStore.state.tabs)
        assertTrue(engineStateStorage.reads.isEmpty())
        assertEquals(1, browserNavigations)
    }

    @Test
    fun `GIVEN in selection mode WHEN an item is clicked THEN nothing is opened`() {
        val store = createStore(RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(firefox)))

        store.dispatch(RecentlyClosedAction.ItemClicked(mozilla))
        advance()

        assertEquals(listOf(otherTab), browserStore.state.tabs)
        assertEquals(listOf(mozilla, firefox), browserStore.state.closedTabs)
        verify(exactly = 0) { fenixBrowserUseCases.loadUrlOrSearch(any(), any(), any()) }
        assertEquals(0, browserNavigations)
        assertEquals(setOf(firefox, mozilla), store.state.selectedTabs)
    }

    @Test
    fun `WHEN show full history is clicked THEN the history is shown`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.ShowFullHistoryClicked)

        assertEquals(1, historyNavigations)
    }

    @Test
    fun `WHEN the close icon is clicked THEN the library is closed`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.CloseClicked)

        assertEquals(1, closes)
        assertEquals(0, backNavigations)
    }

    @Test
    fun `GIVEN not in selection mode WHEN the navigation icon is clicked or back is pressed THEN navigate back`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.NavigationIconClicked)
        store.dispatch(RecentlyClosedAction.BackPressed)

        assertEquals(2, backNavigations)
    }

    @Test
    fun `GIVEN in selection mode WHEN the navigation icon is clicked or back is pressed THEN the selection is cleared without navigating back`() {
        val store = createStore(RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla)))

        store.dispatch(RecentlyClosedAction.NavigationIconClicked)
        assertTrue(store.state.selectedTabs.isEmpty())

        store.dispatch(RecentlyClosedAction.ItemLongClicked(firefox))
        store.dispatch(RecentlyClosedAction.BackPressed)

        assertTrue(store.state.selectedTabs.isEmpty())
        assertEquals(0, backNavigations)
    }

    @Test
    fun `WHEN the selection is shared THEN the selected tabs are shared with their own private flag`() {
        val store = createStore(RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla, firefox)))

        store.dispatch(RecentlyClosedAction.SelectionAction.ShareClicked)

        assertEquals(
            listOf(
                listOf(
                    ShareData(url = mozilla.url, title = mozilla.title, private = false),
                    ShareData(url = firefox.url, title = firefox.title, private = true),
                )
            ),
            shares,
        )
        assertTrue(store.state.selectedTabs.isEmpty())
    }

    @Test
    fun `WHEN the selection is opened in normal tabs THEN tabs are added and the normal tabs are shown`() {
        val store = createStore(RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla, firefox)))

        store.dispatch(RecentlyClosedAction.SelectionAction.OpenInNormalTabsClicked)

        val added = browserStore.state.tabs - otherTab
        assertEquals(listOf(mozilla.url, firefox.url), added.map { it.content.url })
        assertTrue(added.none { it.content.private })
        assertEquals(listOf(false), tabsTrayNavigations)
        assertEquals(listOf(mozilla, firefox), browserStore.state.closedTabs)
        assertTrue(store.state.selectedTabs.isEmpty())
    }

    @Test
    fun `GIVEN private browsing is locked WHEN the selection is opened in private tabs THEN authorization is required`() {
        val store =
            createStore(
                state = RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla)),
                appState = AppState(isPrivateScreenLocked = true),
            )

        store.dispatch(RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked)

        assertEquals(1, authorizationRequests)
        assertEquals(listOf(otherTab), browserStore.state.tabs)
        assertTrue(tabsTrayNavigations.isEmpty())
        assertEquals(setOf(mozilla), store.state.selectedTabs)
    }

    @Test
    fun `GIVEN private browsing is locked WHEN authorization succeeds THEN the selection is opened in private tabs`() {
        val store =
            createStore(
                state = RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla, firefox)),
                appState = AppState(isPrivateScreenLocked = true),
            )

        store.dispatch(RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked)
        store.dispatch(RecentlyClosedAction.PrivateBrowsingAuthorized)

        val added = browserStore.state.tabs - otherTab
        assertEquals(listOf(mozilla.url, firefox.url), added.map { it.content.url })
        assertTrue(added.all { it.content.private })
        assertEquals(listOf(true), tabsTrayNavigations)
        assertTrue(store.state.selectedTabs.isEmpty())
    }

    @Test
    fun `GIVEN private browsing is unlocked WHEN the selection is opened in private tabs THEN private tabs are added and shown`() {
        val store =
            createStore(
                state = RecentlyClosedState(listOf(mozilla, firefox), selectedTabs = setOf(mozilla)),
                appState = AppState(isPrivateScreenLocked = false),
            )

        store.dispatch(RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked)

        assertEquals(0, authorizationRequests)
        val added = browserStore.state.tabs - otherTab
        assertEquals(listOf(mozilla.url), added.map { it.content.url })
        assertTrue(added.all { it.content.private })
        assertEquals(listOf(true), tabsTrayNavigations)
        assertTrue(store.state.selectedTabs.isEmpty())
    }

    @Test
    fun `GIVEN nothing is selected WHEN private browsing is authorized THEN nothing is opened`() {
        val store = createStore()

        store.dispatch(RecentlyClosedAction.PrivateBrowsingAuthorized)

        assertEquals(listOf(otherTab), browserStore.state.tabs)
        assertTrue(tabsTrayNavigations.isEmpty())
    }

    private fun advance() = dispatcher.scheduler.advanceUntilIdle()

    private fun createStore(
        state: RecentlyClosedState = RecentlyClosedState(listOf(mozilla, firefox)),
        appState: AppState = AppState(),
    ) =
        RecentlyClosedStore(
            initialState = state,
            middleware =
                listOf(
                    RecentlyClosedNavigationMiddleware(
                        appStore = AppStore(appState),
                        browserStore = browserStore,
                        restoreTabUseCase = restoreTabUseCase,
                        recentlyClosedTabsStorage = { recentlyClosedTabsStorage },
                        fenixBrowserUseCases = fenixBrowserUseCases,
                        addTabUseCase = tabsUseCases.addTab,
                        scope = scope,
                        navigateToBrowser = { browserNavigations++ },
                        navigateToHistory = { historyNavigations++ },
                        navigateToTabsTray = { tabsTrayNavigations.add(it) },
                        navigateBack = { backNavigations++ },
                        close = { closes++ },
                        share = { shares.add(it) },
                        requirePrivateBrowsingAuthorization = { authorizationRequests++ },
                    )
                ),
        )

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

    private class FakeEngineSessionStateStorage : EngineSessionStateStorage {
        val reads = mutableListOf<String>()

        override suspend fun write(uuid: String, state: EngineSessionState) = true

        override suspend fun read(uuid: String): EngineSessionState? {
            reads.add(uuid)
            return null
        }

        override suspend fun delete(uuid: String) = Unit

        override suspend fun deleteAll() = Unit
    }
}
