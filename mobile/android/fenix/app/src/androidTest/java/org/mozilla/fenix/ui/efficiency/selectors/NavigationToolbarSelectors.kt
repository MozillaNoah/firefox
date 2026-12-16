/* This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/. */

package org.mozilla.fenix.ui.efficiency.selectors

import org.mozilla.fenix.library.LibraryTestTag
import org.mozilla.fenix.ui.efficiency.helpers.PageReadinessProfiles
import org.mozilla.fenix.ui.efficiency.helpers.Selector
import org.mozilla.fenix.ui.efficiency.helpers.SelectorGroup
import org.mozilla.fenix.ui.efficiency.helpers.SelectorStrategy

internal fun navigationToolbarTitle(
    title: String,
    description: String,
    groups: Set<SelectorGroup> = emptySet(),
) =
    Selector(
        strategy = SelectorStrategy.ESPRESSO_BY_ID_WITH_DESCENDANT_TEXT,
        value = "navigationToolbar",
        secondaryValue = title,
        description = description,
        groups = groups,
        readiness = PageReadinessProfiles.IDENTITY_ANCHOR,
    )

/** The title of the Compose top bar drawn by the library screens (History, search group, Recently closed tabs). */
internal fun libraryTopBarTitle(
    title: String,
    description: String,
    groups: Set<SelectorGroup> = emptySet(),
) =
    Selector(
        strategy = SelectorStrategy.COMPOSE_BY_TEXT_UNDER_TAG,
        value = title,
        secondaryValue = LibraryTestTag.TOP_BAR,
        description = description,
        groups = groups,
        readiness = PageReadinessProfiles.IDENTITY_ANCHOR,
    )
