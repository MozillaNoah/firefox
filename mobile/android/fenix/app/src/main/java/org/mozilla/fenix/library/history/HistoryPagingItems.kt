/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.AndroidUiDispatcher
import androidx.paging.CombinedLoadStates
import androidx.paging.ItemSnapshotList
import androidx.paging.PagingData
import androidx.paging.PagingDataEvent
import androidx.paging.PagingDataPresenter
import kotlinx.coroutines.flow.StateFlow

/**
 * Exposes paged [History] items to Compose, backed by a [PagingDataPresenter].
 *
 * Reading an item through [get] notifies the presenter so that the next pages are loaded as the list is scrolled.
 * Paging events are presented on the Compose UI dispatcher, so [collectFrom] is expected to be called from a
 * composition-scoped coroutine.
 */
class HistoryPagingItems {
    private val presenter =
        object : PagingDataPresenter<History>(mainContext = AndroidUiDispatcher.Main) {
            override suspend fun presentPagingDataEvent(event: PagingDataEvent<History>) {
                items = snapshot()
            }
        }

    private var items: ItemSnapshotList<History> by mutableStateOf(presenter.snapshot())

    /** Number of items currently known by the presenter, including placeholders. */
    val itemCount: Int
        get() = items.size

    /** Load states of the underlying paging source. */
    val loadState: StateFlow<CombinedLoadStates?> = presenter.loadStateFlow

    /**
     * Returns the item at [index], or `null` for a placeholder or an index that is no longer valid, and lets the
     * presenter know the item is being displayed so it can load further pages.
     */
    operator fun get(index: Int): History? {
        if (index !in 0 until presenter.size) return null
        presenter[index]
        return peek(index)
    }

    /** Returns the item at [index] without triggering any page load. */
    fun peek(index: Int): History? = items.getOrNull(index)

    /** Reloads the data from the paging source. */
    fun refresh() = presenter.refresh()

    /** Collects and presents [pagingData], suspending until the caller is cancelled. */
    suspend fun collectFrom(pagingData: PagingData<History>) = presenter.collectFrom(pagingData)
}
