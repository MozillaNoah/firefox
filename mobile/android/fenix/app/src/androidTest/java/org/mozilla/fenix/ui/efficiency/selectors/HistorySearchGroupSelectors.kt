/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.efficiency.selectors

import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.library.historymetadata.ui.HistoryMetadataGroupTestTag
import org.mozilla.fenix.library.ui.LibraryTopAppBarTestTag
import org.mozilla.fenix.ui.efficiency.helpers.PageReadinessProfiles
import org.mozilla.fenix.ui.efficiency.helpers.Selector
import org.mozilla.fenix.ui.efficiency.helpers.SelectorContainer
import org.mozilla.fenix.ui.efficiency.helpers.SelectorStrategy

object HistorySearchGroupSelectors : SelectorContainer {
    val TOOLBAR =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = LibraryTopAppBarTestTag.TOOLBAR,
            description = "Search group toolbar",
            readiness = PageReadinessProfiles.IDENTITY_ANCHOR,
        )

    val ITEM =
        Selector(
            strategy = SelectorStrategy.COMPOSE_ON_ALL_NODES_BY_TAG_ON_FIRST,
            value = HistoryMetadataGroupTestTag.ITEM,
            description = "Search group item",
            readiness = PageReadinessProfiles.READY_CONTENT,
        )

    // The screen's toolbar title is the search term itself, which is precisely why HistoryPage cannot stand
    // in for this screen: its arrival check demands the literal "History" title.
    @Suppress("ktlint:standard:function-naming", "FunctionName")
    fun TOOLBAR_TITLE(searchTerm: String = "") =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TEXT_UNDER_TAG,
            value = searchTerm,
            secondaryValue = LibraryTopAppBarTestTag.TOOLBAR,
            description = "'$searchTerm' search group toolbar title",
        )

    // The row merges its title and URL, so the merged node carrying the URL is the whole row. mozLongClick holds
    // a COMPOSE_BY_TEXT_MERGED node long enough to enter multi-selection mode.
    @Suppress("ktlint:standard:function-naming", "FunctionName")
    fun ITEM_WITH_URL(url: String = "") =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TEXT_MERGED,
            value = url,
            description = "Search group item '$url'",
        )

    // Every row has a delete icon with the same content description, so the row is identified by its URL.
    @Suppress("ktlint:standard:function-naming", "FunctionName")
    fun ITEM_DELETE_BUTTON(url: String = "") =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_CONTENT_DESCRIPTION_UNDER_TEXT,
            value = getStringResource(R.string.history_delete_item),
            secondaryValue = url,
            description = "Delete button for '$url'",
        )

    val MULTI_SELECT_OVERFLOW_BUTTON =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = LibraryTopAppBarTestTag.SELECTION_MENU_BUTTON,
            description = "Multi-select toolbar overflow button",
        )

    val MULTI_SELECT_DELETE_MENU_ITEM =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = LibraryTopAppBarTestTag.SELECTION_DELETE,
            description = "Multi-select overflow Delete menu item",
        )
}
