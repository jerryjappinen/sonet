package com.lateralnord.sonetlauncher

import android.app.Application
import android.content.ComponentName
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.AppEntry
import com.lateralnord.sonetlauncher.data.AppListStyle
import com.lateralnord.sonetlauncher.data.AppRepository
import com.lateralnord.sonetlauncher.data.AppSections
import com.lateralnord.sonetlauncher.data.ButtonSlotsStore
import com.lateralnord.sonetlauncher.data.DefaultApps
import com.lateralnord.sonetlauncher.data.Divider
import com.lateralnord.sonetlauncher.data.SectionLayout
import com.lateralnord.sonetlauncher.data.DividerStore
import com.lateralnord.sonetlauncher.data.InstalledApps
import com.lateralnord.sonetlauncher.data.MainSection
import com.lateralnord.sonetlauncher.data.GroupStore
import com.lateralnord.sonetlauncher.data.HiddenAppsStore
import com.lateralnord.sonetlauncher.data.LauncherPreferencesStore
import com.lateralnord.sonetlauncher.data.LegacyMoreFolder
import com.lateralnord.sonetlauncher.data.PlacedWidget
import com.lateralnord.sonetlauncher.data.WidgetSlot
import com.lateralnord.sonetlauncher.data.WidgetStore
import com.lateralnord.sonetlauncher.system.WidgetHost
import com.lateralnord.sonetlauncher.data.partitionApps
import com.lateralnord.sonetlauncher.data.withAppInSlot
import com.lateralnord.sonetlauncher.ui.LauncherActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.text.Collator
import java.util.UUID

class LauncherViewModel(application: Application) : AndroidViewModel(application), LauncherActions {
    private val groupStore = GroupStore(application)
    // An uninstalled app leaves its group for good, so a group can't be left with one app
    // (and reinstalling it doesn't put it back).
    private val repository = AppRepository(application) { packageName ->
        groupStore.removeMembersWhere { packageOf(it) == packageName }
    }
    private val legacyMore = LegacyMoreFolder(application)
    private val moreName = application.getString(R.string.more)
    private val dividerStore = DividerStore(application)
    private val hiddenStore = HiddenAppsStore(application)
    private val preferencesStore = LauncherPreferencesStore(application)
    private val widgetStore = WidgetStore(application)
    private val slotsStore = ButtonSlotsStore(application)
    val widgetHost = WidgetHost(application)

    /** Widgets on the home screen, in order; see [WidgetSlot] for where each sits. */
    val widgets: StateFlow<List<PlacedWidget>> = widgetStore.widgets

    val appListStyle: StateFlow<AppListStyle> = preferencesStore.appListStyle
    val strongOverlay: StateFlow<Boolean> = preferencesStore.strongOverlay
    val hideStatusBar: StateFlow<Boolean> = preferencesStore.hideStatusBar
    val coloredIcons: StateFlow<Boolean> = preferencesStore.coloredIcons

    // Reloaded when apps change, and when "Coloured icons" is switched (to draw those icons).
    private val apps: StateFlow<InstalledApps?> = combine(repository.changes(), preferencesStore.coloredIcons) { _, colored -> colored }
        .conflate()
        .map { repository.loadApps(coloredIcons = it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val sections: StateFlow<AppSections> =
        combine(
            apps.filterNotNull(), groupStore.groups, dividerStore.layout, hiddenStore.hidden,
            // Not before the slots are first filled, so the camera doesn't flash up in the list.
            slotsStore.slots.filterNotNull(),
        ) { apps, groups, layout, hidden, slots ->
            val collator = Collator.getInstance().apply { strength = Collator.PRIMARY }
            partitionApps(apps, groups, layout, hidden, slots, collator::compare)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, AppSections())

    init {
        // Forget widgets whose app is gone, and release ids left over from an interrupted add.
        val placed = widgetStore.widgets.value.filter { widgetHost.info(it.id) != null }
        if (placed != widgetStore.widgets.value) widgetStore.save(placed)
        widgetHost.deleteAllExcept(placed.mapTo(HashSet()) { it.id })

        // First run: hide the default hidden apps (e.g. Settings), put the common Google apps
        // in a "Google" group and the phone apps in a section at the top, once the app list
        // is known.
        viewModelScope.launch {
            val installed = apps.filterNotNull().first()
            // The round buttons start with the camera at the bottom and a wallet app above it,
            // as they were before they could be chosen.
            fun keyOf(packageName: String?) = installed.apps.firstOrNull { it.packageName == packageName }?.key
            slotsStore.seedOnce(listOfNotNull(keyOf(installed.buttons.cameraPackage), keyOf(installed.buttons.walletPackage)))
            val firstRun = !groupStore.defaultsSeeded
            hiddenStore.hideDefaultsOnce(
                installed.apps.filter { it.packageName in DefaultApps.HIDDEN_PACKAGES }.map { it.key }
            )
            val topApps = if (firstRun) {
                val packages = withContext(Dispatchers.IO) { repository.communicationPackages() }
                val hiddenApps = hiddenStore.hidden.value
                installed.apps
                    .filter { it.packageName in packages && it.packageName !in installed.buttons.packages && it.key !in hiddenApps }
                    .map { it.key }
            } else emptyList()
            val googleApps = installed.apps.filter { it.packageName in DefaultApps.GOOGLE_GROUP_PACKAGES }
            groupStore.seedDefaultsOnce(mapOf(DefaultApps.GOOGLE_GROUP_NAME to googleApps.map { it.key }))
            // Then rarely used apps go in a "More" group, an ordinary group like any other.
            // On launchers from before More was a group, this keeps what the user put in it.
            val buttons = installed.buttons.packages
            val hiddenApps = hiddenStore.hidden.value
            val moreApps = installed.apps.filter {
                it.packageName !in buttons && it.key !in hiddenApps && it.key !in topApps && legacyMore.wasInMore(it)
            }
            groupStore.createOnce(GroupStore.MORE_FLAG, moreName, moreApps.map { it.key })
            legacyMore.clear()

            // The phone apps get the first section to themselves: every other app, including
            // apps installed later, is in the section below.
            if (topApps.isNotEmpty() && dividerStore.layout.value == SectionLayout()) {
                val rest = UUID.randomUUID().toString()
                dividerStore.save(SectionLayout(top = topApps, dividers = listOf(Divider(rest, emptyList())), defaultDividerId = rest))
            }

            // Groups saved before hidden and uninstalled apps left their groups may still hold
            // them. (Not "missing from the app list": an app being updated can be missing.)
            val hidden = hiddenStore.hidden.value
            val uninstalled = withContext(Dispatchers.IO) {
                groupStore.groups.value.flatMap { it.members }.mapNotNull(::packageOf).toSet()
                    .filterNotTo(HashSet(), repository::isInstalled)
            }
            groupStore.removeMembersWhere { key -> key in hidden || packageOf(key) in uninstalled }
        }
    }

    private fun packageOf(key: String): String? = ComponentName.unflattenFromString(key)?.packageName

    override fun createGroup(name: String, apps: List<AppEntry>) {
        groupStore.create(name.trim(), apps.map { it.key })
    }

    override fun addToGroup(groupId: String, app: AppEntry) {
        groupStore.addMember(groupId, app.key)
    }

    override fun placeInSlot(app: AppEntry, slot: Int) {
        // A hidden app dragged onto a button is unhidden, so it goes to the main list when it
        // leaves the button again.
        if (app.key in hiddenStore.hidden.value) hiddenStore.setHidden(app.key, false)
        slotsStore.save(currentSlots().withAppInSlot(app.key, slot))
    }

    override fun removeFromSlots(app: AppEntry) = slotsStore.save(currentSlots() - app.key)

    /** The slots as shown: without apps that are no longer installed. */
    private fun currentSlots(): List<String> = sections.value.buttons.map { it.key }

    override fun setHidden(app: AppEntry, hidden: Boolean) {
        hiddenStore.setHidden(app.key, hidden)
        // A hidden app leaves its group; unhidden, it comes back in the main list.
        if (hidden) groupStore.removeMember(app.key)
    }

    override fun removeFromGroup(app: AppEntry) = groupStore.removeMember(app.key)

    override fun setAppListStyle(style: AppListStyle) = preferencesStore.setAppListStyle(style)

    override fun setStrongOverlay(strong: Boolean) = preferencesStore.setStrongOverlay(strong)

    override fun setHideStatusBar(hide: Boolean) = preferencesStore.setHideStatusBar(hide)

    override fun setColoredIcons(colored: Boolean) = preferencesStore.setColoredIcons(colored)

    /**
     * A widget that has been bound (and set up, if it asked to be): it goes first in [slot],
     * e.g. the top of the list.
     */
    fun placeWidget(id: Int, slot: String) {
        val widget = PlacedWidget(id, slot)
        // At the bottom it goes last, at the very end of the list; elsewhere first in its place.
        val all = widgetStore.widgets.value
        widgetStore.save(if (slot == WidgetSlot.BOTTOM) all + widget else listOf(widget) + all)
    }

    /** A widget whose add was cancelled, or that's being removed: the system can forget it. */
    fun discardWidget(id: Int) = widgetHost.host.deleteAppWidgetId(id)

    override fun saveWidgets(widgets: List<PlacedWidget>) = widgetStore.save(widgets)

    override fun removeWidget(id: Int) {
        widgetStore.save(widgetStore.widgets.value.filterNot { it.id == id })
        discardWidget(id)
    }

    override fun renameGroup(groupId: String, name: String) = groupStore.rename(groupId, name.trim())

    override fun ungroup(groupId: String) = groupStore.ungroup(groupId)

    override fun saveSections(main: List<MainSection>) = editSections {
        clear()
        main.forEach { section -> add(DraftSection(section.dividerId, section.apps.mapTo(ArrayList()) { it.key })) }
    }

    private class DraftSection(val id: String?, val keys: MutableList<String>)

    /**
     * Edits the sections as currently shown and saves the result. Saving from what's shown
     * keeps hidden apps in their section, but drops apps that have since moved into a folder
     * or been uninstalled; if they come back, they start in the default section (see
     * [SectionLayout]). Empty sections lose their divider.
     */
    private fun editSections(edit: MutableList<DraftSection>.() -> Unit) {
        val drafts = sections.value.main
            .map { section -> DraftSection(section.dividerId, section.apps.mapTo(ArrayList()) { it.key }) }
            .toMutableList()
        drafts.edit()
        // Hidden apps aren't shown, so keep them in whichever section they were in.
        val hidden = hiddenStore.hidden.value
        val layout = dividerStore.layout.value
        val hiddenIn = layout.dividers.associate { d -> d.id to d.members.filter { it in hidden } }
        val sections = drafts.filter { it.keys.isNotEmpty() }
        dividerStore.save(
            SectionLayout(
                // The first section has no divider, whatever it was before.
                top = sections.firstOrNull()?.keys.orEmpty() + layout.top.filter { it in hidden },
                dividers = sections.drop(1)
                    .map { Divider(it.id ?: UUID.randomUUID().toString(), it.keys + hiddenIn[it.id].orEmpty()) },
                defaultDividerId = layout.defaultDividerId,
            )
        )
    }
}
