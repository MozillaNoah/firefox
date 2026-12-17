/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.button.IconButton
import mozilla.components.compose.base.list.IconListItem
import mozilla.components.compose.base.list.SelectableFaviconListItem
import mozilla.components.compose.base.list.SelectableIconListItem
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.history.HistoryItemTimeGroup
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryListEntry
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.HistoryStore
import org.mozilla.fenix.library.ui.LibrarySelectionTopAppBar
import org.mozilla.fenix.library.ui.LibraryTopAppBar
import org.mozilla.fenix.theme.FirefoxTheme

/** How close to the end of the loaded history the list has to be scrolled to load more history. */
private const val LOAD_MORE_THRESHOLD = 5

private const val PREVIEW_TIMESTAMP = 1_767_225_600_000L

/**
 * The History screen, showing the browsing history of the user.
 *
 * @param store The [HistoryStore] holding the state of the screen.
 * @param searchToolbar The toolbar shown at the top of the screen while searching the history.
 * @param searchSuggestions The search suggestions shown over the history list while searching the history.
 */
@Composable
fun HistoryScreen(
    store: HistoryStore,
    searchToolbar: @Composable () -> Unit,
    searchSuggestions: @Composable () -> Unit,
) {
    val state by store.stateFlow.collectAsState()

    HistoryScreen(
        state = state,
        dispatch = store::dispatch,
        searchToolbar = searchToolbar,
        searchSuggestions = searchSuggestions,
    )
}

@Composable
private fun HistoryScreen(
    state: HistoryState,
    dispatch: (HistoryAction) -> Unit,
    searchToolbar: @Composable () -> Unit,
    searchSuggestions: @Composable () -> Unit,
) {
    val listState = rememberLazyListState()

    BackHandler(enabled = state.isInSelectionMode) { dispatch(HistoryAction.BackPressed) }
    BackHandler(enabled = state.isSearching) { dispatch(HistoryAction.SearchDismissed) }

    if (state.isDeleteDialogVisible) {
        DeleteHistoryDialog(
            onConfirm = { dispatch(HistoryAction.DeleteTimeRangeConfirmed(it)) },
            onDismiss = { dispatch(HistoryAction.DeleteHistoryDialogDismissed) },
        )
    }

    Scaffold(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        topBar = {
            when {
                state.isSearching -> searchToolbar()
                state.isInSelectionMode -> HistorySelectionTopAppBar(state = state, dispatch = dispatch)
                else -> HistoryTopAppBar(isDeleteHistoryEnabled = state.isDeleteHistoryEnabled, dispatch = dispatch)
            }
        },
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            HistoryList(
                state = state,
                listState = listState,
                dispatch = dispatch,
            )

            if (state.isDeletingItems) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }

            if (state.isSearching) {
                searchSuggestions()
            }
        }
    }
}

@Composable
private fun HistoryTopAppBar(
    isDeleteHistoryEnabled: Boolean,
    dispatch: (HistoryAction) -> Unit,
) {
    LibraryTopAppBar(
        title = stringResource(R.string.library_history),
        onNavigationIconClick = { dispatch(HistoryAction.NavigationIconClicked) },
    ) { iconColor ->
        IconButton(
            onClick = { dispatch(HistoryAction.SearchClicked) },
            contentDescription = stringResource(R.string.history_search_1),
            modifier = Modifier.testTag(HistoryTestTag.SEARCH_BUTTON),
        ) {
            Icon(
                painter = painterResource(iconsR.drawable.mozac_ic_search_24),
                contentDescription = null,
                tint = iconColor,
            )
        }

        IconButton(
            onClick = { dispatch(HistoryAction.DeleteHistoryClicked) },
            contentDescription = stringResource(R.string.history_delete_all),
            enabled = isDeleteHistoryEnabled,
            modifier = Modifier.testTag(HistoryTestTag.DELETE_HISTORY_BUTTON),
        ) {
            Icon(
                painter = painterResource(iconsR.drawable.mozac_ic_delete_24),
                contentDescription = null,
                tint =
                    if (isDeleteHistoryEnabled) {
                        iconColor
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
        }
    }
}

@Composable
private fun HistorySelectionTopAppBar(
    state: HistoryState,
    dispatch: (HistoryAction) -> Unit,
) {
    LibrarySelectionTopAppBar(
        selectedItemsCount = state.selectedItems.size,
        onNavigationIconClick = { dispatch(HistoryAction.NavigationIconClicked) },
        onShareClick = { dispatch(HistoryAction.SelectionAction.ShareClicked) },
        onOpenInNormalTabsClick = { dispatch(HistoryAction.SelectionAction.OpenInNormalTabsClicked) },
        onOpenInPrivateTabsClick = { dispatch(HistoryAction.SelectionAction.OpenInPrivateTabsClicked) },
        onDeleteClick = { dispatch(HistoryAction.SelectionAction.DeleteClicked) },
    )
}

@Composable
private fun HistoryList(
    state: HistoryState,
    listState: LazyListState,
    dispatch: (HistoryAction) -> Unit,
) {
    val view = LocalView.current
    val pullToRefreshState = rememberPullToRefreshState()

    LoadMoreEffect(listState = listState, pagination = state.pagination, dispatch = dispatch)

    Box(
        modifier =
            Modifier.fillMaxSize()
                .pullToRefresh(
                    isRefreshing = state.isRefreshing,
                    state = pullToRefreshState,
                    enabled = !state.isInSelectionMode && !state.isSearching,
                    onRefresh = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        }
                        dispatch(HistoryAction.RefreshRequested)
                    },
                )
    ) {
        HistoryLazyColumn(state = state, listState = listState, dispatch = dispatch)

        PullToRefreshDefaults.Indicator(
            state = pullToRefreshState,
            isRefreshing = state.isRefreshing,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

/** Requests more history when the list is scrolled close to the end of the loaded history. */
@Composable
private fun LoadMoreEffect(
    listState: LazyListState,
    pagination: HistoryState.Pagination,
    dispatch: (HistoryAction) -> Unit,
) {
    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val lastVisibleIndex = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisibleIndex >= layoutInfo.totalItemsCount - LOAD_MORE_THRESHOLD
        }
    }

    LaunchedEffect(shouldLoadMore, pagination.nextOffset, pagination.isEndReached) {
        if (shouldLoadMore && !pagination.isEndReached) {
            dispatch(HistoryAction.LoadMoreRequested)
        }
    }
}

@Composable
private fun HistoryLazyColumn(
    state: HistoryState,
    listState: LazyListState,
    dispatch: (HistoryAction) -> Unit,
) {
    val entries = state.listEntries

    LazyColumn(
        state = listState,
        modifier =
            Modifier.fillMaxSize().testTag(HistoryTestTag.HISTORY_LIST).semantics {
                collectionInfo = CollectionInfo(rowCount = state.items.size, columnCount = 1)
            },
        contentPadding = PaddingValues(top = FirefoxTheme.layout.space.static100),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item(key = "recently_closed", contentType = "recently_closed") {
            RecentlyClosedTabsListItem(
                count = state.recentlyClosedTabsCount,
                enabled = !state.isInSelectionMode,
                onClick = { dispatch(HistoryAction.RecentlyClosedClicked) },
            )
        }

        if (state.isEmpty) {
            item(key = "empty", contentType = "empty") {
                EmptyHistory(modifier = Modifier.fillParentMaxSize())
            }
        }

        itemsIndexed(
            items = entries,
            key = { _, entry -> entry.key },
            contentType = { _, entry -> entry::class },
        ) { index, entry ->
            when (entry) {
                is HistoryListEntry.Header -> HistoryHeader(timeGroup = entry.timeGroup)
                is HistoryListEntry.Item ->
                    HistoryListItem(
                        item = entry.item,
                        isSelected = entry.item in state.selectedItems,
                        isInSelectionMode = state.isInSelectionMode,
                        dispatch = dispatch,
                        modifier =
                            Modifier.semantics {
                                collectionItemInfo =
                                    CollectionItemInfo(
                                        rowIndex = index,
                                        rowSpan = 1,
                                        columnIndex = 0,
                                        columnSpan = 1,
                                    )
                            },
                    )
            }
        }
    }
}

@Composable
private fun RecentlyClosedTabsListItem(
    count: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconListItem(
        label = stringResource(R.string.library_recently_closed_tabs),
        description =
            stringResource(
                if (count == 1) R.string.recently_closed_tab else R.string.recently_closed_tabs,
                count,
            ),
        enabled = enabled,
        onClick = onClick,
        beforeIconPainter = painterResource(iconsR.drawable.mozac_ic_tab_tray_24),
        modifier =
            Modifier.width(FirefoxTheme.layout.size.containerMaxWidth).testTag(HistoryTestTag.RECENTLY_CLOSED_TABS),
    )
}

@Composable
private fun EmptyHistory(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.history_empty_message),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = FirefoxTheme.typography.subtitle1,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.padding(FirefoxTheme.layout.space.static200).testTag(HistoryTestTag.EMPTY_HISTORY).semantics {
                    liveRegion = LiveRegionMode.Polite
                },
        )
    }
}

@Composable
private fun HistoryHeader(timeGroup: HistoryItemTimeGroup) {
    val context = LocalContext.current

    Text(
        text = remember(timeGroup) { timeGroup.humanReadable(context) },
        color = MaterialTheme.colorScheme.onSurface,
        style = FirefoxTheme.typography.headline8,
        modifier =
            Modifier.width(FirefoxTheme.layout.size.containerMaxWidth)
                .padding(
                    start = FirefoxTheme.layout.space.static200,
                    end = FirefoxTheme.layout.space.static200,
                    top = FirefoxTheme.layout.space.static400,
                    bottom = FirefoxTheme.layout.space.static100,
                )
                .testTag(HistoryTestTag.HEADER)
                .semantics { heading() },
    )
}

@Composable
private fun HistoryListItem(
    item: History,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    dispatch: (HistoryAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val itemModifier =
        modifier
            .semantics(mergeDescendants = true) {
                if (isInSelectionMode) {
                    selected = isSelected
                }
            }
            .width(FirefoxTheme.layout.size.containerMaxWidth)
            .testTag(HistoryTestTag.ITEM)
    val onClick = { dispatch(HistoryAction.ItemClicked(item)) }
    val onLongClick = {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        dispatch(HistoryAction.ItemLongClicked(item))
    }
    val deleteIcon = painterResource(iconsR.drawable.mozac_ic_cross_24).takeUnless { isInSelectionMode }
    val deleteDescription = stringResource(R.string.history_delete_item)
    val onDeleteClick = { dispatch(HistoryAction.DeleteItemClicked(item)) }

    when (item) {
        is History.Group ->
            SelectableIconListItem(
                label = item.title,
                isSelected = isSelected,
                description =
                    stringResource(
                        if (item.items.size == 1) {
                            R.string.history_search_group_site_1
                        } else {
                            R.string.history_search_group_sites_1
                        },
                        item.items.size,
                    ),
                onClick = onClick,
                onLongClick = onLongClick,
                beforeIconPainter = painterResource(iconsR.drawable.mozac_ic_tab_tray_24),
                afterIconPainter = deleteIcon,
                afterIconDescription = deleteDescription,
                onAfterIconClick = onDeleteClick,
                modifier = itemModifier,
            )
        is History.Regular ->
            SelectableFaviconListItem(
                label = item.title,
                url = item.url,
                isSelected = isSelected,
                description = URLStringUtils.toLosslessDisplayUrl(item.url),
                onClick = onClick,
                onLongClick = onLongClick,
                iconPainter = deleteIcon,
                iconDescription = deleteDescription,
                onIconClick = onDeleteClick,
                modifier = itemModifier,
            )
        // Metadata items are only shown inside of groups.
        is History.Metadata -> Unit
    }
}

private class HistoryStatePreviewProvider : PreviewParameterProvider<HistoryState> {
    private val today = HistoryItemTimeGroup.timeGroupForTimestamp(PREVIEW_TIMESTAMP)
    private val items =
        listOf(
            History.Regular(
                title = "Mozilla",
                url = "https://www.mozilla.org",
                visitedAt = today.timestamp + 2,
                historyTimeGroup = today,
            ),
            History.Group(
                title = "firefox for android",
                visitedAt = today.timestamp + 1,
                historyTimeGroup = today,
                items = emptyList(),
            ),
            History.Regular(
                title = "Wikipedia",
                url = "https://www.wikipedia.org",
                visitedAt = today.timestamp,
                historyTimeGroup = today,
            ),
        )

    override val values =
        sequenceOf(
            HistoryState(items = items, recentlyClosedTabsCount = 3),
            HistoryState(items = items, selectedItems = setOf(items.first()), recentlyClosedTabsCount = 3),
            HistoryState(pagination = HistoryState.Pagination(isEndReached = true)),
        )
}

@FlexibleWindowLightDarkPreview
@Composable
private fun HistoryScreenPreview(@PreviewParameter(HistoryStatePreviewProvider::class) state: HistoryState) {
    FirefoxTheme {
        HistoryScreen(
            state = state,
            dispatch = {},
            searchToolbar = {},
            searchSuggestions = {},
        )
    }
}
