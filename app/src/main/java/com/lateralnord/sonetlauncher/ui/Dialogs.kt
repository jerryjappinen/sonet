package com.lateralnord.sonetlauncher.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.appwidget.AppWidgetProviderInfo
import com.lateralnord.sonetlauncher.system.WidgetHost
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import com.lateralnord.sonetlauncher.data.AppListStyle
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.ui.theme.popupContainer
import com.lateralnord.sonetlauncher.data.AppEntry

/**
 * A group (or the hidden apps) opened over the home screen. Not a panel: the apps sit straight
 * on the wallpaper, in a column narrower than the home screen's list. The home screen's own
 * content fades away behind it (see LauncherScreen). [row] draws each app.
 *
 * The apps appear around [anchorY] (where the folder's row was on screen; mid-screen if null),
 * moved up or down as needed to stay on screen. A list too long for the screen fills its whole
 * height instead, scrolled to the top so the first app shows.
 *
 * Drawn inside the home screen's own window rather than as a dialog, so an app dragged out of
 * it can carry on into the main list in the same gesture. Screen readers still treat it as a
 * pane of its own ([title]), and the home screen behind it is hidden from them while it's open.
 * [hidden] fades it out (while such a drag is under way) but keeps it composed, since the row
 * being dragged owns the gesture. [onBounds] reports where the apps are on screen: a tap
 * anywhere else closes it. [modifier] is for all of the screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FolderPopup(
    title: String,
    anchorY: Float?,
    apps: List<AppEntry>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    hidden: Boolean = false,
    onBounds: (Rect) -> Unit = {},
    row: @Composable (AppEntry) -> Unit,
) {
    // Where each row on screen is, and the area they cover together.
    val rowBounds = remember { mutableStateMapOf<String, Rect>() }
    val rowsArea by remember {
        derivedStateOf {
            val rects = rowBounds.values.filter { !it.isEmpty }
            if (rects.isEmpty()) Rect.Zero
            else Rect(rects.minOf { it.left }, rects.minOf { it.top }, rects.maxOf { it.right }, rects.maxOf { it.bottom })
        }
    }
    LaunchedEffect(rowsArea) { onBounds(rowsArea) }
    val visible by animateFloatAsState(if (hidden) 0f else 1f, tween(durationMillis = 150), label = "folder")
    val statusBar = WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()
    val navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = visible }
            // The rows take their own taps; anywhere else closes it.
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .then(modifier)
            .semantics { paneTitle = title },
        contentAlignment = Alignment.Center,
    ) {
        LazyColumn(
            modifier = Modifier
                // As tall as its apps (up to the whole screen), placed around the anchor.
                .layout { measurable, constraints ->
                    val list = measurable.measure(constraints.copy(minHeight = 0))
                    val space = constraints.maxHeight
                    val y = when {
                        list.height >= space -> 0
                        anchorY == null -> (space - list.height) / 2
                        else -> (anchorY - list.height / 2f).roundToInt().coerceIn(0, space - list.height)
                    }
                    layout(list.width, space) { list.place(0, y) }
                }
                .padding(horizontal = FolderSideMargin)
                .widthIn(max = FolderMaxWidth)
                .fillMaxWidth(),
            // Room for the system bars: a short list never goes under them, and a long one
            // scrolls under them but starts and ends clear of them.
            contentPadding = PaddingValues(top = statusBar + 24.dp, bottom = navigationBar + 24.dp),
        ) {
            items(apps, key = { it.key }) { app ->
                Box(Modifier.onGloballyPositioned { rowBounds[app.key] = it.boundsInRoot() }) { row(app) }
                DisposableEffect(app.key) { onDispose { rowBounds.remove(app.key) } }
            }
        }
    }
}

/** An open folder's column is this much in from each side, and no wider than [FolderMaxWidth]. */
private val FolderSideMargin = 40.dp
private val FolderMaxWidth = 440.dp

/** Asks for a group name; used both when creating and renaming a group. */
@Composable
fun GroupNameDialog(
    title: String,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember {
        mutableStateOf(TextFieldValue(initialName, selection = TextRange(0, initialName.length)))
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val valid = value.text.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.popupContainer,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text(stringResource(R.string.group_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(value.text) }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.text) }, enabled = valid) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

/**
 * What to do with [app], just dropped on the trash: hide it (or, if it's [hidden], bring it back)
 * or uninstall it. If it can't be uninstalled, a note at the bottom says so, and the system's App
 * info, which may have more to offer, such as disabling it, takes the place of uninstalling.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashDialog(
    app: AppEntry,
    hidden: Boolean,
    onToggleHidden: () -> Unit,
    onUninstall: () -> Unit,
    onAppInfo: () -> Unit,
    onDismiss: () -> Unit,
) {
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = AlertDialogDefaults.shape, color = MaterialTheme.colorScheme.popupContainer) {
            Column(Modifier.padding(top = 24.dp, bottom = 12.dp)) {
                Text(
                    app.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = AlertDialogDefaults.titleContentColor,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp).semantics { heading() },
                )
                DialogOption(if (hidden) R.string.unhide_app else R.string.hide_app, onToggleHidden)
                if (app.canUninstall) {
                    DialogOption(R.string.uninstall, onUninstall)
                } else {
                    DialogOption(R.string.app_info, onAppInfo)
                    Text(
                        stringResource(R.string.cannot_uninstall),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}

/** One of the choices in a dialog, across its whole width. */
@Composable
private fun DialogOption(label: Int, onClick: () -> Unit) {
    Text(
        stringResource(label),
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 13.dp),
    )
}

/**
 * The home screen's sheet, from a long press on empty space: widgets to add, then the launcher
 * preferences. A bottom sheet that first opens part way, to halfway down the style buttons, and
 * opens fully when dragged up. No dimming behind it, so each
 * choice shows on the home screen right away. Choices apply (and are saved) as soon as they're
 * picked. Picking a widget, or Hidden apps, slides the sheet away first. Swiping the sheet
 * down, tapping the home screen above it, or Back closes it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LauncherPreferencesSheet(
    appListStyle: AppListStyle,
    onAppListStyleChange: (AppListStyle) -> Unit,
    strongOverlay: Boolean,
    onStrongOverlayChange: (Boolean) -> Unit,
    hideStatusBar: Boolean,
    onHideStatusBarChange: (Boolean) -> Unit,
    // Only shown with "Left with icons", the one style that shows icons.
    coloredIcons: Boolean,
    onColoredIconsChange: (Boolean) -> Unit,
    notificationDots: Boolean,
    onNotificationDotsChange: (Boolean) -> Unit,
    // Open the system's own settings for these.
    onChangeWallpaper: () -> Unit,
    onChangeFontSize: () -> Unit,
    widgetHost: WidgetHost,
    onPickWidget: (AppWidgetProviderInfo) -> Unit,
    // Null when no apps are hidden: then there's no Hidden apps pill.
    onShowHiddenApps: (() -> Unit)?,
    onDismiss: () -> Unit,
    // Opens fully straight away.
    startExpanded: Boolean = false,
    // See [PeekingSheet].
    onOpenness: (Float) -> Unit = {},
) {
    PeekingSheet(
        onDismiss = onDismiss,
        startExpanded = startExpanded,
        onOpenness = onOpenness,
        shape = RoundedCornerShape(topStart = SheetCornerRadius, topEnd = SheetCornerRadius),
    ) {
        // Widgets first, in rows that scroll sideways to the sheet's edges, set apart from the
        // preferences below.
        Spacer(Modifier.height(SheetTopGap))
        WidgetShelf(
            host = widgetHost,
            onPick = { info -> closeThen { onPickWidget(info) } },
            contentPadding = PaddingValues(horizontal = SheetMargin - WidgetShelfInset),
        )
        Spacer(Modifier.height(WidgetsGap))
        // Part way open, a single "more" pill stands in for the preferences: tapping it, or
        // dragging the sheet up, opens the sheet fully and shows them. They're laid out all the
        // same (unseen), so the sheet knows how tall it is when fully open.
        val optionsShown by animateFloatAsState(if (expanded) 1f else 0f, label = "options")
        Box {
            Column(
                Modifier
                    .padding(start = SheetMargin, end = SheetMargin, bottom = SheetBottomGap)
                    .graphicsLayer { alpha = optionsShown }
                    // Out of reach while the "more" pill stands in for them.
                    .then(if (expanded) Modifier else Modifier.clearAndSetSemantics {}),
            ) {
                // App list style: one round button per style, side by side and centred, each
                // showing its layout. The pills below are as far from them as they are apart.
                Row(
                    Modifier.fillMaxWidth().selectableGroup().padding(vertical = OptionGap),
                    horizontalArrangement = Arrangement.spacedBy(OptionGap, Alignment.CenterHorizontally),
                ) {
                    AppListStyle.entries.forEach { style ->
                        StyleButton(
                            icon = style.icon,
                            label = stringResource(style.label),
                            selected = style == appListStyle,
                            onClick = { onAppListStyleChange(style) },
                        )
                    }
                }
                // On/off settings and shortcuts side by side and centred, wrapping onto more lines
                // if they don't fit.
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(PillGap, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(OptionGap),
                ) {
                    // On (the default) shows the status bar; saved the other way round, as "hide".
                    PillToggle(
                        label = stringResource(R.string.status_bar),
                        checked = !hideStatusBar,
                        onCheckedChange = { onHideStatusBarChange(!it) },
                    )
                    // Always there, so the pills don't move about when the style changes. Off with
                    // a style without icons (the setting is kept for when icons come back), and
                    // turning it on then switches to "Left with icons" too.
                    PillToggle(
                        label = stringResource(R.string.colored_icons),
                        checked = coloredIcons && appListStyle.showsIcons,
                        onCheckedChange = { on ->
                            if (on && !appListStyle.showsIcons) onAppListStyleChange(AppListStyle.LeftWithIcons)
                            onColoredIconsChange(on)
                        },
                    )
                    PillToggle(
                        label = stringResource(R.string.strong_overlay),
                        checked = strongOverlay,
                        onCheckedChange = onStrongOverlayChange,
                    )
                    // Turning it on opens Android's settings first if Sonet has no access to
                    // notifications; it shows as on once it has.
                    PillToggle(
                        label = stringResource(R.string.notification_dots),
                        checked = notificationDots,
                        onCheckedChange = onNotificationDotsChange,
                    )
                    // Elsewhere: the system settings that change how the home screen looks.
                    // Pills like the settings (never "on").
                    PillButton(stringResource(R.string.change_wallpaper), onClick = onChangeWallpaper)
                    PillButton(stringResource(R.string.change_font_size), onClick = onChangeFontSize)
                }
                // The hidden apps, without a background: always on a line of its own below the others, however those wrap.
                onShowHiddenApps?.let { show ->
                    Box(Modifier.fillMaxWidth().padding(top = OptionGap), contentAlignment = Alignment.Center) {
                        PillButton(stringResource(R.string.hidden_apps), plain = true) { closeThen(show) }
                    }
                }
            }
            if (optionsShown < 1f) {
                // Above the options, so they can't be touched while unseen.
                Box(Modifier.matchParentSize().pointerInput(Unit) {})
                MorePill(
                    onClick = ::expand,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = OptionGap)
                        // The sheet first opens to just below this.
                        .peekUpTo(space = SheetBottomGap)
                        .graphicsLayer { alpha = 1f - optionsShown },
                )
            }
        }
    }
}

private val SheetMargin = 24.dp
private val SheetBottomGap = 24.dp
private val SheetCornerRadius = 44.dp
// Each widget's preview has this much space round it in its cell: the shelf starts this much
// further out, so the previews themselves line up with the rest of the sheet.
private val WidgetShelfInset = 8.dp
// Above the widgets (where the drag handle used to be), and between them and the preferences.
private val SheetTopGap = 24.dp
private val WidgetsGap = 24.dp
/** Space between the sheet's option buttons and pills, side by side and from row to row. */
private val OptionGap = 8.dp
/** Space between pills side by side: a little tighter, as they're smaller. */
private val PillGap = 6.dp

private val AppListStyle.icon: Int
    get() = when (this) {
        AppListStyle.LeftWithIcons -> R.drawable.ic_list_left_with_icons
        AppListStyle.Left -> R.drawable.ic_list_left
        AppListStyle.Centered -> R.drawable.ic_list_centered
    }

/**
 * One choice of several, as a round button with an icon (and [label] for screen readers): filled in
 * the accent colour when [selected] (like a [PillToggle] that's on), plain otherwise.
 */
@Composable
private fun StyleButton(icon: Int, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) colors.primary else colors.surfaceContainerHighest, label = "styleButton")
    val content by animateColorAsState(if (selected) colors.onPrimary else colors.onSurfaceVariant, label = "styleButtonIcon")
    Box(
        modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(container)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, tint = content)
    }
}

private val AppListStyle.label: Int
    get() = when (this) {
        AppListStyle.LeftWithIcons -> R.string.app_list_style_left_with_icons
        AppListStyle.Left -> R.string.app_list_style_left
        AppListStyle.Centered -> R.string.app_list_style_centered
    }

/**
 * An on/off setting as a pill with its [label]: in the accent colour when on and
 * plain when off, like the [StyleButton]s. Tapping anywhere on it flips it.
 */
@Composable
private fun PillToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) = Pill(
    label = label,
    on = checked,
    interaction = Modifier.toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch),
)

/**
 * Opens something elsewhere (a system settings screen): a pill that's always "off". [plain]:
 * just the label, without a background.
 */
@Composable
private fun PillButton(label: String, plain: Boolean = false, onClick: () -> Unit) = Pill(
    label = label,
    on = false,
    plain = plain,
    interaction = Modifier.clickable(role = Role.Button, onClick = onClick),
)

/**
 * A pill with its [label]: in the accent colour when [on], plain otherwise. [interaction]
 * (its tap handling) goes inside the pill's shape, so the ripple is clipped to it.
 */
@Composable
private fun Pill(label: String, on: Boolean, interaction: Modifier, plain: Boolean = false) = Pill(on, interaction, plain) { color ->
    Text(label, style = MaterialTheme.typography.labelLarge, color = color, maxLines = 1)
}

/**
 * A pill with any [content], given the colour to draw it in. [modifier] goes inside the pill's
 * shape (for tap handling, so the ripple is clipped to it). [plain] leaves out the background.
 */
@Composable
private fun Pill(on: Boolean, modifier: Modifier = Modifier, plain: Boolean = false, content: @Composable (Color) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (on) colors.primary else colors.surfaceContainerHighest, label = "pill")
    val contentColor by animateColorAsState(if (on) colors.onPrimary else colors.onSurfaceVariant, label = "pillLabel")
    Box(
        modifier = Modifier
            .heightIn(min = 36.dp)
            .clip(CircleShape)
            .then(if (plain) Modifier else Modifier.background(container))
            .then(modifier)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        content(contentColor)
    }
}

/** A pill showing an ellipsis, as three dots, for more options. */
@Composable
private fun MorePill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val label = stringResource(R.string.more_options)
    Box(modifier) {
        Pill(
            on = false,
            modifier = Modifier
                .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
                .semantics { contentDescription = label },
        ) { color ->
            Row(horizontalArrangement = Arrangement.spacedBy(MoreDotGap)) {
                repeat(3) { Box(Modifier.size(MoreDotSize).background(color, CircleShape)) }
            }
        }
    }
}

private val MoreDotSize = 5.dp
private val MoreDotGap = 4.dp
