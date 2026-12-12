package com.lateralnord.sonetlauncher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.cleanFolderName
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
import com.lateralnord.sonetlauncher.data.WelcomeStep
import com.lateralnord.sonetlauncher.data.WelcomeStore
import com.lateralnord.sonetlauncher.data.WidgetSlot
import com.lateralnord.sonetlauncher.data.WidgetStore
import com.lateralnord.sonetlauncher.system.NotificationDots
import com.lateralnord.sonetlauncher.system.WidgetHost
import com.lateralnord.sonetlauncher.data.ProfileAppsStore
import com.lateralnord.sonetlauncher.data.ProfileKind
import com.lateralnord.sonetlauncher.data.packageOf
import com.lateralnord.sonetlauncher.data.partitionApps
import com.lateralnord.sonetlauncher.data.personalKeyOf
import com.lateralnord.sonetlauncher.data.profileSerialOf
import com.lateralnord.sonetlauncher.data.withNextTo
import com.lateralnord.sonetlauncher.data.withAppInSlot
import com.lateralnord.sonetlauncher.ui.LauncherActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    // Asked before the first-run setup below, which is what tells a new user from others.
    private val welcomeStore = WelcomeStore(application, newUser = !groupStore.defaultsSeeded)
    private val repository = AppRepository(application, ::onUninstalled)
    private val profileApps = ProfileAppsStore(application)
    private val workName = application.getString(R.string.work)
    private val legacyMore = LegacyMoreFolder(application)
    private val moreName = application.getString(R.string.more)
    private val dividerStore = DividerStore(application)
    private val hiddenStore = HiddenAppsStore(application)
    private val preferencesStore = LauncherPreferencesStore(application)
    private val widgetStore = WidgetStore(application)
    private val slotsStore = ButtonSlotsStore(application)
    val widgetHost = WidgetHost(application, onRemoved = ::removeWidget)

    /** Widgets on the home screen, in order; see [WidgetSlot] for where each sits. */
    val widgets: StateFlow<List<PlacedWidget>> = widgetStore.widgets

    val welcomeStep: StateFlow<WelcomeStep> = welcomeStore.step

    private val _setUp = MutableStateFlow(false)
    /** Whether the apps are loaded and, on the first run, in their starting places. */
    val setUp: StateFlow<Boolean> = _setUp.asStateFlow()

    val appListStyle: StateFlow<AppListStyle> = preferencesStore.appListStyle
    val strongOverlay: StateFlow<Boolean> = preferencesStore.strongOverlay
    val hideStatusBar: StateFlow<Boolean> = preferencesStore.hideStatusBar
    val coloredIcons: StateFlow<Boolean> = preferencesStore.coloredIcons

    private val notificationAccess = MutableStateFlow(NotificationDots.hasAccess(application))

    /** Whether dots show: turned on, and Sonet still has notification access. */
    val notificationDots: StateFlow<Boolean> =
        combine(preferencesStore.notificationDots, notificationAccess) { on, access -> on && access }
            .stateIn(viewModelScope, SharingStarted.Eagerly, preferencesStore.notificationDots.value && notificationAccess.value)

    /** Android doesn't say when access changes, so it's checked each time the home screen shows. */
    fun checkNotificationAccess() {
        notificationAccess.value = NotificationDots.hasAccess(getApplication())
    }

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
        // (Not while a profile is locked or switched off: its widgets can't be found then, but
        // they come back.)
        val saved = widgetStore.widgets.value
        val placed = if (repository.allProfilesUnlocked()) saved.filter { widgetHost.info(it.id) != null } else saved
        if (placed != saved) widgetStore.save(placed)
        widgetHost.deleteAllExcept(placed.mapTo(HashSet()) { it.id })

        // First run: hide the default hidden apps (e.g. Settings), put the common Google apps
        // in a "Google" group and the phone apps in a section at the top, once the app list
        // is known. Only personal apps: see placeProfileApps for the others.
        viewModelScope.launch {
            val installed = apps.filterNotNull().first()
            // The round buttons start with the camera at the bottom and a wallet app above it,
            // as they were before they could be chosen.
            val personalApps = installed.personalApps
            fun keyOf(packageName: String?) = personalApps.firstOrNull { it.packageName == packageName }?.key
            slotsStore.seedOnce(listOfNotNull(keyOf(installed.buttons.cameraPackage), keyOf(installed.buttons.walletPackage)))
            val firstRun = !groupStore.defaultsSeeded
            hiddenStore.hideDefaultsOnce(
                personalApps.filter { it.packageName in DefaultApps.HIDDEN_PACKAGES }.map { it.key }
            )
            val topApps = if (firstRun) {
                val packages = withContext(Dispatchers.IO) { repository.communicationPackages() }
                val hiddenApps = hiddenStore.hidden.value
                personalApps
                    .filter { it.packageName in packages && it.packageName !in installed.buttons.packages && it.key !in hiddenApps }
                    .map { it.key }
            } else emptyList()
            val googleApps = personalApps.filter { it.packageName in DefaultApps.GOOGLE_GROUP_PACKAGES }
            groupStore.seedDefaultsOnce(mapOf(DefaultApps.GOOGLE_GROUP_NAME to googleApps.map { it.key }))
            // Then rarely used apps go in a "More" group, an ordinary group like any other.
            // On launchers from before More was a group, this keeps what the user put in it.
            val buttons = installed.buttons.packages
            val hiddenApps = hiddenStore.hidden.value
            val moreApps = personalApps.filter {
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
                groupStore.groups.value.flatMap { it.members }
                    .filterNotTo(HashSet(), repository::isInstalled)
            }
            groupStore.removeMembersWhere { key -> key in hidden || key in uninstalled }

            apps.filterNotNull().collect {
                placeProfileApps(it)
                _setUp.value = true
            }
        }
    }

    private fun onUninstalled(packageName: String, profileSerial: Long?) {
        fun isGone(key: String) = packageOf(key) == packageName && profileSerialOf(key) == profileSerial
        val workGroup = profileSerial?.let(profileApps::workGroup)
        val hadWorkGroup = groupStore.groups.value.any { it.id == workGroup }
        groupStore.removeMembersWhere(::isGone)
        profileApps.forgetWhere(::isGone)
        // Too few work apps left for a folder, which isn't the user's doing: with more of them,
        // there will be a Work folder again.
        if (profileSerial != null && hadWorkGroup && groupStore.groups.value.none { it.id == workGroup }) {
            profileApps.setWorkGroup(profileSerial, null)
        }
    }

    /**
     * Gives work and cloned apps their starting place when they first appear. After that they're
     * the user's to move, like any other app.
     * - Work apps go in a "Work" folder, one for each work profile, made once there are enough
     *   apps for a folder. If the user empties it, later work apps go in the main list.
     * - Cloned apps go where the original is: in its folder, or its section of the main list.
     */
    private fun placeProfileApps(installed: InstalledApps) {
        // Apps of a profile that was removed leave their groups for good, like uninstalled apps.
        val serials = installed.profiles.mapTo(HashSet()) { it.serial }
        fun isGone(key: String) = profileSerialOf(key).let { it != null && it !in serials }
        groupStore.removeMembersWhere(::isGone)
        profileApps.forgetWhere(::isGone)
        // Nor are its widgets any use. Android doesn't say so, and lists them until it restarts.
        val users = installed.profiles.mapTo(HashSet()) { it.user }
        widgetStore.widgets.value
            .filter { widget -> widgetHost.info(widget.id)?.let { it.profile !in users } ?: false }
            .forEach { removeWidget(it.id) }

        val placed = profileApps.placed
        val (work, clones) = installed.apps
            .filter { it.profile.kind != ProfileKind.Personal }
            .partition { it.profile.kind == ProfileKind.Work }

        val hidden = hiddenStore.hidden.value
        work.groupBy { it.profile.serial }.forEach { (serial, apps) ->
            val grouped = groupStore.groups.value.flatMapTo(HashSet()) { it.members }
            val loose = apps.map { it.key }.filter { it !in grouped && it !in hidden }
            val folder = profileApps.workGroup(serial)
            if (folder == null) {
                if (loose.size >= GroupStore.MIN_MEMBERS) profileApps.setWorkGroup(serial, groupStore.create(workName, loose))
            } else {
                val new = loose.filter { it !in placed }
                if (new.isNotEmpty() && groupStore.groups.value.any { it.id == folder }) groupStore.addMembers(folder, new)
            }
        }

        clones.map { it.key }.filter { it !in placed }.forEach { key ->
            val original = personalKeyOf(key)
            val folder = groupStore.groups.value.firstOrNull { original in it.members }
            if (folder != null) groupStore.addMember(folder.id, key)
            val layout = dividerStore.layout.value
            val next = layout.withNextTo(key, original)
            if (next != layout) dividerStore.save(next)
        }

        profileApps.addPlaced((work + clones).map { it.key }.filter { it !in placed })
    }

    override fun createGroup(name: String, apps: List<AppEntry>): String {
        val id = groupStore.create(cleanFolderName(name), apps.map { it.key })
        apps.forEach(::unhide)
        return id
    }

    override fun addToGroup(groupId: String, app: AppEntry) {
        groupStore.addMember(groupId, app.key)
        unhide(app)
    }

    /** A hidden app dragged to a folder or a round button is no longer hidden. */
    private fun unhide(app: AppEntry) {
        if (app.key in hiddenStore.hidden.value) hiddenStore.setHidden(app.key, false)
    }

    override fun placeInSlot(app: AppEntry, slot: Int) {
        // A hidden app dragged onto a button is unhidden, so it goes to the main list when it
        // leaves the button again.
        unhide(app)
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

    override fun finishEntrance() = welcomeStore.save(WelcomeStep.Message)

    override fun dismissWelcome() = welcomeStore.save(WelcomeStep.Done)

    override fun setNotificationDots(on: Boolean) {
        preferencesStore.setNotificationDots(on)
        NotificationDots.setOn(getApplication(), on)
    }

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

    override fun renameGroup(groupId: String, name: String) = groupStore.rename(groupId, cleanFolderName(name))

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
        // Hidden apps aren't shown, so keep them in whichever section they were in. Except one
        // just dragged into the list, about to be unhidden: it's only in its new section.
        val hidden = hiddenStore.hidden.value - drafts.flatMapTo(HashSet()) { it.keys }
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
