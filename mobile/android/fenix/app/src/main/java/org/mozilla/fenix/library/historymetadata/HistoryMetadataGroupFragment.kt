/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.lib.state.helpers.StoreProvider.Companion.fragmentStore
import mozilla.components.support.ktx.kotlin.toShortUrl
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.addons.showSnackBar
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.share.ShareSheetChooserAction
import org.mozilla.fenix.components.share.ShareSource
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.hideToolbar
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.historymetadata.middleware.HistoryMetadataGroupDeleteMiddleware
import org.mozilla.fenix.library.historymetadata.middleware.HistoryMetadataGroupNavigationMiddleware
import org.mozilla.fenix.library.historymetadata.middleware.HistoryMetadataGroupTelemetryMiddleware
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupAction
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupState
import org.mozilla.fenix.library.historymetadata.store.HistoryMetadataGroupStore
import org.mozilla.fenix.library.historymetadata.ui.HistoryMetadataGroupScreen
import org.mozilla.fenix.pbmlock.registerForVerification
import org.mozilla.fenix.pbmlock.verifyUser
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.theme.FirefoxTheme

/** Displays the history items of a history metadata search group. */
class HistoryMetadataGroupFragment : Fragment(), SystemInsetsPaddedFragment {

    private val args by navArgs<HistoryMetadataGroupFragmentArgs>()

    private val verificationResultLauncher: ActivityResultLauncher<Intent> =
        registerForVerification(onVerified = ::onPrivateBrowsingAuthorized)

    // The store must outlive the view so that a pending deletion can still be undone or committed after the view is
    // recreated.
    private val store by lazy {
        fragmentStore(
                HistoryMetadataGroupState(
                    searchTerm = args.title,
                    items = args.historyMetadataItems.filterIsInstance<History.Metadata>(),
                )
            ) { initialState ->
                HistoryMetadataGroupStore(
                    initialState = initialState,
                    middleware =
                        listOf(
                            HistoryMetadataGroupTelemetryMiddleware(),
                            HistoryMetadataGroupDeleteMiddleware(
                                historyStorage = requireComponents.core.historyStorage,
                                browserStore = requireComponents.core.store,
                                onGroupDeleted = ::onGroupDeleted,
                            ),
                            buildNavigationMiddleware(),
                        ),
                )
            }
            .value
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = content {
        FirefoxTheme {
            HistoryMetadataGroupScreen(
                store = store,
                formatUrlForSnackbar = { it.toShortUrl(requireComponents.publicSuffixList) },
            )
        }
    }

    override fun onResume() {
        super.onResume()
        hideToolbar()
    }

    private fun onPrivateBrowsingAuthorized() {
        store.dispatch(HistoryMetadataGroupAction.PrivateBrowsingAuthorized)
    }

    private fun onGroupDeleted() {
        val rootView = view ?: return
        showSnackBar(rootView, getString(R.string.delete_history_group_snackbar))
        findNavController().popBackStack(R.id.historyFragment, false)
    }

    private fun buildNavigationMiddleware() =
        HistoryMetadataGroupNavigationMiddleware(
            appStore = requireComponents.appStore,
            fenixBrowserUseCases = requireComponents.useCases.fenixBrowserUseCases,
            selectOrAddTabUseCase = requireComponents.useCases.tabsUseCases.selectOrAddTab,
            addTabUseCase = requireComponents.useCases.tabsUseCases.addTab,
            isHomepageAsNewTabEnabled = { requireComponents.settings.enableHomepageAsNewTab },
            navigateToBrowser = { findNavController().navigate(R.id.browserFragment) },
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
                R.id.historyMetadataGroupFragment,
                HistoryMetadataGroupFragmentDirections.actionGlobalTabManagementFragment(
                    page = if (isPrivate) Page.PrivateTabs else Page.NormalTabs
                ),
            )
    }

    private fun share(data: List<ShareData>) {
        requireComponents.useCases.shareUseCases.shareItems(
            items = data,
            source = ShareSource.HISTORY_METADATA_GROUP,
            chooserActions =
                if (data.size == 1) {
                    listOf(ShareSheetChooserAction.SEND_TO_DEVICES, ShareSheetChooserAction.QR_CODE)
                } else {
                    listOf(ShareSheetChooserAction.SEND_TO_DEVICES)
                },
            navigateToShareFragment = {
                findNavController()
                    .navigate(
                        HistoryMetadataGroupFragmentDirections.actionGlobalShareFragment(data = data.toTypedArray())
                    )
            },
        )
    }
}
