/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

@file:Suppress("TooManyFunctions")

package org.mozilla.fenix.library.history

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.paging.CombinedLoadStates
import androidx.paging.LoadState
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.button.TextButton
import mozilla.components.compose.base.list.SelectableFaviconListItem
import mozilla.components.compose.base.list.SelectableIconListItem
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.library.LibraryEmptyMessage
import org.mozilla.fenix.library.LibraryMultiSelectActions
import org.mozilla.fenix.library.LibraryTestTag
import org.mozilla.fenix.library.LibraryTopBar
import org.mozilla.fenix.library.LibraryTopBarIconButton
import org.mozilla.fenix.theme.FirefoxTheme

private const val DISABLED_ALPHA = 0.7f

/**
 * Callbacks for user interactions on the History screen.
 *
 * @property onNavigateUp Invoked when the navigation icon of the top bar is clicked.
 * @property onSearchClick Invoked when the search button is clicked.
 * @property onDeleteHistoryClick Invoked when the button to delete a time range of history is clicked.
 * @property onRecentlyClosedClick Invoked when the recently closed tabs entry is clicked.
 * @property onHistoryItemClick Invoked when a history item is clicked.
 * @property onHistoryItemLongClick Invoked when a history item is long-clicked.
 * @property onDeleteItemClick Invoked when the delete button of a history item is clicked.
 * @property onRefresh Invoked when the list is pulled to refresh.
 * @property onEmptyStateChanged Invoked when the list becomes empty or not empty.
 * @property onShareClick Invoked when the share button is clicked while items are selected.
 * @property onOpenInNewTabsClick Invoked when the "Open in new tab" menu item is clicked.
 * @property onOpenInPrivateTabsClick Invoked when the "Open in private tab" menu item is clicked.
 * @property onDeleteSelectedClick Invoked when the "Delete" menu item is clicked while items are selected.
 */
internal data class HistoryScreenInteractions(
    val onNavigateUp: () -> Unit = {},
    val onSearchClick: () -> Unit = {},
    val onDeleteHistoryClick: () -> Unit = {},
    val onRecentlyClosedClick: () -> Unit = {},
    val onHistoryItemClick: (History) -> Unit = {},
    val onHistoryItemLongClick: (History) -> Unit = {},
    val onDeleteItemClick: (History) -> Unit = {},
    val onRefresh: () -> Unit = {},
    val onEmptyStateChanged: (Boolean) -> Unit = {},
    val onShareClick: () -> Unit = {},
    val onOpenInNewTabsClick: () -> Unit = {},
    val onOpenInPrivateTabsClick: () -> Unit = {},
    val onDeleteSelectedClick: () -> Unit = {},
)

/**
 * The History screen.
 *
 * @param state [HistoryFragmentState] of the screen.
 * @param historyItems Paged history items to display.
 * @param recentlyClosedTabsCount Number of recently closed tabs.
 * @param interactions [HistoryScreenInteractions] handling user interactions.
 * @param searchToolbar Toolbar displayed in place of the top bar while searching.
 * @param searchSuggestions Content displayed above the list while searching.
 */
@Composable
internal fun HistoryScreen(
    state: HistoryFragmentState,
    historyItems: HistoryPagingItems,
    recentlyClosedTabsCount: Int,
    interactions: HistoryScreenInteractions,
    searchToolbar: @Composable () -> Unit,
    searchSuggestions: @Composable () -> Unit,
) {
    val loadState by historyItems.loadState.collectAsState()

    HistoryContent(
        state = state,
        itemCount = historyItems.itemCount,
        itemAt = historyItems::get,
        peekItemAt = historyItems::peek,
        isFullyLoaded = loadState.isFullyLoaded(),
        recentlyClosedTabsCount = recentlyClosedTabsCount,
        interactions = interactions,
        searchToolbar = searchToolbar,
        searchSuggestions = searchSuggestions,
    )
}

private fun CombinedLoadStates?.isFullyLoaded() =
    this != null && source.refresh is LoadState.NotLoading && append.endOfPaginationReached

@Suppress("LongParameterList")
@Composable
private fun HistoryContent(
    state: HistoryFragmentState,
    itemCount: Int,
    itemAt: (Int) -> History?,
    peekItemAt: (Int) -> History?,
    isFullyLoaded: Boolean,
    recentlyClosedTabsCount: Int,
    interactions: HistoryScreenInteractions,
    searchToolbar: @Composable () -> Unit,
    searchSuggestions: @Composable () -> Unit,
) {
    val pendingDeletionItems = state.pendingDeletionItems
    val hasVisibleItems =
        (0 until itemCount).any { index ->
            peekItemAt(index)?.toDisplayedHistory(pendingDeletionItems) != null
        }
    val isEmpty = isFullyLoaded && !hasVisibleItems

    LaunchedEffect(isEmpty) {
        interactions.onEmptyStateChanged(isEmpty)
    }

    Scaffold(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        topBar = {
            if (state.isSearching) {
                searchToolbar()
            } else {
                HistoryTopBar(
                    mode = state.mode,
                    canDeleteHistory = !isEmpty || recentlyClosedTabsCount > 0,
                    interactions = interactions,
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0.dp),
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            HistoryList(
                state = state,
                itemCount = itemCount,
                itemAt = itemAt,
                peekItemAt = peekItemAt,
                isEmpty = isEmpty,
                recentlyClosedTabsCount = recentlyClosedTabsCount,
                interactions = interactions,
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
private fun HistoryTopBar(
    mode: HistoryFragmentState.Mode,
    canDeleteHistory: Boolean,
    interactions: HistoryScreenInteractions,
) {
    LibraryTopBar(
        title = stringResource(R.string.library_history),
        selectedCount = if (mode is HistoryFragmentState.Mode.Editing) mode.selectedItems.size else 0,
        onNavigateUp = interactions.onNavigateUp,
    ) {
        if (mode is HistoryFragmentState.Mode.Editing) {
            LibraryMultiSelectActions(
                onShareClick = interactions.onShareClick,
                onOpenInNewTabsClick = interactions.onOpenInNewTabsClick,
                onOpenInPrivateTabsClick = interactions.onOpenInPrivateTabsClick,
                onDeleteClick = interactions.onDeleteSelectedClick,
            )
        } else {
            LibraryTopBarIconButton(
                onClick = interactions.onSearchClick,
                contentDescription = stringResource(R.string.history_search_1),
                iconPainter = painterResource(iconsR.drawable.mozac_ic_search_24),
                modifier = Modifier.testTag(HistoryTestTag.SEARCH_BUTTON),
            )
            LibraryTopBarIconButton(
                onClick = interactions.onDeleteHistoryClick,
                contentDescription = stringResource(R.string.history_delete_all),
                iconPainter = painterResource(iconsR.drawable.mozac_ic_delete_24),
                enabled = canDeleteHistory,
                modifier = Modifier.testTag(HistoryTestTag.DELETE_BUTTON),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
private fun HistoryList(
    state: HistoryFragmentState,
    itemCount: Int,
    itemAt: (Int) -> History?,
    peekItemAt: (Int) -> History?,
    isEmpty: Boolean,
    recentlyClosedTabsCount: Int,
    interactions: HistoryScreenInteractions,
) {
    val view = LocalView.current
    val pullToRefreshState = rememberPullToRefreshState()
    val isRefreshing = state.mode === HistoryFragmentState.Mode.Syncing
    val mode = state.mode

    Box(
        modifier =
            Modifier.fillMaxSize()
                .pullToRefresh(
                    isRefreshing = isRefreshing,
                    state = pullToRefreshState,
                    enabled = mode === HistoryFragmentState.Mode.Normal || mode === HistoryFragmentState.Mode.Syncing,
                    onRefresh = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                        }
                        interactions.onRefresh()
                    },
                )
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize().testTag(HistoryTestTag.LIST)) {
            item(key = "recently_closed", contentType = "recently_closed") {
                Spacer(modifier = Modifier.height(8.dp))
                RecentlyClosedTabsItem(
                    recentlyClosedTabsCount = recentlyClosedTabsCount,
                    enabled = mode === HistoryFragmentState.Mode.Normal,
                    onClick = interactions.onRecentlyClosedClick,
                )
            }

            if (isEmpty) {
                item(key = "empty", contentType = "empty") {
                    Box(modifier = Modifier.fillParentMaxSize()) {
                        LibraryEmptyMessage(
                            text = stringResource(R.string.history_empty_message),
                            modifier = Modifier.testTag(HistoryTestTag.EMPTY_VIEW),
                        )
                    }
                }
            } else {
                historyItems(
                    state = state,
                    itemCount = itemCount,
                    itemAt = itemAt,
                    peekItemAt = peekItemAt,
                    interactions = interactions,
                )
            }
        }

        PullToRefreshDefaults.Indicator(
            state = pullToRefreshState,
            isRefreshing = isRefreshing,
            modifier = Modifier.align(Alignment.TopCenter),
        )
    }
}

private fun LazyListScope.historyItems(
    state: HistoryFragmentState,
    itemCount: Int,
    itemAt: (Int) -> History?,
    peekItemAt: (Int) -> History?,
    interactions: HistoryScreenInteractions,
) {
    items(
        count = itemCount,
        key = { index -> peekItemAt(index)?.let { "${it::class.simpleName}-${it.visitedAt}" } ?: index },
        contentType = { "history" },
    ) { index ->
        val item = itemAt(index) ?: return@items
        val displayed = item.toDisplayedHistory(state.pendingDeletionItems) ?: return@items
        val previousTimeGroup = previousVisibleTimeGroup(index, peekItemAt, state.pendingDeletionItems)

        if (previousTimeGroup != item.historyTimeGroup) {
            TimeGroupHeader(timeGroup = item.historyTimeGroup)
        }

        HistoryListItem(
            displayed = displayed,
            mode = state.mode,
            onClick = { interactions.onHistoryItemClick(item) },
            onLongClick = { interactions.onHistoryItemLongClick(item) },
            onDeleteClick = { interactions.onDeleteItemClick(item) },
        )
    }
}

/**
 * A [History] item as displayed in the list, taking pending deletions into account.
 *
 * @property item The history item.
 * @property groupSize Number of visible items of a [History.Group].
 */
private data class DisplayedHistory(val item: History, val groupSize: Int = 0)

private fun History.toDisplayedHistory(pendingDeletionItems: Set<PendingDeletionHistory>): DisplayedHistory? {
    if (pendingDeletionItems.isEmpty()) {
        return DisplayedHistory(item = this, groupSize = (this as? History.Group)?.items?.size ?: 0)
    }

    return when (this) {
        is History.Regular -> {
            val isPending = pendingDeletionItems.any { it is PendingDeletionHistory.Item && it.visitedAt == visitedAt }
            if (isPending) null else DisplayedHistory(item = this)
        }
        is History.Group -> {
            val isGroupPending = pendingDeletionItems.any {
                it is PendingDeletionHistory.Group && it.visitedAt == visitedAt
            }
            val pendingCount = items.count { metadata ->
                pendingDeletionItems.any {
                    it is PendingDeletionHistory.MetaData &&
                        it.key == metadata.historyMetadataKey &&
                        it.visitedAt == metadata.visitedAt
                }
            }
            if (isGroupPending || pendingCount == items.size) {
                null
            } else {
                DisplayedHistory(item = this, groupSize = items.size - pendingCount)
            }
        }
        is History.Metadata -> DisplayedHistory(item = this)
    }
}

private fun previousVisibleTimeGroup(
    index: Int,
    peekItemAt: (Int) -> History?,
    pendingDeletionItems: Set<PendingDeletionHistory>,
): HistoryItemTimeGroup? {
    for (previousIndex in index - 1 downTo 0) {
        val previous = peekItemAt(previousIndex) ?: continue
        if (previous.toDisplayedHistory(pendingDeletionItems) != null) {
            return previous.historyTimeGroup
        }
    }
    return null
}

@Composable
private fun RecentlyClosedTabsItem(
    recentlyClosedTabsCount: Int,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 56.dp)
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .clickable(enabled = enabled, onClick = onClick)
                .testTag(HistoryTestTag.RECENTLY_CLOSED_TABS)
                .padding(horizontal = FirefoxTheme.layout.space.static200),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(32.dp),
    ) {
        Icon(
            painter = painterResource(iconsR.drawable.mozac_ic_tab_tray_24),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
        )

        Column {
            Text(
                text = stringResource(R.string.library_recently_closed_tabs),
                color = MaterialTheme.colorScheme.onSurface,
                style = FirefoxTheme.typography.subtitle1,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(HistoryTestTag.RECENTLY_CLOSED_TABS_HEADER),
            )
            val descriptionRes =
                if (recentlyClosedTabsCount == 1) R.string.recently_closed_tab else R.string.recently_closed_tabs
            Text(
                text = stringResource(descriptionRes, recentlyClosedTabsCount),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = FirefoxTheme.typography.body2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag(HistoryTestTag.RECENTLY_CLOSED_TABS_DESCRIPTION),
            )
        }
    }
}

@Composable
private fun TimeGroupHeader(timeGroup: HistoryItemTimeGroup) {
    val context = LocalView.current.context
    Text(
        text = timeGroup.humanReadable(context),
        color = MaterialTheme.colorScheme.onSurface,
        style = FirefoxTheme.typography.headline8,
        modifier =
            Modifier.padding(
                    start = FirefoxTheme.layout.space.static200,
                    top = FirefoxTheme.layout.space.static400,
                    bottom = FirefoxTheme.layout.space.static100,
                )
                .semantics { heading() }
                .testTag(HistoryTestTag.TIME_GROUP_HEADER),
    )
}

@Composable
private fun HistoryListItem(
    displayed: DisplayedHistory,
    mode: HistoryFragmentState.Mode,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val item = displayed.item
    val isEditing = mode is HistoryFragmentState.Mode.Editing
    val isSelected = item in mode.selectedItems
    val itemModifier =
        Modifier.testTag(LibraryTestTag.SITE_ITEM).semantics {
            if (isEditing) {
                selected = isSelected
            }
        }
    val onDelete = if (isEditing) null else onDeleteClick

    when (item) {
        is History.Group ->
            HistoryGroupListItem(
                title = item.title,
                groupSize = displayed.groupSize,
                isSelected = isSelected,
                onClick = onClick,
                onLongClick = onLongClick,
                onDeleteClick = onDelete,
                modifier = itemModifier,
            )
        is History.Regular ->
            HistorySiteListItem(
                title = item.title,
                url = item.url,
                isSelected = isSelected,
                onClick = onClick,
                onLongClick = onLongClick,
                onDeleteClick = onDelete,
                modifier = itemModifier,
            )
        is History.Metadata ->
            HistorySiteListItem(
                title = item.title,
                url = item.url,
                isSelected = isSelected,
                onClick = onClick,
                onLongClick = onLongClick,
                onDeleteClick = onDelete,
                modifier = itemModifier,
            )
    }
}

@Suppress("LongParameterList")
@Composable
private fun HistoryGroupListItem(
    title: String,
    groupSize: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val descriptionRes =
        if (groupSize == 1) R.string.history_search_group_site_1 else R.string.history_search_group_sites_1
    SelectableIconListItem(
        label = title,
        isSelected = isSelected,
        description = stringResource(descriptionRes, groupSize),
        onClick = onClick,
        onLongClick = onLongClick,
        beforeIconPainter = painterResource(iconsR.drawable.mozac_ic_tab_tray_24),
        beforeIconTint = MaterialTheme.colorScheme.onSurface,
        afterIconPainter = onDeleteClick?.let { painterResource(iconsR.drawable.mozac_ic_cross_24) },
        afterIconDescription = onDeleteClick?.let { stringResource(R.string.history_delete_item) },
        onAfterIconClick = onDeleteClick,
        modifier = modifier,
    )
}

@Suppress("LongParameterList")
@Composable
private fun HistorySiteListItem(
    title: String,
    url: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    SelectableFaviconListItem(
        label = title,
        url = url,
        isSelected = isSelected,
        description = URLStringUtils.toLosslessDisplayUrl(url),
        onClick = onClick,
        onLongClick = onLongClick,
        iconPainter = onDeleteClick?.let { painterResource(iconsR.drawable.mozac_ic_cross_24) },
        iconDescription = onDeleteClick?.let { stringResource(R.string.history_delete_item) },
        onIconClick = onDeleteClick,
        modifier = modifier,
    )
}

/**
 * Dialog asking the user which time range of history to delete.
 *
 * @param onDelete Invoked with the selected time range, or `null` to delete everything.
 * @param onCancel Invoked when the cancel button is clicked.
 * @param onDismiss Invoked when the dialog is dismissed without choosing an action.
 */
@Composable
internal fun DeleteHistoryTimeRangeDialog(
    onDelete: (RemoveTimeFrame?) -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedOption by rememberSaveable { mutableStateOf(DeleteTimeRangeOption.LastHour) }

    AlertDialog(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        title = {
            Text(
                text = stringResource(R.string.delete_history_prompt_title),
                style = FirefoxTheme.typography.headline7,
                modifier = Modifier.testTag(HistoryTestTag.DELETE_DIALOG_TITLE),
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.delete_history_prompt_body_2),
                    style = FirefoxTheme.typography.body2,
                    modifier = Modifier.testTag(HistoryTestTag.DELETE_DIALOG_BODY),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(modifier = Modifier.selectableGroup()) {
                    DeleteTimeRangeOption.entries.forEach { option ->
                        DeleteTimeRangeRadioButton(
                            option = option,
                            selected = option == selectedOption,
                            onClick = { selectedOption = option },
                        )
                    }
                }
            }
        },
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                text = stringResource(R.string.delete_browsing_data_prompt_allow),
                onClick = { onDelete(selectedOption.timeFrame) },
            )
        },
        dismissButton = {
            TextButton(
                text = stringResource(R.string.delete_browsing_data_prompt_cancel),
                onClick = onCancel,
            )
        },
    )
}

private enum class DeleteTimeRangeOption(val timeFrame: RemoveTimeFrame?, val labelRes: Int, val testTag: String) {
    LastHour(
        RemoveTimeFrame.LastHour,
        R.string.delete_history_prompt_button_last_hour,
        HistoryTestTag.DELETE_DIALOG_LAST_HOUR,
    ),
    TodayAndYesterday(
        RemoveTimeFrame.TodayAndYesterday,
        R.string.delete_history_prompt_button_today_and_yesterday,
        HistoryTestTag.DELETE_DIALOG_TODAY_AND_YESTERDAY,
    ),
    Everything(
        null,
        R.string.delete_history_prompt_button_everything,
        HistoryTestTag.DELETE_DIALOG_EVERYTHING,
    ),
}

@Composable
private fun DeleteTimeRangeRadioButton(
    option: DeleteTimeRangeOption,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .heightIn(min = 48.dp)
                .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
                .testTag(option.testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text = stringResource(option.labelRes), style = FirefoxTheme.typography.subtitle1)
    }
}

private val previewHistory: List<History> =
    listOf(
        History.Regular(
            position = 0,
            title = "Mozilla",
            url = "https://www.mozilla.org/",
            visitedAt = 2L,
            historyTimeGroup = HistoryItemTimeGroup(timestamp = 1_700_000_000_000L),
        ),
        History.Group(
            position = 1,
            title = "firefox",
            visitedAt = 1L,
            historyTimeGroup = HistoryItemTimeGroup(timestamp = 1_700_000_000_000L),
            items = emptyList(),
        ),
        History.Regular(
            position = 2,
            title = "Example Domain",
            url = "https://www.example.com/",
            visitedAt = 0L,
            historyTimeGroup = HistoryItemTimeGroup(timestamp = 1_600_000_000_000L),
        ),
    )

@Composable
private fun HistoryContentPreview(state: HistoryFragmentState, items: List<History> = previewHistory) {
    FirefoxTheme {
        HistoryContent(
            state = state,
            itemCount = items.size,
            itemAt = items::getOrNull,
            peekItemAt = items::getOrNull,
            isFullyLoaded = true,
            recentlyClosedTabsCount = 2,
            interactions = HistoryScreenInteractions(),
            searchToolbar = {},
            searchSuggestions = {},
        )
    }
}

@FlexibleWindowLightDarkPreview
@Composable
private fun HistoryScreenPreview() {
    HistoryContentPreview(state = HistoryFragmentState.initial)
}

@FlexibleWindowLightDarkPreview
@Composable
private fun HistoryScreenSelectionPreview() {
    HistoryContentPreview(
        state = HistoryFragmentState.initial.copy(mode = HistoryFragmentState.Mode.Editing(setOf(previewHistory[0])))
    )
}

@FlexibleWindowLightDarkPreview
@Composable
private fun HistoryScreenEmptyPreview() {
    HistoryContentPreview(state = HistoryFragmentState.initial, items = emptyList())
}

@FlexibleWindowLightDarkPreview
@Composable
private fun DeleteHistoryTimeRangeDialogPreview() {
    FirefoxTheme {
        DeleteHistoryTimeRangeDialog(onDelete = {}, onCancel = {}, onDismiss = {})
    }
}
