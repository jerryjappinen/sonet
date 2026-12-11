package com.lateralnord.sonetlauncher.data

import android.content.ComponentName
import android.os.UserHandle
import androidx.compose.ui.graphics.ImageBitmap
import java.text.Collator

data class AppEntry(
    /** Stable identifier, different for each profile's copy of an app; see [appKey]. */
    val key: String,
    val component: ComponentName,
    val profile: Profile,
    /** The app's own name. Shown as [name]. */
    val label: String,
    /** One-color glyph without a background, tinted when drawn; see [IconRenderer]. */
    val icon: ImageBitmap,
    /** The icon in its own colours, without its background; only loaded with "Coloured icons" on. */
    val coloredIcon: ImageBitmap? = null,
    /** Whether the heuristic puts this app in the More group on first run. */
    val inMoreByDefault: Boolean,
    /** False for preinstalled system apps, and where the profile's admin doesn't allow it. */
    val canUninstall: Boolean,
    /** Can't be opened for now: its profile is switched off, or an admin suspended the app. */
    val paused: Boolean = false,
) {
    val packageName: String get() = component.packageName
    val user: UserHandle get() = profile.user

    /** The name to show: a cloned app has an asterisk, to tell it from the original. */
    val name: String get() = if (profile.kind == ProfileKind.Clone) "$label*" else label
}

/**
 * The camera and wallet apps the launcher found: what the round buttons hold to begin with
 * (see [ButtonSlotsStore.seedOnce]).
 */
data class ButtonApps(
    val cameraPackage: String? = null,
    val walletPackage: String? = null,
) {
    val packages: Set<String> get() = setOfNotNull(cameraPackage, walletPackage)
}

data class InstalledApps(
    val apps: List<AppEntry> = emptyList(),
    val buttons: ButtonApps = ButtonApps(),
    val profiles: List<Profile> = emptyList(),
) {
    val personalApps: List<AppEntry> get() = apps.filter { it.profile.kind == ProfileKind.Personal }
}

/**
 * The order apps are listed in: alphabetical, and an app's copies in other profiles right after
 * it (so by [AppEntry.label], without the clones' asterisk).
 */
fun appOrder(): Comparator<AppEntry> {
    val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
    return Comparator<AppEntry> { a, b -> collator.compare(a.label, b.label) }
        .thenBy { it.profile.kind }
        .thenBy { it.profile.serial }
}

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
    /** Apps on the round buttons, from the bottom up (see [ButtonSlotsStore]). */
    val buttons: List<AppEntry> = emptyList(),
    /** Whether work apps are switched on; null if there's no work profile. */
    val workAppsOn: Boolean? = null,
) {
    val mainApps: List<AppEntry> get() = main.flatMap { it.apps }

    fun group(id: String): GroupSection? = groups.firstOrNull { it.group.id == id }
}

/**
 * Splits apps into the main list and the user's groups.
 * - Apps on a round button ([slotKeys], from the bottom up) aren't listed at all, not even as
 *   hidden. They keep their section and group, so taking one off a button puts it back there.
 * - Apps in a group aren't in the main list.
 * - Hidden apps ([hiddenKeys]) are in neither, only in [AppSections.hidden]. They keep their
 *   section, so unhiding puts them back there.
 * - Only installed, visible apps count towards a group: one with fewer than
 *   [GroupStore.MIN_MEMBERS] of them isn't shown as a group, and its app is in the main list.
 *   (Hidden and uninstalled apps also leave their group for good, see LauncherViewModel; this
 *   covers what's left, such as apps that are disabled.)
 * - The main list is split into sections as [layout] says; apps no section claims join its
 *   default section. Sections with no apps are left out, so a divider never sits next to
 *   another.
 * App order is preserved, so sort [apps] before calling; groups are ordered by [nameOrder].
 */
fun partitionApps(
    installed: InstalledApps,
    groups: List<AppGroup>,
    layout: SectionLayout,
    hiddenKeys: Set<String>,
    slotKeys: List<String>,
    nameOrder: Comparator<String>,
): AppSections {
    val byKey = installed.apps.associateBy { it.key }
    // An app no longer installed leaves its slot, and the ones above it move down.
    val buttons = slotKeys.mapNotNull { byKey[it] }
    val onButtons = buttons.mapTo(HashSet()) { it.key }
    val (hidden, apps) = installed.apps
        .filter { it.key !in onButtons }
        .partition { it.key in hiddenKeys }
    val visibleKeys = apps.mapTo(HashSet()) { it.key }
    val shownGroups = groups.filter { g -> g.members.count { it in visibleKeys } >= GroupStore.MIN_MEMBERS }
    val groupOf = buildMap { shownGroups.forEach { g -> g.members.forEach { put(it, g.id) } } }
    val (grouped, ungrouped) = apps.partition { it.key in groupOf }
    val appsByGroup = grouped.groupBy { groupOf.getValue(it.key) }
    val sections = shownGroups
        .mapNotNull { g -> appsByGroup[g.id]?.let { GroupSection(g, it) } }
        .sortedWith(compareBy(nameOrder) { it.group.name })
    val main = ungrouped
    val dividers = layout.dividers
    val dividerOf = buildMap { dividers.forEachIndexed { i, d -> d.members.forEach { put(it, i) } } }
    val inTop = layout.top.toHashSet()
    // null is the first section.
    val defaultSection = dividers.indexOfFirst { it.id == layout.defaultDividerId }.takeIf { it >= 0 }
    val bySection = main.groupBy { dividerOf[it.key] ?: if (it.key in inTop) null else defaultSection }
    val mainSections = (listOf(null) + dividers.indices).mapNotNull { i ->
        bySection[i]?.let { MainSection(i?.let { dividers[it].id }, it) }
    }
    val work = installed.profiles.filter { it.kind == ProfileKind.Work }
    return AppSections(
        main = mainSections, groups = sections, hidden = hidden, buttons = buttons,
        workAppsOn = if (work.isEmpty()) null else work.any { !it.paused },
    )
}
