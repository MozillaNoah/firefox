/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.robots

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import org.mozilla.fenix.R
import org.mozilla.fenix.helpers.DataGenerationHelper.getStringResource
import org.mozilla.fenix.helpers.TestAssetHelper.waitingTime
import org.mozilla.fenix.library.LibraryTestTag

/*
 * Compose helpers shared by the robots of the library screens: History, History search group and Recently closed tabs.
 */

internal fun librarySiteItem(text: String, substring: Boolean = true): SemanticsMatcher =
    hasTestTag(LibraryTestTag.SITE_ITEM) and hasText(text, substring = substring)

internal fun selectedLibrarySiteItem(): SemanticsMatcher =
    hasTestTag(LibraryTestTag.SITE_ITEM) and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true)

internal fun libraryItemDeleteButton(itemText: String): SemanticsMatcher =
    hasContentDescription(getStringResource(R.string.history_delete_item)) and hasAnyAncestor(librarySiteItem(itemText))

internal fun libraryTopBarTitle(title: String): SemanticsMatcher =
    hasText(title) and hasAnyAncestor(hasTestTag(LibraryTestTag.TOP_BAR))

internal fun libraryNavigateUpButton(): SemanticsMatcher =
    hasContentDescription(getStringResource(R.string.action_bar_up_description)) and
        hasAnyAncestor(hasTestTag(LibraryTestTag.TOP_BAR))

internal fun clickableWithText(text: String): SemanticsMatcher = hasText(text) and hasClickAction()

/** Waits for a node matching [matcher] to exist and returns the first one, failing with an [AssertionError]. */
internal fun ComposeTestRule.waitForNode(
    matcher: SemanticsMatcher,
    useUnmergedTree: Boolean = false,
    timeoutMillis: Long = waitingTime,
): SemanticsNodeInteraction {
    try {
        waitUntil(timeoutMillis) {
            onAllNodes(matcher, useUnmergedTree).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
        }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("Node (${matcher.description}) was not found after $timeoutMillis ms", e)
    }
    return onAllNodes(matcher, useUnmergedTree).onFirst()
}

/** Waits for no node to match [matcher], failing with an [AssertionError]. */
internal fun ComposeTestRule.waitForNoNode(
    matcher: SemanticsMatcher,
    useUnmergedTree: Boolean = false,
    timeoutMillis: Long = waitingTime,
) {
    try {
        waitUntil(timeoutMillis) {
            onAllNodes(matcher, useUnmergedTree).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()
        }
    } catch (e: ComposeTimeoutException) {
        throw AssertionError("Node (${matcher.description}) still exists after $timeoutMillis ms", e)
    }
}

internal fun ComposeTestRule.assertNodeExists(
    matcher: SemanticsMatcher,
    exists: Boolean = true,
    useUnmergedTree: Boolean = false,
) {
    if (exists) waitForNode(matcher, useUnmergedTree) else waitForNoNode(matcher, useUnmergedTree)
}

internal fun ComposeTestRule.clickNode(matcher: SemanticsMatcher, useUnmergedTree: Boolean = false) {
    waitForNode(matcher, useUnmergedTree).performClick()
    waitForIdle()
}

/**
 * Selects the library site item containing [text]. A long click only starts the selection mode: like the former View
 * based lists, items are then added to the selection with a click.
 */
internal fun ComposeTestRule.selectLibrarySiteItem(text: String) {
    val item = waitForNode(librarySiteItem(text))
    val isInSelectionMode = item.fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) != null
    if (isInSelectionMode) {
        item.performClick()
    } else {
        item.performTouchInput { longClick() }
    }
    waitForIdle()
    waitForNode(librarySiteItem(text) and SemanticsMatcher.expectValue(SemanticsProperties.Selected, true))
}
