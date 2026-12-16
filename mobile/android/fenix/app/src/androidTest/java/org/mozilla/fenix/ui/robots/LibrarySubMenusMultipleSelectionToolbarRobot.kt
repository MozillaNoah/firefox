/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.robots

import android.net.Uri
import android.util.Log
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso.onView
import androidx.test.espresso.assertion.ViewAssertions.matches
import androidx.test.espresso.matcher.ViewMatchers.isDisplayed
import androidx.test.espresso.matcher.ViewMatchers.withId
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.Constants.TAG
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.helpers.TestAssetHelper.waitingTime
import org.mozilla.fenix.helpers.TestHelper.mDevice
import org.mozilla.fenix.helpers.ext.waitNotNull
import org.mozilla.fenix.library.LibraryTestTag
import org.mozilla.fenix.tabstray.TabsTrayTestTag

/*
 * Implementation of Robot Pattern for the multiple selection toolbar of History and Bookmarks menus.
 */
class LibrarySubMenusMultipleSelectionToolbarRobot(private val composeTestRule: ComposeTestRule) {

    fun verifyMultiSelectionCheckmark() {
        Log.i(TAG, "verifyMultiSelectionCheckmark: Trying to verify that the multi-selection checkmark is displayed")
        composeTestRule.waitForNode(selectedLibrarySiteItem()).assertIsDisplayed()
        Log.i(TAG, "verifyMultiSelectionCheckmark: Verified that the multi-selection checkmark is displayed")
    }

    fun verifyMultiSelectionCheckmark(url: Uri) {
        Log.i(
            TAG,
            "verifyMultiSelectionCheckmark: Trying to verify that the multi-selection checkmark for item with url: $url is displayed",
        )
        composeTestRule
            .waitForNode(selectedLibrarySiteItem() and hasText(url.toString(), substring = true))
            .assertIsDisplayed()
        Log.i(
            TAG,
            "verifyMultiSelectionCheckmark: Verified that the multi-selection checkmark for item with url: $url is displayed",
        )
    }

    fun verifyMultiSelectionCounter(counterNumber: Int) {
        Log.i(
            TAG,
            "verifyMultiSelectionCounter: Trying to verify that the multi-selection toolbar containing: \"$counterNumber selected\" is displayed",
        )
        composeTestRule
            .waitForNode(
                libraryTopBarTitle(getStringResource(R.string.history_multi_select_title, counterNumber)),
                useUnmergedTree = true,
            )
            .assertIsDisplayed()
        Log.i(
            TAG,
            "verifyMultiSelectionCounter: Verified that the multi-selection toolbar containing: \"$counterNumber selected\" is displayed",
        )
    }

    fun verifyMultiSelectionCounter(counterNumber: Int, composeTestRule: ComposeTestRule) {
        Log.i(
            TAG,
            "verifyMultiSelectionCounter: Trying to verify that the multi-selection toolbar containing: \"$counterNumber selected\" is displayed",
        )
        composeTestRule.onNodeWithText("$counterNumber selected").assertIsDisplayed()
        Log.i(
            TAG,
            "verifyMultiSelectionCounter: Verified that the multi-selection toolbar containing: \"$counterNumber selected\" is displayed",
        )
    }

    fun verifyShareHistoryButton() {
        Log.i(
            TAG,
            "verifyShareHistoryButton: Trying to verify that the multi-selection share history button is displayed",
        )
        composeTestRule.waitForNode(hasTestTag(LibraryTestTag.SHARE_BUTTON)).assertIsDisplayed()
        Log.i(TAG, "verifyShareHistoryButton: Verified that the multi-selection share history button is displayed")
    }

    fun verifyShareOverlay() {
        Log.i(TAG, "verifyShareOverlay: Trying to verify that the share overlay is displayed")
        onView(withId(R.id.shareWrapper)).check(matches(isDisplayed()))
        Log.i(TAG, "verifyShareOverlay: Verified that the share overlay is displayed")
    }

    fun verifyShareTabFavicon() {
        Log.i(TAG, "verifyShareTabFavicon: Trying to verify that the shared tab favicon is displayed")
        onView(withId(R.id.share_tab_favicon)).check(matches(isDisplayed()))
        Log.i(TAG, "verifyShareTabFavicon: Verified that the shared tab favicon is displayed")
    }

    fun verifyShareTabTitle() {
        Log.i(TAG, "verifyShareTabTitle: Trying to verify that the shared tab title is displayed")
        onView(withId(R.id.share_tab_title)).check(matches(isDisplayed()))
        Log.i(TAG, "verifyShareTabTitle: Verified that the shared tab title is displayed")
    }

    fun verifyShareTabUrl() {
        Log.i(TAG, "verifyShareTabUrl: Trying to verify that the shared tab url is displayed")
        onView(withId(R.id.share_tab_url)).check(matches(isDisplayed()))
        Log.i(TAG, "verifyShareTabUrl: Verified that the shared tab url is displayed")
    }

    fun verifyCloseToolbarButton() {
        Log.i(TAG, "verifyCloseToolbarButton: Trying to verify that the navigate up toolbar button is displayed")
        composeTestRule.waitForNode(libraryNavigateUpButton()).assertIsDisplayed()
        Log.i(TAG, "verifyCloseToolbarButton: Verified that the navigate up toolbar button is displayed")
    }

    fun clickShareHistoryButton() {
        Log.i(TAG, "clickShareHistoryButton: Trying to click the multi-selection share history button")
        composeTestRule.clickNode(hasTestTag(LibraryTestTag.SHARE_BUTTON))
        Log.i(TAG, "clickShareHistoryButton: Clicked the multi-selection share history button")

        mDevice.waitNotNull(
            Until.findObject(By.text("ALL ACTIONS")),
            waitingTime,
        )
    }

    fun clickMultiSelectionDelete() {
        Log.i(TAG, "clickMultiSelectionDelete: Trying to click the multi-selection delete button")
        composeTestRule.clickNode(clickableWithText(getStringResource(R.string.bookmark_menu_delete_button)))
        Log.i(TAG, "clickMultiSelectionDelete: Clicked the multi-selection delete button")
    }

    fun clickMultiSelectDeleteButton(composeTestRule: ComposeTestRule) {
        Log.i(TAG, "clickMultiSelectDeleteButton: Trying to click the multi-selection delete button")
        redesignedBookmarksDeleteButton(composeTestRule).performClick()
        Log.i(TAG, "clickMultiSelectDeleteButton: Clicked the multi-selection delete button")
    }

    fun clickMultiSelectThreeDotButton(composeTestRule: ComposeTestRule) {
        Log.i(TAG, "clickMultiSelectThreeDotButton: Trying to click the multi-selection three dot button")
        composeTestRule
            .onNodeWithContentDescription(getStringResource(R.string.content_description_menu))
            .performClick()
        Log.i(TAG, "clickMultiSelectThreeDotButton: Clicked the multi-selection three dot button")
    }

    class Transition(private val composeTestRule: ComposeTestRule) {
        fun closeToolbarReturnToHistory(interact: HistoryRobot.() -> Unit): HistoryRobot.Transition {
            Log.i(TAG, "closeToolbarReturnToHistory: Trying to click the navigate up toolbar button")
            composeTestRule.clickNode(libraryNavigateUpButton())
            Log.i(TAG, "closeToolbarReturnToHistory: Clicked the navigate up toolbar button")

            HistoryRobot(composeTestRule).interact()
            return HistoryRobot.Transition(composeTestRule)
        }

        fun clickOpenNewTab(interact: TabDrawerRobot.() -> Unit): TabDrawerRobot.Transition {
            Log.i(TAG, "clickOpenNewTab: Trying to click the multi-select \"Open in a new tab\" context menu button")
            composeTestRule.clickNode(
                clickableWithText(getStringResource(R.string.bookmark_menu_open_in_new_tab_button))
            )
            Log.i(TAG, "clickOpenNewTab: Clicked the multi-select \"Open in a new tab\" context menu button")
            Log.i(TAG, "clickOpenNewTab: Trying to verify that the tabs tray exists")
            composeTestRule.onNodeWithTag(TabsTrayTestTag.TABS_TRAY).assertExists()
            Log.i(TAG, "clickOpenNewTab: Verified that the tabs tray exists")

            TabDrawerRobot(composeTestRule).interact()
            return TabDrawerRobot.Transition(composeTestRule)
        }

        fun clickOpenInNewTabButton(interact: TabDrawerRobot.() -> Unit): TabDrawerRobot.Transition {
            Log.i(
                TAG,
                "clickOpenInNewTabButton: Trying to click the multi-select \"Open in a new tab\" context menu button",
            )
            redesignedBookmarksOpenInNewTabButton(composeTestRule).performClick()
            Log.i(TAG, "clickOpenInNewTabButton: Clicked the multi-select \"Open in a new tab\" context menu button")
            Log.i(TAG, "clickOpenInNewTabButton: Trying to verify that the tabs tray exists")
            composeTestRule.onNodeWithTag(TabsTrayTestTag.TABS_TRAY).assertExists()
            Log.i(TAG, "clickOpenInNewTabButton: Verified that the tabs tray exists")

            TabDrawerRobot(composeTestRule).interact()
            return TabDrawerRobot.Transition(composeTestRule)
        }

        fun clickOpenPrivateTab(interact: TabDrawerRobot.() -> Unit): TabDrawerRobot.Transition {
            Log.i(
                TAG,
                "clickOpenPrivateTab: Trying to click the multi-select \"Open in a private tab\" context menu button",
            )
            composeTestRule.clickNode(
                clickableWithText(getStringResource(R.string.bookmark_menu_open_in_private_tab_button))
            )
            Log.i(TAG, "clickOpenPrivateTab: Clicked the multi-select \"Open in a private tab\" context menu button")

            TabDrawerRobot(composeTestRule).interact()
            return TabDrawerRobot.Transition(composeTestRule)
        }
    }
}

fun multipleSelectionToolbar(
    composeTestRule: ComposeTestRule,
    interact: LibrarySubMenusMultipleSelectionToolbarRobot.() -> Unit,
): LibrarySubMenusMultipleSelectionToolbarRobot.Transition {
    LibrarySubMenusMultipleSelectionToolbarRobot(composeTestRule).interact()
    return LibrarySubMenusMultipleSelectionToolbarRobot.Transition(composeTestRule)
}

private fun redesignedBookmarksOpenInNewTabButton(composeTestRule: ComposeTestRule) =
    composeTestRule.onNodeWithText(getStringResource(R.string.bookmark_menu_open_in_new_tab_button))

private fun redesignedBookmarksDeleteButton(composeTestRule: ComposeTestRule) =
    composeTestRule.onNodeWithText(getStringResource(R.string.bookmark_menu_delete_button))
