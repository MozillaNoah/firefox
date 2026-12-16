/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.list.IconListItem
import mozilla.components.lib.state.ext.observeAsComposableState
import mozilla.components.support.ktx.util.URLStringUtils
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.library.LibraryEmptyMessage
import org.mozilla.fenix.library.LibraryMultiSelectActions
import org.mozilla.fenix.library.LibrarySiteListItem
import org.mozilla.fenix.library.LibraryTopBar
import org.mozilla.fenix.library.LibraryTopBarIconButton
import org.mozilla.fenix.library.onSelectableItemClick
import org.mozilla.fenix.library.onSelectableItemLongClick
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * The Recently closed tabs screen.
 *
 * @param store [RecentlyClosedFragmentStore] holding the state of the screen.
 * @param interactor [RecentlyClosedInteractor] handling interactions with the list.
 * @param onNavigateUp Invoked when the navigation icon of the top bar is clicked.
 * @param onCloseClick Invoked when the close button of the top bar is clicked.
 * @param onShareClick Invoked with the selected tabs when the share button is clicked.
 * @param onOpenClick Invoked with the selected tabs when one of the "Open in" menu items is clicked.
 * @param onDeleteClick Invoked with the selected tabs when the "Delete" menu item is clicked.
 */
@Composable
internal fun RecentlyClosedTabsScreen(
    store: RecentlyClosedFragmentStore,
    interactor: RecentlyClosedInteractor,
    onNavigateUp: () -> Unit,
    onCloseClick: () -> Unit,
    onShareClick: (Set<TabState>) -> Unit,
    onOpenClick: (Set<TabState>) -> Unit,
    onDeleteClick: (Set<TabState>) -> Unit,
) {
    val state by store.observeAsComposableState { it }

    RecentlyClosedTabsContent(
        state = state,
        interactor = interactor,
        onNavigateUp = onNavigateUp,
        onCloseClick = onCloseClick,
        onShareClick = { onShareClick(state.selectedTabs) },
        onOpenClick = { onOpenClick(state.selectedTabs) },
        onDeleteClick = { onDeleteClick(state.selectedTabs) },
    )
}

@Composable
private fun RecentlyClosedTabsContent(
    state: RecentlyClosedFragmentState,
    interactor: RecentlyClosedInteractor,
    onNavigateUp: () -> Unit,
    onCloseClick: () -> Unit,
    onShareClick: () -> Unit,
    onOpenClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    val selectedTabs = state.selectedTabs

    Scaffold(
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        topBar = {
            LibraryTopBar(
                title = stringResource(R.string.library_recently_closed_tabs),
                selectedCount = selectedTabs.size,
                onNavigateUp = onNavigateUp,
            ) {
                if (selectedTabs.isEmpty()) {
                    LibraryTopBarIconButton(
                        onClick = onCloseClick,
                        contentDescription = stringResource(R.string.content_description_close_button),
                        iconPainter = painterResource(iconsR.drawable.mozac_ic_cross_24),
                        modifier = Modifier.testTag(RecentlyClosedTabsTestTag.CLOSE_BUTTON),
                    )
                } else {
                    LibraryMultiSelectActions(
                        onShareClick = onShareClick,
                        onOpenInNewTabsClick = onOpenClick,
                        onOpenInPrivateTabsClick = onOpenClick,
                        onDeleteClick = onDeleteClick,
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0.dp),
    ) { paddingValues ->
        Column(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            IconListItem(
                label = stringResource(R.string.recently_closed_show_full_history),
                beforeIconPainter = painterResource(iconsR.drawable.mozac_ic_history_24),
                onClick = interactor::onNavigateToHistory,
                modifier = Modifier.testTag(RecentlyClosedTabsTestTag.SHOW_FULL_HISTORY),
            )

            if (state.items.isEmpty()) {
                LibraryEmptyMessage(
                    text = stringResource(R.string.recently_closed_empty_message),
                    modifier = Modifier.testTag(RecentlyClosedTabsTestTag.EMPTY_VIEW),
                )
            } else {
                RecentlyClosedTabsList(
                    tabs = state.items,
                    selectedTabs = selectedTabs,
                    interactor = interactor,
                )
            }
        }
    }
}

@Composable
private fun RecentlyClosedTabsList(
    tabs: List<TabState>,
    selectedTabs: Set<TabState>,
    interactor: RecentlyClosedInteractor,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(RecentlyClosedTabsTestTag.LIST),
        contentPadding = PaddingValues(bottom = FirefoxTheme.layout.space.static100),
    ) {
        items(items = tabs, key = { it.id }) { tab ->
            val displayUrl = URLStringUtils.toLosslessDisplayUrl(tab.url)
            LibrarySiteListItem(
                title = tab.title.ifEmpty { displayUrl },
                url = tab.url,
                description = displayUrl,
                isSelected = tab in selectedTabs,
                isInSelectionMode = selectedTabs.isNotEmpty(),
                onClick = {
                    onSelectableItemClick(
                        item = tab,
                        selectedItems = selectedTabs,
                        open = interactor::open,
                        select = interactor::select,
                        deselect = interactor::deselect,
                    )
                },
                onLongClick = {
                    onSelectableItemLongClick(
                        item = tab,
                        selectedItems = selectedTabs,
                        select = interactor::select,
                        deselect = interactor::deselect,
                    )
                },
                onDeleteClick = { interactor.onDelete(tab) },
            )
        }
    }
}

private val previewTabs =
    List(4) {
        TabState(
            id = "tab-$it",
            url = "https://www.example$it.com/",
            title = "Example $it",
            lastAccess = it.toLong(),
        )
    }

private object PreviewRecentlyClosedInteractor : RecentlyClosedInteractor {
    override fun onNavigateToHistory() = Unit

    override fun onDelete(tab: TabState) = Unit

    override fun open(item: TabState) = Unit

    override fun select(item: TabState) = Unit

    override fun deselect(item: TabState) = Unit
}

@FlexibleWindowLightDarkPreview
@Composable
private fun RecentlyClosedTabsScreenPreview() {
    FirefoxTheme {
        RecentlyClosedTabsContent(
            state = RecentlyClosedFragmentState(items = previewTabs, selectedTabs = emptySet()),
            interactor = PreviewRecentlyClosedInteractor,
            onNavigateUp = {},
            onCloseClick = {},
            onShareClick = {},
            onOpenClick = {},
            onDeleteClick = {},
        )
    }
}

@FlexibleWindowLightDarkPreview
@Composable
private fun RecentlyClosedTabsScreenSelectionPreview() {
    FirefoxTheme {
        RecentlyClosedTabsContent(
            state = RecentlyClosedFragmentState(items = previewTabs, selectedTabs = setOf(previewTabs.first())),
            interactor = PreviewRecentlyClosedInteractor,
            onNavigateUp = {},
            onCloseClick = {},
            onShareClick = {},
            onOpenClick = {},
            onDeleteClick = {},
        )
    }
}

@FlexibleWindowLightDarkPreview
@Composable
private fun RecentlyClosedTabsScreenEmptyPreview() {
    FirefoxTheme {
        RecentlyClosedTabsContent(
            state = RecentlyClosedFragmentState(items = emptyList(), selectedTabs = emptySet()),
            interactor = PreviewRecentlyClosedInteractor,
            onNavigateUp = {},
            onCloseClick = {},
            onShareClick = {},
            onOpenClick = {},
            onDeleteClick = {},
        )
    }
}
