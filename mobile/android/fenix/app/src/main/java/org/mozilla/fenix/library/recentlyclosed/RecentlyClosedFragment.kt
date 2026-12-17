/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.recentlyclosed

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.fragment.app.Fragment
import androidx.fragment.compose.content
import androidx.lifecycle.coroutineScope
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import mozilla.components.concept.engine.prompt.ShareData
import mozilla.components.lib.state.helpers.StoreProvider.Companion.fragmentStore
import mozilla.telemetry.glean.private.NoExtras
import org.mozilla.fenix.GleanMetrics.RecentlyClosedTabs
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.components.share.ShareSheetChooserAction
import org.mozilla.fenix.components.share.ShareSource
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.hideToolbar
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.openToBrowser
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.library.recentlyclosed.middleware.RecentlyClosedDataMiddleware
import org.mozilla.fenix.library.recentlyclosed.middleware.RecentlyClosedNavigationMiddleware
import org.mozilla.fenix.library.recentlyclosed.middleware.RecentlyClosedTelemetryMiddleware
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedAction
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedState
import org.mozilla.fenix.library.recentlyclosed.store.RecentlyClosedStore
import org.mozilla.fenix.library.recentlyclosed.ui.RecentlyClosedScreen
import org.mozilla.fenix.pbmlock.registerForVerification
import org.mozilla.fenix.pbmlock.verifyUser
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.theme.FirefoxTheme

/** Screen showing all recently closed tabs. */
class RecentlyClosedFragment : Fragment(), SystemInsetsPaddedFragment {

    private val verificationResultLauncher: ActivityResultLauncher<Intent> =
        registerForVerification(onVerified = ::onPrivateBrowsingAuthorized)

    private val store by
        fragmentStore(RecentlyClosedState()) { initialState ->
            RecentlyClosedStore(
                initialState = initialState,
                middleware =
                    listOf(
                        RecentlyClosedTelemetryMiddleware(),
                        RecentlyClosedDataMiddleware(
                            browserStore = requireComponents.core.store,
                            scope = viewLifecycleOwner.lifecycle.coroutineScope,
                        ),
                        buildNavigationMiddleware(),
                    ),
            )
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RecentlyClosedTabs.opened.record(NoExtras())
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = content {
        FirefoxTheme {
            RecentlyClosedScreen(store = store)
        }
    }

    override fun onResume() {
        super.onResume()
        hideToolbar()
    }

    private fun onPrivateBrowsingAuthorized() {
        store.dispatch(RecentlyClosedAction.PrivateBrowsingAuthorized)
    }

    private fun buildNavigationMiddleware() =
        RecentlyClosedNavigationMiddleware(
            appStore = requireComponents.appStore,
            browserStore = requireComponents.core.store,
            restoreTabUseCase = requireComponents.useCases.tabsUseCases.restore,
            recentlyClosedTabsStorage = { requireComponents.core.recentlyClosedTabsStorage.value },
            fenixBrowserUseCases = requireComponents.useCases.fenixBrowserUseCases,
            addTabUseCase = requireComponents.useCases.tabsUseCases.addTab,
            scope = lifecycleScope,
            navigateToBrowser = { findNavController().openToBrowser() },
            navigateToHistory = {
                findNavController()
                    .navigate(
                        RecentlyClosedFragmentDirections.actionGlobalHistoryFragment(),
                        NavOptions.Builder().setPopUpTo(R.id.historyFragment, true).build(),
                    )
            },
            navigateToTabsTray = ::showTabsTray,
            navigateBack = { findNavController().popBackStack() },
            close = {
                if (!findNavController().popBackStack(R.id.browserFragment, false)) {
                    findNavController().popBackStack(R.id.homeFragment, false)
                }
            },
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
                R.id.recentlyClosedFragment,
                RecentlyClosedFragmentDirections.actionGlobalTabManagementFragment(
                    page = if (isPrivate) Page.PrivateTabs else Page.NormalTabs
                ),
            )
    }

    private fun share(data: List<ShareData>) {
        requireComponents.useCases.shareUseCases.shareItems(
            items = data,
            source = ShareSource.RECENTLY_CLOSED,
            chooserActions =
                if (data.size == 1) {
                    listOf(ShareSheetChooserAction.SEND_TO_DEVICES, ShareSheetChooserAction.QR_CODE)
                } else {
                    listOf(ShareSheetChooserAction.SEND_TO_DEVICES)
                },
            navigateToShareFragment = {
                findNavController()
                    .navigate(RecentlyClosedFragmentDirections.actionGlobalShareFragment(data = data.toTypedArray()))
            },
        )
    }
}
