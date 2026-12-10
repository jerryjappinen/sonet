package com.lateralnord.sonetlauncher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.runtime.SideEffect
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.AppEntry

private const val ScrimAlpha = 0.5f

/**
 * A group opened as a popup over the home screen. [row] draws each app.
 *
 * Drawn inside the home screen's own window rather than as a dialog, so an app dragged out of
 * it can carry on into the main list in the same gesture. [hidden] fades it out (while such a
 * drag is under way) but keeps it composed, since the row being dragged owns the gesture.
 * [onBounds] reports where the panel is on screen.
 */
@Composable
fun FolderPopup(
    title: String,
    apps: List<AppEntry>,
    onDismiss: () -> Unit,
    hidden: Boolean = false,
    onBounds: (Rect) -> Unit = {},
    row: @Composable (AppEntry) -> Unit,
) {
    var panel by remember { mutableStateOf(Rect.Zero) }
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(durationMillis = 160)) }
    val visible by animateFloatAsState(if (hidden) 0f else 1f, tween(durationMillis = 150), label = "folder")
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = appear.value * visible }
            .background(Color.Black.copy(alpha = ScrimAlpha))
            // Taps outside the panel close it; the panel itself sits on top and blocks the list.
            .pointerInput(Unit) { detectTapGestures { if (it !in panel) onDismiss() } },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            // The same as the bottom sheets (widget picker, Launcher preferences) use by default.
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier
                .padding(horizontal = 44.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .graphicsLayer {
                    val scale = 0.92f + 0.08f * appear.value
                    scaleX = scale
                    scaleY = scale
                }
                .onGloballyPositioned { panel = it.boundsInRoot(); onBounds(panel) },
        ) {
            // Just the apps, no visible title (it's kept for screen readers). The padding is part
            // of the list, so scrolled rows run all the way to the panel's rounded edges.
            Column(Modifier.semantics { paneTitle = title }) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 560.dp),
                    contentPadding = PaddingValues(vertical = 16.dp),
                ) {
                    items(apps, key = { it.key }) { row(it) }
                }
            }
        }
    }
}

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
 * Launcher preferences, from the home screen's long-press menu: a bottom sheet only as tall as
 * its contents, with no dimming behind it, so each choice shows on the home screen right away.
 * Choices apply (and are saved) as soon as they're picked. Swiping the sheet down, tapping the
 * home screen above it, or Back closes it.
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
    // Whether the home screen's text is dark (a light wallpaper): the status bar icons match it.
    darkStatusBarIcons: Boolean,
    // Open the system's own settings for these.
    onChangeWallpaper: () -> Unit,
    onChangeFontSize: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        scrimColor = Color.Transparent,
    ) {
        // The sheet has a window of its own, which shows the status bar unless told otherwise:
        // follow "Hide status bar" here too, so the change shows while the sheet is open.
        val view = LocalView.current
        // That window also colours the status bar icons by the system's dark mode; above this
        // sheet they sit on the wallpaper, so they follow the home screen's text instead. Set
        // after every update, since the sheet resets it when it updates.
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkStatusBarIcons
        }
        LaunchedEffect(hideStatusBar) {
            val window = (view.parent as? DialogWindowProvider)?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (hideStatusBar) controller.hide(WindowInsetsCompat.Type.statusBars())
            else controller.show(WindowInsetsCompat.Type.statusBars())
        }
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
            // App list style: one button per style, side by side, each showing its layout.
            Row(
                Modifier.selectableGroup().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppListStyle.entries.forEach { style ->
                    StyleButton(
                        icon = style.icon,
                        label = stringResource(style.label),
                        selected = style == appListStyle,
                        onClick = { onAppListStyleChange(style) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            SwitchRow(
                label = stringResource(R.string.strong_overlay),
                checked = strongOverlay,
                onCheckedChange = onStrongOverlayChange,
            )
            SwitchRow(
                label = stringResource(R.string.hide_status_bar),
                checked = hideStatusBar,
                onCheckedChange = onHideStatusBarChange,
            )
            // Shortcuts to the system settings that change how the home screen looks.
            Spacer(Modifier.height(16.dp))
            LinkRow(stringResource(R.string.change_wallpaper), onChangeWallpaper)
            LinkRow(stringResource(R.string.change_font_size), onChangeFontSize)
        }
    }
}

private val AppListStyle.icon: Int
    get() = when (this) {
        AppListStyle.LeftWithIcons -> R.drawable.ic_list_left_with_icons
        AppListStyle.Left -> R.drawable.ic_list_left
        AppListStyle.Centered -> R.drawable.ic_list_centered
    }

/**
 * One choice of several, as a button with an icon (and [label] for screen readers): filled in
 * the accent colour when [selected], plain otherwise.
 */
@Composable
private fun StyleButton(icon: Int, label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) colors.secondaryContainer else colors.surfaceContainerHighest, label = "styleButton")
    val content by animateColorAsState(if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant, label = "styleButtonIcon")
    Box(
        modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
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

/** A label that opens something elsewhere (a system settings screen); the whole row is the touch target. */
@Composable
private fun LinkRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

/** A label with a switch at the end; the whole row is the touch target. */
@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(16.dp))
        // The row handles the toggle, so the switch itself doesn't need to.
        Switch(checked = checked, onCheckedChange = null)
    }
}
