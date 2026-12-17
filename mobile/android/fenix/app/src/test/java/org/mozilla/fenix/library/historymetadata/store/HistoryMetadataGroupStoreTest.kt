/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.store

import mozilla.components.concept.storage.HistoryMetadataKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState.Snackbar

class HistoryMetadataGroupStoreTest {

    private val mozilla = metadata("https://mozilla.org", visitedAt = 2)
    private val firefox = metadata("https://firefox.com", visitedAt = 1)
    private val pocket = metadata("https://getpocket.com", visitedAt = 0)
    private val initial = HistoryMetadataGroupState(searchTerm = "mozilla", items = listOf(mozilla, firefox, pocket))

    @Test
    fun `GIVEN not in selection mode WHEN an item is clicked THEN the state is unchanged`() {
        val state = historyMetadataGroupReducer(initial, HistoryMetadataGroupAction.ItemClicked(mozilla))

        assertSame(initial, state)
        assertFalse(state.isInSelectionMode)
    }

    @Test
    fun `GIVEN in selection mode WHEN items are clicked THEN their selection is toggled`() {
        val selecting = initial.copy(selectedItems = setOf(mozilla))

        val added = historyMetadataGroupReducer(selecting, HistoryMetadataGroupAction.ItemClicked(firefox))
        assertEquals(setOf(mozilla, firefox), added.selectedItems)

        val removed = historyMetadataGroupReducer(added, HistoryMetadataGroupAction.ItemClicked(mozilla))
        assertEquals(setOf(firefox), removed.selectedItems)

        val none = historyMetadataGroupReducer(removed, HistoryMetadataGroupAction.ItemClicked(firefox))
        assertTrue(none.selectedItems.isEmpty())
        assertFalse(none.isInSelectionMode)
    }

    @Test
    fun `WHEN an item is long clicked THEN it is selected`() {
        val state = historyMetadataGroupReducer(initial, HistoryMetadataGroupAction.ItemLongClicked(mozilla))
        assertEquals(setOf(mozilla), state.selectedItems)
        assertTrue(state.isInSelectionMode)

        val again = historyMetadataGroupReducer(state, HistoryMetadataGroupAction.ItemLongClicked(mozilla))
        assertEquals(setOf(mozilla), again.selectedItems)

        val other = historyMetadataGroupReducer(again, HistoryMetadataGroupAction.ItemLongClicked(firefox))
        assertEquals(setOf(mozilla, firefox), other.selectedItems)
    }

    @Test
    fun `WHEN the delete icon of an item is clicked THEN it is pending deletion, deselected and can be undone`() {
        val state =
            historyMetadataGroupReducer(
                initial.copy(selectedItems = setOf(mozilla, firefox)),
                HistoryMetadataGroupAction.DeleteItemClicked(mozilla),
            )

        assertEquals(setOf(mozilla), state.pendingDeletionItems)
        assertEquals(setOf(firefox), state.selectedItems)
        assertEquals(Snackbar.UndoDeletion(setOf(mozilla)), state.snackbar)
        assertEquals(listOf(firefox, pocket), state.visibleItems)
        assertEquals(listOf(mozilla, firefox, pocket), state.items)
    }

    @Test
    fun `WHEN the selection is deleted THEN the selected items are pending deletion and the selection is cleared`() {
        val state =
            historyMetadataGroupReducer(
                initial.copy(selectedItems = setOf(mozilla, pocket)),
                HistoryMetadataGroupAction.SelectionAction.DeleteClicked,
            )

        assertEquals(setOf(mozilla, pocket), state.pendingDeletionItems)
        assertTrue(state.selectedItems.isEmpty())
        assertEquals(Snackbar.UndoDeletion(setOf(mozilla, pocket)), state.snackbar)
        assertEquals(listOf(firefox), state.visibleItems)
    }

    @Test
    fun `GIVEN nothing is selected WHEN the selection is deleted THEN the state is unchanged`() {
        val state = historyMetadataGroupReducer(initial, HistoryMetadataGroupAction.SelectionAction.DeleteClicked)

        assertSame(initial, state)
    }

    @Test
    fun `GIVEN items pending deletion WHEN more items are deleted THEN all are pending and the snackbar shows the latest`() {
        val first = historyMetadataGroupReducer(initial, HistoryMetadataGroupAction.DeleteItemClicked(mozilla))
        val second = historyMetadataGroupReducer(first, HistoryMetadataGroupAction.DeleteItemClicked(firefox))

        assertEquals(setOf(mozilla, firefox), second.pendingDeletionItems)
        assertEquals(Snackbar.UndoDeletion(setOf(firefox)), second.snackbar)
        assertEquals(listOf(pocket), second.visibleItems)
    }

    @Test
    fun `WHEN the deletion is undone THEN the items of the snackbar are restored`() {
        val deleting =
            initial.copy(
                pendingDeletionItems = setOf(mozilla, firefox),
                snackbar = Snackbar.UndoDeletion(setOf(firefox)),
            )

        val state = historyMetadataGroupReducer(deleting, HistoryMetadataGroupAction.UndoDeletionClicked)

        assertEquals(setOf(mozilla), state.pendingDeletionItems)
        assertEquals(Snackbar.None, state.snackbar)
        assertEquals(listOf(firefox, pocket), state.visibleItems)
    }

    @Test
    fun `GIVEN no undo snackbar WHEN the deletion is undone THEN the state is unchanged`() {
        val deleting = initial.copy(pendingDeletionItems = setOf(mozilla))

        val state = historyMetadataGroupReducer(deleting, HistoryMetadataGroupAction.UndoDeletionClicked)

        assertSame(deleting, state)
    }

    @Test
    fun `WHEN the snackbar is dismissed THEN it is hidden and the items stay pending deletion`() {
        val deleting =
            initial.copy(pendingDeletionItems = setOf(mozilla), snackbar = Snackbar.UndoDeletion(setOf(mozilla)))

        val state = historyMetadataGroupReducer(deleting, HistoryMetadataGroupAction.SnackbarDismissed)

        assertEquals(Snackbar.None, state.snackbar)
        assertEquals(setOf(mozilla), state.pendingDeletionItems)
    }

    @Test
    fun `WHEN items are deleted THEN they are removed from the items and the pending deletions`() {
        val deleting = initial.copy(pendingDeletionItems = setOf(mozilla, firefox))

        val state = historyMetadataGroupReducer(deleting, HistoryMetadataGroupAction.ItemsDeleted(setOf(mozilla)))

        assertEquals(listOf(firefox, pocket), state.items)
        assertEquals(setOf(firefox), state.pendingDeletionItems)
        assertEquals(listOf(pocket), state.visibleItems)
    }

    @Test
    fun `WHEN the delete all icon is clicked and the dialog dismissed THEN the dialog is shown then hidden`() {
        val shown = historyMetadataGroupReducer(initial, HistoryMetadataGroupAction.DeleteAllClicked)
        assertTrue(shown.isDeleteAllDialogVisible)

        val dismissed = historyMetadataGroupReducer(shown, HistoryMetadataGroupAction.DeleteAllDialogDismissed)
        assertFalse(dismissed.isDeleteAllDialogVisible)
        assertEquals(initial.items, dismissed.items)
    }

    @Test
    fun `WHEN the deletion of the group is confirmed THEN the dialog is hidden and items and selection are cleared`() {
        val state =
            historyMetadataGroupReducer(
                initial.copy(isDeleteAllDialogVisible = true, selectedItems = setOf(mozilla)),
                HistoryMetadataGroupAction.DeleteAllConfirmed,
            )

        assertFalse(state.isDeleteAllDialogVisible)
        assertTrue(state.items.isEmpty())
        assertTrue(state.visibleItems.isEmpty())
        assertTrue(state.selectedItems.isEmpty())
    }

    @Test
    fun `WHEN actions leaving selection mode are dispatched THEN the selection is cleared`() {
        val selecting = initial.copy(selectedItems = setOf(mozilla, firefox))

        listOf(
                HistoryMetadataGroupAction.NavigationIconClicked,
                HistoryMetadataGroupAction.BackPressed,
                HistoryMetadataGroupAction.SelectionAction.ShareClicked,
                HistoryMetadataGroupAction.SelectionAction.OpenInNormalTabsClicked,
                HistoryMetadataGroupAction.PrivateBrowsingAuthorized,
            )
            .forEach { action ->
                val state = historyMetadataGroupReducer(selecting, action)
                assertTrue("$action should clear the selection", state.selectedItems.isEmpty())
                assertFalse(state.isInSelectionMode)
            }
    }

    @Test
    fun `WHEN the selection is opened in private tabs THEN the selection is kept until authorized`() {
        val selecting = initial.copy(selectedItems = setOf(mozilla))

        val state =
            historyMetadataGroupReducer(selecting, HistoryMetadataGroupAction.SelectionAction.OpenInPrivateTabsClicked)

        assertSame(selecting, state)
    }

    @Test
    fun `WHEN the store dispatches actions THEN the reducer is applied`() {
        val store = HistoryMetadataGroupStore(initial)

        store.dispatch(HistoryMetadataGroupAction.ItemLongClicked(firefox))
        store.dispatch(HistoryMetadataGroupAction.SelectionAction.DeleteClicked)

        assertEquals(listOf(mozilla, pocket), store.state.visibleItems)
        assertEquals(Snackbar.UndoDeletion(setOf(firefox)), store.state.snackbar)
    }

    private fun metadata(url: String, visitedAt: Long) =
        History.Metadata(
            title = url,
            url = url,
            visitedAt = visitedAt,
            historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(visitedAt),
            totalViewTime = 1,
            historyMetadataKey = HistoryMetadataKey(url, "mozilla", null),
        )
}
