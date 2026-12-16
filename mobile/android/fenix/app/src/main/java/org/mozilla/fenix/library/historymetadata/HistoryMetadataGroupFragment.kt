/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.library.historymetadata

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.compose.content
import androidx.navigation.fragment.findNavController
import androidx.navigation.fragment.navArgs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import mozilla.components.lib.state.ext.flowScoped
import mozilla.components.lib.state.helpers.StoreProvider.Companion.fragmentStore
import mozilla.components.support.base.feature.UserInteractionHandler
import mozilla.components.support.ktx.kotlin.toShortUrl
import org.mozilla.fenix.HomeActivity
import org.mozilla.fenix.R
import org.mozilla.fenix.addons.showSnackBar
import org.mozilla.fenix.browser.browsingmode.BrowsingMode
import org.mozilla.fenix.e2e.SystemInsetsPaddedFragment
import org.mozilla.fenix.ext.components
import org.mozilla.fenix.ext.hideToolbar
import org.mozilla.fenix.ext.nav
import org.mozilla.fenix.ext.requireComponents
import org.mozilla.fenix.ext.runIfFragmentIsAttached
import org.mozilla.fenix.library.LibraryPageFragment
import org.mozilla.fenix.library.history.History
import org.mozilla.fenix.library.historymetadata.controller.DefaultHistoryMetadataGroupController
import org.mozilla.fenix.library.historymetadata.interactor.DefaultHistoryMetadataGroupInteractor
import org.mozilla.fenix.library.historymetadata.interactor.HistoryMetadataGroupInteractor
import org.mozilla.fenix.library.historymetadata.view.HistoryMetadataGroupScreen
import org.mozilla.fenix.pbmlock.registerForVerification
import org.mozilla.fenix.pbmlock.verifyUser
import org.mozilla.fenix.tabstray.redux.state.Page
import org.mozilla.fenix.theme.FirefoxTheme
import org.mozilla.fenix.utils.allowUndo

/** Displays a list of history metadata items for a history metadata search group. */
@SuppressWarnings("TooManyFunctions")
class HistoryMetadataGroupFragment :
    LibraryPageFragment<History.Metadata>(), UserInteractionHandler, SystemInsetsPaddedFragment {

    private lateinit var historyMetadataGroupStore: HistoryMetadataGroupFragmentStore
    private lateinit var interactor: HistoryMetadataGroupInteractor

    private var showDeleteAllDialog by mutableStateOf(false)

    private val args by navArgs<HistoryMetadataGroupFragmentArgs>()
    private var verificationResultLauncher: ActivityResultLauncher<Intent> =
        registerForVerification(onVerified = ::openHistoryInPrivate)

    override val selectedItems: Set<History.Metadata>
        get() = historyMetadataGroupStore.state.items.filter { it.selected }.toSet()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val historyItems = args.historyMetadataItems.filterIsInstance<History.Metadata>()
        historyMetadataGroupStore =
            fragmentStore(
                    HistoryMetadataGroupFragmentState(
                        items = historyItems,
                        pendingDeletionItems = requireContext().components.appStore.state.pendingDeletionHistoryItems,
                        isEmpty = historyItems.isEmpty(),
                    )
                ) {
                    HistoryMetadataGroupFragmentStore(it)
                }
                .value

        interactor =
            DefaultHistoryMetadataGroupInteractor(
                controller =
                    DefaultHistoryMetadataGroupController(
                        historyStorage = requireComponents.core.historyStorage,
                        browserStore = requireComponents.core.store,
                        appStore = requireComponents.appStore,
                        store = historyMetadataGroupStore,
                        selectOrAddUseCase = requireComponents.useCases.tabsUseCases.selectOrAddTab,
                        fenixBrowserUseCases = requireComponents.useCases.fenixBrowserUseCases,
                        navController = findNavController(),
                        settings = requireComponents.settings,
                        shareUseCases = requireComponents.useCases.shareUseCases,
                        scope = CoroutineScope(Dispatchers.IO),
                        searchTerm = args.title,
                        deleteSnackbar = ::deleteSnackbar,
                        promptDeleteAll = ::promptDeleteAll,
                        allDeletedSnackbar = ::allDeletedSnackbar,
                    )
            )

        return content {
            FirefoxTheme {
                HistoryMetadataGroupScreen(
                    title = args.title,
                    store = historyMetadataGroupStore,
                    interactor = interactor,
                    showDeleteAllDialog = showDeleteAllDialog,
                    onDeleteAllDialogDismissed = { showDeleteAllDialog = false },
                    onNavigateUp = { requireActivity().onBackPressedDispatcher.onBackPressed() },
                    onOpenInNewTabsClick = {
                        openItemsInNewTab { selectedItem ->
                            selectedItem.url
                        }

                        showTabTray()
                    },
                    onOpenInPrivateTabsClick = ::handleOpenHistoryInPrivateTabsMultiSelectMenuItem,
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        requireContext().components.appStore.flowScoped(viewLifecycleOwner, Dispatchers.Main) { flow ->
            flow
                .map { state -> state.pendingDeletionHistoryItems }
                .collect { items ->
                    historyMetadataGroupStore.dispatch(
                        HistoryMetadataGroupFragmentAction.UpdatePendingDeletionItems(pendingDeletionItems = items)
                    )
                }
        }
    }

    override fun onResume() {
        super.onResume()
        hideToolbar()
    }

    override fun onBackPressed(): Boolean = interactor.onBackPressed(selectedItems)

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
            selectedItem.url
        }

        (activity as HomeActivity).apply {
            browsingModeManager.mode = BrowsingMode.Private
            supportActionBar?.hide()
        }

        showTabTray(openInPrivate = true)
    }

    private fun deleteSnackbar(
        items: Set<History.Metadata>,
        undo: suspend (items: Set<History.Metadata>) -> Unit,
        delete: (Set<History.Metadata>) -> suspend (context: Context) -> Unit,
    ) {
        CoroutineScope(Dispatchers.IO)
            .allowUndo(
                requireView(),
                settings = requireComponents.settings,
                getSnackBarMessage(items),
                getString(R.string.snackbar_deleted_undo),
                {
                    undo.invoke(items)
                },
                delete(items),
            )
    }

    private fun promptDeleteAll() {
        showDeleteAllDialog = true
    }

    private fun allDeletedSnackbar() {
        runIfFragmentIsAttached {
            showSnackBar(
                requireView(),
                getString(R.string.delete_history_group_snackbar),
            )
        }
    }

    private fun showTabTray(openInPrivate: Boolean = false) {
        findNavController()
            .nav(
                R.id.historyMetadataGroupFragment,
                HistoryMetadataGroupFragmentDirections.actionGlobalTabManagementFragment(
                    page =
                        if (openInPrivate) {
                            Page.PrivateTabs
                        } else {
                            Page.NormalTabs
                        }
                ),
            )
    }

    private fun getSnackBarMessage(historyItems: Set<History.Metadata>): String {
        val historyItem = historyItems.first()
        return String.format(
            requireContext().getString(R.string.history_delete_single_item_snackbar),
            historyItem.url.toShortUrl(requireComponents.publicSuffixList),
        )
    }
}
