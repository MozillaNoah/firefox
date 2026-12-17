/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import mozilla.components.compose.browser.awesomebar.AwesomeBar
import mozilla.components.compose.browser.awesomebar.AwesomeBarDefaults
import mozilla.components.compose.browser.awesomebar.AwesomeBarOrientation
import mozilla.components.concept.awesomebar.AwesomeBar.GroupedSuggestion
import mozilla.components.concept.awesomebar.AwesomeBar.VisibilityState
import mozilla.components.concept.base.profiler.Profiler
import mozilla.components.lib.state.ext.observeAsComposableState
import mozilla.components.support.ktx.android.view.hideKeyboard
import org.mozilla.fenix.search.SearchFragmentAction.SuggestionClicked
import org.mozilla.fenix.search.SearchFragmentAction.SuggestionSelected
import org.mozilla.fenix.search.SearchFragmentStore

/** The scrim shown over the history list while the search query is empty. */
private val SearchScrimColor = Color(0x52000000)

/**
 * The search suggestions shown over the history list while searching the history.
 *
 * @param searchStore The [SearchFragmentStore] holding the search query and suggestions.
 * @param profiler The [Profiler] used to measure the suggestions.
 * @param onRemoveSuggestionClick Invoked when the user removes a suggestion from history.
 * @param onVisibilityStateUpdated Invoked when the visible suggestions change.
 * @param onDismiss Invoked when the user taps outside of the suggestions to dismiss the search.
 */
@Composable
fun HistorySearchSuggestions(
    searchStore: SearchFragmentStore,
    profiler: Profiler?,
    onRemoveSuggestionClick: (GroupedSuggestion) -> Unit,
    onVisibilityStateUpdated: (VisibilityState) -> Unit,
    onDismiss: () -> Unit,
) {
    val searchState by searchStore.observeAsComposableState { it }
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val background =
        if (searchState.query.isEmpty()) {
            SearchScrimColor
        } else {
            AwesomeBarDefaults.colors().background
        }

    DisposableEffect(Unit) {
        onDispose {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    Box(
        modifier =
            Modifier.fillMaxSize().background(background).pointerInput(Unit) {
                // Dismiss the search when the user taps outside of the suggestions.
                detectTapGestures(onPress = { onDismiss() })
            }
    ) {
        if (searchState.shouldShowSearchSuggestions) {
            AwesomeBar(
                text = searchState.query,
                providers = searchState.searchSuggestionsProviders,
                hiddenSuggestions = searchState.hiddenSuggestions,
                orientation = AwesomeBarOrientation.TOP,
                onSuggestionClicked = { searchStore.dispatch(SuggestionClicked(it)) },
                onAutoComplete = { searchStore.dispatch(SuggestionSelected(it)) },
                onRemoveClicked = onRemoveSuggestionClick,
                onVisibilityStateUpdated = onVisibilityStateUpdated,
                onScroll = { view.hideKeyboard() },
                profiler = profiler,
            )
        }
    }
}
