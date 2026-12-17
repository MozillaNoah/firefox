/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed.store

import mozilla.components.browser.state.state.recover.TabState
import mozilla.components.lib.state.Action
import mozilla.components.lib.state.Middleware
import mozilla.components.lib.state.State
import mozilla.components.lib.state.Store

/**
 * The state of the Recently closed tabs screen.
 *
 * @property items The recently closed tabs, most recently closed first.
 * @property selectedTabs The tabs selected in multi-select mode. Multi-select mode is active when not empty.
 */
data class RecentlyClosedState(
    val items: List<TabState> = emptyList(),
    val selectedTabs: Set<TabState> = emptySet(),
) : State {
    /** Whether multi-select mode is active. */
    val isInSelectionMode: Boolean
        get() = selectedTabs.isNotEmpty()
}

/** Actions dispatched to the [RecentlyClosedStore]. */
sealed interface RecentlyClosedAction : Action {

    /** The [RecentlyClosedStore] has been created. */
    data object Init : RecentlyClosedAction

    /** The recently closed tabs changed to [items]. */
    data class ItemsChanged(val items: List<TabState>) : RecentlyClosedAction

    /** The user clicked on a recently closed [tab]. */
    data class ItemClicked(val tab: TabState) : RecentlyClosedAction

    /** The user long clicked on a recently closed [tab]. */
    data class ItemLongClicked(val tab: TabState) : RecentlyClosedAction

    /** The user clicked on the delete button of a recently closed [tab]. */
    data class DeleteItemClicked(val tab: TabState) : RecentlyClosedAction

    /** The user clicked on "Show full history". */
    data object ShowFullHistoryClicked : RecentlyClosedAction

    /** The user clicked on the close icon of the toolbar. */
    data object CloseClicked : RecentlyClosedAction

    /** The user clicked on the navigation icon of the toolbar. */
    data object NavigationIconClicked : RecentlyClosedAction

    /** The user pressed back. */
    data object BackPressed : RecentlyClosedAction

    /** Actions of the toolbar in multi-select mode. */
    sealed interface SelectionAction : RecentlyClosedAction {
        /** The user clicked on the share icon. */
        data object ShareClicked : SelectionAction

        /** The user clicked on "Open in new tab". */
        data object OpenInNormalTabsClicked : SelectionAction

        /** The user clicked on "Open in private tab". */
        data object OpenInPrivateTabsClicked : SelectionAction

        /** The user clicked on "Delete". */
        data object DeleteClicked : SelectionAction
    }

    /** The user has been authorized to access private browsing after an [SelectionAction.OpenInPrivateTabsClicked]. */
    data object PrivateBrowsingAuthorized : RecentlyClosedAction
}

/** The [Store] holding the [RecentlyClosedState] of the Recently closed tabs screen. */
class RecentlyClosedStore(
    initialState: RecentlyClosedState = RecentlyClosedState(),
    middleware: List<Middleware<RecentlyClosedState, RecentlyClosedAction>> = emptyList(),
) : Store<RecentlyClosedState, RecentlyClosedAction>(initialState, ::recentlyClosedReducer, middleware) {
    init {
        dispatch(RecentlyClosedAction.Init)
    }
}

internal fun recentlyClosedReducer(state: RecentlyClosedState, action: RecentlyClosedAction): RecentlyClosedState =
    when (action) {
        is RecentlyClosedAction.ItemsChanged ->
            state.copy(items = action.items, selectedTabs = state.selectedTabs.intersect(action.items.toSet()))
        is RecentlyClosedAction.ItemClicked ->
            when {
                !state.isInSelectionMode -> state
                action.tab in state.selectedTabs -> state.copy(selectedTabs = state.selectedTabs - action.tab)
                else -> state.copy(selectedTabs = state.selectedTabs + action.tab)
            }
        is RecentlyClosedAction.ItemLongClicked -> state.copy(selectedTabs = state.selectedTabs + action.tab)
        is RecentlyClosedAction.NavigationIconClicked,
        is RecentlyClosedAction.BackPressed,
        is RecentlyClosedAction.SelectionAction.ShareClicked,
        is RecentlyClosedAction.SelectionAction.OpenInNormalTabsClicked,
        is RecentlyClosedAction.SelectionAction.DeleteClicked,
        is RecentlyClosedAction.PrivateBrowsingAuthorized -> state.copy(selectedTabs = emptySet())
        is RecentlyClosedAction.Init,
        is RecentlyClosedAction.DeleteItemClicked,
        is RecentlyClosedAction.ShowFullHistoryClicked,
        is RecentlyClosedAction.CloseClicked,
        is RecentlyClosedAction.SelectionAction.OpenInPrivateTabsClicked -> state
    }
