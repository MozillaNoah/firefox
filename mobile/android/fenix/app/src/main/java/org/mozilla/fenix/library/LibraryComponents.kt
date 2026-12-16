/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.button.IconButton
import mozilla.components.compose.base.list.SelectableFaviconListItem
import mozilla.components.compose.base.menu.DropdownMenu
import mozilla.components.compose.base.menu.MenuItem
import mozilla.components.compose.base.text.Text as MenuText
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * Top app bar shared by the library screens.
 *
 * @param title Title displayed when no item is selected.
 * @param selectedCount Number of selected items. A non-zero value switches the bar to its selection styling.
 * @param onNavigateUp Invoked when the navigation icon is clicked.
 * @param modifier [Modifier] to be applied to the bar.
 * @param actions Actions displayed at the end of the bar.
 */
@Composable
internal fun LibraryTopBar(
    title: String,
    selectedCount: Int,
    onNavigateUp: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val isSelecting = selectedCount > 0
    val containerColor = if (isSelecting) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val contentColor = if (isSelecting) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    TopAppBar(
        modifier = modifier.testTag(LibraryTestTag.TOP_BAR),
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = containerColor,
                titleContentColor = contentColor,
                navigationIconContentColor = contentColor,
                actionIconContentColor = contentColor,
            ),
        title = {
            Text(
                text =
                    if (isSelecting) {
                        stringResource(R.string.history_multi_select_title, selectedCount)
                    } else {
                        title
                    },
                style = FirefoxTheme.typography.headline5,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            LibraryTopBarIconButton(
                onClick = onNavigateUp,
                contentDescription = stringResource(R.string.action_bar_up_description),
                iconPainter = painterResource(iconsR.drawable.mozac_ic_back_24),
            )
        },
        actions = actions,
        windowInsets = WindowInsets(0.dp, 0.dp, 0.dp, 0.dp),
    )
}

/**
 * An [IconButton] for [LibraryTopBar] that follows the content color of the bar.
 *
 * @param onClick Invoked when the button is clicked.
 * @param contentDescription Accessibility description of the button.
 * @param iconPainter [Painter] of the icon displayed in the button.
 * @param modifier [Modifier] to be applied to the button.
 * @param enabled Whether the button is enabled.
 */
@Composable
internal fun LibraryTopBarIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    iconPainter: Painter,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val contentColor = LocalContentColor.current
    IconButton(
        onClick = onClick,
        contentDescription = contentDescription,
        modifier = modifier,
        enabled = enabled,
        colors =
            IconButtonDefaults.iconButtonColors(
                contentColor = contentColor,
                disabledContentColor = contentColor.copy(alpha = DISABLED_ICON_ALPHA),
            ),
    ) {
        Icon(painter = iconPainter, contentDescription = null)
    }
}

private const val DISABLED_ICON_ALPHA = 0.38f

/**
 * Top app bar actions displayed while items are selected on a library screen.
 *
 * @param onShareClick Invoked when the share button is clicked.
 * @param onOpenInNewTabsClick Invoked when the "Open in new tab" menu item is clicked.
 * @param onOpenInPrivateTabsClick Invoked when the "Open in private tab" menu item is clicked.
 * @param onDeleteClick Invoked when the "Delete" menu item is clicked.
 */
@Composable
internal fun LibraryMultiSelectActions(
    onShareClick: () -> Unit,
    onOpenInNewTabsClick: () -> Unit,
    onOpenInPrivateTabsClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }

    LibraryTopBarIconButton(
        onClick = onShareClick,
        contentDescription = stringResource(R.string.browser_menu_share),
        iconPainter = painterResource(iconsR.drawable.mozac_ic_share_android_24),
        modifier = Modifier.testTag(LibraryTestTag.SHARE_BUTTON),
    )

    Box {
        LibraryTopBarIconButton(
            onClick = { showMenu = true },
            contentDescription = stringResource(R.string.content_description_menu),
            iconPainter = painterResource(iconsR.drawable.mozac_ic_more_vertical_round_24),
            modifier = Modifier.testTag(LibraryTestTag.OVERFLOW_MENU_BUTTON),
        )

        DropdownMenu(
            menuItems =
                listOf(
                    MenuItem.TextItem(
                        text = MenuText.Resource(R.string.bookmark_menu_open_in_new_tab_button),
                        onClick = onOpenInNewTabsClick,
                    ),
                    MenuItem.TextItem(
                        text = MenuText.Resource(R.string.bookmark_menu_open_in_private_tab_button),
                        onClick = onOpenInPrivateTabsClick,
                    ),
                    MenuItem.TextItem(
                        text = MenuText.Resource(R.string.bookmark_menu_delete_button),
                        level = MenuItem.FixedItem.Level.Critical,
                        onClick = onDeleteClick,
                    ),
                ),
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
        )
    }
}

/**
 * A selectable list item for a visited site, with a delete button shown outside of selection mode.
 *
 * @param title Title of the site.
 * @param url URL used to load the favicon.
 * @param description Text displayed below the title.
 * @param isSelected Whether the item is selected.
 * @param isInSelectionMode Whether any item of the list is selected.
 * @param onClick Invoked when the item is clicked.
 * @param onLongClick Invoked when the item is long-clicked.
 * @param onDeleteClick Invoked when the delete button is clicked.
 * @param modifier [Modifier] to be applied to the item.
 */
@Suppress("LongParameterList")
@Composable
internal fun LibrarySiteListItem(
    title: String,
    url: String,
    description: String,
    isSelected: Boolean,
    isInSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SelectableFaviconListItem(
        label = title,
        url = url,
        isSelected = isSelected,
        description = description,
        onClick = onClick,
        onLongClick = onLongClick,
        iconPainter = if (isInSelectionMode) null else painterResource(iconsR.drawable.mozac_ic_cross_24),
        iconDescription = if (isInSelectionMode) null else stringResource(R.string.history_delete_item),
        onIconClick = if (isInSelectionMode) null else onDeleteClick,
        modifier =
            modifier.testTag(LibraryTestTag.SITE_ITEM).semantics {
                if (isInSelectionMode) {
                    selected = isSelected
                }
            },
    )
}

/**
 * Centered message displayed when a library list is empty.
 *
 * @param text The message to display.
 * @param modifier [Modifier] to be applied to the message text.
 */
@Composable
internal fun LibraryEmptyMessage(
    text: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = FirefoxTheme.layout.space.static200),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = FirefoxTheme.typography.subtitle1,
            textAlign = TextAlign.Center,
            modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/**
 * Handles a click on a selectable library item, mirroring the behavior of the previous View-based list: open the item
 * when nothing is selected, otherwise toggle its selection.
 */
internal inline fun <T> onSelectableItemClick(
    item: T,
    selectedItems: Set<T>,
    open: (T) -> Unit,
    select: (T) -> Unit,
    deselect: (T) -> Unit,
) {
    when {
        selectedItems.isEmpty() -> open(item)
        item in selectedItems -> deselect(item)
        else -> select(item)
    }
}

/**
 * Handles a long click on a selectable library item: selects it when nothing is selected yet, otherwise toggles its
 * selection like a click, as the previous View-based list did.
 */
internal inline fun <T> onSelectableItemLongClick(
    item: T,
    selectedItems: Set<T>,
    select: (T) -> Unit,
    deselect: (T) -> Unit,
) {
    if (item in selectedItems) {
        deselect(item)
    } else {
        select(item)
    }
}
