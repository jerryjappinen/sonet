package com.lateralnord.sonetlauncher.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap

data class AppEntry(
    /** Stable identifier, used for list keys and the More overrides. */
    val key: String,
    val component: ComponentName,
    val user: UserHandle,
    val label: String,
    /** One-color glyph without a background, tinted when drawn; see [IconRenderer]. */
    val icon: ImageBitmap,
    /** Whether the heuristic puts this app in the More group on first run. */
    val inMoreByDefault: Boolean,
    /** False for preinstalled system apps, which can't be uninstalled. */
    val canUninstall: Boolean,
) {
    val packageName: String get() = component.packageName
}

/** Apps that have their own floating button, and are therefore left out of the list. */
data class ButtonApps(
    val cameraPackage: String? = null,
    val walletPackage: String? = null,
    /** Google Wallet's own icon, as a glyph like the list's icons, when that's the wallet app. */
    val walletIcon: ImageBitmap? = null,
) {
    val packages: Set<String> get() = setOfNotNull(cameraPackage, walletPackage)
}

data class InstalledApps(
    val apps: List<AppEntry> = emptyList(),
    val buttons: ButtonApps = ButtonApps(),
)

/** A group with its installed apps, alphabetical. */
data class GroupSection(
    val group: AppGroup,
    val apps: List<AppEntry>,
)

/**
 * A run of apps in the main list, alphabetical. Every section but the first has a divider
 * above it, identified by [dividerId].
 */
data class MainSection(
    val dividerId: String?,
    val apps: List<AppEntry>,
)

/** What the home screen shows, top to bottom: ungrouped apps in sections, then groups. */
data class AppSections(
    val main: List<MainSection> = emptyList(),
    val groups: List<GroupSection> = emptyList(),
    /** Apps the user hid, alphabetically. Shown only on request. */
    val hidden: List<AppEntry> = emptyList(),
    val buttons: ButtonApps = ButtonApps(),
) {
    val mainApps: List<AppEntry> get() = main.flatMap { it.apps }

    fun group(id: String): GroupSection? = groups.firstOrNull { it.group.id == id }
}

/**
 * Splits apps into the main list and the user's groups.
 * - Apps with a floating button ([ButtonApps]) aren't listed at all.
 * - Apps in a group aren't in the main list.
 * - Hidden apps ([hiddenKeys]) are in neither, only in [AppSections.hidden]. They keep their
 *   group and section, so unhiding puts them back.
 * - Groups whose apps are all uninstalled are hidden (kept, in case they come back).
 * - The main list is split at [dividers]; apps no divider claims form the first section.
 *   Sections with no apps are left out, so a divider never sits next to another or at the top.
 * App order is preserved, so sort [apps] before calling; groups are ordered by [nameOrder].
 */
fun partitionApps(
    installed: InstalledApps,
    groups: List<AppGroup>,
    dividers: List<Divider>,
    hiddenKeys: Set<String>,
    nameOrder: Comparator<String>,
): AppSections {
    val buttonPackages = installed.buttons.packages
    val (hidden, apps) = installed.apps
        .filter { it.packageName !in buttonPackages }
        .partition { it.key in hiddenKeys }
    val groupOf = buildMap { groups.forEach { g -> g.members.forEach { put(it, g.id) } } }
    val (grouped, ungrouped) = apps.partition { it.key in groupOf }
    val appsByGroup = grouped.groupBy { groupOf.getValue(it.key) }
    val sections = groups
        .mapNotNull { g -> appsByGroup[g.id]?.let { GroupSection(g, it) } }
        .sortedWith(compareBy(nameOrder) { it.group.name })
    val main = ungrouped
    val dividerOf = buildMap { dividers.forEachIndexed { i, d -> d.members.forEach { put(it, i) } } }
    val bySection = main.groupBy { dividerOf[it.key] }
    val mainSections = (listOf(null) + dividers.indices).mapNotNull { i ->
        bySection[i]?.let { MainSection(i?.let { dividers[it].id }, it) }
    }
    return AppSections(main = mainSections, groups = sections, hidden = hidden, buttons = installed.buttons)
}
