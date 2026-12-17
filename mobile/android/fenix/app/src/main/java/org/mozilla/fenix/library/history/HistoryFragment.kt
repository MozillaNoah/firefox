/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.history

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.remember
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import androidx.lifecycle.coroutineScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import mozilla.components.browser.state.action.AwesomeBarAction
import mozilla.components.compose.browser.toolbar.BrowserToolbar
import mozilla.components.compose.browser.toolbar.store.BrowserEditToolbarAction
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarState
import mozilla.components.compose.browser.toolbar.store.BrowserToolbarStore
import mozilla.components.compose.browser.toolbar.store.Mode
import mozilla.components.compose.browser.toolbar.ui.BrowserToolbarQuery
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.concept.sync.SyncEngine
import mozilla.components.lib.state.helpers.StoreProvider.Companion.fragmentStore
import mozilla.components.service.fxa.sync.SyncReason
import mozilla.components.support.base.feature.ViewBoundFeatureWrapper
import mozilla.telemetry.glean.private.NoExtras
import org.mozilla.fenix.GleanMetrics.History as GleanHistory
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.LensFeature
import org.mozilla.fenix.components.QrScanFenixFeature
import org.mozilla.fenix.components.VoiceSearchFeature
import org.mozilla.fenix.components.history.DefaultPagedHistoryProvider
import org.mozilla.fenix.components.metrics.MetricsUtils
import org.mozilla.fenix.components.share.ShareSheetChooserAction
import org.mozilla.fenix.components.share.ShareSource
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.getRootView
import org.mozilla.fenix.ext.hideToolbar
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.home.toolbar.BrowserToolbarTelemetryMiddleware
import org.mozilla.fenix.library.history.middleware.HistoryDataMiddleware
import org.mozilla.fenix.library.history.middleware.HistoryNavigationMiddleware
import org.mozilla.fenix.library.history.middleware.HistorySearchMiddleware
import org.mozilla.fenix.library.history.middleware.HistoryTelemetryMiddleware
import org.mozilla.fenix.library.history.store.HistoryAction
import org.mozilla.fenix.library.history.store.HistoryState
import org.mozilla.fenix.library.history.store.HistoryStore
import org.mozilla.fenix.library.history.ui.HistoryScreen
import org.mozilla.fenix.library.history.ui.HistorySearchSuggestions
import org.mozilla.fenix.pbmlock.registerForVerification
import org.mozilla.fenix.pbmlock.verifyUser
import org.mozilla.fenix.search.BrowserStoreToFenixSearchMapperMiddleware
import org.mozilla.fenix.search.BrowserToolbarSearchMiddleware
import org.mozilla.fenix.search.BrowserToolbarSearchStatusSyncMiddleware
import org.mozilla.fenix.search.BrowserToolbarToFenixSearchMapperMiddleware
import org.mozilla.fenix.search.FenixSearchMiddleware
import org.mozilla.fenix.search.SearchFragmentState
import org.mozilla.fenix.search.SearchFragmentStore
import org.mozilla.fenix.search.awesomebar.DeleteHistoryEntryDelegate
import org.mozilla.fenix.search.createInitialSearchFragmentState
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.theme.FirefoxTheme

/** Browser history screen. */
class HistoryFragment : Fragment(), SystemInsetsPaddedFragment {

    private val historyStore by
        fragmentStore(HistoryState()) { initialState ->
            HistoryStore(
                initialState = initialState,
                middleware =
                    listOf(
                        HistoryTelemetryMiddleware(
                            isInPrivateMode = { requireComponents.appStore.state.mode.isPrivate }
                        ),
                        HistoryDataMiddleware(
                            historyProvider = DefaultPagedHistoryProvider(requireComponents.core.historyStorage),
                            historyStorage = requireComponents.core.historyStorage,
                            browserStore = requireComponents.core.store,
                            syncHistory = ::syncHistory,
                            scope = viewLifecycleOwner.lifecycle.coroutineScope,
                        ),
                        HistorySearchMiddleware(
                            appStore = requireComponents.appStore,
                            browserStore = requireComponents.core.store,
                            clearSearchQuery = {
                                toolbarStore.dispatch(
                                    BrowserEditToolbarAction.SearchQueryUpdated(BrowserToolbarQuery(""))
                                )
                            },
                        ),
                        buildNavigationMiddleware(),
                    ),
            )
        }

    private val toolbarStore by
        fragmentStore(BrowserToolbarState(mode = Mode.EDIT)) { initialState ->
            buildToolbarStore(initialState)
        }

    // The initial search state needs a context, so the store is only declared once the fragment is attached.
    private val searchStoreLazy by
        lazy(LazyThreadSafetyMode.NONE) {
            fragmentStore(
                createInitialSearchFragmentState(
                    context = requireContext(),
                    components = requireComponents,
                    tabId = null,
                    pastedText = null,
                    searchAccessPoint = MetricsUtils.Source.NONE,
                )
            ) { initialState ->
                buildSearchStore(initialState)
            }
        }
    private val searchStore: SearchFragmentStore
        get() = searchStoreLazy.value

    private val verificationResultLauncher: ActivityResultLauncher<Intent> =
        registerForVerification(onVerified = ::onPrivateBrowsingAuthorized)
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        GleanHistory.opened.record(NoExtras())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = content {
        FirefoxTheme {
            HistoryScreen(
                store = historyStore,
                searchToolbar = { BrowserToolbar(toolbarStore) },
                searchSuggestions = {
                    val rootView = requireActivity().getRootView()
                    val deleteHistoryEntryDelegate =
                        remember(rootView) {
                            rootView?.let { DeleteHistoryEntryDelegate(it, requireComponents, searchStore) }
                        }

                    HistorySearchSuggestions(
                        searchStore = searchStore,
                        profiler = requireComponents.core.engine.profiler,
                        onRemoveSuggestionClick = { deleteHistoryEntryDelegate?.handleDeletingHistoryEntry(it) },
                        onVisibilityStateUpdated = {
                            requireComponents.core.store.dispatch(AwesomeBarAction.VisibilityStateUpdated(it))
                        },
                        onDismiss = { historyStore.dispatch(HistoryAction.SearchDismissed) },
                    )
                },
            )
        }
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

    private suspend fun syncHistory() {
        requireComponents.backgroundServices.accountManager.syncNow(
            reason = SyncReason.User,
            debounce = true,
            customEngineSubset = listOf(SyncEngine.History),
        )
    }

    private fun onPrivateBrowsingAuthorized() {
        historyStore.dispatch(HistoryAction.PrivateBrowsingAuthorized)
    }

    private fun buildNavigationMiddleware() =
        HistoryNavigationMiddleware(
            appStore = requireComponents.appStore,
            fenixBrowserUseCases = requireComponents.useCases.fenixBrowserUseCases,
            addTabUseCase = requireComponents.useCases.tabsUseCases.addTab,
            isHomepageAsNewTabEnabled = { requireComponents.settings.enableHomepageAsNewTab },
            navigateToBrowser = { findNavController().navigate(R.id.browserFragment) },
            navigateToSearchGroup = { group ->
                findNavController()
                    .navigate(
                        HistoryFragmentDirections.actionGlobalHistoryMetadataGroup(
                            title = group.title,
                            historyMetadataItems = group.items.toTypedArray(),
                        ),
                        NavOptions.Builder().setPopUpTo(R.id.historyMetadataGroupFragment, true).build(),
                    )
            },
            navigateToRecentlyClosed = {
                findNavController()
                    .navigate(
                        HistoryFragmentDirections.actionGlobalRecentlyClosed(),
                        NavOptions.Builder().setPopUpTo(R.id.recentlyClosedFragment, true).build(),
                    )
            },
            navigateToTabsTray = ::showTabsTray,
            navigateBack = { findNavController().popBackStack() },
            share = ::share,
            requirePrivateBrowsingAuthorization = {
                verifyUser(
                    fallbackVerification = verificationResultLauncher,
                    onVerified = ::onPrivateBrowsingAuthorized,
                )
            },
        )

    private fun showTabsTray(isPrivate: Boolean) {
        (activity as? HomeActivity)?.browsingModeManager?.mode = BrowsingMode.fromBoolean(isPrivate)
        findNavController()
            .nav(
                R.id.historyFragment,
                HistoryFragmentDirections.actionGlobalTabManagementFragment(
                    page = if (isPrivate) Page.PrivateTabs else Page.NormalTabs
                ),
            )
    }

    private fun share(data: List<ShareData>) {
        requireComponents.useCases.shareUseCases.shareItems(
            items = data,
            source = ShareSource.HISTORY,
            chooserActions =
                if (data.size == 1) {
                    listOf(ShareSheetChooserAction.SEND_TO_DEVICES, ShareSheetChooserAction.QR_CODE)
                } else {
                    listOf(ShareSheetChooserAction.SEND_TO_DEVICES)
                },
            navigateToShareFragment = {
                findNavController()
                    .nav(
                        R.id.historyFragment,
                        HistoryFragmentDirections.actionGlobalShareFragment(data = data.toTypedArray()),
                    )
            },
        )
    }

    private fun buildToolbarStore(initialState: BrowserToolbarState): BrowserToolbarStore {
        val lifecycleScope = viewLifecycleOwner.lifecycle.coroutineScope
        val browsingModeManager = (requireActivity() as HomeActivity).browsingModeManager

        return BrowserToolbarStore(
            initialState = initialState,
            middleware =
                listOf(
                    BrowserToolbarSyncToHistoryMiddleware(historyStore),
                    BrowserToolbarSearchStatusSyncMiddleware(
                        appStore = requireComponents.appStore,
                        browsingModeManager = browsingModeManager,
                        scope = lifecycleScope,
                    ),
                    BrowserToolbarSearchMiddleware(
                        uiContext = requireActivity(),
                        appStore = requireComponents.appStore,
                        browserStore = requireComponents.core.store,
                        components = requireComponents,
                        navController = findNavController(),
                        browsingModeManager = browsingModeManager,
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

    private fun buildSearchStore(initialState: SearchFragmentState): SearchFragmentStore {
        val lifecycleScope = viewLifecycleOwner.lifecycle.coroutineScope
        val browsingModeManager = (requireActivity() as HomeActivity).browsingModeManager

        return SearchFragmentStore(
            initialState = initialState,
            middleware =
                listOf(
                    BrowserToolbarToFenixSearchMapperMiddleware(
                        toolbarStore = toolbarStore,
                        browsingModeManager = browsingModeManager,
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
                        browsingModeManager = browsingModeManager,
                        shareUseCases = requireComponents.useCases.shareUseCases,
                        clipboardHandler = requireComponents.clipboardHandler,
                    ),
                ),
        )
    }
}
