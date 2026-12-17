/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import mozilla.components.compose.base.annotation.FlexibleWindowLightDarkPreview
import mozilla.components.compose.base.button.IconButton
import mozilla.components.compose.base.menu.DropdownMenu
import mozilla.components.compose.base.menu.MenuItem
import mozilla.components.compose.base.text.Text
import mozilla.components.ui.icons.R as iconsR
import org.mozilla.fenix.R
import org.mozilla.fenix.theme.FirefoxTheme

/**
 * The toolbar of a library screen, such as History, outside of multi-select mode.
 *
 * @param title The title of the screen.
 * @param onNavigationIconClick Invoked when the user clicks on the "Navigate up" icon.
 * @param modifier The [Modifier] applied to the toolbar.
 * @param actions The icon buttons displayed at the end of the toolbar, given the color to tint them with.
 */
@Composable
fun LibraryTopAppBar(
    title: String,
    onNavigationIconClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.(iconColor: Color) -> Unit = {},
) {
    LibraryTopAppBarLayout(
        title = title,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        onNavigationIconClick = onNavigationIconClick,
        modifier = modifier,
        actions = actions,
    )
}

/**
 * The toolbar of a library screen in multi-select mode, with the actions applying to the selected items.
 *
 * @param selectedItemsCount The number of selected items.
 * @param onNavigationIconClick Invoked when the user clicks on the "Navigate up" icon.
 * @param onShareClick Invoked when the user clicks on the share icon.
 * @param onOpenInNormalTabsClick Invoked when the user clicks on "Open in new tab".
 * @param onOpenInPrivateTabsClick Invoked when the user clicks on "Open in private tab".
 * @param onDeleteClick Invoked when the user clicks on "Delete".
 * @param modifier The [Modifier] applied to the toolbar.
 */
@Suppress("LongParameterList")
@Composable
fun LibrarySelectionTopAppBar(
    selectedItemsCount: Int,
    onNavigationIconClick: () -> Unit,
    onShareClick: () -> Unit,
    onOpenInNormalTabsClick: () -> Unit,
    onOpenInPrivateTabsClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LibraryTopAppBarLayout(
        title = stringResource(R.string.history_multi_select_title, selectedItemsCount),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        onNavigationIconClick = onNavigationIconClick,
        modifier = modifier,
    ) { iconColor ->
        IconButton(
            onClick = onShareClick,
            contentDescription = stringResource(R.string.browser_menu_share),
            modifier = Modifier.testTag(LibraryTopAppBarTestTag.SELECTION_SHARE_BUTTON),
        ) {
            Icon(
                painter = painterResource(iconsR.drawable.mozac_ic_share_android_24),
                contentDescription = null,
                tint = iconColor,
            )
        }

        // The icon button and the menu share a parent so that the menu is anchored to the icon button.
        Box {
            var isMenuExpanded by remember { mutableStateOf(false) }

            IconButton(
                onClick = { isMenuExpanded = true },
                contentDescription = stringResource(R.string.content_description_menu),
                modifier = Modifier.testTag(LibraryTopAppBarTestTag.SELECTION_MENU_BUTTON),
            ) {
                Icon(
                    painter = painterResource(iconsR.drawable.mozac_ic_more_vertical_round_24),
                    contentDescription = null,
                    tint = iconColor,
                )
            }

            DropdownMenu(
                expanded = isMenuExpanded,
                menuItems =
                    listOf(
                        MenuItem.TextItem(
                            text = Text.Resource(R.string.bookmark_menu_open_in_new_tab_button),
                            testTag = LibraryTopAppBarTestTag.SELECTION_OPEN_IN_NORMAL_TABS,
                            onClick = onOpenInNormalTabsClick,
                        ),
                        MenuItem.TextItem(
                            text = Text.Resource(R.string.bookmark_menu_open_in_private_tab_button),
                            testTag = LibraryTopAppBarTestTag.SELECTION_OPEN_IN_PRIVATE_TABS,
                            onClick = onOpenInPrivateTabsClick,
                        ),
                        MenuItem.TextItem(
                            text = Text.Resource(R.string.bookmark_menu_delete_button),
                            level = MenuItem.FixedItem.Level.Critical,
                            testTag = LibraryTopAppBarTestTag.SELECTION_DELETE,
                            onClick = onDeleteClick,
                        ),
                    ),
                onDismissRequest = { isMenuExpanded = false },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Suppress("LongParameterList")
@Composable
private fun LibraryTopAppBarLayout(
    title: String,
    containerColor: Color,
    contentColor: Color,
    onNavigationIconClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.(iconColor: Color) -> Unit = {},
) {
    TopAppBar(
        title = {
            Text(
                text = title,
                color = contentColor,
                style = FirefoxTheme.typography.headline5,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        modifier = modifier.testTag(LibraryTopAppBarTestTag.TOOLBAR),
        navigationIcon = {
            IconButton(
                onClick = onNavigationIconClick,
                contentDescription = stringResource(R.string.action_bar_up_description),
                modifier = Modifier.testTag(LibraryTopAppBarTestTag.NAVIGATE_UP_BUTTON),
            ) {
                Icon(
                    painter = painterResource(iconsR.drawable.mozac_ic_back_24),
                    contentDescription = null,
                    tint = contentColor,
                )
            }
        },
        actions = { actions(contentColor) },
        windowInsets = WindowInsets(top = 0.dp, bottom = 0.dp),
        colors = TopAppBarDefaults.topAppBarColors(containerColor = containerColor),
    )
}

@FlexibleWindowLightDarkPreview
@Composable
private fun LibraryTopAppBarPreview() {
    FirefoxTheme {
        LibraryTopAppBar(
            title = stringResource(R.string.library_history),
            onNavigationIconClick = {},
        )
    }
}

@FlexibleWindowLightDarkPreview
@Composable
private fun LibrarySelectionTopAppBarPreview() {
    FirefoxTheme {
        LibrarySelectionTopAppBar(
            selectedItemsCount = 2,
            onNavigationIconClick = {},
            onShareClick = {},
            onOpenInNormalTabsClick = {},
            onOpenInPrivateTabsClick = {},
            onDeleteClick = {},
        )
    }
}
