/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.compose.LocalActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.core.graphics.toColorInt
import androidx.fragment.compose.content
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDirections
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import mozilla.components.browser.state.action.AwesomeBarAction
import mozilla.components.browser.state.action.AwesomeBarAction.EngagementFinished
import mozilla.components.browser.state.action.EngineAction
import mozilla.components.browser.state.action.HistoryMetadataAction
import mozilla.components.browser.state.action.RecentlyClosedAction
import mozilla.components.browser.state.state.searchEngines
import mozilla.components.browser.state.store.BrowserStore
import mozilla.components.browser.storage.sync.PlacesHistoryStorage
import mozilla.components.compose.base.utils.BackInvokedHandler
import mozilla.components.compose.browser.awesomebar.AwesomeBar
import mozilla.components.compose.browser.awesomebar.AwesomeBarDefaults
import mozilla.components.compose.browser.awesomebar.AwesomeBarOrientation
import mozilla.components.compose.browser.toolbar.BrowserToolbar
import mozilla.components.compose.browser.toolbar.store.BrowserEditToolbarAction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarState
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarStore
import mozilla.components.compose.browser.toolbar.store.Mode
import mozilla.components.compose.browser.toolbar.ui.BrowserToolbarQuery
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.concept.sync.SyncEngine
import mozilla.components.lib.state.ext.observeAsComposableState
import mozilla.components.lib.state.helpers.StoreProvider.Companion.fragmentStore
import mozilla.components.service.fxa.sync.SyncReason
import mozilla.components.support.base.feature.UserInteractionHandler
import mozilla.components.support.base.feature.ViewBoundFeatureWrapper
import mozilla.components.support.ktx.android.view.hideKeyboard
import mozilla.telemetry.glean.private.NoExtras
import org.mozilla.fenix.GleanMetrics.History as GleanHistory
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.LensFeature
import org.mozilla.fenix.components.QrScanFenixFeature
import org.mozilla.fenix.components.VoiceSearchFeature
import org.mozilla.fenix.components.appstate.AppAction
import org.mozilla.fenix.components.history.DefaultPagedHistoryProvider
import org.mozilla.fenix.components.metrics.MetricsUtils
import org.mozilla.fenix.components.search.HISTORY_SEARCH_ENGINE_ID
import org.mozilla.fenix.components.share.ShareSheetChooserAction
import org.mozilla.fenix.components.share.ShareSource
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.getRootView
import org.mozilla.fenix.ext.hideToolbar
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.runIfFragmentIsAttached
import org.mozilla.fenix.home.toolbar.BrowserToolbarTelemetryMiddleware
import org.mozilla.fenix.library.LibraryPageFragment
import org.mozilla.fenix.library.history.HistoryFragmentAction.SearchClicked
import org.mozilla.fenix.library.history.HistoryFragmentAction.SearchDismissed
import org.mozilla.fenix.library.history.state.HistoryTelemetryMiddleware
import org.mozilla.fenix.pbmlock.registerForVerification
import org.mozilla.fenix.pbmlock.verifyUser
import org.mozilla.fenix.search.BrowserStoreToFenixSearchMapperMiddleware
import org.mozilla.fenix.search.BrowserToolbarSearchMiddleware
import org.mozilla.fenix.search.BrowserToolbarSearchStatusSyncMiddleware
import org.mozilla.fenix.search.BrowserToolbarToFenixSearchMapperMiddleware
import org.mozilla.fenix.search.FenixSearchMiddleware
import org.mozilla.fenix.search.SearchFragmentAction.SuggestionClicked
import org.mozilla.fenix.search.SearchFragmentAction.SuggestionSelected
import org.mozilla.fenix.search.SearchFragmentStore
import org.mozilla.fenix.search.awesomebar.DeleteHistoryEntryDelegate
import org.mozilla.fenix.search.createInitialSearchFragmentState
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.theme.FirefoxTheme

private const val MATERIAL_DESIGN_SCRIM = "#52000000"

/** Browser history screen. */
@SuppressWarnings("TooManyFunctions", "LargeClass")
class HistoryFragment : LibraryPageFragment<History>(), UserInteractionHandler, SystemInsetsPaddedFragment {
    private lateinit var historyStore: HistoryFragmentStore
    private lateinit var searchStore: SearchFragmentStore
    private lateinit var toolbarStore: BrowserToolbarStore

    private lateinit var historyProvider: DefaultPagedHistoryProvider

    private var history: Flow<PagingData<History>> =
        Pager(
                PagingConfig(PAGE_SIZE),
                null,
            ) {
                HistoryDataSource(historyProvider = historyProvider)
            }
            .flow

    private var historyItems: HistoryPagingItems? = null

    private var showDeleteDialog by mutableStateOf(false)

    private var verificationResultLauncher: ActivityResultLauncher<Intent> =
        registerForVerification(onVerified = ::openHistoryInPrivate)
    private var qrScanFenixFeature: ViewBoundFeatureWrapper<QrScanFenixFeature>? =
        ViewBoundFeatureWrapper<QrScanFenixFeature>()
    private val qrScanLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            qrScanFenixFeature?.get()?.handleToolbarQrScanResults(result.resultCode, result.data)
        }
    private var voiceSearchFeature: ViewBoundFeatureWrapper<VoiceSearchFeature>? =
        ViewBoundFeatureWrapper<VoiceSearchFeature>()
    private val voiceSearchLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            voiceSearchFeature?.get()?.handleVoiceSearchResult(result.resultCode, result.data)
        }
    private var lensFeature: ViewBoundFeatureWrapper<LensFeature>? = ViewBoundFeatureWrapper<LensFeature>()
    private val lensLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            lensFeature
                ?.get()
                ?.handleCameraActivityResult(
                    result.resultCode,
                    result.data,
                    qrScanFenixFeature?.get(),
                )
        }
    private val lensCameraPermissionLauncher: ActivityResultLauncher<String> =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            lensFeature?.get()?.onCameraPermissionResult(isGranted)
        }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        historyStore =
            fragmentStore(HistoryFragmentState.initial) {
                    HistoryFragmentStore(
                        initialState = it,
                        middleware =
                            listOf(
                                HistoryTelemetryMiddleware(
                                    isInPrivateMode = requireComponents.appStore.state.mode == BrowsingMode.Private
                                )
                            ),
                    )
                }
                .value
        toolbarStore = buildToolbarStore().value
        searchStore = buildSearchStore(toolbarStore).value

        val historyItems = HistoryPagingItems().also { historyItems = it }

        return content {
            FirefoxTheme {
                val historyState by historyStore.observeAsComposableState { it }
                val recentlyClosedTabsCount by
                    requireComponents.core.store.observeAsComposableState { it.closedTabs.size }
                val focusManager = LocalFocusManager.current
                val keyboardController = LocalSoftwareKeyboardController.current
                var wasSearching by remember { mutableStateOf(historyState.isSearching) }

                LaunchedEffect(historyItems) {
                    history.collectLatest { historyItems.collectFrom(it) }
                }

                LaunchedEffect(historyState.isSearching) {
                    if (wasSearching && !historyState.isSearching) {
                        closeSearchUx(focusManager, keyboardController)
                    }
                    wasSearching = historyState.isSearching
                }

                BackInvokedHandler(historyState.isSearching) {
                    historyStore.dispatch(SearchDismissed)
                }

                HistoryScreen(
                    state = historyState,
                    historyItems = historyItems,
                    recentlyClosedTabsCount = recentlyClosedTabsCount,
                    interactions = buildInteractions(historyItems),
                    searchToolbar = { BrowserToolbar(toolbarStore) },
                    searchSuggestions = { SearchSuggestions() },
                )

                if (showDeleteDialog) {
                    DeleteHistoryTimeRangeDialog(
                        onDelete = { timeFrame ->
                            showDeleteDialog = false
                            onDeleteTimeRange(timeFrame)
                        },
                        onCancel = {
                            GleanHistory.removePromptCancelled.record(NoExtras())
                            showDeleteDialog = false
                        },
                        onDismiss = { showDeleteDialog = false },
                    )
                }
            }
        }
    }

    private fun buildInteractions(historyItems: HistoryPagingItems) =
        HistoryScreenInteractions(
            onNavigateUp = { requireActivity().onBackPressedDispatcher.onBackPressed() },
            onSearchClick = {
                historyStore.dispatch(SearchClicked)
                startSearch()
            },
            onDeleteHistoryClick = {
                GleanHistory.removePromptOpened.record(NoExtras())
                showDeleteDialog = true
            },
            onRecentlyClosedClick = ::navigateToRecentlyClosed,
            onHistoryItemClick = { item ->
                val isSelecting = historyStore.state.mode.selectedItems.isNotEmpty()
                historyStore.dispatch(HistoryFragmentAction.HistoryItemClicked(item))
                if (!isSelecting) {
                    openItem(item)
                }
            },
            onHistoryItemLongClick = { item ->
                historyStore.dispatch(HistoryFragmentAction.HistoryItemLongClicked(item))
            },
            onDeleteItemClick = { item ->
                historyStore.dispatch(HistoryFragmentAction.DeleteItems(setOf(item)))
                onDeleteInitiated(setOf(item))
            },
            onRefresh = { syncHistory(historyItems) },
            onEmptyStateChanged = { isEmpty ->
                historyStore.dispatch(HistoryFragmentAction.ChangeEmptyState(isEmpty))
            },
            onShareClick = ::shareSelectedItems,
            onOpenInNewTabsClick = {
                openItemsInNewTab { selectedItem ->
                    GleanHistory.openedItemsInNewTabs.record(NoExtras())
                    (selectedItem as? History.Regular)?.url ?: (selectedItem as? History.Metadata)?.url
                }

                showTabTray()
                historyStore.dispatch(HistoryFragmentAction.ExitEditMode)
            },
            onOpenInPrivateTabsClick = ::handleOpenHistoryInPrivateTabsMultiSelectMenuItem,
            onDeleteSelectedClick = {
                with(historyStore) {
                    dispatch(HistoryFragmentAction.DeleteItems(state.mode.selectedItems))
                    onDeleteInitiated(state.mode.selectedItems)
                    dispatch(HistoryFragmentAction.ExitEditMode)
                }
            },
        )

    /**
     * All the current selected items. Individual history entries and entries from a group. When a history group is
     * selected, this will instead contain all the history entries in that group.
     */
    override val selectedItems
        get() =
            historyStore.state.mode.selectedItems
                .fold(emptyList<History>()) { accumulator, item ->
                    when (item) {
                        is History.Group -> accumulator + item.items
                        else -> accumulator + item
                    }
                }
                .toSet()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        historyProvider = DefaultPagedHistoryProvider(requireComponents.core.historyStorage)

        GleanHistory.opened.record(NoExtras())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        qrScanFenixFeature = QrScanFenixFeature.register(this, qrScanLauncher)
        voiceSearchFeature = VoiceSearchFeature.register(this, voiceSearchLauncher)
        lensFeature = LensFeature.register(this, lensLauncher, lensCameraPermissionLauncher)
    }

    override fun onResume() {
        super.onResume()
        hideToolbar()
    }

    @Composable
    private fun SearchSuggestions() {
        val searchState = searchStore.observeAsComposableState { it }.value
        val awesomebarBackground = AwesomeBarDefaults.colors().background
        val awesomebarScrim by
            remember(searchState.query.isEmpty()) {
                derivedStateOf {
                    when (searchState.query.isNotEmpty()) {
                        true -> awesomebarBackground
                        else -> Color(MATERIAL_DESIGN_SCRIM.toColorInt())
                    }
                }
            }
        val activity = LocalActivity.current
        val deleteHistoryDelegate =
            remember(activity?.getRootView(), searchStore) {
                activity?.getRootView()?.let {
                    DeleteHistoryEntryDelegate(it, it.context.components, searchStore)
                }
            }

        val view = LocalView.current
        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current

        Box(
            modifier =
                Modifier.background(awesomebarScrim).fillMaxSize().pointerInput(WindowInsets.isImeVisible) {
                    detectTapGestures(
                        // Exit search for any touches in the empty area of the awesomebar
                        onPress = {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            historyStore.dispatch(SearchDismissed)
                        }
                    )
                }
        ) {
            if (searchState.shouldShowSearchSuggestions) {
                AwesomeBar(
                    text = searchState.query,
                    providers = searchState.searchSuggestionsProviders,
                    hiddenSuggestions = searchState.hiddenSuggestions,
                    orientation = AwesomeBarOrientation.TOP,
                    onSuggestionClicked = { suggestion ->
                        searchStore.dispatch(SuggestionClicked(suggestion))
                    },
                    onAutoComplete = { suggestion ->
                        searchStore.dispatch(SuggestionSelected(suggestion))
                    },
                    onRemoveClicked = { suggestion ->
                        deleteHistoryDelegate?.handleDeletingHistoryEntry(suggestion)
                    },
                    onVisibilityStateUpdated = {
                        requireComponents.core.store.dispatch(AwesomeBarAction.VisibilityStateUpdated(it))
                    },
                    onScroll = { view.hideKeyboard() },
                    profiler = requireComponents.core.engine.profiler,
                )
            }
        }
    }

    private fun startSearch() {
        val appStore = requireComponents.appStore
        if (!appStore.state.searchState.isSearchActive) {
            val historySearchEngine =
                requireComponents.core.store.state.search.searchEngines.firstOrNull {
                    it.id == HISTORY_SEARCH_ENGINE_ID
                }
            historySearchEngine?.let {
                appStore.dispatch(AppAction.SearchAction.SearchEngineSelected(it, false))
            }
            appStore.dispatch(AppAction.SearchAction.SearchStarted())
        }
    }

    private fun closeSearchUx(
        focusManager: FocusManager,
        keyboardController: SoftwareKeyboardController?,
    ) {
        focusManager.clearFocus()
        keyboardController?.hide()

        requireComponents.appStore.dispatch(AppAction.SearchAction.SearchEnded)
        toolbarStore.dispatch(BrowserEditToolbarAction.SearchQueryUpdated(BrowserToolbarQuery("")))
        requireComponents.core.store.dispatch(EngagementFinished(abandoned = true))
    }

    private fun syncHistory(historyItems: HistoryPagingItems) {
        historyStore.dispatch(HistoryFragmentAction.StartSync)
        lifecycleScope.launch {
            requireComponents.backgroundServices.accountManager.syncNow(
                reason = SyncReason.User,
                debounce = true,
                customEngineSubset = listOf(SyncEngine.History),
            )
        }
        historyItems.refresh()
        historyStore.dispatch(HistoryFragmentAction.FinishSync)
    }

    private fun shareSelectedItems() {
        val selectedHistory = historyStore.state.mode.selectedItems
        val shareTabs = mutableListOf<ShareData>()
        val isPrivate = requireComponents.appStore.state.mode.isPrivate
        for (history in selectedHistory) {
            when (history) {
                is History.Regular -> {
                    shareTabs.add(
                        ShareData(
                            url = history.url,
                            title = history.title,
                            private = isPrivate,
                        )
                    )
                }
                is History.Group -> {
                    shareTabs.addAll(
                        history.items.map { metadata ->
                            ShareData(
                                url = metadata.url,
                                title = metadata.title,
                                private = isPrivate,
                            )
                        }
                    )
                }
                else -> {
                    // no-op, There is no [History.Metadata] in the HistoryFragment.
                }
            }
        }

        share(shareTabs)
        historyStore.dispatch(HistoryFragmentAction.ExitEditMode)
    }

    private fun handleOpenHistoryInPrivateTabsMultiSelectMenuItem() {
        if (requireComponents.appStore.state.isPrivateScreenLocked) {
            verifyUser(
                fallbackVerification = verificationResultLauncher,
                onVerified = {
                    openHistoryInPrivate()
                },
            )
        } else {
            openHistoryInPrivate()
        }
    }

    private fun openHistoryInPrivate() {
        openItemsInNewTab(private = true) { selectedItem ->
            GleanHistory.openedItemsInNewTabs.record(NoExtras())
            (selectedItem as? History.Regular)?.url ?: (selectedItem as? History.Metadata)?.url
        }

        (activity as HomeActivity).apply {
            browsingModeManager.mode = BrowsingMode.Private
            supportActionBar?.hide()
        }

        showTabTray(openInPrivate = true)
        historyStore.dispatch(HistoryFragmentAction.ExitEditMode)
    }

    private fun showTabTray(openInPrivate: Boolean = false) {
        findNavController()
            .nav(
                R.id.historyFragment,
                HistoryFragmentDirections.actionGlobalTabManagementFragment(
                    page =
                        if (openInPrivate) {
                            Page.PrivateTabs
                        } else {
                            Page.NormalTabs
                        }
                ),
            )
    }

    override fun onBackPressed(): Boolean {
        // The state needs to be updated accordingly if Edit mode is active
        return if (historyStore.state.mode is HistoryFragmentState.Mode.Editing) {
            historyStore.dispatch(HistoryFragmentAction.BackPressed)
            true
        } else {
            false
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        historyItems = null
    }

    private fun openItem(item: History) {
        when (item) {
            is History.Regular -> openRegularItem(item)
            is History.Group -> {
                findNavController()
                    .navigate(
                        HistoryFragmentDirections.actionGlobalHistoryMetadataGroup(
                            title = item.title,
                            historyMetadataItems = item.items.toTypedArray(),
                        ),
                        NavOptions.Builder().setPopUpTo(R.id.historyMetadataGroupFragment, true).build(),
                    )
            }
            else -> Unit
        }
    }

    private fun openRegularItem(item: History.Regular) = runIfFragmentIsAttached {
        requireComponents.useCases.fenixBrowserUseCases.loadUrlOrSearch(
            searchTermOrURL = item.url,
            newTab = requireComponents.settings.enableHomepageAsNewTab.not(),
            private = (requireActivity() as HomeActivity).browsingModeManager.mode.isPrivate,
        )
        findNavController().navigate(R.id.browserFragment)
    }

    private fun onDeleteInitiated(items: Set<History>) {
        val browserStore = requireComponents.core.store
        val historyStorage = requireComponents.core.historyStorage
        lifecycleScope.launch {
            delete(
                browserStore = browserStore,
                historyStorage = historyStorage,
                items = items,
            )
            historyItems?.refresh()
        }
    }

    private fun share(data: List<ShareData>) {
        GleanHistory.shared.record(NoExtras())

        requireComponents.useCases.shareUseCases.shareItems(
            items = data,
            source = ShareSource.HISTORY,
            chooserActions =
                if (data.size == 1) {
                    listOf(
                        ShareSheetChooserAction.SEND_TO_DEVICES,
                        ShareSheetChooserAction.QR_CODE,
                    )
                } else {
                    listOf(ShareSheetChooserAction.SEND_TO_DEVICES)
                },
            navigateToShareFragment = {
                val directions = HistoryFragmentDirections.actionGlobalShareFragment(data = data.toTypedArray())
                navigateToHistoryFragment(directions)
            },
        )
    }

    private fun navigateToHistoryFragment(directions: NavDirections) {
        findNavController()
            .nav(
                R.id.historyFragment,
                directions,
            )
    }

    private fun navigateToRecentlyClosed() {
        findNavController()
            .navigate(
                HistoryFragmentDirections.actionGlobalRecentlyClosed(),
                NavOptions.Builder().setPopUpTo(R.id.recentlyClosedFragment, true).build(),
            )
    }

    private suspend fun delete(
        browserStore: BrowserStore,
        historyStorage: PlacesHistoryStorage,
        items: Set<History>,
    ) {
        historyStore.dispatch(HistoryFragmentAction.EnterDeletionMode)

        for (item in items) {
            when (item) {
                is History.Regular -> {
                    historyStorage.deleteVisitsFor(item.url)
                }

                is History.Group -> {
                    historyProvider.deleteMetadataSearchGroup(item)
                    browserStore.dispatch(HistoryMetadataAction.DisbandSearchGroupAction(searchTerm = item.title))
                }
                // We won't encounter individual metadata entries outside of groups.
                is History.Metadata -> Unit
            }
        }

        historyStore.dispatch(HistoryFragmentAction.ExitDeletionMode)
    }

    private fun onDeleteTimeRange(selectedTimeFrame: RemoveTimeFrame?) {
        historyStore.dispatch(HistoryFragmentAction.DeleteTimeRange(selectedTimeFrame))
        historyStore.dispatch(HistoryFragmentAction.EnterDeletionMode)

        val browserStore = requireComponents.core.store
        val historyStorage = requireContext().components.core.historyStorage
        lifecycleScope.launch {
            if (selectedTimeFrame == null) {
                historyStorage.deleteEverything()
            } else {
                val longRange = selectedTimeFrame.toLongRange()
                historyStorage.deleteVisitsBetween(
                    startTime = longRange.first,
                    endTime = longRange.last,
                )
            }
            browserStore.dispatch(RecentlyClosedAction.RemoveAllClosedTabAction)
            browserStore.dispatch(EngineAction.PurgeHistoryAction)

            historyStore.dispatch(HistoryFragmentAction.ExitDeletionMode)
            historyItems?.refresh()
        }
    }

    private fun buildToolbarStore() =
        fragmentStore(BrowserToolbarState(mode = Mode.EDIT)) {
            val lifecycleScope = viewLifecycleOwner.lifecycle.coroutineScope

            BrowserToolbarStore(
                initialState = it,
                middleware =
                    listOf(
                        BrowserToolbarSyncToHistoryMiddleware(historyStore),
                        BrowserToolbarSearchStatusSyncMiddleware(
                            appStore = requireComponents.appStore,
                            browsingModeManager = (requireActivity() as HomeActivity).browsingModeManager,
                            scope = lifecycleScope,
                        ),
                        BrowserToolbarSearchMiddleware(
                            uiContext = requireActivity(),
                            appStore = requireComponents.appStore,
                            browserStore = requireComponents.core.store,
                            components = requireComponents,
                            navController = findNavController(),
                            browsingModeManager = (requireActivity() as HomeActivity).browsingModeManager,
                            settings = requireComponents.settings,
                            scope = lifecycleScope,
                        ),
                        BrowserToolbarTelemetryMiddleware(
                            appStore = requireComponents.appStore,
                            settings = requireComponents.settings,
                        ),
                    ),
            )
        }

    private fun buildSearchStore(toolbarStore: BrowserToolbarStore) =
        fragmentStore(
            createInitialSearchFragmentState(
                context = requireContext(),
                components = requireComponents,
                tabId = null,
                pastedText = null,
                searchAccessPoint = MetricsUtils.Source.NONE,
            )
        ) {
            val lifecycleScope = viewLifecycleOwner.lifecycle.coroutineScope

            SearchFragmentStore(
                initialState = it,
                middleware =
                    listOf(
                        BrowserToolbarToFenixSearchMapperMiddleware(
                            toolbarStore = toolbarStore,
                            browsingModeManager = (requireActivity() as HomeActivity).browsingModeManager,
                            scope = lifecycleScope,
                        ),
                        BrowserStoreToFenixSearchMapperMiddleware(
                            browserStore = requireComponents.core.store,
                            scope = lifecycleScope,
                            appStore = requireComponents.appStore,
                        ),
                        FenixSearchMiddleware(
                            fragment = this@HistoryFragment,
                            engine = requireComponents.core.engine,
                            useCases = requireComponents.useCases,
                            nimbusComponents = requireComponents.nimbus,
                            settings = requireComponents.settings,
                            appStore = requireComponents.appStore,
                            browserStore = requireComponents.core.store,
                            toolbarStore = toolbarStore,
                            navController = findNavController(),
                            browsingModeManager = (requireActivity() as HomeActivity).browsingModeManager,
                            shareUseCases = requireComponents.useCases.shareUseCases,
                            clipboardHandler = requireComponents.clipboardHandler,
                        ),
                    ),
            )
        }

    companion object {
        private const val PAGE_SIZE = 25
    }
}
