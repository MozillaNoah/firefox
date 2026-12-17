/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.store

import mozilla.components.lib.state.State
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup

/**
 * The state of the History screen.
 *
 * @property items The history items loaded so far, most recent first.
 * @property pagination Which part of the history has been loaded.
 * @property selectedItems The items selected in multi-select mode. Multi-select mode is active when not empty.
 * @property recentlyClosedTabsCount The number of recently closed tabs, shown above the history list.
 * @property isRefreshing Whether a pull to refresh is syncing and reloading the history.
 * @property isDeletingItems Whether history items are being removed from storage.
 * @property isSearching Whether the history search is shown.
 * @property isDeleteDialogVisible Whether the dialog asking which time range of history to delete is shown.
 */
data class HistoryState(
    val items: List<History> = emptyList(),
    val pagination: Pagination = Pagination(),
    val selectedItems: Set<History> = emptySet(),
    val recentlyClosedTabsCount: Int = 0,
    val isRefreshing: Boolean = false,
    val isDeletingItems: Boolean = false,
    val isSearching: Boolean = false,
    val isDeleteDialogVisible: Boolean = false,
) : State {

    /**
     * Which part of the history has been loaded from storage.
     *
     * @property nextOffset The storage offset of the next page to load.
     * @property isLoading Whether a page is being loaded.
     * @property isEndReached Whether all the history has been loaded.
     */
    data class Pagination(
        val nextOffset: Int = 0,
        val isLoading: Boolean = false,
        val isEndReached: Boolean = false,
    )

    /** Whether multi-select mode is active. */
    val isInSelectionMode: Boolean
        get() = selectedItems.isNotEmpty()

    /** Whether all the history has been loaded and there is none. */
    val isEmpty: Boolean
        get() = items.isEmpty() && pagination.isEndReached

    /** Whether the "Delete history" action can be used. */
    val isDeleteHistoryEnabled: Boolean
        get() = !isEmpty || recentlyClosedTabsCount > 0

    /** The rows of the history list: the [items] in a section per day. */
    val listEntries: List<HistoryListEntry> by lazy {
        buildList {
            var currentTimeGroup: HistoryItemTimeGroup? = null
            for (item in items) {
                if (item.historyTimeGroup != currentTimeGroup) {
                    currentTimeGroup = item.historyTimeGroup
                    add(HistoryListEntry.Header(item.historyTimeGroup))
                }
                add(HistoryListEntry.Item(item))
            }
        }
    }

    /** The selected [History.Regular] and [History.Metadata] items, with selected groups replaced by their items. */
    val selectedPages: List<History>
        get() = selectedItems.flatMap { item ->
            when (item) {
                is History.Group -> item.items
                else -> listOf(item)
            }
        }
}

/** A row of the history list. */
sealed interface HistoryListEntry {
    /** A unique and stable key of the row. */
    val key: String

    /** The header of the section of the history items visited on the day of [timeGroup]. */
    data class Header(val timeGroup: HistoryItemTimeGroup) : HistoryListEntry {
        override val key: String = "header:${timeGroup.timestamp}"
    }

    /** A history [item]. */
    data class Item(val item: History) : HistoryListEntry {
        override val key: String = item.key
    }
}

/** A key uniquely identifying a [History] item of the history list. */
val History.key: String
    get() =
        when (this) {
            is History.Regular -> "regular:$visitedAt:$url"
            is History.Metadata -> "metadata:$visitedAt:$url"
            is History.Group -> "group:$title"
        }

/** The URL of the page of a [History.Regular] or [History.Metadata] item, or null for a [History.Group]. */
val History.url: String?
    get() =
        when (this) {
            is History.Regular -> url
            is History.Metadata -> url
            is History.Group -> null
        }
