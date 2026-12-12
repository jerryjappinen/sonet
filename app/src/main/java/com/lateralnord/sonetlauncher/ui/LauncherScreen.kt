package com.lateralnord.sonetlauncher.ui

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.layout.onGloballyPositioned
import com.lateralnord.sonetlauncher.data.cleanFolderName
import com.lateralnord.sonetlauncher.data.BUTTON_SLOTS
import androidx.compose.runtime.key
import androidx.compose.ui.text.TextRange
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.input.TextFieldState
import android.util.Log
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.foundation.border
import androidx.compose.ui.layout.boundsInRoot
import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shadow
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlin.math.abs
import androidx.compose.ui.zIndex
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.AppEntry
import com.lateralnord.sonetlauncher.data.AppGroup
import com.lateralnord.sonetlauncher.data.AppListStyle
import com.lateralnord.sonetlauncher.data.AppSections
import com.lateralnord.sonetlauncher.data.MainSection
import com.lateralnord.sonetlauncher.data.PlacedWidget
import com.lateralnord.sonetlauncher.data.WelcomeStep
import com.lateralnord.sonetlauncher.data.WidgetSlot
import com.lateralnord.sonetlauncher.data.withNewFirstSection
import com.lateralnord.sonetlauncher.system.DottedApp
import com.lateralnord.sonetlauncher.system.NotificationDots
import com.lateralnord.sonetlauncher.system.WidgetHost
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.lazy.LazyListScope
import com.lateralnord.sonetlauncher.data.withNewSection
import java.util.UUID
import com.lateralnord.sonetlauncher.data.withAppIn
import com.lateralnord.sonetlauncher.system.expandNotificationShade
import com.lateralnord.sonetlauncher.system.launchApp
import com.lateralnord.sonetlauncher.system.openAppInfo
import com.lateralnord.sonetlauncher.system.openFontSizeSettings
import com.lateralnord.sonetlauncher.system.openNotificationAccessSettings
import com.lateralnord.sonetlauncher.system.openWallpaperSettings
import com.lateralnord.sonetlauncher.system.uninstallApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.withResumed
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

// Space below the last row: keeps it clear of the floating buttons, and away from the bottom
// edge when a long list is scrolled to the end.
private val FabAreaHeight = 120.dp
private val DragIconSize = 48.dp
private val AutoScrollEdge = 96.dp
// The round buttons' free slots show while a dragged app is this near them. (Never while a
// folder is open: an app dragged in a folder only becomes a drag once it leaves the folder,
// which then fades away.)
private val SlotRevealDistance = 200.dp
// How far below the status bar the trash is.
private val TrashTopGap = 16.dp
// How long a folder shows its new name while that's being saved.
private const val SavedNameMillis = 2000L
// Side margin of what's in an open folder, within its column.
private val FolderRowPadding = 16.dp
// How far past a folder popup's edge an app must be dragged to leave the folder.
private val DragOutMargin = 24.dp
private val FoldersGap = 24.dp
// How far above the first app, or below the last one when there are no folders, a drop still
// starts a new section.
private val EndDropZone = 80.dp
// The least space kept above the first app (below the status bar). Small, so a list that
// fits on the screen doesn't become scrollable just because of padding; a short list sits at
// the bottom anyway, so this only shows when the list fills the screen.
private val ListTopGap = 32.dp
// On wide screens (tablets, landscape, foldables) the list stays this wide, centered.
private val MaxListWidth = 600.dp
private val DropLineHeight = 2.dp
// How soft the shadow behind the list's titles is, with "Shadow" on.
private val TextShadowBlur = 6.dp
// The round buttons sit this much nearer the bottom right corner than the list's side margin.
private val FabNudge = 8.dp

// Opening or closing a folder, what's on screen fades out first ([FolderFadeOutMillis]), and
// what replaces it starts fading in partway through ([FolderFadeInDelayMillis]), overlapping
// only the end of the fade-out, so the two barely show on top of each other.
private const val FolderFadeOutMillis = 140
private const val FolderFadeInDelayMillis = 80
private const val FolderFadeInMillis = 200

/**
 * A part of the home screen (its list, or one round button) while a folder is open over it
 * ([folderShown]): scaled down towards its own centre by up to [shrink], blurred and faded by
 * [fade] (0 to 1) to a faint trace of itself, and hidden from screen readers.
 */
private fun Modifier.homeContent(folderShown: Boolean, fade: Float, shrink: Float = 0.08f): Modifier = this
    .graphicsLayer {
        val scale = 1f - shrink * fade
        scaleX = scale
        scaleY = scale
        alpha = 1f - (1f - HomeTraceAlpha) * fade
        // Decal: the blur fades out past the edges rather than smearing them.
        val blur = HomeBlur.toPx() * fade
        renderEffect = if (blur > 0f) BlurEffect(blur, blur, TileMode.Decal) else null
    }
    .then(if (folderShown) Modifier.clearAndSetSemantics { } else Modifier)

/** How much of the home screen still shows behind an open folder, and how blurred it is. */
private const val HomeTraceAlpha = 0.3f
private val HomeBlur = 16.dp

/** How much smaller the list gets while the launcher preferences are open. */
private const val SheetListShrink = 0.06f

/** The list item with the welcome message. */
private const val WELCOME_KEY = "welcome"
/** List items that are part of the entrance, by the start of their keys. */
private val EntranceRowPrefixes = listOf("app:", "group:", "widget:")
/** How long the app list must stay the same before the entrance starts. */
private const val EntranceSettleMillis = 300L

/** [openFolder] value for the list of hidden apps; group ids are UUIDs, so it can't clash. */
private const val HIDDEN_APPS = "hidden-apps"

/** Everything the home screen can change. Implemented by the ViewModel. */
interface LauncherActions {
    /** Returns the new group's id. */
    fun createGroup(name: String, apps: List<AppEntry>): String
    fun addToGroup(groupId: String, app: AppEntry)
    fun removeFromGroup(app: AppEntry)
    fun renameGroup(groupId: String, name: String)
    fun setHidden(app: AppEntry, hidden: Boolean)
    /** Saves the main list's sections as given, e.g. after dragging an app. */
    fun saveSections(main: List<MainSection>)
    fun setAppListStyle(style: AppListStyle)
    fun setStrongOverlay(strong: Boolean)
    fun setHideStatusBar(hide: Boolean)
    fun setColoredIcons(colored: Boolean)
    /** Notification dots on or off; on does nothing until the user gives notification access. */
    fun setNotificationDots(on: Boolean)
    /** Puts [app] on the round button in [slot] (0 is the bottom); see withAppInSlot. */
    fun placeInSlot(app: AppEntry, slot: Int)
    /** Takes [app] off its round button, back to where it was in the list. */
    fun removeFromSlots(app: AppEntry)
    /** The new user's entrance has played; next is the welcome message. */
    fun finishEntrance()
    /** The user dismissed the welcome message. */
    fun dismissWelcome()
    /** Saves the widgets as given, e.g. after one moved. */
    fun saveWidgets(widgets: List<PlacedWidget>)
    fun removeWidget(id: Int)
}

@OptIn(ExperimentalLayoutApi::class, FlowPreview::class)
@Composable
fun LauncherScreen(
    sections: AppSections,
    // Chosen in Launcher preferences: whether rows show icons and how they're aligned.
    appListStyle: AppListStyle,
    // Chosen in Launcher preferences: a stronger tint over the wallpaper.
    strongOverlay: Boolean,
    // Chosen in Launcher preferences: no status bar on the home screen (the activity hides it).
    hideStatusBar: Boolean,
    // Chosen in Launcher preferences: app icons in their own colours ("Left with icons" only).
    coloredIcons: Boolean,
    // Chosen in Launcher preferences: a dot on apps with notifications, and those apps.
    notificationDots: Boolean,
    dottedApps: Set<DottedApp>,
    // Whether there's anything in the notification shade.
    shadeHasNotifications: Boolean,
    // Whether the battery is low, as far as Android is concerned.
    batteryLow: Boolean,
    widgets: List<PlacedWidget>,
    widgetHost: WidgetHost,
    // Binds and places a widget picked in the home screen's sheet; the activity runs that flow.
    onAddWidget: (AppWidgetProviderInfo, slot: String) -> Unit,
    homePressed: Flow<Unit>,
    // For new users: the home screen's entrance, then a message at the end of the list.
    welcomeStep: WelcomeStep,
    // Whether the apps are loaded and in their places, so the entrance can start.
    setUp: Boolean,
    // Opened from Android's settings: show the preferences, then call [onPreferencesOpened].
    preferencesRequested: Boolean,
    onPreferencesOpened: () -> Unit,
    actions: LauncherActions,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val contrast = rememberWallpaperContrast()
    // With "Shadow" on, a soft shadow (no offset, just blur) behind the list's titles.
    val wallpaperStyle = contrast.rowStyle(
        textShadow = if (strongOverlay) Shadow(contrast.textShadow, blurRadius = with(density) { TextShadowBlur.toPx() }) else null,
    )
    val drag = remember { DragState(moveThresholdPx = with(density) { 16.dp.toPx() }) }

    // Id of the group open as a popup, or HIDDEN_APPS for the hidden apps list.
    var openFolder by rememberSaveable { mutableStateOf<String?>(null) }
    // Where on screen (y, in pixels) the open folder's row was when it was opened: the folder's
    // apps appear around there. Null (the hidden apps, opened from a menu): mid-screen.
    var folderAnchorY by rememberSaveable { mutableStateOf<Float?>(null) }
    // The app just dropped on the trash, while its dialog is open.
    var trashedApp by remember { mutableStateOf<AppEntry?>(null) }
    // An app is being dragged inside the open folder; outside it, [drag] takes over.
    var draggingInFolder by remember { mutableStateOf(false) }
    // The folder just made by dropping an app on another, until it's open and being named.
    var newFolder by remember { mutableStateOf<String?>(null) }
    val newFolderName = stringResource(R.string.new_folder)
    var screenHeight by remember { mutableIntStateOf(0) }
    var screenWidth by remember { mutableIntStateOf(0) }
    // The home screen's sheet (widgets and preferences), from a long press on empty space or a
    // divider; open while this is set: where a widget picked in it goes (a WidgetSlot).
    var sheetWidgetSlot by rememberSaveable { mutableStateOf<String?>(null) }
    // How far that sheet is open (0 to 1): the list shrinks a little with it. Smoothed, for when
    // the sheet goes away at once.
    var sheetOpenness by remember { mutableFloatStateOf(0f) }
    val sheetShrink = animateFloatAsState(sheetOpenness, spring(stiffness = Spring.StiffnessMedium), label = "sheetShrink")
    // Whether the sheet opens fully straight away, rather than part way.
    var sheetStartsExpanded by rememberSaveable { mutableStateOf(false) }
    // Changes to open the sheet afresh if it's already open.
    var sheetOpenings by remember { mutableIntStateOf(0) }
    // The widget showing its resize frame, if any, and where that frame is on screen.
    var resizingWidget by remember { mutableStateOf<Int?>(null) }
    // Where each widget is on screen, for telling touches on its resize frame from touches elsewhere.
    val widgetFrames = remember { HashMap<Int, Rect>() }
    // Dragging a widget to another place: which one, where the finger is, and where it would land.
    var widgetDragId by remember { mutableStateOf<Int?>(null) }
    var widgetDragMoved by remember { mutableStateOf(false) }
    var widgetDragStartY by remember { mutableFloatStateOf(0f) }
    var widgetPointerY by remember { mutableFloatStateOf(0f) }
    // Where on the widget the finger is (from its top), and where the widget's place is now.
    var widgetGrabOffset by remember { mutableFloatStateOf(0f) }
    var draggedWidgetTop by remember { mutableFloatStateOf(0f) }
    var widgetDrop by remember { mutableStateOf<Pair<WidgetDrop, Float>?>(null) }
    // Positions of the list items that widget drops are measured against.
    val itemBounds = remember { HashMap<String, Rect>() }
    val occupied = remember { OccupiedAreas() }
    // Where the round buttons (and, while dragging, their free slots) are on screen.
    var buttonsArea by remember { mutableStateOf(Rect.Zero) }
    // Just dropped: shown until the saved sections come back, so the list doesn't flicker.
    var settling by remember { mutableStateOf<List<MainSection>?>(null) }
    LaunchedEffect(sections.main) { settling = null }

    // The main list as shown: while dragging, previews where things would land.
    val draggedApp = drag.dragging
    val mainSections = settling ?: run {
        val target = drag.targetSection
        when {
            draggedApp != null && drag.moved && target != null -> sections.main.withAppIn(draggedApp, target.dividerId)
            else -> sections.main
        }
    }
    // Where widgets can sit in the list as shown, and the widgets whose app is still there.
    val widgetSlots = widgetSlots(mainSections)
    val shownWidgets = widgets.mapNotNull { w -> widgetHost.info(w.id)?.let { w to it } }
    // A widget just added goes at the very top: scroll there so it's in view. (Otherwise the
    // list keeps the rows that were showing in place, and the new widget lands above them.)
    var knownWidgets by remember { mutableStateOf(widgets.mapTo(HashSet()) { it.id }) }
    LaunchedEffect(widgets) {
        // A new widget at the top or bottom of the list: show it. Added above a divider, it
        // lands where the divider was, already in view.
        val added = widgets.filter { it.id !in knownWidgets }.map { it.slot }
        knownWidgets = widgets.mapTo(HashSet()) { it.id }
        when {
            WidgetSlot.TOP in added -> listState.animateScrollToItem(0)
            WidgetSlot.BOTTOM in added -> listState.animateScrollToItem(listState.layoutInfo.totalItemsCount - 1)
        }
    }

    val swipeDown = remember(listState) {
        SwipeDownToOpenShade(
            listState = listState,
            thresholdPx = with(density) { 48.dp.toPx() },
            onThresholdReached = { haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate) },
            onTrigger = { expandNotificationShade(context) },
        )
    }

    fun resetToTop() {
        openFolder = null
        trashedApp = null
        newFolder = null
        sheetWidgetSlot = null
        resizingWidget = null
        widgetDragId = null
        widgetDragMoved = false
        widgetDrop = null
        drag.cancel()
        scope.launch { listState.animateScrollToItem(0) }
    }

    fun commitSections(next: List<MainSection>) {
        if (next == sections.main) return
        settling = next
        actions.saveSections(next)
    }

    /** Puts [app] and the app it was dropped [onto] in a folder, which then opens to be named. */
    fun createFolder(app: AppEntry, onto: AppEntry) {
        folderAnchorY = drag.boundsOf(DropTarget.App(onto.key))?.center?.y
        newFolder = actions.createGroup(newFolderName, listOf(app, onto))
    }
    // Once the folder is there: an open folder without apps closes.
    val newFolderReady = newFolder?.let(sections::group) != null
    LaunchedEffect(newFolder, newFolderReady) { if (newFolderReady) openFolder = newFolder }

    fun onDrop(app: AppEntry, target: DropTarget?) {
        when (target) {
            is DropTarget.Slot -> actions.placeInSlot(app, target.index)
            is DropTarget.App -> sections.mainApps.firstOrNull { it.key == target.key }
                ?.let { createFolder(app, it) }
            is DropTarget.Group -> actions.addToGroup(target.id, app)
            is DropTarget.Section -> commitSections(sections.main.withAppIn(app, target.dividerId))
            is DropTarget.NewSection ->
                commitSections(sections.main.withNewSection(app, target.beforeDividerId, UUID.randomUUID().toString()))
            DropTarget.NewFirstSection ->
                commitSections(sections.main.withNewFirstSection(app, UUID.randomUUID().toString()))
            DropTarget.Trash -> trashedApp = app
            null -> Unit
        }
    }

    /**
     * An app dragged out of folder [groupId] and dropped: the same as dropping a main-list
     * app, except that it leaves the folder. Dropped on nothing in particular, it just
     * leaves the folder. The new sections are saved before the app leaves the folder, so it
     * appears straight in its new place. On a round button's slot, it keeps its folder, to
     * return to when it leaves the button. [groupId] null: from the hidden apps, where leaving
     * means it's unhidden, or not from a folder at all (see onDropFromButton).
     */
    fun onDropFromFolder(app: AppEntry, groupId: String?, target: DropTarget?) {
        fun leave() {
            if (sections.hidden.any { it.key == app.key }) actions.setHidden(app, false) else actions.removeFromGroup(app)
        }
        when (target) {
            is DropTarget.Slot -> actions.placeInSlot(app, target.index)
            is DropTarget.App -> sections.mainApps.firstOrNull { it.key == target.key }
                ?.let { createFolder(app, it) }
            is DropTarget.Group -> if (target.id != groupId) actions.addToGroup(target.id, app)
            is DropTarget.Section -> {
                commitSections(sections.main.withAppIn(app, target.dividerId))
                leave()
            }
            is DropTarget.NewSection -> {
                commitSections(sections.main.withNewSection(app, target.beforeDividerId, UUID.randomUUID().toString()))
                leave()
            }
            DropTarget.NewFirstSection -> {
                commitSections(sections.main.withNewFirstSection(app, UUID.randomUUID().toString()))
                leave()
            }
            // It stays in the folder unless the dialog then takes it out.
            DropTarget.Trash -> trashedApp = app
            null -> leave()
        }
    }

    /**
     * An app dragged off its round button and dropped: onto a slot, it moves there (swapping
     * with the app there). Anywhere else it leaves the buttons: dropped on nothing in
     * particular, back to where it was before (its folder, if that still exists); on a place
     * in the list or a folder, there, as if dragged out of a folder.
     */
    fun onDropFromButton(app: AppEntry, target: DropTarget?) {
        when (target) {
            is DropTarget.Slot -> actions.placeInSlot(app, target.index)
            // It stays on its button unless the dialog then takes it off.
            DropTarget.Trash -> trashedApp = app
            null -> actions.removeFromSlots(app)
            else -> {
                actions.removeFromSlots(app)
                onDropFromFolder(app, groupId = null, target)
            }
        }
    }

    /** Hides [app], wherever it is, or brings it back if it's hidden. */
    fun toggleHidden(app: AppEntry) {
        val hide = sections.hidden.none { it.key == app.key }
        // An app on a round button shows there even if it's hidden.
        if (hide && sections.buttons.any { it.key == app.key }) actions.removeFromSlots(app)
        actions.setHidden(app, hide)
    }

    // Screen-reader actions: what a sighted user does by dragging, for people who can't. They
    // go through the same drop handling, so they behave just like the drags. None shows on
    // screen; screen readers list them in their actions menu.
    val announcer = LocalView.current
    val resources = LocalResources.current
    /** Says [text] through the screen reader, confirming an action taken with it. */
    fun announce(text: String) = announcer.announceForAccessibility(text)
    fun a11yAction(label: String, run: () -> Unit) = CustomAccessibilityAction(label) { run(); true }
    /** Opens the home screen's sheet; a widget picked in it goes to [widgetSlot]. */
    fun sheetAction(widgetSlot: String = WidgetSlot.BOTTOM) =
        a11yAction(resources.getString(R.string.a11y_widgets_and_settings)) { sheetWidgetSlot = widgetSlot }
    /**
     * Putting [app] on a round button: on the next free one, or, when all are taken, in place of
     * one of them. [place] puts it in a slot (as a drop there would).
     */
    fun buttonActions(app: AppEntry, place: (slot: Int) -> Unit): List<CustomAccessibilityAction> {
        val buttons = sections.buttons
        if (buttons.any { it.key == app.key }) return emptyList()
        fun placeAt(slot: Int) {
            place(slot)
            announce(resources.getString(R.string.a11y_added_to_buttons, app.name))
        }
        return if (buttons.size < BUTTON_SLOTS) {
            listOf(a11yAction(resources.getString(R.string.a11y_add_to_buttons)) { placeAt(buttons.size) })
        } else {
            buttons.mapIndexed { slot, other ->
                a11yAction(resources.getString(R.string.a11y_replace_button, other.name)) { placeAt(slot) }
            }
        }
    }
    /** What dropping [app] on the trash offers. */
    fun trashActions(app: AppEntry) = listOf(
        a11yAction(resources.getString(if (sections.hidden.any { it.key == app.key }) R.string.unhide_app else R.string.hide_app)) {
            toggleHidden(app)
        },
        if (app.canUninstall) a11yAction(resources.getString(R.string.uninstall)) { uninstallApp(context, app) }
        else a11yAction(resources.getString(R.string.app_info)) { openAppInfo(context, app) },
    )
    /** For an app in the main list's section [sectionIndex] of [mainSections]. */
    fun mainAppActions(app: AppEntry, sectionIndex: Int, mainSections: List<MainSection>) = buildList {
        val alone = mainSections[sectionIndex].apps.size == 1
        val last = mainSections.lastIndex
        fun move(label: Int, target: DropTarget) = add(a11yAction(resources.getString(label)) {
            onDrop(app, target)
            announce(resources.getString(R.string.a11y_moved, app.name))
        })
        if (sectionIndex > 0) {
            move(R.string.a11y_move_to_previous_section, DropTarget.Section(mainSections[sectionIndex - 1].dividerId))
        }
        if (sectionIndex < last) {
            move(R.string.a11y_move_to_next_section, DropTarget.Section(mainSections[sectionIndex + 1].dividerId))
        }
        if (!(sectionIndex == 0 && alone)) move(R.string.a11y_move_to_new_first_section, DropTarget.NewFirstSection)
        if (!(sectionIndex == last && alone)) move(R.string.a11y_move_to_new_last_section, DropTarget.NewSection(null))
        sections.groups.forEach { section ->
            val group = section.group
            add(a11yAction(resources.getString(R.string.a11y_add_to_folder, group.name)) {
                onDrop(app, DropTarget.Group(group.id))
                announce(resources.getString(R.string.a11y_added_to_folder, app.name, group.name))
            })
        }
        addAll(buttonActions(app) { onDrop(app, DropTarget.Slot(it)) })
        addAll(trashActions(app))
        add(sheetAction())
    }
    /** For an app in the open folder [groupId] (null: the hidden apps). */
    fun folderAppActions(app: AppEntry, groupId: String?) = buildList {
        if (groupId != null) {
            add(a11yAction(resources.getString(R.string.a11y_remove_from_folder)) {
                onDropFromFolder(app, groupId, null)
                announce(resources.getString(R.string.a11y_removed_from_folder, app.name))
            })
        }
        addAll(buttonActions(app) { onDropFromFolder(app, groupId, DropTarget.Slot(it)) })
        addAll(trashActions(app))
    }
    /** For the round button in [slot] (0 is the bottom), showing [app]. */
    fun roundButtonActions(app: AppEntry, slot: Int) = buildList {
        add(a11yAction(resources.getString(R.string.a11y_remove_from_buttons)) {
            actions.removeFromSlots(app)
            announce(resources.getString(R.string.a11y_removed_from_buttons, app.name))
        })
        fun moveTo(label: Int, to: Int) = add(a11yAction(resources.getString(label)) {
            actions.placeInSlot(app, to)
            announce(resources.getString(R.string.a11y_moved, app.name))
        })
        if (slot < sections.buttons.lastIndex) moveTo(R.string.a11y_move_button_up, slot + 1)
        if (slot > 0) moveTo(R.string.a11y_move_button_down, slot - 1)
        addAll(trashActions(app))
    }

    // Home while already home, or Back: close everything and return to the top.
    LaunchedEffect(homePressed) { homePressed.collect { resetToTop() } }
    BackHandler { resetToTop() }
    LaunchedEffect(preferencesRequested) {
        if (!preferencesRequested) return@LaunchedEffect
        resetToTop()
        sheetOpenings++
        sheetStartsExpanded = true
        sheetWidgetSlot = WidgetSlot.BOTTOM
        onPreferencesOpened()
    }
    LaunchedEffect(sheetWidgetSlot) { if (sheetWidgetSlot == null) sheetStartsExpanded = false }

    val entrance = remember { Entrance(play = welcomeStep == WelcomeStep.Entrance) }
    val entranceReady by rememberUpdatedState(setUp to sections)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(entrance) {
        if (entrance.finished) return@LaunchedEffect
        // Once the first-run setup has moved apps into their folders and sections, and it shows.
        snapshotFlow { entranceReady }.debounce(EntranceSettleMillis).first { (ready, _) -> ready }
        lifecycle.withResumed {}
        val rows = listState.layoutInfo.visibleItemsInfo.map { it.key }.filter { key ->
            key == WELCOME_KEY || EntranceRowPrefixes.any { (key as? String)?.startsWith(it) == true }
        }
        val buttons = entranceReady.second.buttons.asReversed().map { "button:" + it.key }
        entrance.play(rows + buttons)
        actions.finishEntrance()
    }

    // The welcome message: there until dismissed, and then the greeting for a little while.
    val welcomed = remember { welcomeStep != WelcomeStep.Done }
    var welcomeText by remember { mutableStateOf(if (welcomed) WelcomeText.Hint else WelcomeText.None) }
    LaunchedEffect(welcomeText) {
        if (welcomeText != WelcomeText.Greeting) return@LaunchedEffect
        delay(GreetingMillis)
        welcomeText = WelcomeText.None
    }

    // A tick each time the dragged app moves over a new target.
    LaunchedEffect(drag.hovered) {
        if (drag.hovered != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }
    // ...and each time the list rearranges under a drag.
    LaunchedEffect(drag.targetSection) {
        if (drag.moved) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    fun updateWidgetDrop() {
        val id = widgetDragId ?: return
        widgetDrop = nearestWidgetDrop(widgets, id, widgetSlots, itemBounds, widgetPointerY)
    }
    val currentUpdateWidgetDrop by rememberUpdatedState(::updateWidgetDrop)
    // A tick each time a dragged widget's landing place changes.
    LaunchedEffect(widgetDrop?.first) {
        if (widgetDragMoved && widgetDrop != null) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
    }

    // While dragging near the top or bottom edge, scroll the list so far-away targets are reachable.
    LaunchedEffect(drag.moved, widgetDragMoved) {
        if (!drag.moved && !widgetDragMoved) return@LaunchedEffect
        val edge = with(density) { AutoScrollEdge.toPx() }
        while (isActive && (drag.moved || widgetDragMoved)) {
            val y = if (widgetDragMoved) widgetPointerY else drag.pointer.y
            // Not while an app is held over the round buttons' slots or the trash, near the edges.
            val overButtons = !widgetDragMoved && (buttonsArea.contains(drag.pointer) || drag.hovered == DropTarget.Trash)
            val speed = when {
                overButtons -> 0f
                y < edge -> -(edge - y) / edge
                y > screenHeight - edge -> (y - (screenHeight - edge)) / edge
                else -> 0f
            }
            if (speed != 0f) {
                listState.scrollBy(speed * 24f)
                if (widgetDragMoved) {
                    currentUpdateWidgetDrop()
                } else {
                    drag.updateHover()
                }
            }
            withFrameNanos { }
        }
    }

    // Room for the status bar even while it's hidden, so the list doesn't jump when it shows.
    val statusBarPadding = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues()
    val sideInset = ((with(density) { screenWidth.toDp() } - MaxListWidth) / 2).coerceAtLeast(0.dp)
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues()

    // A folder (or the hidden apps) is open over the home screen. Not while an app dragged out
    // of it is on its way into the list: the home screen comes back for the drop.
    val folderShown = openFolder != null && drag.dragging == null
    val homeFade by animateFloatAsState(
        targetValue = if (folderShown) 1f else 0f,
        // Away at once when a folder opens; back only once the folder has (almost) gone.
        animationSpec = if (folderShown) tween(FolderFadeOutMillis)
        else tween(FolderFadeInMillis, delayMillis = FolderFadeInDelayMillis),
        label = "homeFade",
    )
    // An app or widget is being dragged, not just held.
    val dragging = (drag.dragging != null && drag.moved) || draggingInFolder || widgetDragMoved
    // The status bar goes away while something is dragged (the system animates it), and comes
    // back afterwards unless "Status bar" is off, keeping it hidden anyway.
    val view = LocalView.current
    LaunchedEffect(dragging, hideStatusBar) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (dragging) controller.hide(WindowInsetsCompat.Type.statusBars())
        else if (!hideStatusBar) controller.show(WindowInsetsCompat.Type.statusBars())
    }

    // No tint over the wallpaper, unless the user asks for one ("Shadow") to keep the
    // list readable on busy images: see WallpaperScrim. Fades in and out when the setting changes.
    val scrim by animateColorAsState(if (strongOverlay) contrast.scrim else contrast.scrim.copy(alpha = 0f), label = "scrim")
    CompositionLocalProvider(
        LocalAppListStyle provides appListStyle,
        LocalColoredIcons provides (coloredIcons && appListStyle.showsIcons),
        LocalSectionLineColor provides wallpaperStyle.text,
        LocalDottedApps provides if (notificationDots) dottedApps else emptySet(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { screenHeight = it.height; screenWidth = it.width }
                // Behind the sheet, out of reach of screen readers too, as of fingers.
                .then(if (sheetWidgetSlot != null) Modifier.clearAndSetSemantics {} else Modifier)
                // While a widget shows its resize frame, touching anywhere else puts the frame
                // away. The touch itself still does what it would (scroll, open an app...).
                .pointerInput(resizingWidget) {
                    if (resizingWidget == null) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val frame = widgetFrames[resizingWidget] ?: Rect.Zero
                        if (!frame.inflate(with(density) { 32.dp.toPx() }).contains(down.position)) resizingWidget = null
                    }
                }
        ) {
            WallpaperScrim(scrim, centered = appListStyle == AppListStyle.Centered, Modifier.matchParentSize())
            // The home screen's list (apps and widgets) and each round button shrink and fade
            // away on their own while a folder is open, and are hidden from screen readers.
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    // A subtler shrink than the round buttons': the list is much bigger.
                    .homeContent(folderShown, homeFade, shrink = 0.04f)
                    .graphicsLayer {
                        val scale = 1f - SheetListShrink * sheetShrink.value
                        scaleX = scale
                        scaleY = scale
                    }
                    .nestedScroll(swipeDown)
                    .longPressOnEmptySpace(
                        areas = occupied,
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            sheetWidgetSlot = emptySpaceSlot(it.y, widgetSlots, itemBounds)
                        },
                        onEnd = {},
                    ),
                // A short list sits at the bottom, within thumb reach. A list too long for the screen
                // starts from the top as usual, and scrolls down.
                verticalArrangement = Arrangement.Bottom,
                // Centering via content padding keeps the whole screen scrollable and swipeable.
                contentPadding = PaddingValues(
                    start = sideInset,
                    end = sideInset,
                    top = statusBarPadding.calculateTopPadding() + ListTopGap,
                    bottom = navBarPadding.calculateBottomPadding() + FabAreaHeight,
                ),
            ) {
                /** The widgets in [slot]. */
                fun LazyListScope.widgetItems(slot: String) {
                    val inSlot = shownWidgets.filter { (w, _) -> effectiveSlot(w, widgetSlots) == slot }
                    items(inSlot, key = { (w, _) -> "widget:${w.id}" }) { (widget, info) ->
                        val occupiedKey = "widget:${widget.id}"
                        WidgetRow(
                            widget = widget,
                            info = info,
                            host = widgetHost,
                            onLongPress = { _, y ->
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                // Held: the resize frame shows. Moved: the widget follows the finger instead.
                                resizingWidget = widget.id
                                widgetDragId = widget.id
                                widgetDragMoved = false
                                widgetDragStartY = y
                                widgetPointerY = y
                                val top = itemBounds[WidgetBoundsKeys.widget(widget.id)]?.top ?: y
                                draggedWidgetTop = top
                                widgetGrabOffset = y - top
                            },
                            onLongPressMove = { _, y ->
                                widgetPointerY = y
                                if (!widgetDragMoved && abs(y - widgetDragStartY) > with(density) { 16.dp.toPx() }) {
                                    widgetDragMoved = true
                                    if (resizingWidget == widget.id) resizingWidget = null
                                }
                                if (widgetDragMoved) updateWidgetDrop()
                            },
                            onLongPressEnd = { cancelled ->
                                val drop = widgetDrop?.first
                                if (widgetDragMoved && !cancelled && drop != null) {
                                    actions.saveWidgets(applyWidgetDrop(widgets, widget.id, drop, widgetSlots))
                                }
                                widgetDragId = null
                                widgetDragMoved = false
                                widgetDrop = null
                            },
                            pressed = widgetDragId == widget.id,
                            dragOffset = {
                                if (widgetDragId == widget.id && widgetDragMoved) {
                                    widgetPointerY - widgetGrabOffset - draggedWidgetTop
                                } else 0f
                            },
                            resizing = resizingWidget == widget.id,
                            onRemove = {
                                resizingWidget = null
                                actions.removeWidget(widget.id)
                            },
                            frameColor = wallpaperStyle.text,
                            onResize = { w, h ->
                                actions.saveWidgets(widgets.map { if (it.id == widget.id) it.copy(width = w, height = h) else it })
                            },
                            onFrameBounds = { widgetFrames[widget.id] = it },
                            modifier = Modifier
                                .animateItem()
                                .entrance(entrance, "widget:${widget.id}")
                                // Drawn above the rest of the list while dragged.
                                .zIndex(if (widgetDragId == widget.id) 1f else 0f)
                                .tracked(itemBounds, WidgetBoundsKeys.widget(widget.id)) {
                                    if (widgetDragId == widget.id) draggedWidgetTop = it.top
                                },
                            // Only the widget counts as occupied: beside a narrow widget is empty
                            // space, where a long press opens the home screen's sheet.
                            widgetModifier = Modifier.occupies(occupied, occupiedKey),
                        )
                    }
                }
                val topWidgets = shownWidgets.any { (w, _) -> effectiveSlot(w, widgetSlots) == WidgetSlot.TOP }
                val bottomWidgets = shownWidgets.any { (w, _) -> effectiveSlot(w, widgetSlots) == WidgetSlot.BOTTOM }

                widgetItems(WidgetSlot.TOP)

                // The empty space above the first app is where a new first section starts.
                if (mainSections.isNotEmpty()) {
                    item(key = "start-gap") {
                        StartGapRow(
                            active = drag.hovered == DropTarget.NewFirstSection,
                            lineOffset = FoldersGap / 2,
                            modifier = Modifier.animateItem().tracked(itemBounds, WidgetBoundsKeys.START_GAP).dropTarget(
                                drag,
                                DropTarget.NewFirstSection,
                                // Below a widget, only the gap between it and the first app.
                                extendAbovePx = with(density) { (if (topWidgets) WidgetVerticalPadding else EndDropZone).toPx() },
                            ),
                        )
                    }
                }

                mainSections.forEachIndexed { sectionIndex, section ->
                    val sectionTarget = DropTarget.Section(section.dividerId)
                    if (sectionIndex > 0 && section.dividerId != null) {
                        val dividerId: String = section.dividerId
                        widgetItems(WidgetSlot.beforeDivider(dividerId))
                        item(key = "divider:$dividerId") {
                            // Not draggable (sections are in alphabetical order, so moving the
                            // gap would only confuse): a long press opens the home screen's
                            // sheet, where a widget picked goes right here, between the sections.
                            DividerRow(
                                gestures = Modifier.longPress(
                                    key = dividerId,
                                    onLongPress = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        sheetWidgetSlot = WidgetSlot.beforeDivider(dividerId)
                                    },
                                    onEnd = {},
                                ),
                                // An app hovering over it to start a new section here.
                                active = drag.hovered == DropTarget.NewSection(dividerId),
                                modifier = Modifier
                                    // For screen readers: a heading starting the next section,
                                    // to jump between sections, with the long press's sheet.
                                    .semantics {
                                        heading()
                                        contentDescription = resources.getString(R.string.a11y_section, sectionIndex + 1)
                                        customActions = listOf(sheetAction(WidgetSlot.beforeDivider(dividerId)))
                                    }
                                    .animateItem()
                                    .dropTarget(drag, DropTarget.NewSection(dividerId))
                                    .tracked(itemBounds, WidgetBoundsKeys.divider(dividerId))
                                    .occupies(occupied, "divider:$dividerId"),
                            )
                        }
                    }
                    items(section.apps, key = { app -> "app:" + app.key }) { app ->
                        val isDragged = drag.dragging?.key == app.key
                        // Keep the dragged row composed even if auto-scroll moves it off screen,
                        // otherwise its gesture would be cancelled mid-drag.
                        val pinnable = LocalPinnableContainer.current
                        DisposableEffect(isDragged) {
                            val handle = if (isDragged) pinnable?.pin() else null
                            onDispose { handle?.release() }
                        }
                        val rowKey = "app:" + app.key
                        ListRow(
                            title = app.name,
                            stateDescription = appState(app),
                            dot = hasDot(app),
                            trailing = { AppMark(app, wallpaperStyle) },
                            style = wallpaperStyle,
                            onClick = { launchApp(context, app) },
                            gestures = Modifier.longPressDrag(
                                key = app.key,
                                onLongPress = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    drag.start(app, it, sectionTarget)
                                },
                                onDrag = { drag.move(it) },
                                // Dragged: drop it. Held still: nothing happens.
                                onRelease = { drag.finish()?.let { (dropped, target) -> onDrop(dropped, target) } },
                                onCancel = { drag.cancel() },
                            ),
                            leading = { AppIcon(app) },
                            onClickLabel = stringResource(R.string.a11y_open),
                            accessibilityActions = mainAppActions(app, sectionIndex, mainSections),
                            // Highlighted when another app hovers over it; held, it shrinks and fades a little.
                            highlighted = drag.hovered == DropTarget.App(app.key),
                            pressed = isDragged && !drag.moved,
                            dimmed = isDragged && drag.moved,
                            modifier = Modifier
                                .animateItem()
                                .entrance(entrance, rowKey)
                                // All across the screen, so it's easy to hit.
                                .dropTarget(drag, DropTarget.App(app.key), edge = sectionTarget),
                            // Beside the name is empty space, where a long press opens the sheet.
                            contentModifier = Modifier.occupies(occupied, rowKey),
                        )
                    }
                }

                // Folders come after all sections, set apart from them.
                if (sections.main.isNotEmpty() && sections.groups.isNotEmpty()) {
                    item(key = "folders-gap") {
                        GapRow(
                            height = FoldersGap,
                            active = drag.hovered == DropTarget.NewSection(null),
                            modifier = Modifier.animateItem().dropTarget(drag, DropTarget.NewSection(null)),
                        )
                    }
                }

                // No folders: the empty space below the last app is where a new last section starts.
                if (mainSections.isNotEmpty() && sections.groups.isEmpty()) {
                    item(key = "end-gap") {
                        EndGapRow(
                            active = drag.hovered == DropTarget.NewSection(null),
                            lineOffset = FoldersGap / 2,
                            modifier = Modifier.animateItem().dropTarget(
                                drag,
                                DropTarget.NewSection(null),
                                extendBelowPx = with(density) { (if (bottomWidgets) WidgetVerticalPadding else EndDropZone).toPx() },
                            ),
                        )
                    }
                }

                items(sections.groups, key = { "group:" + it.group.id }) { section ->
                    val group = section.group
                    val rowKey = "group:" + group.id
                    val dot = section.apps.any { hasDot(it) }
                    ListRow(
                        title = group.name,
                        dot = dot,
                        style = wallpaperStyle,
                        onClick = {
                            folderAnchorY = drag.boundsOf(DropTarget.Group(group.id))?.center?.y
                            openFolder = group.id
                        },
                        leading = { FolderIcon(section.apps) },
                        onClickLabel = stringResource(R.string.a11y_open_folder),
                        accessibilityActions = listOf(sheetAction()),
                        stateDescription = listOfNotNull(
                            pluralStringResource(R.plurals.a11y_folder_state, section.apps.size, section.apps.size),
                            if (dot) stringResource(R.string.a11y_has_notifications) else null,
                        ).joinToString(),
                        highlighted = drag.hovered == DropTarget.Group(group.id),
                        modifier = Modifier.animateItem().entrance(entrance, rowKey).dropTarget(drag, DropTarget.Group(group.id)),
                        contentModifier = Modifier.occupies(occupied, rowKey),
                    )
                }

                // Marks where the apps end: a long press below it adds widgets at the bottom.
                item(key = WidgetBoundsKeys.CONTENT_END) {
                    Box(Modifier.fillMaxWidth().height(0.dp).tracked(itemBounds, WidgetBoundsKeys.CONTENT_END))
                }
                widgetItems(WidgetSlot.BOTTOM)
                // Marks the end of the list, where a widget dropped at the bottom goes.
                item(key = WidgetBoundsKeys.LIST_END) {
                    Box(Modifier.fillMaxWidth().height(0.dp).tracked(itemBounds, WidgetBoundsKeys.LIST_END))
                }
                if (welcomed) {
                    item(key = WELCOME_KEY) {
                        WelcomeItem(
                            text = welcomeText,
                            style = wallpaperStyle,
                            onDismiss = {
                                // Saved first: the greeting isn't worth repeating.
                                actions.dismissWelcome()
                                welcomeText = WelcomeText.Greeting
                            },
                            modifier = Modifier.entrance(entrance, WELCOME_KEY),
                        )
                    }
                }
            }

            // The top of the screen opens the notification shade. With no status bar to show
            // notification and battery icons, a bar says there are notifications, and a text that
            // the battery is low.
            TopTapArea(
                showBar = hideStatusBar && notificationDots && shadeHasNotifications,
                showLowBattery = hideStatusBar && batteryLow,
                covered = openFolder != null || dragging,
                // These take the focus too, but leave the top of the screen as it is.
                ownPopupOpen = trashedApp != null,
                style = wallpaperStyle,
                darkText = contrast.darkText,
                statusBarHeight = statusBarPadding.calculateTopPadding(),
                statusBarShown = !hideStatusBar,
                iconCenter = sideInset + RowHorizontalPadding + IconSize / 2,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(if (folderShown) Modifier.clearAndSetSemantics { } else Modifier),
            )

            // The round buttons, from the bottom up. While an app is dragged, the free slots are
            // there too, showing once the finger nears the corner.
            val appDragged = drag.dragging != null && drag.moved
            val nearButtons = appDragged && buttonsArea.inflate(with(density) { SlotRevealDistance.toPx() }).contains(drag.pointer)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = RowHorizontalPadding - FabNudge, bottom = 24.dp - FabNudge)
                    .onGloballyPositioned { buttonsArea = it.boundsInRoot() },
                // Colored icons are smaller than the round buttons, in the same places: closer
                // together, so they're about as far apart as the buttons look.
                verticalArrangement = Arrangement.spacedBy(if (LocalColoredIcons.current) ColoredButtonGap else RoundButtonGap),
                horizontalAlignment = Alignment.End,
            ) {
                val slots = if (appDragged) BUTTON_SLOTS else sections.buttons.size
                for (slot in slots - 1 downTo 0) {
                    val app = sections.buttons.getOrNull(slot)
                    // Keyed by app, so a button being dragged keeps its gesture when the free
                    // slots appear above it (or the buttons move).
                    key(app?.key ?: "free-slot-$slot") {
                    val target = DropTarget.Slot(slot)
                    val slotModifier = Modifier
                        .homeContent(folderShown, homeFade)
                        .then(if (app == null) Modifier else Modifier.entrance(entrance, "button:" + app.key))
                        .dropTarget(drag, target)
                    if (app == null) {
                        EmptySlot(
                            visible = nearButtons,
                            highlighted = drag.hovered == target,
                            color = wallpaperStyle.text,
                            modifier = slotModifier,
                        )
                    } else {
                            AppButton(
                                app = app,
                                darkText = contrast.darkText,
                                dotColor = contrast.dot,
                                glow = scrim,
                                highlighted = drag.hovered == target && drag.dragging?.key != app.key,
                                dimmed = drag.dragging?.key == app.key && drag.moved,
                                // Hold and drag: onto another slot to move it there, or anywhere
                                // else to take it off (into the list, or the folder it's dropped on).
                                gestures = Modifier.longPressDrag(
                                    key = app.key,
                                    onLongPress = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        drag.start(app, it, section = null)
                                    },
                                    onDrag = { drag.move(it) },
                                    onRelease = { drag.finish()?.let { (dropped, target) -> onDropFromButton(dropped, target) } },
                                    onCancel = { drag.cancel() },
                                ),
                                modifier = slotModifier,
                                accessibilityActions = roundButtonActions(app, slot),
                            ) { launchApp(context, app) }
                    }
                    }
                }
            }

            // Drawn in this window (not as a dialog), so an app can be dragged out of it
            // straight into the list.
            FolderPopupHost(
                sections = sections,
                openFolder = openFolder,
                anchorY = folderAnchorY,
                nameFolder = newFolder,
                onNaming = { newFolder = null },
                style = wallpaperStyle,
                onClose = { openFolder = null },
                onRename = { group, name -> actions.renameGroup(group.id, name) },
                onLongPressEmptySpace = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    sheetWidgetSlot = WidgetSlot.BOTTOM
                },
                // Not closed before the finger lifts: that would cut the gesture short.
                onLongPressEnd = {
                    openFolder = null
                },
                drag = drag,
                onDropOut = ::onDropFromFolder,
                appActions = { app -> folderAppActions(app, openFolder.takeIf { it != HIDDEN_APPS }) },
                onDraggingInside = { draggingInFolder = it },
            )

            // Where a dragged app can be dropped to hide or uninstall it: above an open folder
            // too, and in line with the round buttons.
            EmptySlot(
                visible = appDragged || draggingInFolder,
                highlighted = drag.hovered == DropTarget.Trash,
                color = wallpaperStyle.text,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = statusBarPadding.calculateTopPadding() + TrashTopGap, end = RowHorizontalPadding - FabNudge)
                    .dropTarget(drag, DropTarget.Trash),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_trash),
                    contentDescription = null,
                    modifier = Modifier.size(RoundButtonIconSize),
                    colorFilter = ColorFilter.tint(wallpaperStyle.text),
                )
            }

            // Where a dragged widget would land: a line in the gap.
            val dropLineY = widgetDrop?.second
            if (widgetDragMoved && dropLineY != null) {
                Box(
                    Modifier
                        .offset { IntOffset(0, (dropLineY - DropLineHeight.toPx() / 2).roundToInt()) }
                        .padding(horizontal = sideInset + RowHorizontalPadding)
                        .fillMaxWidth()
                        .height(DropLineHeight)
                        .background(wallpaperStyle.text, RoundedCornerShape(DropLineHeight / 2))
                )
            }

            // The app (icon or name) following the finger while dragging.
            val dragged = drag.dragging
            if (dragged != null && drag.moved) {
                DragGhost(dragged, pointer = { drag.pointer }, style = wallpaperStyle, iconSize = DragIconSize)
            }

            // Nothing can be touched until the entrance is over.
            if (!entrance.finished) Box(Modifier.matchParentSize().pointerInput(Unit) {})
        }
    }

    sheetWidgetSlot?.let { slot ->
        key(sheetOpenings) {
        LauncherPreferencesSheet(
            startExpanded = sheetStartsExpanded,
            onOpenness = { sheetOpenness = it },
            appListStyle = appListStyle,
            onAppListStyleChange = actions::setAppListStyle,
            strongOverlay = strongOverlay,
            onStrongOverlayChange = actions::setStrongOverlay,
            hideStatusBar = hideStatusBar,
            onHideStatusBarChange = actions::setHideStatusBar,
            coloredIcons = coloredIcons,
            onColoredIconsChange = actions::setColoredIcons,
            notificationDots = notificationDots,
            onNotificationDotsChange = { on ->
                actions.setNotificationDots(on)
                if (on && !NotificationDots.hasAccess(context)) openNotificationAccessSettings(context)
            },
            onChangeWallpaper = { openWallpaperSettings(context) },
            onChangeFontSize = { openFontSizeSettings(context) },
            widgetHost = widgetHost,
            onPickWidget = { sheetWidgetSlot = null; onAddWidget(it, slot) },
            onShowHiddenApps = if (sections.hidden.isEmpty()) null else {
                { sheetWidgetSlot = null; folderAnchorY = null; openFolder = HIDDEN_APPS }
            },
            onDismiss = { sheetWidgetSlot = null },
        )
        }
    }

    trashedApp?.let { app ->
        TrashDialog(
            app = app,
            hidden = sections.hidden.any { it.key == app.key },
            onToggleHidden = { trashedApp = null; toggleHidden(app) },
            onUninstall = { trashedApp = null; uninstallApp(context, app) },
            onAppInfo = { trashedApp = null; openAppInfo(context, app) },
            onDismiss = { trashedApp = null },
        )
    }
}

/**
 * Shows the open group (or the hidden apps) as a popup; closes itself if the folder disappears
 * (e.g. emptied). An app dragged out of it goes to [onDropOut] with its group (null: hidden).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderPopupHost(
    sections: AppSections,
    openFolder: String?,
    anchorY: Float?,
    // A new folder, to be named as soon as it opens; [onNaming] once it is.
    nameFolder: String?,
    onNaming: () -> Unit,
    style: RowStyle,
    onClose: () -> Unit,
    onRename: (AppGroup, name: String) -> Unit,
    onLongPressEmptySpace: () -> Unit,
    onLongPressEnd: () -> Unit,
    drag: DragState,
    onDropOut: (app: AppEntry, groupId: String?, target: DropTarget?) -> Unit,
    // Screen-reader actions for an app in the folder (see folderAppActions).
    appActions: (AppEntry) -> List<CustomAccessibilityAction>,
    // Whether an app is being dragged and is still inside the folder.
    onDraggingInside: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    // The folder shown: the open one, or, while it animates away, the one just closed.
    var shownFolder by remember { mutableStateOf(openFolder) }
    if (openFolder != null) shownFolder = openFolder
    val isHidden = shownFolder == HIDDEN_APPS
    val group = shownFolder?.takeUnless { isHidden }?.let(sections::group)
    val apps = if (isHidden) sections.hidden else group?.apps.orEmpty()

    LaunchedEffect(openFolder, apps.isEmpty()) {
        if (openFolder != null && apps.isEmpty()) onClose()
    }
    val folderId = shownFolder ?: return
    if (apps.isEmpty()) return

    val occupied = remember(folderId) { OccupiedAreas() }
    var panel by remember { mutableStateOf(Rect.Zero) }
    // Where the held app was pressed, and whether it has been dragged out of the panel.
    var pressedAt by remember { mutableStateOf(Offset.Zero) }
    var draggedOut by remember(folderId) { mutableStateOf(false) }
    // The app being held, where the finger is, and whether it has moved far enough to count
    // as a drag: shown straight away, before the app leaves the panel.
    var heldApp by remember(folderId) { mutableStateOf<AppEntry?>(null) }
    var fingerAt by remember { mutableStateOf(Offset.Zero) }
    var movedInside by remember(folderId) { mutableStateOf(false) }
    val dragDistance = with(density) { 16.dp.toPx() }
    val draggingInside = heldApp != null && movedInside && !draggedOut
    LaunchedEffect(draggingInside) { onDraggingInside(draggingInside) }
    DisposableEffect(Unit) { onDispose { onDraggingInside(false) } }
    val outMargin = with(density) { DragOutMargin.toPx() }

    // Renaming the folder, in place of its title: what's typed so far, if it's being renamed.
    var nameInput by remember(folderId) {
        // All selected, so typing replaces the temporary name.
        val temporary = group?.group?.name?.takeIf { folderId == nameFolder }
        mutableStateOf(temporary?.let { TextFieldState(it, TextRange(0, it.length)) })
    }
    LaunchedEffect(folderId, nameFolder) { if (folderId == nameFolder) onNaming() }
    var titleArea by remember { mutableStateOf(Rect.Zero) }
    // The new name, until the folder has it, so the old one doesn't flash by. If it never gets
    // it, the old one comes back.
    var savedName by remember(folderId, group?.group?.name) { mutableStateOf<String?>(null) }
    LaunchedEffect(savedName) {
        if (savedName == null) return@LaunchedEffect
        delay(SavedNameMillis)
        savedName = null
    }
    val keyboard = LocalSoftwareKeyboardController.current
    /** Saves the name and puts the title back. Not with an empty name: then false. */
    fun saveName(): Boolean {
        val name = nameInput?.text?.toString()?.let(::cleanFolderName) ?: return true
        if (name.isEmpty()) return false
        nameInput = null
        val renamed = group?.group ?: return true
        if (name != renamed.name) {
            runCatching { onRename(renamed, name) }
                .onSuccess { savedName = name }
                .onFailure { Log.w("FolderPopup", "Could not rename a folder", it) }
        }
        return true
    }
    // An empty name has to be filled in first.
    fun finishRenaming() { if (!saveName()) keyboard?.show() }
    val currentFinishRenaming by rememberUpdatedState(::finishRenaming)
    val renaming = nameInput != null
    BackHandler(enabled = renaming) { finishRenaming() }
    // Putting the keyboard away ends it too.
    val keyboardShown = WindowInsets.isImeVisible
    var keyboardWasShown by remember(renaming) { mutableStateOf(false) }
    LaunchedEffect(renaming, keyboardShown) {
        if (renaming && keyboardWasShown && !keyboardShown) finishRenaming()
        keyboardWasShown = keyboardShown
    }
    // The folder was closed by going home: keeps the new name, if there is one.
    LaunchedEffect(openFolder) { if (openFolder == null && !saveName()) nameInput = null }
    // Settles into place from the folder's row as the home screen shrinks away behind it, and
    // the reverse on closing.
    val screenHeight = LocalWindowInfo.current.containerSize.height.toFloat()
    val origin = TransformOrigin(0.5f, if (anchorY != null && screenHeight > 0f) (anchorY / screenHeight).coerceIn(0f, 1f) else 0.5f)
    AnimatedVisibility(
        visible = openFolder != null,
        // In only once the home screen has (almost) gone; away at once on closing.
        enter = fadeIn(tween(FolderFadeInMillis, delayMillis = FolderFadeInDelayMillis)) +
            scaleIn(tween(FolderFadeInMillis, delayMillis = FolderFadeInDelayMillis), initialScale = 1.06f, transformOrigin = origin),
        exit = fadeOut(tween(FolderFadeOutMillis)) +
            scaleOut(tween(FolderFadeOutMillis), targetScale = 1.06f, transformOrigin = origin),
    ) {
    val title = if (isHidden) stringResource(R.string.hidden_apps) else savedName ?: group!!.group.name
    FolderPopup(
        title = title,
        anchorY = anchorY,
        apps = apps,
        onDismiss = onClose,
        hidden = draggedOut,
        atTop = renaming,
        onBounds = { panel = it },
        modifier = if (renaming) {
            // Touching anything but the title only ends renaming.
            Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (titleArea.contains(down.position)) return@awaitEachGesture
                    down.consume()
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        event.changes.forEach { it.consume() }
                    } while (event.changes.any { it.pressed })
                    currentFinishRenaming()
                }
            }
        } else {
            Modifier.longPressOnEmptySpace(occupied, onLongPress = { onLongPressEmptySpace() }, onEnd = onLongPressEnd)
        },
        header = {
            FolderTitle(
                title = title,
                style = style,
                horizontalPadding = FolderRowPadding,
                // With the cursor at the end.
                onClick = group?.let { { nameInput = TextFieldState(savedName ?: it.group.name) } },
                input = nameInput,
                onDone = ::finishRenaming,
                contentModifier = Modifier.occupies(occupied, "title").onGloballyPositioned { titleArea = it.boundsInRoot() },
            )
        },
    ) { app ->
        CompositionLocalProvider(
            // Hidden apps stay out of the way: no dots.
            LocalDottedApps provides if (isHidden) emptySet() else LocalDottedApps.current,
        ) {
            ListRow(
                title = app.name,
                stateDescription = appState(app),
                dot = hasDot(app),
                trailing = { AppMark(app, style) },
                style = style,
                onClick = { onClose(); launchApp(context, app) },
                // Hold, then drag clearly out of the panel (or onto the trash, which may be over
                // it) to take the app out of the folder. The panel then fades away and the drag carries on in the main list,
                // dropping just as a main-list app would. A hidden app is unhidden by the drop.
                gestures = if (renaming) Modifier else {
                    Modifier.longPressDrag(
                        key = app.key,
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            pressedAt = it
                            fingerAt = it
                            heldApp = app
                            movedInside = false
                        },
                        onDrag = {
                            fingerAt = it
                            if (!draggedOut) {
                                if (!movedInside && (it - pressedAt).getDistance() > dragDistance) movedInside = true
                                val overTrash = movedInside && drag.boundsOf(DropTarget.Trash)?.contains(it) == true
                                if (overTrash || !panel.inflate(outMargin).contains(it)) {
                                    draggedOut = true
                                    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    drag.start(app, pressedAt, section = null)
                                }
                            }
                            if (draggedOut) drag.move(it)
                        },
                        onRelease = {
                            heldApp = null
                            movedInside = false
                            if (draggedOut) {
                                val dropped = drag.finish()
                                draggedOut = false
                                onClose()
                                dropped?.let { (dropped, target) -> onDropOut(dropped, group?.group?.id, target) }
                            }
                        },
                        onCancel = {
                            heldApp = null
                            movedInside = false
                            if (draggedOut) drag.cancel()
                            draggedOut = false
                        },
                    )
                },
                leading = { AppIcon(app) },
                onClickLabel = stringResource(R.string.a11y_open),
                accessibilityActions = appActions(app),
                // Like the main list: shrinks and fades a little while held, fades more once dragged.
                pressed = heldApp?.key == app.key && !movedInside,
                dimmed = heldApp?.key == app.key && movedInside,
                horizontalPadding = FolderRowPadding,
                contentModifier = Modifier.occupies(occupied, app.key),
            )
        }
    }

    }

    // The held app follows the finger inside the folder too. Once it's dragged out, the main
    // list's drag takes over drawing it.
    val held = heldApp
    if (held != null && movedInside && !draggedOut) {
        DragGhost(held, pointer = { fingerAt }, style = style, iconSize = DragIconSize)
    }
}

/**
 * An app's round button over the wallpaper: a filled circle in Quick Settings' colours (flipped
 * on light wallpapers, see [darkText]) around the app's icon (in its own colours, with "Color
 * icons"). With "Shadow" on, a soft [glow] of the overlay's tint sits behind it (clear when the
 * setting is off). [gestures] (a long press to drag it) go after the tap, so a drag doesn't
 * also open the app. [highlighted] while another app is held over it; [dimmed] while it's the
 * one being dragged.
 */
@Composable
private fun AppButton(
    app: AppEntry,
    darkText: Boolean,
    dotColor: Color,
    glow: Color,
    highlighted: Boolean,
    dimmed: Boolean,
    gestures: Modifier,
    modifier: Modifier = Modifier,
    // For screen readers, standing in for dragging the button (see roundButtonActions).
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    onClick: () -> Unit,
) {
    val scale by animateFloatAsState(if (highlighted) SlotHoverScale else 1f, label = "buttonScale")
    val alpha by animateFloatAsState(if (dimmed) 0.4f else 1f, label = "buttonAlpha")
    val (fill, content) = roundButtonColors(darkText)
    // With "Color icons" the app's whole icon, background and all, is the button: smaller,
    // in the system's icon shape, centred in the button's place so the slots still line up.
    // Otherwise its glyph sits on a round button.
    val colored = app.coloredIcon?.takeIf { LocalColoredIcons.current }
    // Not marked as a work or paused app to see, but screen readers say so.
    val state = appState(app)
    Box(
        // [modifier] first, so a scale in it (see homeContent) shrinks the button and its glow
        // together, towards the button's own centre.
        modifier
            .graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }
            .size(RoundButtonSize),
        contentAlignment = Alignment.Center,
    ) {
        val size = if (colored != null) ColoredButtonSize else RoundButtonSize
        Box(
            Modifier
                .wallpaperGlow(glow, size * 0.85f)
                .size(size)
                .clip(if (colored != null) SystemIconShape else CircleShape)
                .then(if (colored != null) Modifier else Modifier.background(fill))
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.a11y_open), onClick = onClick)
                .semantics {
                    if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
                    state?.let { stateDescription = it }
                }
                .then(gestures),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = colored ?: app.icon,
                contentDescription = app.name,
                modifier = Modifier.size(if (colored != null) ColoredButtonSize else RoundButtonIconSize),
                colorFilter = if (colored != null) null else ColorFilter.tint(content),
            )
        }
        // A notification dot on the button's edge, at the top end, with a rim
        // in the icon's colour so it stands out from the button and the wallpaper alike.
        val dotGrowth by dotGrowth(hasDot(app))
        Canvas(Modifier.size(size)) {
            if (dotGrowth == 0f) return@Canvas
            val out = this.size.width / 2 * DiagonalEdge
            val at = center + Offset(if (layoutDirection == LayoutDirection.Ltr) out else -out, -out)
            drawCircle(content, (ButtonDotRadius + ButtonDotRim).toPx() * dotGrowth, at)
            drawCircle(dotColor, ButtonDotRadius.toPx() * dotGrowth, at)
        }
    }
}

/** A round button's fill and what's on it, going with the list's [darkText]. */
@Composable
private fun roundButtonColors(darkText: Boolean): Pair<Color, Color> {
    val dark = colorResource(android.R.color.system_accent1_900)
    val light = colorResource(android.R.color.system_accent1_100)
    return if (darkText) dark to light else light to dark
}

/**
 * The top of the screen: tapping it opens the notification shade, as does swiping down from there
 * (which the list under it would otherwise see to).
 *
 * With [showBar], there's a small rounded bar where the status bar has its clock and notification
 * icons, in the colour of the app list and centred over its icons ([iconCenter] from the screen's
 * edge, whether or not the list style shows them). With [showLowBattery], it says so on a pill
 * in the round buttons' colours, where the status bar has its battery icon, a little lower than
 * the bar. Both go away while something is over the home screen: see [uncovered], for
 * [covered] and [ownPopupOpen] too.
 */
@Composable
private fun TopTapArea(
    showBar: Boolean,
    showLowBattery: Boolean,
    covered: Boolean,
    ownPopupOpen: Boolean,
    style: RowStyle,
    darkText: Boolean,
    statusBarHeight: Dp,
    statusBarShown: Boolean,
    iconCenter: Dp,
    modifier: Modifier = Modifier,
) {
    val barAlpha by animateFloatAsState(if (showBar) 1f else 0f, tween(200), label = "notificationBar")
    val lowBatteryAlpha by animateFloatAsState(if (showLowBattery) 1f else 0f, tween(200), label = "lowBattery")
    val uncovered = uncovered(covered, ownPopupOpen)
    fun GraphicsLayerScope.show(shown: Float) {
        alpha = shown * uncovered.value
        scaleX = CoveredScale + (1f - CoveredScale) * uncovered.value
        scaleY = scaleX
    }
    val label = stringResource(R.string.notification_dots)
    val hasNotifications = stringResource(R.string.a11y_has_notifications)
    val lowBattery = stringResource(R.string.low_battery)
    val aligned = iconCenter - NotificationBarWidth / 2
    // A camera in that corner: start after it, as the clock does.
    val cutout = LocalView.current.rootWindowInsets?.displayCutout?.boundingRectTop
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val screen = LocalWindowInfo.current.containerSize.width
    val from = cutout?.let { if (rtl) screen - it.right else it.left } ?: 0
    val to = cutout?.let { if (rtl) screen - it.left else it.right } ?: 0
    val start = with(LocalDensity.current) {
        val overlaps = to > from && from.toDp() < aligned + NotificationBarWidth && to.toDp() > aligned
        if (overlaps) to.toDp() + 8.dp else aligned
    }
    // Likewise in the other corner, where the text ends in line with the round buttons, which are
    // smaller with "Color icons".
    val buttonInset = if (LocalColoredIcons.current) (RoundButtonSize - ColoredButtonSize) / 2 else 0.dp
    val end = with(LocalDensity.current) {
        val inCorner = to > from && from > screen * 3 / 4
        if (inCorner) (screen - from).toDp() + 8.dp else RowHorizontalPadding - FabNudge + buttonInset
    }
    val context = LocalContext.current
    Box(
        modifier
            .fillMaxWidth()
            // Android keeps taps on the status bar to itself, so with it there, the area goes on
            // below it, through the empty space above the list.
            .height(if (statusBarShown) statusBarHeight + ListTopGap else maxOf(statusBarHeight, MinTouchHeight))
            .clickable(
                interactionSource = null,
                indication = null,
                onClickLabel = stringResource(R.string.a11y_open),
                role = Role.Button,
            ) { expandNotificationShade(context) }
            .pointerInput(Unit) {
                var opened = false
                detectVerticalDragGestures(onDragStart = { opened = false }) { _, down ->
                    if (down > 0 && !opened) {
                        opened = true
                        expandNotificationShade(context)
                    }
                }
            }
            .semantics {
                contentDescription = label
                val states = listOfNotNull(hasNotifications.takeIf { showBar }, lowBattery.takeIf { showLowBattery })
                if (states.isNotEmpty()) stateDescription = states.joinToString()
            },
    ) {
        Box(
            Modifier
                .padding(start = start, top = ((statusBarHeight - NotificationBarHeight) / 2).coerceAtLeast(0.dp))
                .size(NotificationBarWidth, NotificationBarHeight)
                .graphicsLayer { show(barAlpha) }
                .background(style.text, CircleShape),
        )
        if (lowBatteryAlpha > 0f) {
            val (fill, content) = roundButtonColors(darkText)
            Text(
                lowBattery,
                color = content,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = end, top = LowBatteryDrop)
                    .height(statusBarHeight)
                    .wrapContentHeight(unbounded = true)
                    .graphicsLayer { show(lowBatteryAlpha) }
                    .background(fill, CircleShape)
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    // Said by the area as a whole.
                    .clearAndSetSemantics { },
            )
        }
    }
}

/**
 * From 1 to 0 as something covers the home screen, and back a little after it's gone: an open
 * folder or a dragged app or widget ([covered]), or anything that isn't part of the home screen. Android
 * doesn't tell apps that the notification shade is open, but the shade does take the focus from
 * the home screen, as do other apps and the power menu. Sonet's own menus and dialogs
 * ([ownPopupOpen]) do so too, but don't count.
 */
@Composable
private fun uncovered(covered: Boolean, ownPopupOpen: Boolean): State<Float> {
    val focused = LocalWindowInfo.current.isWindowFocused
    var focusTaken by remember { mutableStateOf(!focused) }
    // Decided when the focus goes, not while it's away: a menu has closed slightly before the
    // focus is back.
    LaunchedEffect(focused) { focusTaken = !focused && !ownPopupOpen }
    val away = covered || focusTaken
    return animateFloatAsState(
        targetValue = if (away) 0f else 1f,
        animationSpec = if (away) tween(CoverMillis) else tween(UncoverMillis, delayMillis = UncoverDelayMillis),
        label = "uncovered",
    )
}

private const val CoverMillis = 120
private const val UncoverMillis = 350
private const val UncoverDelayMillis = 450
/** How small the bar and the pill get as they go away. */
private const val CoveredScale = 0.9f

/** How far below the status bar's middle the text sits, to clear the display's round corner. */
private val LowBatteryDrop = 10.dp
private val NotificationBarWidth = 40.dp
private val NotificationBarHeight = 6.dp
// The least height for comfortable tapping (it stays within the empty space above the list).
private val MinTouchHeight = 48.dp

/**
 * A round place to drop an app, shown while one is dragged ([visible]): a free slot for a round
 * button, or the trash. An outline in the list's text colour, filled in faintly while the app is
 * over it ([highlighted]), with [content] inside.
 */
@Composable
private fun EmptySlot(
    visible: Boolean,
    highlighted: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit = {},
) {
    val alpha by animateFloatAsState(if (visible) 1f else 0f, label = "slotAlpha")
    val scale by animateFloatAsState(if (highlighted) SlotHoverScale else 1f, label = "slotScale")
    Box(
        modifier
            .graphicsLayer { this.alpha = alpha; scaleX = scale; scaleY = scale }
            .size(RoundButtonSize)
            .clip(CircleShape)
            .background(if (highlighted) color.copy(alpha = 0.25f) else Color.Transparent)
            .border(1.5.dp, color.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center,
    ) { content() }
}

// How much a slot grows while a dragged app is over it.
private const val SlotHoverScale = 1.12f
private val RoundButtonIconSize = 30.dp
// A coloured icon on its own, as a button (still a comfortable touch target).
private val ColoredButtonSize = 48.dp

private val ButtonDotRadius = 5.5.dp
private val ButtonDotRim = 1.5.dp
// How far along each axis a circle's edge is at 45 degrees, next to its radius.
private const val DiagonalEdge = 0.707f

// A little larger than a standard 56dp floating button.
private val RoundButtonSize = 60.dp
private val RoundButtonGap = 16.dp
private val ColoredButtonGap = 6.dp
