/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.robots

import android.net.Uri
import android.util.Log
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.Constants.LONG_CLICK_DURATION
import org.mozilla.fenix.helpers.Constants.TAG
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.helpers.TestAssetHelper.waitingTime
import org.mozilla.fenix.library.recentlyclosed.ui.RecentlyClosedTestTag
import org.mozilla.fenix.library.ui.LibraryTopAppBarTestTag

/** Implementation of Robot Pattern for the recently closed tabs menu. */
class RecentlyClosedTabsRobot(private val composeTestRule: ComposeTestRule) {

    fun waitForListToExist() {
        Log.i(TAG, "waitForListToExist: Waiting for $waitingTime ms for recently closed tabs list to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(RecentlyClosedTestTag.LIST), waitingTime)
        Log.i(TAG, "waitForListToExist: Waited for $waitingTime ms for recently closed tabs list to exist")
    }

    fun verifyRecentlyClosedTabsMenuView() {
        Log.i(
            TAG,
            "verifyRecentlyClosedTabsMenuView: Trying to verify that the recently closed tabs menu view is visible",
        )
        composeTestRule
            .onNode(
                hasText(getStringResource(R.string.library_recently_closed_tabs))
                    .and(hasAnyAncestor(hasTestTag(LibraryTopAppBarTestTag.TOOLBAR)))
            )
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag(LibraryTopAppBarTestTag.NAVIGATE_UP_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(RecentlyClosedTestTag.CLOSE_BUTTON).assertIsDisplayed()
        composeTestRule
            .onNodeWithTag(RecentlyClosedTestTag.SHOW_FULL_HISTORY)
            .assertIsDisplayed()
            .assert(hasText(getStringResource(R.string.recently_closed_show_full_history)))
        Log.i(TAG, "verifyRecentlyClosedTabsMenuView: Verified that the recently closed tabs menu view is visible")
    }

    fun verifyEmptyRecentlyClosedTabsList() {
        Log.i(TAG, "verifyEmptyRecentlyClosedTabsList: Waiting for $waitingTime ms for the empty view to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(RecentlyClosedTestTag.EMPTY), waitingTime)
        Log.i(TAG, "verifyEmptyRecentlyClosedTabsList: Waited for $waitingTime ms for the empty view to exist")
        Log.i(
            TAG,
            "verifyEmptyRecentlyClosedTabsList: Trying to verify that the empty recently closed tabs list is visible",
        )
        composeTestRule
            .onNodeWithTag(RecentlyClosedTestTag.EMPTY)
            .assertIsDisplayed()
            .assert(hasText(getStringResource(R.string.recently_closed_empty_message)))
        Log.i(TAG, "verifyEmptyRecentlyClosedTabsList: Verified that the empty recently closed tabs list is visible")
    }

    fun verifyRecentlyClosedTabsPageTitle(title: String) {
        Log.i(TAG, "verifyRecentlyClosedTabsPageTitle: Waiting for $waitingTime ms for tab with title: $title to exist")
        composeTestRule.waitUntilAtLeastOneExists(recentlyClosedItem(title), waitingTime)
        Log.i(TAG, "verifyRecentlyClosedTabsPageTitle: Waited for $waitingTime ms for tab with title: $title to exist")
        Log.i(TAG, "verifyRecentlyClosedTabsPageTitle: Trying to verify that the tab with title: $title is visible")
        composeTestRule.onAllNodes(recentlyClosedItem(title)).onFirst().assertIsDisplayed()
        Log.i(TAG, "verifyRecentlyClosedTabsPageTitle: Verified that the tab with title: $title is visible")
    }

    fun verifyRecentlyClosedTabsUrl(expectedUrl: Uri) {
        val item = recentlyClosedItem(expectedUrl.toString())
        Log.i(TAG, "verifyRecentlyClosedTabsUrl: Waiting for $waitingTime ms for tab with url: $expectedUrl to exist")
        composeTestRule.waitUntilAtLeastOneExists(item, waitingTime)
        Log.i(TAG, "verifyRecentlyClosedTabsUrl: Waited for $waitingTime ms for tab with url: $expectedUrl to exist")
        Log.i(TAG, "verifyRecentlyClosedTabsUrl: Trying to verify that the tab with url: $expectedUrl is visible")
        composeTestRule.onAllNodes(item).onFirst().assertIsDisplayed()
        Log.i(TAG, "verifyRecentlyClosedTabsUrl: Verified that the tab with url: $expectedUrl is visible")
    }

    fun verifyRecentlyClosedItemSelected(url: Uri) {
        Log.i(TAG, "verifyRecentlyClosedItemSelected: Trying to verify that the tab with url: $url is selected")
        composeTestRule.onNode(recentlyClosedItem(url.toString())).assertIsDisplayed().assertIsSelected()
        Log.i(TAG, "verifyRecentlyClosedItemSelected: Verified that the tab with url: $url is selected")
    }

    fun longClickRecentlyClosedItem(url: Uri) {
        val item = recentlyClosedItem(url.toString())
        Log.i(TAG, "longClickRecentlyClosedItem: Waiting for $waitingTime ms for tab with url: $url to exist")
        composeTestRule.waitUntilAtLeastOneExists(item, waitingTime)
        Log.i(TAG, "longClickRecentlyClosedItem: Waited for $waitingTime ms for tab with url: $url to exist")
        Log.i(TAG, "longClickRecentlyClosedItem: Trying to long click tab with url: $url")
        composeTestRule.onNode(item).performTouchInput { longClick(durationMillis = LONG_CLICK_DURATION) }
        Log.i(TAG, "longClickRecentlyClosedItem: Long clicked tab with url: $url")
    }

    fun clickDeleteRecentlyClosedTabs(url: Uri) {
        val deleteButton =
            hasContentDescription(getStringResource(R.string.history_delete_item))
                .and(hasAnyAncestor(recentlyClosedItem(url.toString())))
        Log.i(TAG, "clickDeleteRecentlyClosedTabs: Waiting for $waitingTime ms for tab with url: $url to exist")
        composeTestRule.waitUntilAtLeastOneExists(deleteButton, waitingTime)
        Log.i(TAG, "clickDeleteRecentlyClosedTabs: Waited for $waitingTime ms for tab with url: $url to exist")
        Log.i(TAG, "clickDeleteRecentlyClosedTabs: Trying to click the delete button of the tab with url: $url")
        composeTestRule.onNode(deleteButton).performClick()
        Log.i(TAG, "clickDeleteRecentlyClosedTabs: Clicked the delete button of the tab with url: $url")
    }

    class Transition(private val composeTestRule: ComposeTestRule) {
        fun clickRecentlyClosedItem(title: String, interact: BrowserRobot.() -> Unit): BrowserRobot.Transition {
            val item = recentlyClosedItem(title)
            Log.i(TAG, "clickRecentlyClosedItem: Waiting for $waitingTime ms for tab with title: $title to exist")
            composeTestRule.waitUntilAtLeastOneExists(item, waitingTime)
            Log.i(TAG, "clickRecentlyClosedItem: Waited for $waitingTime ms for tab with title: $title to exist")
            Log.i(TAG, "clickRecentlyClosedItem: Trying to click the recently closed tab with title: $title")
            composeTestRule.onAllNodes(item).onFirst().performClick()
            Log.i(TAG, "clickRecentlyClosedItem: Clicked the recently closed tab with title: $title")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun goBackToHistoryMenu(interact: HistoryRobot.() -> Unit): HistoryRobot.Transition {
            Log.i(TAG, "goBackToHistoryMenu: Trying to click navigate up toolbar button")
            composeTestRule.onNodeWithTag(LibraryTopAppBarTestTag.NAVIGATE_UP_BUTTON).performClick()
            Log.i(TAG, "goBackToHistoryMenu: Clicked navigate up toolbar button")

            HistoryRobot(composeTestRule).interact()
            return HistoryRobot.Transition(composeTestRule)
        }
    }
}

private fun recentlyClosedItem(text: String): SemanticsMatcher =
    hasTestTag(RecentlyClosedTestTag.ITEM).and(hasText(text))
