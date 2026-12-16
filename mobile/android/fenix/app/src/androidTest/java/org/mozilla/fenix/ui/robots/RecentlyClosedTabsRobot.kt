/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.robots

import android.net.Uri
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.Constants.TAG
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.helpers.TestAssetHelper.waitingTime
import org.mozilla.fenix.library.LibraryTestTag
import org.mozilla.fenix.library.recentlyclosed.RecentlyClosedTabsTestTag

/** Implementation of Robot Pattern for the recently closed tabs menu. */
class RecentlyClosedTabsRobot(private val composeTestRule: ComposeTestRule) {

    fun waitForListToExist() {
        Log.i(TAG, "waitForListToExist: Waiting for $waitingTime ms for recently closed tabs list to exist")
        composeTestRule.waitForNode(hasTestTag(RecentlyClosedTabsTestTag.LIST))
        Log.i(TAG, "waitForListToExist: Waited for $waitingTime ms for recently closed tabs list to exist")
    }

    fun verifyRecentlyClosedTabsMenuView() {
        Log.i(
            TAG,
            "verifyRecentlyClosedTabsMenuView: Trying to verify that the recently closed tabs menu view is visible",
        )
        composeTestRule
            .waitForNode(libraryTopBarTitle(getStringResource(R.string.library_recently_closed_tabs)), true)
            .assertIsDisplayed()
        Log.i(TAG, "verifyRecentlyClosedTabsMenuView: Verified that the recently closed tabs menu view is visible")
    }

    fun verifyEmptyRecentlyClosedTabsList() {
        Log.i(
            TAG,
            "verifyEmptyRecentlyClosedTabsList: Trying to verify that the empty recently closed tabs list is visible",
        )
        composeTestRule
            .waitForNode(hasTestTag(RecentlyClosedTabsTestTag.EMPTY_VIEW), true)
            .assertIsDisplayed()
            .assertTextEquals(getStringResource(R.string.recently_closed_empty_message))
        Log.i(TAG, "verifyEmptyRecentlyClosedTabsList: Verified that the empty recently closed tabs list is visible")
    }

    fun verifyRecentlyClosedTabsPageTitle(title: String) {
        Log.i(TAG, "verifyRecentlyClosedTabsPageTitle: Trying to verify the recently closed tab with title: $title")
        composeTestRule.waitForNode(librarySiteItem(title)).assertIsDisplayed()
        Log.i(TAG, "verifyRecentlyClosedTabsPageTitle: Verified the recently closed tab with title: $title")
    }

    fun verifyRecentlyClosedTabsUrl(expectedUrl: Uri) {
        Log.i(
            TAG,
            "verifyRecentlyClosedTabsUrl: Trying to verify that the recently closed tab with url: $expectedUrl is visible",
        )
        composeTestRule.waitForNode(librarySiteItem(expectedUrl.toString())).assertIsDisplayed()
        Log.i(
            TAG,
            "verifyRecentlyClosedTabsUrl: Verified that the recently closed tab with url: $expectedUrl is visible",
        )
    }

    fun clickDeleteRecentlyClosedTabs() {
        Log.i(TAG, "clickDeleteRecentlyClosedTabs: Trying to click the recently closed tab item delete button")
        composeTestRule.clickNode(
            hasContentDescription(getStringResource(R.string.history_delete_item)) and
                hasAnyAncestor(hasTestTag(LibraryTestTag.SITE_ITEM))
        )
        Log.i(TAG, "clickDeleteRecentlyClosedTabs: Clicked the recently closed tab item delete button")
    }

    fun clickMultiSelectionOverflowMenuButton() {
        Log.i(TAG, "clickMultiSelectionOverflowMenuButton: Trying to click the multi-selection overflow menu button")
        composeTestRule.clickNode(hasTestTag(LibraryTestTag.OVERFLOW_MENU_BUTTON))
        Log.i(TAG, "clickMultiSelectionOverflowMenuButton: Clicked the multi-selection overflow menu button")
    }

    class Transition(private val composeTestRule: ComposeTestRule) {
        fun clickRecentlyClosedItem(
            composeTestRule: ComposeTestRule,
            title: String,
            interact: BrowserRobot.() -> Unit,
        ): BrowserRobot.Transition {
            Log.i(TAG, "clickRecentlyClosedItem: Trying to click the recently closed tab with title: $title")
            composeTestRule.clickNode(librarySiteItem(title))
            Log.i(TAG, "clickRecentlyClosedItem: Clicked the recently closed tab with title: $title")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun clickOpenInNewTab(
            testRule: ComposeTestRule,
            interact: TabDrawerRobot.() -> Unit,
        ): TabDrawerRobot.Transition {
            Log.i(TAG, "clickOpenInNewTab: Trying to click the multi-select \"Open in a new tab\" context menu button")
            testRule.clickNode(clickableWithText(getStringResource(R.string.bookmark_menu_open_in_new_tab_button)))
            Log.i(TAG, "clickOpenInNewTab: Clicked the multi-select \"Open in a new tab\" context menu button")

            TabDrawerRobot(testRule).interact()
            return TabDrawerRobot.Transition(testRule)
        }

        fun clickOpenInPrivateTab(
            testRule: ComposeTestRule,
            interact: TabDrawerRobot.() -> Unit,
        ): TabDrawerRobot.Transition {
            Log.i(
                TAG,
                "clickOpenInPrivateTab: Trying to click the multi-select \"Open in a private tab\" context menu button",
            )
            testRule.clickNode(clickableWithText(getStringResource(R.string.bookmark_menu_open_in_private_tab_button)))
            Log.i(TAG, "clickOpenInPrivateTab: Clicked the multi-select \"Open in a private tab\" context menu button")

            TabDrawerRobot(testRule).interact()
            return TabDrawerRobot.Transition(testRule)
        }

        fun clickShare(interact: ShareOverlayRobot.() -> Unit): ShareOverlayRobot.Transition {
            Log.i(TAG, "clickShare: Trying to click the share recently closed tabs button")
            composeTestRule.clickNode(hasTestTag(LibraryTestTag.SHARE_BUTTON))
            Log.i(TAG, "clickShare: Clicked the share recently closed tabs button")

            ShareOverlayRobot().interact()
            return ShareOverlayRobot.Transition()
        }

        fun goBackToHistoryMenu(
            composeTestRule: ComposeTestRule,
            interact: HistoryRobot.() -> Unit,
        ): HistoryRobot.Transition {
            Log.i(TAG, "goBackToHistoryMenu: Trying to click navigate up toolbar button")
            composeTestRule.clickNode(libraryNavigateUpButton())
            Log.i(TAG, "goBackToHistoryMenu: Clicked navigate up toolbar button")

            HistoryRobot(composeTestRule).interact()
            return HistoryRobot.Transition(composeTestRule)
        }
    }
}
