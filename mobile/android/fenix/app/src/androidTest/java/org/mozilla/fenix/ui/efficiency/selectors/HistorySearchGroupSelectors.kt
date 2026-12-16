/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.efficiency.selectors

import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.library.LibraryTestTag
import org.mozilla.fenix.library.historymetadata.view.HistoryMetadataGroupTestTag
import org.mozilla.fenix.ui.efficiency.helpers.PageReadinessProfiles
import org.mozilla.fenix.ui.efficiency.helpers.Selector
import org.mozilla.fenix.ui.efficiency.helpers.SelectorContainer
import org.mozilla.fenix.ui.efficiency.helpers.SelectorStrategy

object HistorySearchGroupSelectors : SelectorContainer {
    val TOP_BAR =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = LibraryTestTag.TOP_BAR,
            description = "Library top bar",
            readiness = PageReadinessProfiles.IDENTITY_ANCHOR,
        )

    val ITEM =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = LibraryTestTag.SITE_ITEM,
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
            secondaryValue = LibraryTestTag.TOP_BAR,
            description = "'$searchTerm' search group toolbar title",
        )

    // A Compose node, so mozLongClick holds the press for the full long-press duration through the Compose
    // test input; a short UiAutomator press would be handled as a tap and open the page instead.
    @Suppress("ktlint:standard:function-naming", "FunctionName")
    fun ITEM_WITH_URL(url: String = "") =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TEXT_UNDER_TAG,
            value = url,
            secondaryValue = HistoryMetadataGroupTestTag.LIST,
            description = "Search group item '$url'",
        )

    val MULTI_SELECT_OVERFLOW_BUTTON =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = LibraryTestTag.OVERFLOW_MENU_BUTTON,
            description = "Multi-select toolbar overflow button",
        )

    // The Delete entry in the multi-selection toolbar's overflow menu. Matched on text, which the per-row
    // delete crosses do not have — they carry "Delete" as a content description only.
    val MULTI_SELECT_DELETE_MENU_ITEM =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TEXT,
            value = getStringResource(R.string.bookmark_menu_delete_button),
            description = "Multi-select overflow Delete menu item",
        )
}
