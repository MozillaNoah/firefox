/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.robots

import android.net.Uri
import android.text.format.DateUtils
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import org.junit.Assert.assertTrue
import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.Constants.TAG
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.helpers.TestHelper.appContext
import org.mozilla.fenix.helpers.TestHelper.snackbarButton
import org.mozilla.fenix.library.LibraryTestTag
import org.mozilla.fenix.library.history.HistoryTestTag
import org.mozilla.fenix.library.historymetadata.view.HistoryMetadataGroupTestTag

/** Implementation of Robot Pattern for the history menu. */
class HistoryRobot(private val composeTestRule: ComposeTestRule) {

    fun verifyHistoryMenuView(historyItemExists: Boolean = false) {
        Log.i(TAG, "verifyHistoryMenuView: Trying to verify the history menu view")
        composeTestRule
            .waitForNode(libraryTopBarTitle(getStringResource(R.string.library_history)), true)
            .assertIsDisplayed()
        composeTestRule.waitForNode(libraryNavigateUpButton()).assertIsDisplayed()
        listOf(
                HistoryTestTag.SEARCH_BUTTON,
                HistoryTestTag.DELETE_BUTTON,
                HistoryTestTag.RECENTLY_CLOSED_TABS_HEADER,
                HistoryTestTag.RECENTLY_CLOSED_TABS_DESCRIPTION,
                HistoryTestTag.LIST,
            )
            .forEach { composeTestRule.waitForNode(hasTestTag(it), true).assertIsDisplayed() }
        if (historyItemExists) {
            composeTestRule.waitForNode(hasTestTag(LibraryTestTag.SITE_ITEM)).assertIsDisplayed()
        } else {
            composeTestRule.waitForNode(hasTestTag(HistoryTestTag.EMPTY_VIEW), true).assertIsDisplayed()
        }
        Log.i(TAG, "verifyHistoryMenuView: Verified the history menu view")
    }

    fun verifyEmptyHistoryView() {
        Log.i(TAG, "verifyEmptyHistoryView: Trying to verify empty history list view")
        composeTestRule
            .waitForNode(hasTestTag(HistoryTestTag.EMPTY_VIEW), true)
            .assertIsDisplayed()
            .assertTextEquals(getStringResource(R.string.history_empty_message))
        Log.i(TAG, "verifyEmptyHistoryView: Verified empty history list view")
    }

    fun verifyHistoryListExists() {
        Log.i(TAG, "verifyHistoryListExists: Trying to verify that the history list exists")
        composeTestRule.waitForNode(hasTestTag(HistoryTestTag.LIST))
        Log.i(TAG, "verifyHistoryListExists: Verified that the history list exists")
    }

    fun verifyVisitedTimeTitle(timestamp: Long = System.currentTimeMillis()) {
        val expectedTitle =
            DateUtils.formatDateTime(
                appContext,
                timestamp,
                DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_YEAR,
            )
        Log.i(TAG, "verifyVisitedTimeTitle: Trying to verify \"$expectedTitle\" chronological timeline title")
        composeTestRule.waitForNode(hasTestTag(HistoryTestTag.TIME_GROUP_HEADER) and hasText(expectedTitle), true)
        Log.i(TAG, "verifyVisitedTimeTitle: Verified \"$expectedTitle\" chronological timeline title")
    }

    fun verifyHistoryItemExists(shouldExist: Boolean, item: String) {
        Log.i(TAG, "verifyHistoryItemExists: Trying to verify that history item: $item exists: $shouldExist")
        composeTestRule.assertNodeExists(librarySiteItem(item), shouldExist)
        Log.i(TAG, "verifyHistoryItemExists: Verified that history item: $item exists: $shouldExist")
    }

    fun verifyFirstTestPageTitle(title: String) {
        Log.i(TAG, "verifyFirstTestPageTitle: Trying to verify $title page title is visible")
        composeTestRule.waitForNode(librarySiteItem(title, substring = false)).assertIsDisplayed()
        Log.i(TAG, "verifyFirstTestPageTitle: Verified $title page title is visible")
    }

    fun verifyTestPageUrl(expectedUrl: Uri) {
        Log.i(TAG, "verifyTestPageUrl: Trying to verify page url: $expectedUrl is displayed")
        composeTestRule.waitForNode(librarySiteItem(expectedUrl.toString())).assertIsDisplayed()
        Log.i(TAG, "verifyTestPageUrl: Verified page url: $expectedUrl is displayed")
    }

    fun verifyDeleteConfirmationMessage() {
        Log.i(TAG, "verifyDeleteConfirmationMessage: Trying to verify the delete history dialog")
        composeTestRule
            .waitForNode(hasTestTag(HistoryTestTag.DELETE_DIALOG_TITLE), true)
            .assertTextEquals(getStringResource(R.string.delete_history_prompt_title))
        composeTestRule
            .waitForNode(hasTestTag(HistoryTestTag.DELETE_DIALOG_BODY), true)
            .assertTextEquals(getStringResource(R.string.delete_history_prompt_body_2))
        Log.i(TAG, "verifyDeleteConfirmationMessage: Verified the delete history dialog")
    }

    fun clickDeleteHistoryButton(item: String) {
        Log.i(TAG, "clickDeleteHistoryButton: Trying to click delete history button for item: $item")
        composeTestRule.clickNode(libraryItemDeleteButton(item))
        Log.i(TAG, "clickDeleteHistoryButton: Clicked delete history button for item: $item")
    }

    fun verifyDeleteHistoryItemButton(historyItemTitle: String) {
        Log.i(
            TAG,
            "verifyDeleteHistoryItemButton: Trying to verify delete history button for item: $historyItemTitle is visible",
        )
        composeTestRule.waitForNode(libraryItemDeleteButton(historyItemTitle)).assertIsDisplayed()
        Log.i(
            TAG,
            "verifyDeleteHistoryItemButton: Verified delete history button for item: $historyItemTitle is visible",
        )
    }

    fun clickDeleteAllHistoryButton() {
        Log.i(TAG, "clickDeleteAllHistoryButton: Trying to click delete all history button")
        composeTestRule.clickNode(hasTestTag(HistoryTestTag.DELETE_BUTTON))
        Log.i(TAG, "clickDeleteAllHistoryButton: Clicked delete all history button")
    }

    fun selectEverythingOption() {
        Log.i(TAG, "selectEverythingOption: Trying to click \"Everything\" dialog option")
        composeTestRule.clickNode(hasTestTag(HistoryTestTag.DELETE_DIALOG_EVERYTHING))
        Log.i(TAG, "selectEverythingOption: Clicked \"Everything\" dialog option")
    }

    fun confirmDeleteAllHistory() {
        Log.i(TAG, "confirmDeleteAllHistory: Trying to click \"Delete\" dialog button")
        composeTestRule.clickNode(clickableWithText(getStringResource(R.string.delete_browsing_data_prompt_allow)))
        Log.i(TAG, "confirmDeleteAllHistory: Clicked \"Delete\" dialog button")
    }

    fun cancelDeleteHistory() {
        Log.i(TAG, "cancelDeleteHistory: Trying to click \"Cancel\" dialog button")
        composeTestRule.clickNode(clickableWithText(getStringResource(R.string.delete_browsing_data_prompt_cancel)))
        Log.i(TAG, "cancelDeleteHistory: Clicked \"Cancel\" dialog button")
    }

    fun verifyUndoDeleteSnackBarButton() {
        Log.i(TAG, "verifyUndoDeleteSnackBarButton: Trying to verify \"Undo\" snackbar button")
        composeTestRule.waitForIdle()
        assertTrue(snackbarButton!!.children.count { it.text == "UNDO" } == 1)
        Log.i(TAG, "verifyUndoDeleteSnackBarButton: Verified \"Undo\" snackbar button")
    }

    fun verifySearchGroupDisplayed(shouldBeDisplayed: Boolean, searchTerm: String, groupSize: Int) {
        val groupSizeText =
            getStringResource(
                if (groupSize == 1) R.string.history_search_group_site_1 else R.string.history_search_group_sites_1,
                groupSize,
            )
        Log.i(
            TAG,
            "verifySearchGroupDisplayed: Trying to verify that the search group: $searchTerm with: $groupSizeText is displayed: $shouldBeDisplayed",
        )
        composeTestRule.assertNodeExists(librarySiteItem(searchTerm) and hasText(groupSizeText), shouldBeDisplayed)
        Log.i(
            TAG,
            "verifySearchGroupDisplayed: Verified that the search group: $searchTerm with: $groupSizeText is displayed: $shouldBeDisplayed",
        )
    }

    fun openSearchGroup(searchTerm: String) {
        Log.i(TAG, "openSearchGroup: Trying to click search group: $searchTerm")
        composeTestRule.clickNode(librarySiteItem(searchTerm, substring = false))
        Log.i(TAG, "openSearchGroup: Clicked search group: $searchTerm")
    }

    fun clickMultiSelectionOverflowMenuButton() {
        Log.i(TAG, "clickMultiSelectionOverflowMenuButton: Trying to click the multi-selection overflow menu button")
        composeTestRule.clickNode(hasTestTag(LibraryTestTag.OVERFLOW_MENU_BUTTON))
        Log.i(TAG, "clickMultiSelectionOverflowMenuButton: Clicked the multi-selection overflow menu button")
    }

    class Transition(private val composeTestRule: ComposeTestRule) {
        fun goBackToHomeScreen(interact: HomeScreenRobot.() -> Unit): HomeScreenRobot.Transition {
            Log.i(TAG, "goBackToHomeScreen: Trying to click go back button")
            composeTestRule.clickNode(libraryNavigateUpButton())
            Log.i(TAG, "goBackToHomeScreen: Clicked go back button")

            HomeScreenRobot(composeTestRule).interact()
            return HomeScreenRobot.Transition(composeTestRule)
        }

        fun goBack(interact: BrowserRobot.() -> Unit): BrowserRobot.Transition {
            Log.i(TAG, "goBack: Trying to click go back menu button")
            composeTestRule.clickNode(libraryNavigateUpButton())
            Log.i(TAG, "goBack: Clicked go back menu button")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun openWebsite(url: Uri, interact: BrowserRobot.() -> Unit): BrowserRobot.Transition {
            Log.i(TAG, "openWebsite: Trying to click history item with url: $url")
            composeTestRule.clickNode(librarySiteItem(url.toString()))
            Log.i(TAG, "openWebsite: Clicked history item with url: $url")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun openWebsiteFromSearchGroup(url: Uri, interact: BrowserRobot.() -> Unit): BrowserRobot.Transition {
            composeTestRule.waitForNode(hasTestTag(HistoryMetadataGroupTestTag.LIST))
            Log.i(TAG, "openWebsiteFromSearchGroup: Trying to click group item with url: $url")
            composeTestRule.clickNode(librarySiteItem(url.toString()))
            Log.i(TAG, "openWebsiteFromSearchGroup: Clicked group item with url: $url")

            BrowserRobot(composeTestRule).interact()
            return BrowserRobot.Transition(composeTestRule)
        }

        fun openRecentlyClosedTabs(interact: RecentlyClosedTabsRobot.() -> Unit): RecentlyClosedTabsRobot.Transition {
            Log.i(TAG, "openRecentlyClosedTabs: Trying to click \"Recently closed tabs\" button")
            composeTestRule.clickNode(hasTestTag(HistoryTestTag.RECENTLY_CLOSED_TABS))
            Log.i(TAG, "openRecentlyClosedTabs: Clicked \"Recently closed tabs\" button")

            RecentlyClosedTabsRobot(composeTestRule).interact()
            return RecentlyClosedTabsRobot.Transition(composeTestRule)
        }

        fun clickSearchButton(interact: SearchRobot.() -> Unit): SearchRobot.Transition {
            Log.i(TAG, "clickSearchButton: Trying to click search history button")
            composeTestRule.clickNode(hasTestTag(HistoryTestTag.SEARCH_BUTTON))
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
