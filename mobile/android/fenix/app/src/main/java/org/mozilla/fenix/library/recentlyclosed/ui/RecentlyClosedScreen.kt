/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.button.IconButton
import mozilla.components.compose.base.list.IconListItem
import mozilla.components.compose.base.list.SelectableFaviconListItem
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedStore
import org.mozilla.fenix.library.ui.LibrarySelectionTopAppBar
import org.mozilla.fenix.library.ui.LibraryTopAppBar
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * The screen showing the recently closed tabs.
 *
 * @param store The [RecentlyClosedStore] holding the state of the screen.
 */
@Composable
fun RecentlyClosedScreen(store: RecentlyClosedStore) {
    val state by store.stateFlow.collectAsState()

    RecentlyClosedScreen(state = state, dispatch = store::dispatch)
}

@Composable
private fun RecentlyClosedScreen(
    state: RecentlyClosedState,
    dispatch: (RecentlyClosedAction) -> Unit,
) {
    BackHandler { dispatch(RecentlyClosedAction.BackPressed) }

    Scaffold(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        topBar = { RecentlyClosedTopAppBar(state = state, dispatch = dispatch) },
    ) { paddingValues ->
        LazyColumn(
            modifier =
                Modifier.padding(paddingValues).fillMaxSize().testTag(RecentlyClosedTestTag.LIST).semantics {
                    collectionInfo = CollectionInfo(rowCount = state.items.size, columnCount = 1)
                },
            contentPadding = PaddingValues(vertical = FirefoxTheme.layout.space.static100),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item(key = "show_full_history") {
                IconListItem(
                    label = stringResource(R.string.recently_closed_show_full_history),
                    beforeIconPainter = painterResource(iconsR.drawable.mozac_ic_history_24),
                    enabled = !state.isInSelectionMode,
                    onClick = { dispatch(RecentlyClosedAction.ShowFullHistoryClicked) },
                    modifier =
                        Modifier.width(FirefoxTheme.layout.size.containerMaxWidth)
                            .testTag(RecentlyClosedTestTag.SHOW_FULL_HISTORY),
                )
            }

            if (state.items.isEmpty()) {
                item(key = "empty") {
                    EmptyRecentlyClosedTabs(modifier = Modifier.fillParentMaxSize())
                }
            }

            itemsIndexed(items = state.items, key = { _, tab -> tab.id }) { index, tab ->
                RecentlyClosedListItem(
                    tab = tab,
                    isSelected = tab in state.selectedTabs,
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
}

@Composable
private fun RecentlyClosedTopAppBar(
    state: RecentlyClosedState,
    dispatch: (RecentlyClosedAction) -> Unit,
) {
    if (state.isInSelectionMode) {
        LibrarySelectionTopAppBar(
            selectedItemsCount = state.selectedTabs.size,
            onNavigationIconClick = { dispatch(RecentlyClosedAction.NavigationIconClicked) },
            onShareClick = { dispatch(RecentlyClosedAction.SelectionAction.ShareClicked) },
            onOpenInNormalTabsClick = { dispatch(RecentlyClosedAction.SelectionAction.OpenInNormalTabsClicked) },
            onOpenInPrivateTabsClick = { dispatch(RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked) },
            onDeleteClick = { dispatch(RecentlyClosedAction.SelectionAction.DeleteClicked) },
        )
    } else {
        LibraryTopAppBar(
            title = stringResource(R.string.library_recently_closed_tabs),
            onNavigationIconClick = { dispatch(RecentlyClosedAction.NavigationIconClicked) },
        ) { iconColor ->
            IconButton(
                onClick = { dispatch(RecentlyClosedAction.CloseClicked) },
                contentDescription = stringResource(R.string.content_description_close_button),
                modifier = Modifier.testTag(RecentlyClosedTestTag.CLOSE_BUTTON),
            ) {
                Icon(
                    painter = painterResource(iconsR.drawable.mozac_ic_cross_24),
                    contentDescription = null,
                    tint = iconColor,
                )
            }
        }
    }
}

@Composable
private fun RecentlyClosedListItem(
    tab: TabState,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    dispatch: (RecentlyClosedAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val displayUrl = URLStringUtils.toLosslessDisplayUrl(tab.url)

    SelectableFaviconListItem(
        label = tab.title.ifEmpty { displayUrl },
        url = tab.url,
        isSelected = isSelected,
        description = displayUrl,
        onClick = { dispatch(RecentlyClosedAction.ItemClicked(tab)) },
        onLongClick = {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            dispatch(RecentlyClosedAction.ItemLongClicked(tab))
        },
        iconPainter = painterResource(iconsR.drawable.mozac_ic_cross_24).takeUnless { isInSelectionMode },
        iconDescription = stringResource(R.string.history_delete_item),
        onIconClick = { dispatch(RecentlyClosedAction.DeleteItemClicked(tab)) },
        modifier =
            modifier
                .semantics(mergeDescendants = true) {
                    if (isInSelectionMode) {
                        selected = isSelected
                    }
                }
                .width(FirefoxTheme.layout.size.containerMaxWidth)
                .testTag(RecentlyClosedTestTag.ITEM),
    )
}

@Composable
private fun EmptyRecentlyClosedTabs(modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = stringResource(R.string.recently_closed_empty_message),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = FirefoxTheme.typography.subtitle1,
            textAlign = TextAlign.Center,
            modifier =
                Modifier.padding(FirefoxTheme.layout.space.static200).testTag(RecentlyClosedTestTag.EMPTY).semantics {
                    liveRegion = LiveRegionMode.Polite
                },
        )
    }
}

private class RecentlyClosedStatePreviewProvider : PreviewParameterProvider<RecentlyClosedState> {
    private val tabs =
        listOf(
            TabState(id = "1", title = "Mozilla", url = "https://www.mozilla.org", lastAccess = 0L),
            TabState(id = "2", title = "", url = "https://www.wikipedia.org", lastAccess = 0L),
        )

    override val values =
        sequenceOf(
            RecentlyClosedState(items = tabs),
            RecentlyClosedState(items = tabs, selectedTabs = setOf(tabs.first())),
            RecentlyClosedState(),
        )
}

@FlexibleWindowLightDarkPreview
@Composable
private fun RecentlyClosedScreenPreview(
    @PreviewParameter(RecentlyClosedStatePreviewProvider::class) state: RecentlyClosedState
) {
    FirefoxTheme {
        RecentlyClosedScreen(state = state, dispatch = {})
    }
}
