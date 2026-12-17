/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.feature.tabs.TabsUseCases
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.usecases.FenixBrowserUseCases
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.url

/**
 * [Middleware] opening, sharing and navigating away from history items.
 *
 * @param appStore The [AppStore] holding the browsing mode and whether private browsing is locked.
 * @param fenixBrowserUseCases Used to open a history item in the browser.
 * @param addTabUseCase Used to open history items in new tabs.
 * @param isHomepageAsNewTabEnabled Whether a history item opened from the list replaces the current tab.
 * @param navigateToBrowser Shows the browser.
 * @param navigateToSearchGroup Shows the history items of a search group.
 * @param navigateToRecentlyClosed Shows the recently closed tabs.
 * @param navigateToTabsTray Shows the normal or private tabs.
 * @param navigateBack Leaves the History screen.
 * @param share Shares pages.
 * @param requirePrivateBrowsingAuthorization Asks the user to unlock private browsing, dispatching a
 *   [HistoryAction.PrivateBrowsingAuthorized] when successful.
 */
@Suppress("LongParameterList")
class HistoryNavigationMiddleware(
    private val appStore: AppStore,
    private val fenixBrowserUseCases: FenixBrowserUseCases,
    private val addTabUseCase: TabsUseCases.AddNewTabUseCase,
    private val isHomepageAsNewTabEnabled: () -> Boolean,
    private val navigateToBrowser: () -> Unit,
    private val navigateToSearchGroup: (History.Group) -> Unit,
    private val navigateToRecentlyClosed: () -> Unit,
    private val navigateToTabsTray: (isPrivate: Boolean) -> Unit,
    private val navigateBack: () -> Unit,
    private val share: (List<ShareData>) -> Unit,
    private val requirePrivateBrowsingAuthorization: () -> Unit,
) : Middleware<HistoryState, HistoryAction> {

    override fun invoke(
        store: Store<HistoryState, HistoryAction>,
        next: (HistoryAction) -> Unit,
        action: HistoryAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is HistoryAction.ItemClicked ->
                if (!preReductionState.isInSelectionMode) {
                    open(action.item)
                }
            is HistoryAction.RecentlyClosedClicked -> navigateToRecentlyClosed()
            is HistoryAction.NavigationIconClicked ->
                if (!preReductionState.isInSelectionMode) {
                    navigateBack()
                }
            is HistoryAction.SelectionAction.ShareClicked ->
                share(
                    preReductionState.selectedPages.mapNotNull { page ->
                        page.url?.let { url ->
                            ShareData(url = url, title = page.title, private = appStore.state.mode.isPrivate)
                        }
                    }
                )
            is HistoryAction.SelectionAction.OpenInNormalTabsClicked ->
                openInNewTabs(preReductionState.selectedPages, isPrivate = false)
            is HistoryAction.SelectionAction.OpenInPrivateTabsClicked ->
                if (appStore.state.isPrivateScreenLocked) {
                    requirePrivateBrowsingAuthorization()
                } else {
                    store.dispatch(HistoryAction.PrivateBrowsingAuthorized)
                }
            is HistoryAction.PrivateBrowsingAuthorized ->
                if (preReductionState.isInSelectionMode) {
                    openInNewTabs(preReductionState.selectedPages, isPrivate = true)
                }
            else -> Unit
        }
    }

    private fun open(item: History) {
        when (item) {
            is History.Regular -> {
                fenixBrowserUseCases.loadUrlOrSearch(
                    searchTermOrURL = item.url,
                    newTab = !isHomepageAsNewTabEnabled(),
                    private = appStore.state.mode.isPrivate,
                )
                navigateToBrowser()
            }
            is History.Group -> navigateToSearchGroup(item)
            // Metadata items are only shown inside of groups.
            is History.Metadata -> Unit
        }
    }

    private fun openInNewTabs(pages: List<History>, isPrivate: Boolean) {
        pages.mapNotNull { it.url }.forEach { url -> addTabUseCase(url, private = isPrivate) }
        navigateToTabsTray(isPrivate)
    }
}
