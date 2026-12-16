/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.efficiency.selectors

import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.library.LibraryTestTag
import org.mozilla.fenix.library.recentlyclosed.RecentlyClosedTabsTestTag
import org.mozilla.fenix.ui.efficiency.helpers.Selector
import org.mozilla.fenix.ui.efficiency.helpers.SelectorContainer
import org.mozilla.fenix.ui.efficiency.helpers.SelectorGroup
import org.mozilla.fenix.ui.efficiency.helpers.SelectorStrategy

object RecentlyClosedTabsSelectors : SelectorContainer {
    enum class Group : SelectorGroup {
        EMPTY_RECENTLY_CLOSED_TABS_LIST
    }

    // Toolbar title is present whether the list is empty or populated, so it (not the empty-state view)
    // is the reliable page-arrival signal for navigateToPage().
    val MENU_TITLE =
        libraryTopBarTitle(
            title = getStringResource(R.string.library_recently_closed_tabs),
            description = "Recently closed tabs toolbar title",
        )

    // Only present when there are no recently-closed tabs. Kept out of readiness so the page
    // is reachable/assertable in the populated state too.
    val EMPTY_RECENTLY_CLOSED_TABS_LIST =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = RecentlyClosedTabsTestTag.EMPTY_VIEW,
            description = "Empty recently closed tabs view",
            groups = setOf(Group.EMPTY_RECENTLY_CLOSED_TABS_LIST),
        )

    @Suppress("FunctionName")
    fun RECENTLY_CLOSED_ITEM(title: String = "") =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TEXT_UNDER_TAG,
            value = title,
            secondaryValue = RecentlyClosedTabsTestTag.LIST,
            description = "Recently closed tab item with title: $title",
        )

    @Suppress("FunctionName")
    fun RECENTLY_CLOSED_ITEM_URL(url: String = "") =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TEXT_SUBSTRING,
            value = url,
            description = "Recently closed tab item with url: $url",
        )

    val ITEM_DELETE_BUTTON =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_CONTENT_DESCRIPTION_UNDER_TAG,
            value = getStringResource(R.string.history_delete_item),
            secondaryValue = RecentlyClosedTabsTestTag.LIST,
            description = "Recently closed tab item delete button",
        )

    val SHOW_FULL_HISTORY_BUTTON =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_TAG,
            value = RecentlyClosedTabsTestTag.SHOW_FULL_HISTORY,
            description = "Recently closed tab item show full history button",
        )

    val NAVIGATE_UP_BUTTON =
        Selector(
            strategy = SelectorStrategy.COMPOSE_BY_CONTENT_DESCRIPTION_UNDER_TAG,
            value = getStringResource(R.string.action_bar_up_description),
            secondaryValue = LibraryTestTag.TOP_BAR,
            description = "Recently closed tabs navigate up toolbar button",
        )
}
