/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.middleware

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.action.HistoryMetadataAction
import mozilla.components.browser.state.action.RecentlyClosedAction
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.concept.storage.HistoryStorage
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import mozilla.components.lib.state.ext.flow
import org.mozilla.fenix.components.history.PagedHistoryProvider
import org.mozilla.fenix.components.history.toHistory
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.RemoveTimeFrame
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState

/** The number of history items loaded from storage at once. */
internal const val HISTORY_PAGE_SIZE = 25

/**
 * [Middleware] loading the history from storage, page by page, and removing history from storage.
 *
 * @param historyProvider Provides pages of history items.
 * @param historyStorage The storage history is removed from.
 * @param browserStore The [BrowserStore] holding the recently closed tabs and the history metadata search groups.
 * @param syncHistory Syncs the history with the other devices of the user's account.
 * @param scope The [CoroutineScope] history is loaded and removed in.
 * @param pageSize The number of history items loaded from storage at once.
 */
class HistoryDataMiddleware(
    private val historyProvider: PagedHistoryProvider,
    private val historyStorage: HistoryStorage,
    private val browserStore: BrowserStore,
    private val syncHistory: suspend () -> Unit,
    private val scope: CoroutineScope,
    private val pageSize: Int = HISTORY_PAGE_SIZE,
) : Middleware<HistoryState, HistoryAction> {

    private var loadJob: Job? = null

    override fun invoke(
        store: Store<HistoryState, HistoryAction>,
        next: (HistoryAction) -> Unit,
        action: HistoryAction,
    ) {
        val preReductionState = store.state
        next(action)

        when (action) {
            is HistoryAction.Init -> {
                observeRecentlyClosedTabs(store)
                if (store.state.items.isEmpty()) {
                    store.loadFirstPage()
                } else {
                    store.reload()
                }
            }
            is HistoryAction.LoadMoreRequested -> {
                val pagination = store.state.pagination
                if (!pagination.isLoading && !pagination.isEndReached) {
                    store.load(offset = pagination.nextOffset, count = pageSize, replace = false)
                }
            }
            is HistoryAction.RefreshRequested ->
                scope.launch {
                    syncHistory()
                    store.loadFirstPage()?.join()
                    store.dispatch(HistoryAction.RefreshFinished)
                }
            is HistoryAction.DeleteItemClicked -> store.delete(setOf(action.item))
            is HistoryAction.SelectionAction.DeleteClicked -> store.delete(preReductionState.selectedItems)
            is HistoryAction.DeleteTimeRangeConfirmed -> store.deleteTimeRange(action.timeFrame)
            else -> Unit
        }
    }

    private fun observeRecentlyClosedTabs(store: Store<HistoryState, HistoryAction>) {
        scope.launch {
            browserStore
                .flow()
                .map { it.closedTabs.size }
                .distinctUntilChanged()
                .collect { store.dispatch(HistoryAction.RecentlyClosedTabsCountChanged(it)) }
        }
    }

    private fun Store<HistoryState, HistoryAction>.loadFirstPage() = load(offset = 0, count = pageSize, replace = true)

    /** Reloads all the history loaded so far, e.g. after history was removed from storage. */
    private fun Store<HistoryState, HistoryAction>.reload() =
        load(offset = 0, count = maxOf(pageSize, state.pagination.nextOffset), replace = true)

    /**
     * Loads [count] history items from [offset]. A load replacing the loaded items cancels the one in progress, while a
     * load adding to them is skipped if another one is in progress.
     */
    private fun Store<HistoryState, HistoryAction>.load(offset: Int, count: Int, replace: Boolean): Job? {
        if (replace) {
            loadJob?.cancel()
        } else if (loadJob?.isActive == true) {
            return null
        }

        dispatch(HistoryAction.LoadStarted)
        return scope
            .launch {
                val items = historyProvider.getHistory(offset, count).map { it.toHistory() }
                dispatch(
                    HistoryAction.ItemsLoaded(
                        items = items,
                        nextOffset = offset + count,
                        isEndReached = items.isEmpty(),
                        replace = replace,
                    )
                )
            }
            .also { loadJob = it }
    }

    private fun Store<HistoryState, HistoryAction>.delete(items: Set<History>) {
        if (items.isEmpty()) return

        dispatch(HistoryAction.DeletionStarted)
        scope.launch {
            for (item in items) {
                when (item) {
                    is History.Regular -> historyStorage.deleteVisitsFor(item.url)
                    is History.Group -> {
                        historyProvider.deleteMetadataSearchGroup(item)
                        browserStore.dispatch(HistoryMetadataAction.DisbandSearchGroupAction(searchTerm = item.title))
                    }
                    // Metadata items are only shown inside of groups.
                    is History.Metadata -> Unit
                }
            }
            dispatch(HistoryAction.DeletionFinished)
            reload()
        }
    }

    private fun Store<HistoryState, HistoryAction>.deleteTimeRange(timeFrame: RemoveTimeFrame?) {
        dispatch(HistoryAction.DeletionStarted)
        scope.launch {
            if (timeFrame == null) {
                historyStorage.deleteEverything()
            } else {
                val range = timeFrame.toLongRange()
                historyStorage.deleteVisitsBetween(startTime = range.first, endTime = range.last)
            }
            browserStore.dispatch(RecentlyClosedAction.RemoveAllClosedTabAction)
            browserStore.dispatch(EngineAction.PurgeHistoryAction)
            dispatch(HistoryAction.DeletionFinished)
            loadFirstPage()
        }
    }
}
