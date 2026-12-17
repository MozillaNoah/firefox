/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.robots

import android.net.Uri
import android.text.format.DateUtils
import android.util.Log
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertTrue
import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.Constants.LONG_CLICK_DURATION
import org.mozilla.fenix.helpers.Constants.TAG
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.helpers.MatcherHelper.assertUIObjectExists
import org.mozilla.fenix.helpers.MatcherHelper.itemContainingText
import org.mozilla.fenix.helpers.MatcherHelper.itemWithText
import org.mozilla.fenix.helpers.TestAssetHelper.waitingTime
import org.mozilla.fenix.helpers.TestHelper.appContext
import org.mozilla.fenix.helpers.TestHelper.snackbarButton
import org.mozilla.fenix.library.history.ui.HistoryTestTag
import org.mozilla.fenix.library.historymetadata.ui.HistoryMetadataGroupTestTag
import org.mozilla.fenix.library.ui.LibraryTopAppBarTestTag

/** Implementation of Robot Pattern for the history menu and the history search group screen. */
class HistoryRobot(private val composeTestRule: ComposeTestRule) {

    fun verifyHistoryMenuView(historyItemExists: Boolean = false) {
        Log.i(TAG, "verifyHistoryMenuView: Waiting for $waitingTime ms for the history list to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.HISTORY_LIST), waitingTime)
        Log.i(TAG, "verifyHistoryMenuView: Waited for $waitingTime ms for the history list to exist")
        Log.i(TAG, "verifyHistoryMenuView: Trying to verify the history toolbar items are displayed")
        composeTestRule
            .onNode(
                hasText(getStringResource(R.string.library_history))
                    .and(hasAnyAncestor(hasTestTag(LibraryTopAppBarTestTag.TOOLBAR)))
            )
            .assertIsDisplayed()
        composeTestRule.navigateUpButton().assertIsDisplayed()
        composeTestRule.searchButton().assertIsDisplayed()
        composeTestRule.deleteHistoryButton().assertIsDisplayed()
        Log.i(TAG, "verifyHistoryMenuView: Verified the history toolbar items are displayed")
        Log.i(TAG, "verifyHistoryMenuView: Trying to verify the \"Recently closed tabs\" button is displayed")
        composeTestRule
            .recentlyClosedTabsButton()
            .assertIsDisplayed()
            .assert(hasText(getStringResource(R.string.library_recently_closed_tabs)))
        Log.i(TAG, "verifyHistoryMenuView: Verified the \"Recently closed tabs\" button is displayed")
        if (historyItemExists) {
            verifyHistoryListExists()
        } else {
            verifyEmptyHistoryView()
        }
    }

    fun verifyEmptyHistoryView() {
        Log.i(TAG, "verifyEmptyHistoryView: Waiting for $waitingTime ms for empty history list view to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.EMPTY_HISTORY), waitingTime)
        Log.i(TAG, "verifyEmptyHistoryView: Waited for $waitingTime ms for empty history list view to exist")
        Log.i(TAG, "verifyEmptyHistoryView: Trying to verify empty history list view")
        composeTestRule
            .onNodeWithTag(HistoryTestTag.EMPTY_HISTORY)
            .assertIsDisplayed()
            .assert(hasText(getStringResource(R.string.history_empty_message)))
        Log.i(TAG, "verifyEmptyHistoryView: Verified empty history list view")
    }

    fun verifyHistoryListExists() {
        Log.i(TAG, "verifyHistoryListExists: Waiting for $waitingTime ms for a history item to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.ITEM), waitingTime)
        Log.i(TAG, "verifyHistoryListExists: Waited for $waitingTime ms for a history item to exist")
        Log.i(TAG, "verifyHistoryListExists: Trying to verify the history list is displayed")
        composeTestRule.onNodeWithTag(HistoryTestTag.HISTORY_LIST).assertIsDisplayed()
        Log.i(TAG, "verifyHistoryListExists: Verified the history list is displayed")
    }

    fun verifyVisitedTimeTitle(timestamp: Long = System.currentTimeMillis()) {
        val expectedTitle =
            DateUtils.formatDateTime(
                appContext,
                timestamp,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR,
            )
        val header = hasTestTag(HistoryTestTag.HEADER).and(hasText(expectedTitle))
        Log.i(TAG, "verifyVisitedTimeTitle: Waiting for $waitingTime ms for \"$expectedTitle\" title to exist")
        composeTestRule.waitUntilAtLeastOneExists(header, waitingTime)
        Log.i(TAG, "verifyVisitedTimeTitle: Waited for $waitingTime ms for \"$expectedTitle\" title to exist")
        Log.i(TAG, "verifyVisitedTimeTitle: Trying to verify \"$expectedTitle\" chronological timeline title")
        composeTestRule.onAllNodes(header).onFirst().assertIsDisplayed()
        Log.i(TAG, "verifyVisitedTimeTitle: Verified \"$expectedTitle\" chronological timeline title")
    }

    fun verifyHistoryItemExists(shouldExist: Boolean, item: String) =
        assertUIObjectExists(itemContainingText(item), exists = shouldExist)

    fun verifyFirstTestPageTitle(title: String) {
        Log.i(TAG, "verifyFirstTestPageTitle: Waiting for $waitingTime ms for a history item to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.ITEM), waitingTime)
        Log.i(TAG, "verifyFirstTestPageTitle: Waited for $waitingTime ms for a history item to exist")
        Log.i(TAG, "verifyFirstTestPageTitle: Trying to verify $title page title is visible")
        composeTestRule.onAllNodesWithTag(HistoryTestTag.ITEM).onFirst().assertIsDisplayed().assert(hasText(title))
        Log.i(TAG, "verifyFirstTestPageTitle: Verified $title page title is visible")
    }

    fun verifyTestPageUrl(expectedUrl: Uri) = assertUIObjectExists(itemWithText(expectedUrl.toString()))

    fun verifyDeleteConfirmationMessage() {
        Log.i(TAG, "verifyDeleteConfirmationMessage: Waiting for $waitingTime ms for the delete dialog to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.DELETE_DIALOG), waitingTime)
        Log.i(TAG, "verifyDeleteConfirmationMessage: Waited for $waitingTime ms for the delete dialog to exist")
        Log.i(TAG, "verifyDeleteConfirmationMessage: Trying to verify the delete dialog title and message")
        composeTestRule.onNodeWithText(getStringResource(R.string.delete_history_prompt_title)).assertIsDisplayed()
        composeTestRule.onNodeWithText(getStringResource(R.string.delete_history_prompt_body_2)).assertIsDisplayed()
        Log.i(TAG, "verifyDeleteConfirmationMessage: Verified the delete dialog title and message")
    }

    fun clickDeleteHistoryButton(item: String) {
        Log.i(TAG, "clickDeleteHistoryButton: Waiting for $waitingTime ms for item: $item to exist")
        composeTestRule.waitUntilAtLeastOneExists(deleteItemButton(item), waitingTime)
        Log.i(TAG, "clickDeleteHistoryButton: Waited for $waitingTime ms for item: $item to exist")
        Log.i(TAG, "clickDeleteHistoryButton: Trying to click delete history button for item: $item")
        composeTestRule.onNode(deleteItemButton(item)).performClick()
        Log.i(TAG, "clickDeleteHistoryButton: Clicked delete history button for item: $item")
    }

    fun verifyDeleteHistoryItemButton(historyItemTitle: String) {
        Log.i(
            TAG,
            "verifyDeleteHistoryItemButton: Trying to verify delete history button for item: $historyItemTitle is visible",
        )
        composeTestRule.onNode(deleteItemButton(historyItemTitle)).assertIsDisplayed()
        Log.i(
            TAG,
            "verifyDeleteHistoryItemButton: Verified delete history button for item: $historyItemTitle is visible",
        )
    }

    fun longClickHistoryItem(url: Uri) {
        val item = historyItem(url.toString())
        Log.i(TAG, "longClickHistoryItem: Waiting for $waitingTime ms for item with url: $url to exist")
        composeTestRule.waitUntilAtLeastOneExists(item, waitingTime)
        Log.i(TAG, "longClickHistoryItem: Waited for $waitingTime ms for item with url: $url to exist")
        Log.i(TAG, "longClickHistoryItem: Trying to long click item with url: $url")
        composeTestRule.onNode(item).performTouchInput { longClick(durationMillis = LONG_CLICK_DURATION) }
        Log.i(TAG, "longClickHistoryItem: Long clicked item with url: $url")
    }

    fun clickDeleteAllHistoryButton() {
        Log.i(TAG, "clickDeleteAllHistoryButton: Trying to click delete all history button")
        composeTestRule.deleteHistoryButton().performClick()
        Log.i(TAG, "clickDeleteAllHistoryButton: Clicked delete all history button")
    }

    fun selectEverythingOption() {
        Log.i(TAG, "selectEverythingOption: Waiting for $waitingTime ms for \"Everything\" dialog option to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.DELETE_DIALOG_EVERYTHING), waitingTime)
        Log.i(TAG, "selectEverythingOption: Waited for $waitingTime ms for \"Everything\" dialog option to exist")
        Log.i(TAG, "selectEverythingOption: Trying to click \"Everything\" dialog option")
        composeTestRule.onNodeWithTag(HistoryTestTag.DELETE_DIALOG_EVERYTHING).performClick()
        Log.i(TAG, "selectEverythingOption: Clicked \"Everything\" dialog option")
    }

    fun confirmDeleteAllHistory() {
        Log.i(TAG, "confirmDeleteAllHistory: Trying to click \"Delete\" dialog button")
        composeTestRule.onNodeWithTag(HistoryTestTag.DELETE_DIALOG_CONFIRM).assertIsDisplayed().performClick()
        Log.i(TAG, "confirmDeleteAllHistory: Clicked \"Delete\" dialog button")
    }

    fun cancelDeleteHistory() {
        Log.i(TAG, "cancelDeleteHistory: Trying to click \"Cancel\" dialog button")
        composeTestRule.onNodeWithTag(HistoryTestTag.DELETE_DIALOG_CANCEL).performClick()
        Log.i(TAG, "cancelDeleteHistory: Clicked \"Cancel\" dialog button")
    }

    fun clickDeleteSearchGroupButton() {
        Log.i(TAG, "clickDeleteSearchGroupButton: Waiting for $waitingTime ms for delete search group button to exist")
        composeTestRule.waitUntilAtLeastOneExists(
            hasTestTag(HistoryMetadataGroupTestTag.DELETE_ALL_BUTTON),
            waitingTime,
        )
        Log.i(TAG, "clickDeleteSearchGroupButton: Waited for $waitingTime ms for delete search group button to exist")
        Log.i(TAG, "clickDeleteSearchGroupButton: Trying to click delete search group button")
        composeTestRule.onNodeWithTag(HistoryMetadataGroupTestTag.DELETE_ALL_BUTTON).performClick()
        Log.i(TAG, "clickDeleteSearchGroupButton: Clicked delete search group button")
    }

    fun confirmDeleteSearchGroup() {
        Log.i(TAG, "confirmDeleteSearchGroup: Waiting for $waitingTime ms for the delete search group dialog to exist")
        composeTestRule.waitUntilAtLeastOneExists(
            hasTestTag(HistoryMetadataGroupTestTag.DELETE_ALL_DIALOG),
            waitingTime,
        )
        Log.i(TAG, "confirmDeleteSearchGroup: Waited for $waitingTime ms for the delete search group dialog to exist")
        Log.i(TAG, "confirmDeleteSearchGroup: Trying to click \"Delete\" dialog button")
        composeTestRule
            .onNodeWithTag(HistoryMetadataGroupTestTag.DELETE_ALL_DIALOG_CONFIRM)
            .assertIsDisplayed()
            .assert(hasText(getStringResource(R.string.delete_history_group_prompt_allow)))
            .performClick()
        Log.i(TAG, "confirmDeleteSearchGroup: Clicked \"Delete\" dialog button")
    }

    fun longClickSearchGroupItem(url: Uri) {
        val item = searchGroupItem(url.toString())
        Log.i(TAG, "longClickSearchGroupItem: Waiting for $waitingTime ms for group item with url: $url to exist")
        composeTestRule.waitUntilAtLeastOneExists(item, waitingTime)
        Log.i(TAG, "longClickSearchGroupItem: Waited for $waitingTime ms for group item with url: $url to exist")
        Log.i(TAG, "longClickSearchGroupItem: Trying to long click group item with url: $url")
        composeTestRule.onNode(item).performTouchInput { longClick(durationMillis = LONG_CLICK_DURATION) }
        Log.i(TAG, "longClickSearchGroupItem: Long clicked group item with url: $url")
    }

    fun verifyUndoDeleteSnackBarButton() {
        Log.i(TAG, "verifyUndoDeleteSnackBarButton: Trying to verify \"Undo\" snackbar button")
        assertTrue(snackbarButton!!.children.count { it.text == "UNDO" } == 1)
        Log.i(TAG, "verifyUndoDeleteSnackBarButton: Verified \"Undo\" snackbar button")
    }

    fun verifySearchGroupDisplayed(shouldBeDisplayed: Boolean, searchTerm: String, groupSize: Int) {
        val searchGroup =
            historyItem(searchTerm).and(hasText(getStringResource(R.string.history_search_group_sites_1, groupSize)))
        Log.i(TAG, "verifySearchGroupDisplayed: Waiting for $waitingTime ms for the history list to exist")
        composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.HISTORY_LIST), waitingTime)
        Log.i(TAG, "verifySearchGroupDisplayed: Waited for $waitingTime ms for the history list to exist")
        Log.i(
            TAG,
            "verifySearchGroupDisplayed: Trying to verify search group: $searchTerm with $groupSize sites is displayed: $shouldBeDisplayed",
        )
        if (shouldBeDisplayed) {
            composeTestRule.waitUntilAtLeastOneExists(searchGroup, waitingTime)
            composeTestRule.onAllNodes(searchGroup).onFirst().assertIsDisplayed()
        } else {
            composeTestRule.waitUntilDoesNotExist(searchGroup, waitingTime)
        }
        Log.i(
            TAG,
            "verifySearchGroupDisplayed: Verified search group: $searchTerm with $groupSize sites is displayed: $shouldBeDisplayed",
        )
    }

    fun openSearchGroup(searchTerm: String) {
        Log.i(TAG, "openSearchGroup: Waiting for $waitingTime ms for search group: $searchTerm to exist")
        composeTestRule.waitUntilAtLeastOneExists(historyItem(searchTerm), waitingTime)
        Log.i(TAG, "openSearchGroup: Waited for $waitingTime ms for search group: $searchTerm to exist")
        Log.i(TAG, "openSearchGroup: Trying to click search group: $searchTerm")
        composeTestRule.onAllNodes(historyItem(searchTerm)).onFirst().performClick()
        Log.i(TAG, "openSearchGroup: Clicked search group: $searchTerm")
    }

    class Transition(private val composeTestRule: ComposeTestRule) {
        fun goBackToHomeScreen(interact: HomeScreenRobot.() -> Unit): HomeScreenRobot.Transition {
            Log.i(TAG, "goBackToHomeScreen: Trying to click go back button")
            composeTestRule.navigateUpButton().performClick()
            Log.i(TAG, "goBackToHomeScreen: Clicked go back button")

            HomeScreenRobot(composeTestRule).interact()
            return HomeScreenRobot.Transition(composeTestRule)
        }

        fun goBack(interact: BrowserRobot.() -> Unit): BrowserRobot.Transition {
            Log.i(TAG, "goBack: Trying to click go back menu button")
            composeTestRule.navigateUpButton().performClick()
            Log.i(TAG, "goBack: Clicked go back menu button")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun openWebsite(url: Uri, interact: BrowserRobot.() -> Unit): BrowserRobot.Transition {
            val item = historyItem(url.toString())
            Log.i(TAG, "openWebsite: Waiting for $waitingTime ms for history item with url: $url to exist")
            composeTestRule.waitUntilAtLeastOneExists(item, waitingTime)
            Log.i(TAG, "openWebsite: Waited for $waitingTime ms for history item with url: $url to exist")
            Log.i(TAG, "openWebsite: Trying to click history item with url: $url")
            composeTestRule.onAllNodes(item).onFirst().performClick()
            Log.i(TAG, "openWebsite: Clicked history item with url: $url")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun openWebsiteFromSearchGroup(url: Uri, interact: BrowserRobot.() -> Unit): BrowserRobot.Transition {
            val item = searchGroupItem(url.toString())
            Log.i(TAG, "openWebsiteFromSearchGroup: Waiting for $waitingTime ms for group item with url: $url to exist")
            composeTestRule.waitUntilAtLeastOneExists(item, waitingTime)
            Log.i(TAG, "openWebsiteFromSearchGroup: Waited for $waitingTime ms for group item with url: $url to exist")
            composeTestRule.onNodeWithTag(HistoryMetadataGroupTestTag.LIST).assertIsDisplayed()
            Log.i(TAG, "openWebsiteFromSearchGroup: Trying to click group item with url: $url")
            composeTestRule.onNode(item).performClick()
            Log.i(TAG, "openWebsiteFromSearchGroup: Clicked group item with url: $url")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun openRecentlyClosedTabs(interact: RecentlyClosedTabsRobot.() -> Unit): RecentlyClosedTabsRobot.Transition {
            Log.i(
                TAG,
                "openRecentlyClosedTabs: Waiting for $waitingTime ms for \"Recently closed tabs\" button to exist",
            )
            composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.RECENTLY_CLOSED_TABS), waitingTime)
            Log.i(
                TAG,
                "openRecentlyClosedTabs: Waited for $waitingTime ms for \"Recently closed tabs\" button to exist",
            )
            Log.i(TAG, "openRecentlyClosedTabs: Trying to click \"Recently closed tabs\" button")
            composeTestRule.recentlyClosedTabsButton().performClick()
            Log.i(TAG, "openRecentlyClosedTabs: Clicked \"Recently closed tabs\" button")

            RecentlyClosedTabsRobot(composeTestRule).interact()
            return RecentlyClosedTabsRobot.Transition(composeTestRule)
        }

        fun clickSearchButton(interact: SearchRobot.() -> Unit): SearchRobot.Transition {
            Log.i(TAG, "clickSearchButton: Waiting for $waitingTime ms for search history button to exist")
            composeTestRule.waitUntilAtLeastOneExists(hasTestTag(HistoryTestTag.SEARCH_BUTTON), waitingTime)
            Log.i(TAG, "clickSearchButton: Waited for $waitingTime ms for search history button to exist")
            Log.i(TAG, "clickSearchButton: Trying to click search history button")
            composeTestRule.searchButton().performClick()
            Log.i(TAG, "clickSearchButton: Clicked search history button")

            SearchRobot(composeTestRule).interact()
            return SearchRobot.Transition(composeTestRule)
        }
    }
}

fun historyMenu(composeTestRule: ComposeTestRule, interact: HistoryRobot.() -> Unit): HistoryRobot.Transition {
    HistoryRobot(composeTestRule).interact()
    return HistoryRobot.Transition(composeTestRule)
}

private fun historyItem(text: String): SemanticsMatcher = hasTestTag(HistoryTestTag.ITEM).and(hasText(text))

private fun searchGroupItem(url: String): SemanticsMatcher =
    hasTestTag(HistoryMetadataGroupTestTag.ITEM).and(hasText(url))

private fun deleteItemButton(item: String): SemanticsMatcher =
    hasContentDescription(getStringResource(R.string.history_delete_item)).and(hasAnyAncestor(historyItem(item)))

private fun ComposeTestRule.navigateUpButton() = onNodeWithTag(LibraryTopAppBarTestTag.NAVIGATE_UP_BUTTON)

private fun ComposeTestRule.searchButton() = onNodeWithTag(HistoryTestTag.SEARCH_BUTTON)

private fun ComposeTestRule.deleteHistoryButton() = onNodeWithTag(HistoryTestTag.DELETE_HISTORY_BUTTON)

private fun ComposeTestRule.recentlyClosedTabsButton() = onNodeWithTag(HistoryTestTag.RECENTLY_CLOSED_TABS)
