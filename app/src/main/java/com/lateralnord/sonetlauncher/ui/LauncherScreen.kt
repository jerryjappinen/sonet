package com.lateralnord.sonetlauncher.ui

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.platform.LocalView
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
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlin.math.abs
import androidx.compose.ui.zIndex
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.AppEntry
import com.lateralnord.sonetlauncher.data.AppListStyle
import com.lateralnord.sonetlauncher.data.AppSections
import com.lateralnord.sonetlauncher.data.MainSection
import com.lateralnord.sonetlauncher.data.PlacedWidget
import com.lateralnord.sonetlauncher.data.WidgetSlot
import com.lateralnord.sonetlauncher.data.withNewFirstSection
import com.lateralnord.sonetlauncher.system.WidgetHost
import android.appwidget.AppWidgetProviderInfo
import androidx.compose.foundation.lazy.LazyListScope
import com.lateralnord.sonetlauncher.data.withNewSection
import java.util.UUID
import com.lateralnord.sonetlauncher.data.withAppIn
import com.lateralnord.sonetlauncher.system.expandNotificationShade
import com.lateralnord.sonetlauncher.system.launchApp
import com.lateralnord.sonetlauncher.system.openAppInfo
import com.lateralnord.sonetlauncher.system.openCamera
import com.lateralnord.sonetlauncher.system.openFontSizeSettings
import com.lateralnord.sonetlauncher.system.openWallpaperSettings
import com.lateralnord.sonetlauncher.system.openWallet
import com.lateralnord.sonetlauncher.system.uninstallApp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Space below the last row: keeps it clear of the floating buttons, and away from the bottom
// edge when a long list is scrolled to the end.
private val FabAreaHeight = 120.dp
private val DragIconSize = 48.dp
private val AutoScrollEdge = 96.dp
// How far past a folder popup's edge an app must be dragged to leave the folder.
private val DragOutMargin = 24.dp
private val FoldersGap = 24.dp
// Long-press menu text: the size of list titles in the system Settings app. In sp, so it
// follows the system font size.
private val MenuItemTextStyle = TextStyle(fontSize = 20.sp, lineHeight = 26.sp)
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

/** [openFolder] value for the list of hidden apps; group ids are UUIDs, so it can't clash. */
private const val HIDDEN_APPS = "hidden-apps"

/** Everything the home screen can change. Implemented by the ViewModel. */
interface LauncherActions {
    fun createGroup(name: String, apps: List<AppEntry>)
    fun addToGroup(groupId: String, app: AppEntry)
    fun removeFromGroup(app: AppEntry)
    fun renameGroup(groupId: String, name: String)
    fun ungroup(groupId: String)
    fun setHidden(app: AppEntry, hidden: Boolean)
    /** Saves the main list's sections as given, e.g. after dragging an app. */
    fun saveSections(main: List<MainSection>)
    fun setAppListStyle(style: AppListStyle)
    fun setStrongOverlay(strong: Boolean)
    fun setHideStatusBar(hide: Boolean)
    fun setColoredIcons(colored: Boolean)
    /** Saves the widgets as given, e.g. after one moved. */
    fun saveWidgets(widgets: List<PlacedWidget>)
    fun removeWidget(id: Int)
}

private sealed interface NameDialog {
    data class Create(val apps: List<AppEntry>) : NameDialog
    data class Rename(val groupId: String, val currentName: String) : NameDialog
}

@OptIn(ExperimentalLayoutApi::class)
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
    widgets: List<PlacedWidget>,
    widgetHost: WidgetHost,
    // Binds and places a widget picked in the widget picker; the activity runs that flow.
    onAddWidget: (AppWidgetProviderInfo, slot: String) -> Unit,
    homePressed: Flow<Unit>,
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
    // Which main-list row ("app:<key>" / "group:<id>") has its long-press menu open.
    var openMenu by remember { mutableStateOf<String?>(null) }
    var nameDialog by remember { mutableStateOf<NameDialog?>(null) }
    var screenHeight by remember { mutableIntStateOf(0) }
    var screenWidth by remember { mutableIntStateOf(0) }
    // Where the long-press menu for empty space is open, if it is.
    var emptySpaceMenuAt by remember { mutableStateOf<Offset?>(null) }
    var showPreferences by rememberSaveable { mutableStateOf(false) }
    // Open while picking a widget: where the widget will go (a WidgetSlot).
    var widgetPickerSlot by rememberSaveable { mutableStateOf<String?>(null) }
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
    // The finger that opened a long-press menu is still down (see LocalMenuFingerDown).
    var fingerDown by remember { mutableStateOf(false) }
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
        openMenu = null
        nameDialog = null
        showPreferences = false
        widgetPickerSlot = null
        resizingWidget = null
        widgetDragId = null
        widgetDragMoved = false
        widgetDrop = null
        drag.cancel()
        emptySpaceMenuAt = null
        scope.launch { listState.animateScrollToItem(0) }
    }

    fun commitSections(next: List<MainSection>) {
        if (next == sections.main) return
        settling = next
        actions.saveSections(next)
    }

    fun onDrop(app: AppEntry, target: DropTarget?) {
        when (target) {
            is DropTarget.App -> sections.mainApps.firstOrNull { it.key == target.key }
                ?.let { nameDialog = NameDialog.Create(listOf(app, it)) }
            is DropTarget.Group -> actions.addToGroup(target.id, app)
            is DropTarget.Section -> commitSections(sections.main.withAppIn(app, target.dividerId))
            is DropTarget.NewSection ->
                commitSections(sections.main.withNewSection(app, target.beforeDividerId, UUID.randomUUID().toString()))
            DropTarget.NewFirstSection ->
                commitSections(sections.main.withNewFirstSection(app, UUID.randomUUID().toString()))
            null -> Unit
        }
    }

    /**
     * An app dragged out of folder [groupId] and dropped: the same as dropping a main-list
     * app, except that it leaves the folder. Dropped on nothing in particular, it just
     * leaves the folder. The new sections are saved before the app leaves the folder, so it
     * appears straight in its new place.
     */
    fun onDropFromFolder(app: AppEntry, groupId: String, target: DropTarget?) {
        when (target) {
            is DropTarget.App -> sections.mainApps.firstOrNull { it.key == target.key }
                ?.let { nameDialog = NameDialog.Create(listOf(app, it)) }
            is DropTarget.Group -> if (target.id != groupId) actions.addToGroup(target.id, app)
            is DropTarget.Section -> {
                commitSections(sections.main.withAppIn(app, target.dividerId))
                actions.removeFromGroup(app)
            }
            is DropTarget.NewSection -> {
                commitSections(sections.main.withNewSection(app, target.beforeDividerId, UUID.randomUUID().toString()))
                actions.removeFromGroup(app)
            }
            DropTarget.NewFirstSection -> {
                commitSections(sections.main.withNewFirstSection(app, UUID.randomUUID().toString()))
                actions.removeFromGroup(app)
            }
            null -> actions.removeFromGroup(app)
        }
    }

    // Home while already home, or Back: close everything and return to the top.
    LaunchedEffect(homePressed) { homePressed.collect { resetToTop() } }
    BackHandler { resetToTop() }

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
            val speed = when {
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
    // The status bar goes away while a folder is open (the system animates it), and comes back
    // afterwards unless "Status bar" is off, keeping it hidden anyway.
    val view = LocalView.current
    LaunchedEffect(folderShown, hideStatusBar) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, view)
        if (folderShown) controller.hide(WindowInsetsCompat.Type.statusBars())
        else if (!hideStatusBar) controller.show(WindowInsetsCompat.Type.statusBars())
    }

    // No tint over the wallpaper, unless the user asks for one ("Shadow") to keep the
    // list readable on busy images: see WallpaperScrim. Fades in and out when the setting changes.
    val scrim by animateColorAsState(if (strongOverlay) contrast.scrim else contrast.scrim.copy(alpha = 0f), label = "scrim")
    CompositionLocalProvider(
        LocalMenuFingerDown provides fingerDown,
        LocalAppListStyle provides appListStyle,
        LocalColoredIcons provides (coloredIcons && appListStyle.showsIcons),
        LocalSectionLineColor provides wallpaperStyle.text,
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { screenHeight = it.height; screenWidth = it.width }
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
            // Where a widget added from a long press on empty space at [y] goes: at the bottom if
            // that's below the last app or folder, otherwise at the top. If the end of the apps is
            // scrolled out of view, whether the list's end is on screen tells which side it's on.
            fun emptySpaceWidgetSlot(y: Float): String {
                val contentEnd = itemBounds[WidgetBoundsKeys.CONTENT_END]?.top
                val below = if (contentEnd != null) y >= contentEnd else itemBounds[WidgetBoundsKeys.LIST_END] != null
                return if (below) WidgetSlot.BOTTOM else WidgetSlot.TOP
            }
            // The home screen menu, from a long press on empty space or between sections: the
            // same either way, except where a new widget goes ([widgetSlot]).
            val homeMenu: @Composable ColumnScope.(widgetSlot: String, close: () -> Unit) -> Unit = { widgetSlot, close ->
                MenuItem(R.string.add_widget) { close(); widgetPickerSlot = widgetSlot }
                MenuItem(R.string.preferences) { close(); showPreferences = true }
                MenuItem(R.string.hidden_apps, enabled = sections.hidden.isNotEmpty()) {
                    close(); folderAnchorY = null; openFolder = HIDDEN_APPS
                }
            }
            // The home screen's list (apps and widgets) and each round button shrink and fade
            // away on their own while a folder is open, and are hidden from screen readers.
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    // A subtler shrink than the round buttons': the list is much bigger.
                    .homeContent(folderShown, homeFade, shrink = 0.04f)
                    .nestedScroll(swipeDown)
                    .longPressOnEmptySpace(
                        areas = occupied,
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            fingerDown = true
                            emptySpaceMenuAt = it
                        },
                        onEnd = { fingerDown = false },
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
                /** The widgets in [slot], each with a long-press menu to move or remove it. */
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
                                // Drawn above the rest of the list while dragged.
                                .zIndex(if (widgetDragId == widget.id) 1f else 0f)
                                .tracked(itemBounds, WidgetBoundsKeys.widget(widget.id)) {
                                    if (widgetDragId == widget.id) draggedWidgetTop = it.top
                                },
                            // Only the widget counts as occupied: beside a narrow widget is empty
                            // space, where a long press opens the home screen menu.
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
                            val menuKey = "divider:$dividerId"
                            // Not draggable (sections are in alphabetical order, so moving the
                            // gap would only confuse): a long press shows the home screen menu.
                            DividerRow(
                                gestures = Modifier.longPress(
                                    key = dividerId,
                                    onLongPress = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        fingerDown = true
                                        openMenu = menuKey
                                    },
                                    onEnd = { fingerDown = false },
                                ),
                                // An app hovering over it to start a new section here.
                                active = drag.hovered == DropTarget.NewSection(dividerId),
                                modifier = Modifier
                                    .animateItem()
                                    .dropTarget(drag, DropTarget.NewSection(dividerId))
                                    .tracked(itemBounds, WidgetBoundsKeys.divider(dividerId))
                                    .occupies(occupied, menuKey),
                                menuOpen = openMenu == menuKey,
                                onDismissMenu = { openMenu = null },
                                // A new widget goes right here, between the two sections.
                                menu = { homeMenu(WidgetSlot.beforeDivider(dividerId)) { openMenu = null } },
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
                        val menuKey = "app:" + app.key
                        ListRow(
                            title = app.label,
                            style = wallpaperStyle,
                            onClick = { launchApp(context, app) },
                            gestures = Modifier.longPressDrag(
                                key = app.key,
                                onLongPress = {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    drag.start(app, it, sectionTarget)
                                    fingerDown = true
                                    openMenu = menuKey
                                },
                                onDrag = {
                                    drag.move(it)
                                    // Moving turns the hold into a drag: the menu goes away.
                                    if (drag.moved && openMenu == menuKey) openMenu = null
                                },
                                onRelease = {
                                    // Dragged: drop it. Held still: the menu stays open.
                                    fingerDown = false
                                    drag.finish()?.let { (dropped, target) -> onDrop(dropped, target) }
                                },
                                onCancel = {
                                    fingerDown = false
                                    drag.cancel()
                                    if (openMenu == menuKey) openMenu = null
                                },
                            ),
                            menuOpen = openMenu == menuKey,
                            onDismissMenu = { openMenu = null },
                            menu = {
                                AppMenuItems(app, closeMenu = { openMenu = null }) {
                                    MenuItem(R.string.hide_app) { openMenu = null; actions.setHidden(app, true) }
                                }
                            },
                            leading = { AppIcon(app) },
                            // Highlighted when another app hovers over it; held, it shrinks and fades a little.
                            highlighted = drag.hovered == DropTarget.App(app.key),
                            pressed = isDragged && !drag.moved,
                            dimmed = isDragged && drag.moved,
                            modifier = Modifier
                                .animateItem()
                                .dropTarget(drag, DropTarget.App(app.key), edge = sectionTarget)
                                .occupies(occupied, menuKey),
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
                    val menuKey = "group:" + group.id
                    ListRow(
                        title = group.name,
                        style = wallpaperStyle,
                        onClick = {
                            folderAnchorY = drag.boundsOf(DropTarget.Group(group.id))?.center?.y
                            openFolder = group.id
                        },
                        gestures = Modifier.longPress(
                            key = group.id,
                            onLongPress = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                fingerDown = true
                                openMenu = menuKey
                            },
                            onEnd = { fingerDown = false },
                        ),
                        menuOpen = openMenu == menuKey,
                        onDismissMenu = { openMenu = null },
                        menu = {
                            MenuItem(R.string.rename) {
                                openMenu = null
                                nameDialog = NameDialog.Rename(group.id, group.name)
                            }
                            MenuItem(R.string.ungroup) { openMenu = null; actions.ungroup(group.id) }
                        },
                        leading = { FolderIcon(section.apps) },
                        highlighted = drag.hovered == DropTarget.Group(group.id),
                        pressed = fingerDown && openMenu == menuKey,
                        modifier = Modifier.animateItem().dropTarget(drag, DropTarget.Group(group.id)).occupies(occupied, menuKey),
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

            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = RowHorizontalPadding - FabNudge, bottom = 24.dp - FabNudge),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.End,
            ) {
                // Each button only appears when its app exists; that app is then left out of the list.
                // With "Colored icons", the camera and wallet apps' own icons, in their colours.
                val useColoredIcons = LocalColoredIcons.current
                sections.buttons.walletPackage?.let { wallet ->
                    // Google Wallet's own icon if it's the wallet app, otherwise Sonet's wallet icon.
                    val colored = sections.buttons.walletColoredIcon?.takeIf { useColoredIcons }
                    val icon = (colored ?: sections.buttons.walletIcon)?.let { remember(it) { BitmapPainter(it) } }
                        ?: painterResource(R.drawable.ic_wallet)
                    RoundButton(icon, stringResource(R.string.open_wallet), colored = colored != null, darkText = contrast.darkText, glow = scrim, Modifier.homeContent(folderShown, homeFade)) { openWallet(context, wallet) }
                }
                if (sections.buttons.cameraPackage != null) {
                    val colored = sections.buttons.cameraColoredIcon?.takeIf { useColoredIcons }
                    val icon = colored?.let { remember(it) { BitmapPainter(it) } } ?: painterResource(R.drawable.ic_camera)
                    RoundButton(icon, stringResource(R.string.open_camera), colored = colored != null, darkText = contrast.darkText, glow = scrim, Modifier.homeContent(folderShown, homeFade)) { openCamera(context) }
                }
            }

            // Long press on empty space: the home screen menu, where the finger is. A new widget
            // goes at the bottom if the press was below the apps, otherwise at the top.
            emptySpaceMenuAt?.let { at ->
                Box(Modifier.offset { IntOffset(at.x.roundToInt(), at.y.roundToInt()) }) {
                    LongPressMenu(expanded = true, onDismiss = { emptySpaceMenuAt = null }) {
                        homeMenu(emptySpaceWidgetSlot(at.y)) { emptySpaceMenuAt = null }
                    }
                }
            }

            // Drawn in this window (not as a dialog), so an app can be dragged out of it
            // straight into the list.
            FolderPopupHost(
                sections = sections,
                openFolder = openFolder,
                anchorY = folderAnchorY,
                style = wallpaperStyle,
                onClose = { openFolder = null },
                actions = actions,
                drag = drag,
                onDropOut = ::onDropFromFolder,
            )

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
        }
    }

    widgetPickerSlot?.let { slot ->
        WidgetPickerSheet(
            host = widgetHost,
            onPick = { widgetPickerSlot = null; onAddWidget(it, slot) },
            onDismiss = { widgetPickerSlot = null },
        )
    }

    if (showPreferences) {
        LauncherPreferencesSheet(
            appListStyle = appListStyle,
            onAppListStyleChange = actions::setAppListStyle,
            strongOverlay = strongOverlay,
            onStrongOverlayChange = actions::setStrongOverlay,
            hideStatusBar = hideStatusBar,
            onHideStatusBarChange = actions::setHideStatusBar,
            coloredIcons = coloredIcons,
            onColoredIconsChange = actions::setColoredIcons,
            darkStatusBarIcons = contrast.darkText,
            onChangeWallpaper = { openWallpaperSettings(context) },
            onChangeFontSize = { openFontSizeSettings(context) },
            onDismiss = { showPreferences = false },
        )
    }

    when (val dialog = nameDialog) {
        is NameDialog.Create -> GroupNameDialog(
            title = stringResource(R.string.new_group_title),
            initialName = "",
            onConfirm = { name -> nameDialog = null; actions.createGroup(name, dialog.apps) },
            onDismiss = { nameDialog = null },
        )
        is NameDialog.Rename -> GroupNameDialog(
            title = stringResource(R.string.rename_group_title),
            initialName = dialog.currentName,
            onConfirm = { name -> nameDialog = null; actions.renameGroup(dialog.groupId, name) },
            onDismiss = { nameDialog = null },
        )
        null -> Unit
    }
}

/** Shows the open group (or the hidden apps) as a popup; closes itself if the folder disappears (e.g. emptied). */
@Composable
private fun FolderPopupHost(
    sections: AppSections,
    openFolder: String?,
    anchorY: Float?,
    style: RowStyle,
    onClose: () -> Unit,
    actions: LauncherActions,
    drag: DragState,
    onDropOut: (app: AppEntry, groupId: String, target: DropTarget?) -> Unit,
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

    var openMenu by remember(folderId) { mutableStateOf<String?>(null) }
    var fingerDown by remember { mutableStateOf(false) }
    var panel by remember { mutableStateOf(Rect.Zero) }
    // Where the held app was pressed, and whether it has been dragged out of the panel.
    var pressedAt by remember { mutableStateOf(Offset.Zero) }
    var draggedOut by remember(folderId) { mutableStateOf(false) }
    // The app being held, where the finger is, and whether it has moved far enough to count
    // as a drag: shown straight away, before the app leaves the panel.
    var heldApp by remember(folderId) { mutableStateOf<AppEntry?>(null) }
    var fingerAt by remember { mutableStateOf(Offset.Zero) }
    var movedInside by remember(folderId) { mutableStateOf(false) }
    val menuCloseDistance = with(density) { 16.dp.toPx() }
    val outMargin = with(density) { DragOutMargin.toPx() }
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
    FolderPopup(
        title = if (isHidden) stringResource(R.string.hidden_apps) else group!!.group.name,
        anchorY = anchorY,
        apps = apps,
        onDismiss = onClose,
        hidden = draggedOut,
        onBounds = { panel = it },
    ) { app ->
        CompositionLocalProvider(LocalMenuFingerDown provides fingerDown) {
            ListRow(
                title = app.label,
                style = style,
                onClick = { onClose(); launchApp(context, app) },
                gestures = if (group == null) {
                    Modifier.longPress(
                        key = app.key,
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            fingerDown = true
                            openMenu = app.key
                        },
                        onEnd = { fingerDown = false },
                    )
                } else {
                    // Hold for the menu; drag clearly out of the panel to take the app out of
                    // the folder. The panel then fades away and the drag carries on in the
                    // main list, dropping just as a main-list app would.
                    Modifier.longPressDrag(
                        key = app.key,
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            fingerDown = true
                            openMenu = app.key
                            pressedAt = it
                            fingerAt = it
                            heldApp = app
                            movedInside = false
                        },
                        onDrag = {
                            fingerAt = it
                            if (!draggedOut) {
                                if (!movedInside && (it - pressedAt).getDistance() > menuCloseDistance) {
                                    movedInside = true
                                    if (openMenu == app.key) openMenu = null
                                }
                                if (!panel.inflate(outMargin).contains(it)) {
                                    draggedOut = true
                                    openMenu = null
                                    haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
                                    drag.start(app, pressedAt, section = null)
                                }
                            }
                            if (draggedOut) drag.move(it)
                        },
                        onRelease = {
                            fingerDown = false
                            heldApp = null
                            movedInside = false
                            if (draggedOut) {
                                val dropped = drag.finish()
                                draggedOut = false
                                onClose()
                                dropped?.let { (dropped, target) -> onDropOut(dropped, group.group.id, target) }
                            }
                        },
                        onCancel = {
                            fingerDown = false
                            heldApp = null
                            movedInside = false
                            if (draggedOut) drag.cancel()
                            draggedOut = false
                            if (openMenu == app.key) openMenu = null
                        },
                    )
                },
                menuOpen = openMenu == app.key,
                onDismissMenu = { openMenu = null },
                menu = {
                    AppMenuItems(app, closeMenu = { openMenu = null }) {
                        if (isHidden) {
                            MenuItem(R.string.unhide_app) { openMenu = null; actions.setHidden(app, false) }
                        } else {
                            MenuItem(R.string.hide_app) { openMenu = null; actions.setHidden(app, true) }
                        }
                    }
                },
                leading = { AppIcon(app) },
                // Like the main list: shrinks and fades a little while held, fades more once dragged.
                pressed = heldApp?.key == app.key && !movedInside,
                dimmed = heldApp?.key == app.key && movedInside,
                horizontalPadding = 16.dp,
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

@Composable
private fun MenuItem(label: Int, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(stringResource(label), style = MenuItemTextStyle) },
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
    )
}

/** An app's long-press menu: App info, then [hideItem] (hide or unhide), then Uninstall. */
@Composable
private fun AppMenuItems(app: AppEntry, closeMenu: () -> Unit, hideItem: @Composable () -> Unit) {
    val context = LocalContext.current
    MenuItem(R.string.app_info) { closeMenu(); openAppInfo(context, app) }
    hideItem()
    if (app.canUninstall) {
        MenuItem(R.string.uninstall) { closeMenu(); uninstallApp(context, app) }
    }
}

/**
 * A floating button over the wallpaper: a filled circle in Quick Settings' colours (flipped on
 * light wallpapers, see [darkText]) around the icon. With "Shadow" on, a soft [glow] of the
 * overlay's tint sits behind it (clear when the setting is off).
 */
@Composable
private fun RoundButton(
    icon: Painter,
    description: String,
    // An app's own coloured icon, drawn as it is rather than in the button's icon colour.
    colored: Boolean,
    darkText: Boolean,
    glow: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        // [modifier] first, so a scale in it (see homeContent) shrinks the button and its glow
        // together, towards the button's own centre.
        modifier = modifier
            .wallpaperGlow(glow, RoundButtonSize * 0.85f)
            .size(RoundButtonSize),
        shape = CircleShape,
        // The colours of an enabled tile in Quick Settings: pale with a deep icon. Flipped where
        // the list's text is dark (on a light wallpaper), so the button stands out there too.
        color = colorResource(if (darkText) android.R.color.system_accent1_900 else android.R.color.system_accent1_100),
        contentColor = colorResource(if (darkText) android.R.color.system_accent1_100 else android.R.color.system_accent1_900),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = description,
                modifier = Modifier.size(30.dp),
                tint = if (colored) Color.Unspecified else LocalContentColor.current,
            )
        }
    }
}

// A little larger than a standard 56dp floating button.
private val RoundButtonSize = 60.dp
