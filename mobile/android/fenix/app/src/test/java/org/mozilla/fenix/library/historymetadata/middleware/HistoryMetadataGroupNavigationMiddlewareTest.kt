/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.middleware

import io.mockk.mockk
import io.mockk.verify
import mozilla.components.browser.state.action.BrowserAction
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.action.TabListAction
import mozilla.components.browser.state.state.BrowserState
import mozilla.components.browser.state.state.createTab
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
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupStore

class HistoryMetadataGroupNavigationMiddlewareTest {

    private val mozilla = metadata("https://mozilla.org")
    private val firefox = metadata("https://firefox.com")

    private val fenixBrowserUseCases: FenixBrowserUseCases = mockk(relaxed = true)
    private val existingTab =
        createTab(url = mozilla.url, id = "existing", historyMetadata = mozilla.historyMetadataKey)
    private val otherTab = createTab(url = "https://example.org", id = "other")
    private val browserStore =
        BrowserStore(
            initialState = BrowserState(tabs = listOf(otherTab), selectedTabId = otherTab.id),
            middleware = listOf(IgnoreEngineActionsMiddleware()),
        )
    private val tabsUseCases = TabsUseCases(browserStore)

    private var browserNavigations = 0
    private val tabsTrayNavigations = mutableListOf<Boolean>()
    private var backNavigations = 0
    private val shares = mutableListOf<List<ShareData>>()
    private var authorizationRequests = 0

    private fun createStore(
        state: HistoryMetadataGroupState = HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla, firefox)),
        appState: AppState = AppState(),
        isHomepageAsNewTabEnabled: Boolean = false,
    ) =
        HistoryMetadataGroupStore(
            initialState = state,
            middleware =
                listOf(
                    HistoryMetadataGroupNavigationMiddleware(
                        appStore = AppStore(appState),
                        fenixBrowserUseCases = fenixBrowserUseCases,
                        selectOrAddTabUseCase = tabsUseCases.selectOrAddTab,
                        addTabUseCase = tabsUseCases.addTab,
                        isHomepageAsNewTabEnabled = { isHomepageAsNewTabEnabled },
                        navigateToBrowser = { browserNavigations++ },
                        navigateToTabsTray = { tabsTrayNavigations.add(it) },
                        navigateBack = { backNavigations++ },
                        share = { shares.add(it) },
                        requirePrivateBrowsingAuthorization = { authorizationRequests++ },
                    )
                ),
        )

    @Test
    fun `GIVEN a tab was opened from the item WHEN the item is clicked THEN that tab is selected and the browser is shown`() {
        browserStore.dispatch(TabListAction.AddTabAction(existingTab))
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.ItemClicked(mozilla))

        assertEquals(existingTab.id, browserStore.state.selectedTabId)
        assertEquals(2, browserStore.state.tabs.size)
        assertEquals(1, browserNavigations)
        verify(exactly = 0) { fenixBrowserUseCases.loadUrlOrSearch(any(), any(), any()) }
    }

    @Test
    fun `GIVEN no tab was opened from the item WHEN the item is clicked THEN it is opened in a new selected tab`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.ItemClicked(firefox))

        val selectedTab = browserStore.state.tabs.single { it.id == browserStore.state.selectedTabId }
        assertEquals(firefox.url, selectedTab.content.url)
        assertEquals(2, browserStore.state.tabs.size)
        assertEquals(1, browserNavigations)
    }

    @Test
    fun `GIVEN homepage as a new tab is enabled WHEN an item is clicked THEN it is opened in the current tab`() {
        val store = createStore(isHomepageAsNewTabEnabled = true)

        store.dispatch(HistoryMetadataGroupAction.ItemClicked(mozilla))

        verify { fenixBrowserUseCases.loadUrlOrSearch(searchTermOrURL = mozilla.url, newTab = false, private = false) }
        assertEquals(listOf(otherTab), browserStore.state.tabs)
        assertEquals(1, browserNavigations)
    }

    @Test
    fun `GIVEN homepage as a new tab is enabled and private browsing mode WHEN an item is clicked THEN it is opened privately`() {
        val store = createStore(appState = AppState(mode = BrowsingMode.Private), isHomepageAsNewTabEnabled = true)

        store.dispatch(HistoryMetadataGroupAction.ItemClicked(mozilla))

        verify { fenixBrowserUseCases.loadUrlOrSearch(searchTermOrURL = mozilla.url, newTab = false, private = true) }
        assertEquals(1, browserNavigations)
    }

    @Test
    fun `GIVEN in selection mode WHEN an item is clicked THEN nothing is opened`() {
        val store =
            createStore(
                HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla, firefox), selectedItems = setOf(firefox))
            )

        store.dispatch(HistoryMetadataGroupAction.ItemClicked(mozilla))

        assertEquals(listOf(otherTab), browserStore.state.tabs)
        assertEquals(otherTab.id, browserStore.state.selectedTabId)
        verify(exactly = 0) { fenixBrowserUseCases.loadUrlOrSearch(any(), any(), any()) }
        assertEquals(0, browserNavigations)
        assertEquals(setOf(mozilla, firefox), store.state.selectedItems)
    }

    @Test
    fun `GIVEN not in selection mode WHEN the navigation icon is clicked THEN navigate back`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.NavigationIconClicked)

        assertEquals(1, backNavigations)
    }

    @Test
    fun `GIVEN in selection mode WHEN the navigation icon is clicked THEN the selection is cleared without navigating back`() {
        val store = createStore(HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla), selectedItems = setOf(mozilla)))

        store.dispatch(HistoryMetadataGroupAction.NavigationIconClicked)

        assertEquals(0, backNavigations)
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `WHEN the selection is shared THEN the selected pages are shared`() {
        val store =
            createStore(
                HistoryMetadataGroupState(
                    SEARCH_TERM,
                    listOf(mozilla, firefox),
                    selectedItems = setOf(mozilla, firefox),
                )
            )

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.ShareClicked)

        assertEquals(
            listOf(
                listOf(
                    ShareData(url = mozilla.url, title = mozilla.title, private = false),
                    ShareData(url = firefox.url, title = firefox.title, private = false),
                )
            ),
            shares,
        )
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `GIVEN private browsing mode WHEN the selection is shared THEN the share data is private`() {
        val store =
            createStore(
                state = HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla), selectedItems = setOf(mozilla)),
                appState = AppState(mode = BrowsingMode.Private),
            )

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.ShareClicked)

        assertEquals(listOf(listOf(ShareData(url = mozilla.url, title = mozilla.title, private = true))), shares)
    }

    @Test
    fun `WHEN the selection is opened in normal tabs THEN tabs are added and the normal tabs are shown`() {
        val store =
            createStore(
                HistoryMetadataGroupState(
                    SEARCH_TERM,
                    listOf(mozilla, firefox),
                    selectedItems = setOf(mozilla, firefox),
                )
            )

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.OpenInNormalTabsClicked)

        val added = browserStore.state.tabs - otherTab
        assertEquals(listOf(mozilla.url, firefox.url), added.map { it.content.url })
        assertTrue(added.none { it.content.private })
        assertEquals(listOf(false), tabsTrayNavigations)
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `GIVEN private browsing is locked WHEN the selection is opened in private tabs THEN authorization is required`() {
        val store =
            createStore(
                state = HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla), selectedItems = setOf(mozilla)),
                appState = AppState(isPrivateScreenLocked = true),
            )

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.OpenInPrivateTabsClicked)

        assertEquals(1, authorizationRequests)
        assertEquals(listOf(otherTab), browserStore.state.tabs)
        assertTrue(tabsTrayNavigations.isEmpty())
        assertEquals(setOf(mozilla), store.state.selectedItems)
    }

    @Test
    fun `GIVEN private browsing is locked WHEN authorization succeeds THEN the selection is opened in private tabs`() {
        val store =
            createStore(
                state =
                    HistoryMetadataGroupState(
                        SEARCH_TERM,
                        listOf(mozilla, firefox),
                        selectedItems = setOf(mozilla, firefox),
                    ),
                appState = AppState(isPrivateScreenLocked = true),
            )

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.OpenInPrivateTabsClicked)
        store.dispatch(HistoryMetadataGroupAction.PrivateBrowsingAuthorized)

        val added = browserStore.state.tabs - otherTab
        assertEquals(listOf(mozilla.url, firefox.url), added.map { it.content.url })
        assertTrue(added.all { it.content.private })
        assertEquals(listOf(true), tabsTrayNavigations)
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `GIVEN private browsing is unlocked WHEN the selection is opened in private tabs THEN private tabs are added and shown`() {
        val store =
            createStore(
                state =
                    HistoryMetadataGroupState(SEARCH_TERM, listOf(mozilla, firefox), selectedItems = setOf(firefox)),
                appState = AppState(isPrivateScreenLocked = false),
            )

        store.dispatch(HistoryMetadataGroupAction.SelectionAction.OpenInPrivateTabsClicked)

        assertEquals(0, authorizationRequests)
        val added = browserStore.state.tabs - otherTab
        assertEquals(listOf(firefox.url), added.map { it.content.url })
        assertTrue(added.all { it.content.private })
        assertEquals(listOf(true), tabsTrayNavigations)
        assertTrue(store.state.selectedItems.isEmpty())
    }

    @Test
    fun `GIVEN nothing is selected WHEN private browsing is authorized THEN nothing is opened`() {
        val store = createStore()

        store.dispatch(HistoryMetadataGroupAction.PrivateBrowsingAuthorized)

        assertEquals(listOf(otherTab), browserStore.state.tabs)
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
    }
}
