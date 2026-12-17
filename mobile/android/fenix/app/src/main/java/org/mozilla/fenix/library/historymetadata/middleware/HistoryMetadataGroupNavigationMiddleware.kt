/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.middleware

import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.feature.tabs.TabsUseCases
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.components.AppStore
import org.mozilla.fenix.components.usecases.FenixBrowserUseCases
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState

/**
 * [Middleware] opening, sharing and navigating away from the history items of a search group.
 *
 * @param appStore The [AppStore] holding the browsing mode and whether private browsing is locked.
 * @param fenixBrowserUseCases Used to open a history item in the current tab.
 * @param selectOrAddTabUseCase Used to open a history item in the tab it was opened from, or in a new tab.
 * @param addTabUseCase Used to open history items in new tabs.
 * @param isHomepageAsNewTabEnabled Whether a history item opened from the list replaces the current tab.
 * @param navigateToBrowser Shows the browser.
 * @param navigateToTabsTray Shows the normal or private tabs.
 * @param navigateBack Leaves the search group screen.
 * @param share Shares pages.
 * @param requirePrivateBrowsingAuthorization Asks the user to unlock private browsing, dispatching a
 *   [HistoryMetadataGroupAction.PrivateBrowsingAuthorized] when successful.
 */
@Suppress("LongParameterList")
class HistoryMetadataGroupNavigationMiddleware(
    private val appStore: AppStore,
    private val fenixBrowserUseCases: FenixBrowserUseCases,
    private val selectOrAddTabUseCase: TabsUseCases.SelectOrAddUseCase,
    private val addTabUseCase: TabsUseCases.AddNewTabUseCase,
    private val isHomepageAsNewTabEnabled: () -> Boolean,
    private val navigateToBrowser: () -> Unit,
    private val navigateToTabsTray: (isPrivate: Boolean) -> Unit,
    private val navigateBack: () -> Unit,
    private val share: (List<ShareData>) -> Unit,
    private val requirePrivateBrowsingAuthorization: () -> Unit,
) : Middleware<HistoryMetadataGroupState, HistoryMetadataGroupAction> {

    override fun invoke(
        store: Store<HistoryMetadataGroupState, HistoryMetadataGroupAction>,
        next: (HistoryMetadataGroupAction) -> Unit,
        action: HistoryMetadataGroupAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is HistoryMetadataGroupAction.ItemClicked ->
                if (!preReductionState.isInSelectionMode) {
                    open(action.item)
                }
            is HistoryMetadataGroupAction.NavigationIconClicked ->
                if (!preReductionState.isInSelectionMode) {
                    navigateBack()
                }
            is HistoryMetadataGroupAction.SelectionAction.ShareClicked ->
                share(
                    preReductionState.selectedItems.map {
                        ShareData(url = it.url, title = it.title, private = appStore.state.mode.isPrivate)
                    }
                )
            is HistoryMetadataGroupAction.SelectionAction.OpenInNormalTabsClicked ->
                openInNewTabs(preReductionState.selectedItems, isPrivate = false)
            is HistoryMetadataGroupAction.SelectionAction.OpenInPrivateTabsClicked ->
                if (appStore.state.isPrivateScreenLocked) {
                    requirePrivateBrowsingAuthorization()
                } else {
                    store.dispatch(HistoryMetadataGroupAction.PrivateBrowsingAuthorized)
                }
            is HistoryMetadataGroupAction.PrivateBrowsingAuthorized ->
                if (preReductionState.isInSelectionMode) {
                    openInNewTabs(preReductionState.selectedItems, isPrivate = true)
                }
            else -> Unit
        }
    }

    private fun open(item: History.Metadata) {
        if (isHomepageAsNewTabEnabled()) {
            fenixBrowserUseCases.loadUrlOrSearch(
                searchTermOrURL = item.url,
                newTab = false,
                private = appStore.state.mode.isPrivate,
            )
        } else {
            selectOrAddTabUseCase(item.url, item.historyMetadataKey)
        }
        navigateToBrowser()
    }

    private fun openInNewTabs(items: Set<History.Metadata>, isPrivate: Boolean) {
        items.forEach { addTabUseCase(it.url, private = isPrivate) }
        navigateToTabsTray(isPrivate)
    }
}
