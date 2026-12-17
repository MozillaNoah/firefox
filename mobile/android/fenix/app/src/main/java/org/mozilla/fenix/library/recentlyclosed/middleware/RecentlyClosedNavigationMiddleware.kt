/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.middleware

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import mozilla.components.browser.state.action.RecentlyClosedAction.RemoveClosedTabAction
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.feature.recentlyclosed.RecentlyClosedTabsStorage
import mozilla.components.feature.tabs.TabsUseCases
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.usecases.FenixBrowserUseCases
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState

/**
 * [Middleware] restoring, opening, sharing and navigating away from recently closed tabs.
 *
 * @param appStore The [AppStore] holding the browsing mode and whether private browsing is locked.
 * @param browserStore The [BrowserStore] holding the recently closed tabs.
 * @param restoreTabUseCase Used to restore a recently closed tab in normal browsing mode.
 * @param recentlyClosedTabsStorage The storage of the state of the recently closed tabs.
 * @param fenixBrowserUseCases Used to open a recently closed tab in private browsing mode.
 * @param addTabUseCase Used to open recently closed tabs in new tabs.
 * @param scope The [CoroutineScope] tabs are restored in.
 * @param navigateToBrowser Shows the browser.
 * @param navigateToHistory Shows the full history.
 * @param navigateToTabsTray Shows the normal or private tabs.
 * @param navigateBack Leaves the Recently closed tabs screen.
 * @param close Leaves the library, back to the browser or the homepage.
 * @param share Shares pages.
 * @param requirePrivateBrowsingAuthorization Asks the user to unlock private browsing, dispatching a
 *   [RecentlyClosedAction.PrivateBrowsingAuthorized] when successful.
 */
@Suppress("LongParameterList")
class RecentlyClosedNavigationMiddleware(
    private val appStore: AppStore,
    private val browserStore: BrowserStore,
    private val restoreTabUseCase: TabsUseCases.RestoreUseCase,
    private val recentlyClosedTabsStorage: () -> RecentlyClosedTabsStorage,
    private val fenixBrowserUseCases: FenixBrowserUseCases,
    private val addTabUseCase: TabsUseCases.AddNewTabUseCase,
    private val scope: CoroutineScope,
    private val navigateToBrowser: () -> Unit,
    private val navigateToHistory: () -> Unit,
    private val navigateToTabsTray: (isPrivate: Boolean) -> Unit,
    private val navigateBack: () -> Unit,
    private val close: () -> Unit,
    private val share: (List<ShareData>) -> Unit,
    private val requirePrivateBrowsingAuthorization: () -> Unit,
) : Middleware<RecentlyClosedState, RecentlyClosedAction> {

    override fun invoke(
        store: Store<RecentlyClosedState, RecentlyClosedAction>,
        next: (RecentlyClosedAction) -> Unit,
        action: RecentlyClosedAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is RecentlyClosedAction.ItemClicked ->
                if (!preReductionState.isInSelectionMode) {
                    restore(action.tab)
                }
            is RecentlyClosedAction.ShowFullHistoryClicked -> navigateToHistory()
            is RecentlyClosedAction.CloseClicked -> close()
            is RecentlyClosedAction.NavigationIconClicked,
            is RecentlyClosedAction.BackPressed ->
                if (!preReductionState.isInSelectionMode) {
                    navigateBack()
                }
            is RecentlyClosedAction.SelectionAction.ShareClicked ->
                share(
                    preReductionState.selectedTabs.map {
                        ShareData(url = it.url, title = it.title, private = it.private)
                    }
                )
            is RecentlyClosedAction.SelectionAction.OpenInNormalTabsClicked ->
                openInNewTabs(preReductionState.selectedTabs, isPrivate = false)
            is RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked ->
                if (appStore.state.isPrivateScreenLocked) {
                    requirePrivateBrowsingAuthorization()
                } else {
                    store.dispatch(RecentlyClosedAction.PrivateBrowsingAuthorized)
                }
            is RecentlyClosedAction.PrivateBrowsingAuthorized ->
                if (preReductionState.isInSelectionMode) {
                    openInNewTabs(preReductionState.selectedTabs, isPrivate = true)
                }
            else -> Unit
        }
    }

    /**
     * Restores [tab] with its state in normal browsing mode. In private browsing mode, its URL is opened in a new
     * private tab instead, keeping it in the recently closed tabs.
     */
    private fun restore(tab: TabState) {
        if (appStore.state.mode.isPrivate) {
            fenixBrowserUseCases.loadUrlOrSearch(searchTermOrURL = tab.url, newTab = true, private = true)
            navigateToBrowser()
        } else {
            scope.launch {
                restoreTabUseCase(tab, recentlyClosedTabsStorage().engineStateStorage())
                browserStore.dispatch(RemoveClosedTabAction(tab))
                navigateToBrowser()
            }
        }
    }

    private fun openInNewTabs(tabs: Set<TabState>, isPrivate: Boolean) {
        tabs.forEach { addTabUseCase(it.url, private = isPrivate) }
        navigateToTabsTray(isPrivate)
    }
}
