/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.button.IconButton
import mozilla.components.compose.base.button.TextButton
import mozilla.components.compose.base.list.SelectableFaviconListItem
import mozilla.components.compose.base.snackbar.Snackbar
import mozilla.components.compose.base.snackbar.displaySnackbar
import mozilla.components.concept.storage.HistoryMetadataKey
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupStore
import org.mozilla.fenix.library.ui.LibrarySelectionTopAppBar
import org.mozilla.fenix.library.ui.LibraryTopAppBar
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * The screen showing the history items of a search group.
 *
 * @param store The [HistoryMetadataGroupStore] holding the state of the screen.
 * @param formatUrlForSnackbar Formats the URL of a deleted item for the snackbar allowing to undo its deletion.
 */
@Composable
fun HistoryMetadataGroupScreen(
    store: HistoryMetadataGroupStore,
    formatUrlForSnackbar: (String) -> String,
) {
    val state by store.stateFlow.collectAsState()

    HistoryMetadataGroupScreen(
        state = state,
        dispatch = store::dispatch,
        formatUrlForSnackbar = formatUrlForSnackbar,
    )
}

@Composable
private fun HistoryMetadataGroupScreen(
    state: HistoryMetadataGroupState,
    dispatch: (HistoryMetadataGroupAction) -> Unit,
    formatUrlForSnackbar: (String) -> String,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val snackbar = state.snackbar
    val undoLabel = stringResource(R.string.snackbar_deleted_undo)
    val deletedMessage =
        (snackbar as? HistoryMetadataGroupState.Snackbar.UndoDeletion)?.items?.firstOrNull()?.let {
            stringResource(R.string.history_delete_single_item_snackbar, formatUrlForSnackbar(it.url))
        }

    BackHandler(enabled = state.isInSelectionMode) { dispatch(HistoryMetadataGroupAction.BackPressed) }

    LaunchedEffect(snackbar) {
        if (snackbar is HistoryMetadataGroupState.Snackbar.UndoDeletion && deletedMessage != null) {
            snackbarHostState.displaySnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                onActionPerformed = { dispatch(HistoryMetadataGroupAction.UndoDeletionClicked) },
                onDismissPerformed = { dispatch(HistoryMetadataGroupAction.SnackbarDismissed) },
            )
        }
    }

    if (state.isDeleteAllDialogVisible) {
        DeleteGroupDialog(
            searchTerm = state.searchTerm,
            onConfirm = { dispatch(HistoryMetadataGroupAction.DeleteAllConfirmed) },
            onDismiss = { dispatch(HistoryMetadataGroupAction.DeleteAllDialogDismissed) },
        )
    }

    Scaffold(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        topBar = { HistoryMetadataGroupTopAppBar(state = state, dispatch = dispatch) },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { Snackbar(snackbarData = it) }
        },
    ) { paddingValues ->
        if (state.visibleItems.isEmpty()) {
            EmptyGroup(modifier = Modifier.padding(paddingValues).fillMaxSize())
        } else {
            HistoryMetadataGroupList(state = state, paddingValues = paddingValues, dispatch = dispatch)
        }
    }
}

@Composable
private fun HistoryMetadataGroupTopAppBar(
    state: HistoryMetadataGroupState,
    dispatch: (HistoryMetadataGroupAction) -> Unit,
) {
    if (state.isInSelectionMode) {
        LibrarySelectionTopAppBar(
            selectedItemsCount = state.selectedItems.size,
            onNavigationIconClick = { dispatch(HistoryMetadataGroupAction.NavigationIconClicked) },
            onShareClick = { dispatch(HistoryMetadataGroupAction.SelectionAction.ShareClicked) },
            onOpenInNormalTabsClick = { dispatch(HistoryMetadataGroupAction.SelectionAction.OpenInNormalTabsClicked) },
            onOpenInPrivateTabsClick = {
                dispatch(HistoryMetadataGroupAction.SelectionAction.OpenInPrivateTabsClicked)
            },
            onDeleteClick = { dispatch(HistoryMetadataGroupAction.SelectionAction.DeleteClicked) },
        )
    } else {
        LibraryTopAppBar(
            title = state.searchTerm,
            onNavigationIconClick = { dispatch(HistoryMetadataGroupAction.NavigationIconClicked) },
        ) { iconColor ->
            IconButton(
                onClick = { dispatch(HistoryMetadataGroupAction.DeleteAllClicked) },
                contentDescription = stringResource(R.string.history_delete_all),
                modifier = Modifier.testTag(HistoryMetadataGroupTestTag.DELETE_ALL_BUTTON),
            ) {
                Icon(
                    painter = painterResource(iconsR.drawable.mozac_ic_delete_24),
                    contentDescription = null,
                    tint = iconColor,
                )
            }
        }
    }
}

@Composable
private fun HistoryMetadataGroupList(
    state: HistoryMetadataGroupState,
    paddingValues: PaddingValues,
    dispatch: (HistoryMetadataGroupAction) -> Unit,
) {
    val items = state.visibleItems

    LazyColumn(
        modifier =
            Modifier.padding(paddingValues).fillMaxSize().testTag(HistoryMetadataGroupTestTag.LIST).semantics {
                collectionInfo = CollectionInfo(rowCount = items.size, columnCount = 1)
            },
        contentPadding = PaddingValues(vertical = FirefoxTheme.layout.space.static100),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        itemsIndexed(items = items, key = { _, item -> "${item.visitedAt}:${item.url}" }) { index, item ->
            HistoryMetadataGroupListItem(
                item = item,
                isSelected = item in state.selectedItems,
                isInSelectionMode = state.isInSelectionMode,
                dispatch = dispatch,
                modifier =
                    Modifier.semantics {
                        collectionItemInfo =
                            CollectionItemInfo(rowIndex = index, rowSpan = 1, columnIndex = 0, columnSpan = 1)
                    },
            )
        }
    }
}

@Composable
private fun HistoryMetadataGroupListItem(
    item: History.Metadata,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    dispatch: (HistoryMetadataGroupAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current

    SelectableFaviconListItem(
        label = item.title,
        url = item.url,
        isSelected = isSelected,
        description = URLStringUtils.toLosslessDisplayUrl(item.url),
        onClick = { dispatch(HistoryMetadataGroupAction.ItemClicked(item)) },
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            dispatch(HistoryMetadataGroupAction.ItemLongClicked(item))
        },
        iconPainter = painterResource(iconsR.drawable.mozac_ic_cross_24).takeUnless { isInSelectionMode },
        iconDescription = stringResource(R.string.history_delete_item),
        onIconClick = { dispatch(HistoryMetadataGroupAction.DeleteItemClicked(item)) },
        modifier =
            modifier
                .semantics(mergeDescendants = true) {
                    if (isInSelectionMode) {
                        selected = isSelected
                    }
                }
                .width(FirefoxTheme.layout.size.containerMaxWidth)
                .testTag(HistoryMetadataGroupTestTag.ITEM),
    )
}

@Composable
private fun EmptyGroup(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.history_empty_message),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = FirefoxTheme.typography.subtitle1,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.padding(FirefoxTheme.layout.space.static200)
                    .testTag(HistoryMetadataGroupTestTag.EMPTY)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                    },
        )
    }
}

@Composable
private fun DeleteGroupDialog(
    searchTerm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(HistoryMetadataGroupTestTag.DELETE_ALL_DIALOG),
        text = {
            Text(
                text = stringResource(R.string.delete_all_history_group_prompt_message, searchTerm),
                style = FirefoxTheme.typography.body1,
            )
        },
        confirmButton = {
            TextButton(
                text = stringResource(R.string.delete_history_group_prompt_allow),
                onClick = onConfirm,
                modifier = Modifier.testTag(HistoryMetadataGroupTestTag.DELETE_ALL_DIALOG_CONFIRM),
            )
        },
        dismissButton = {
            TextButton(
                text = stringResource(R.string.delete_history_group_prompt_cancel),
                onClick = onDismiss,
                modifier = Modifier.testTag(HistoryMetadataGroupTestTag.DELETE_ALL_DIALOG_CANCEL),
            )
        },
    )
}

private const val PREVIEW_TIMESTAMP = 1_767_225_600_000L

private class HistoryMetadataGroupStatePreviewProvider : PreviewParameterProvider<HistoryMetadataGroupState> {
    private val items =
        listOf("https://www.mozilla.org/firefox/", "https://support.mozilla.org/").mapIndexed { index, url ->
            History.Metadata(
                title = "Firefox $index",
                url = url,
                visitedAt = PREVIEW_TIMESTAMP + index,
                historyTimeGroup = HistoryItemTimeGroup.timeGroupForTimestamp(PREVIEW_TIMESTAMP),
                totalViewTime = 0,
                historyMetadataKey = HistoryMetadataKey(url = url, searchTerm = "firefox", referrerUrl = null),
            )
        }

    override val values =
        sequenceOf(
            HistoryMetadataGroupState(searchTerm = "firefox", items = items),
            HistoryMetadataGroupState(searchTerm = "firefox", items = items, selectedItems = setOf(items.first())),
            HistoryMetadataGroupState(searchTerm = "firefox", items = emptyList()),
        )
}

@FlexibleWindowLightDarkPreview
@Composable
private fun HistoryMetadataGroupScreenPreview(
    @PreviewParameter(HistoryMetadataGroupStatePreviewProvider::class) state: HistoryMetadataGroupState
) {
    FirefoxTheme {
        HistoryMetadataGroupScreen(state = state, dispatch = {}, formatUrlForSnackbar = { it })
    }
}
