/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.store

import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.Store
import org.mozilla.fenix.library.history.History

/** The [Store] holding the [HistoryState] of the History screen. */
class HistoryStore(
    initialState: HistoryState = HistoryState(),
    middleware: List<Middleware<HistoryState, HistoryAction>> = emptyList(),
) : Store<HistoryState, HistoryAction>(initialState, ::historyReducer, middleware) {
    init {
        dispatch(HistoryAction.Init)
    }
}

internal fun historyReducer(state: HistoryState, action: HistoryAction): HistoryState =
    when (action) {
        is HistoryAction.LoadStarted -> state.copy(pagination = state.pagination.copy(isLoading = true))
        is HistoryAction.ItemsLoaded -> state.withLoadedItems(action)
        is HistoryAction.RefreshRequested -> state.copy(isRefreshing = true)
        is HistoryAction.RefreshFinished -> state.copy(isRefreshing = false)
        is HistoryAction.RecentlyClosedTabsCountChanged -> state.copy(recentlyClosedTabsCount = action.count)
        is HistoryAction.ItemClicked ->
            if (state.isInSelectionMode) {
                state.toggleSelection(action.item)
            } else {
                state
            }
        is HistoryAction.ItemLongClicked -> state.copy(selectedItems = state.selectedItems + action.item)
        is HistoryAction.DeleteItemClicked -> state.withoutItems(setOf(action.item))
        is HistoryAction.NavigationIconClicked,
        is HistoryAction.BackPressed,
        is HistoryAction.SelectionAction.ShareClicked,
        is HistoryAction.SelectionAction.OpenInNormalTabsClicked,
        is HistoryAction.PrivateBrowsingAuthorized -> state.copy(selectedItems = emptySet())
        is HistoryAction.SelectionAction.DeleteClicked -> state.withoutItems(state.selectedItems)
        is HistoryAction.SearchClicked -> state.copy(isSearching = true)
        is HistoryAction.SearchDismissed -> state.copy(isSearching = false)
        is HistoryAction.DeleteHistoryClicked -> state.copy(isDeleteDialogVisible = true)
        is HistoryAction.DeleteHistoryDialogDismissed,
        is HistoryAction.DeleteTimeRangeConfirmed -> state.copy(isDeleteDialogVisible = false)
        is HistoryAction.DeletionStarted -> state.copy(isDeletingItems = true)
        is HistoryAction.DeletionFinished -> state.copy(isDeletingItems = false)
        is HistoryAction.Init,
        is HistoryAction.LoadMoreRequested,
        is HistoryAction.RecentlyClosedClicked,
        is HistoryAction.SelectionAction.OpenInPrivateTabsClicked -> state
    }

private fun HistoryState.withLoadedItems(action: HistoryAction.ItemsLoaded): HistoryState {
    val loadedItems =
        if (action.replace) {
            action.items
        } else {
            items + action.items
        }
    val newItems = loadedItems.distinctBy { it.key }.sortedByDescending { it.visitedAt }
    val newKeys = newItems.mapTo(HashSet()) { it.key }

    return copy(
        items = newItems,
        selectedItems = selectedItems.filterTo(HashSet()) { it.key in newKeys },
        pagination =
            HistoryState.Pagination(
                nextOffset = action.nextOffset,
                isLoading = false,
                isEndReached = action.isEndReached,
            ),
    )
}

private fun HistoryState.toggleSelection(item: History): HistoryState =
    if (item in selectedItems) {
        copy(selectedItems = selectedItems - item)
    } else {
        copy(selectedItems = selectedItems + item)
    }

private fun HistoryState.withoutItems(removedItems: Set<History>): HistoryState =
    copy(
        items = items - removedItems,
        selectedItems = selectedItems - removedItems,
    )
