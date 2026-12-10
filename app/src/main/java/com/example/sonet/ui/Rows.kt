package com.example.sonet.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.example.sonet.data.AppEntry
import com.example.sonet.data.AppRepository

val IconSize = AppRepository.ICON_SIZE_DP.dp
val RowHorizontalPadding = 32.dp

/**
 * App names are larger than Material's bodyLarge (16sp) so they read comfortably at a glance:
 * largest in the main list, a bit smaller in folder popups. Sizes are in sp, so the OS
 * font-size setting still scales them.
 */
private val MainListTitleSize = 24.sp
private val PopupTitleSize = 20.sp

@Composable
private fun rowTitleStyle(size: TextUnit) =
    MaterialTheme.typography.bodyLarge.copy(fontSize = size, lineHeight = size * 1.3f)

/**
 * Text colors and size for a row: on the wallpaper (the main list) they come from
 * [WallpaperContrast], in popups from the theme.
 */
@Immutable
data class RowStyle(val text: Color, val secondaryText: Color, val shadow: Shadow?, val titleSize: TextUnit)

fun WallpaperContrast.rowStyle() = RowStyle(text, secondaryText, textShadow, MainListTitleSize)

@Composable
fun surfaceRowStyle() = RowStyle(
    text = MaterialTheme.colorScheme.onSurface,
    secondaryText = MaterialTheme.colorScheme.onSurfaceVariant,
    shadow = null,
    titleSize = PopupTitleSize,
)

/**
 * One line in a list: [leading] icon, [title]. [gestures] goes *after* the
 * click handler so a long press can stop the tap from firing. [menu] is the long-press menu.
 */
@Composable
fun ListRow(
    title: String,
    style: RowStyle,
    onClick: () -> Unit,
    gestures: Modifier,
    menuOpen: Boolean,
    onDismissMenu: () -> Unit,
    menu: @Composable ColumnScope.() -> Unit,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    dimmed: Boolean = false,
    horizontalPadding: Dp = RowHorizontalPadding,
) {
    val highlight = when {
        highlighted -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    Box(modifier.padding(horizontal = 8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(highlight)
                .clickable(onClick = onClick)
                .then(gestures)
                .padding(horizontal = horizontalPadding - 8.dp, vertical = 10.dp)
                .alpha(if (dimmed) 0.35f else 1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CompositionLocalProvider(LocalIconTint provides style.text) { leading() }
            Spacer(Modifier.width(16.dp))
            Text(
                text = title,
                style = rowTitleStyle(style.titleSize).copy(shadow = style.shadow),
                color = style.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
        LongPressMenu(expanded = menuOpen, onDismiss = onDismissMenu, content = menu)
    }
}

/**
 * True while the finger that opened a long-press menu is still down. The menu opens as soon
 * as the press is recognised, but mustn't take focus until the finger lifts: a focusable
 * popup window appearing mid-gesture stops touch events reaching the main window (and has
 * led to an ANR). Once the finger is up the menu becomes focusable, so Back and taps
 * outside close it as usual.
 */
val LocalMenuFingerDown = compositionLocalOf { false }

/** The long-press menu used throughout: rows, dividers and empty space. */
@Composable
fun LongPressMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(16.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        properties = PopupProperties(focusable = !LocalMenuFingerDown.current),
        content = content,
    )
}

/** Slightly taller than the gap before the folders, so sections read as clearly separate. */
val DividerHeight = 32.dp

/**
 * Blank space of [height] between parts of the list. While an app is dragged over it
 * ([active]), a line shows where its new section would start.
 */
@Composable
fun GapRow(height: Dp, active: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
        if (active) SectionLine()
    }
}

/**
 * Takes no space at the end of the list; while an app is dragged into the empty space below
 * the last app ([active]), shows a line there where its new section would start.
 */
@Composable
fun EndGapRow(active: Boolean, lineOffset: Dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(0.dp)) {
        if (active) {
            Box(
                Modifier.fillMaxWidth().requiredHeight(lineOffset * 2).offset(y = lineOffset),
                contentAlignment = Alignment.Center,
            ) { SectionLine() }
        }
    }
}

@Composable
private fun SectionLine() {
    Box(
        Modifier
            .padding(horizontal = RowHorizontalPadding)
            .fillMaxWidth()
            .height(2.dp)
            .background(MaterialTheme.colorScheme.primary, CircleShape)
    )
}

/**
 * The empty space between sections of the main list, with its long-press [menu]. It's blank
 * unless [active] (being dragged) or its menu is open; then an accent line shows what's held.
 */
@Composable
fun DividerRow(
    gestures: Modifier,
    active: Boolean,
    menuOpen: Boolean,
    onDismissMenu: () -> Unit,
    menu: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(DividerHeight)
            .then(gestures),
        contentAlignment = Alignment.Center,
    ) {
        if (active || menuOpen) SectionLine()
        LongPressMenu(expanded = menuOpen, onDismiss = onDismissMenu, content = menu)
    }
}

@Composable
fun AppIcon(app: AppEntry, size: Dp = IconSize) {
    // Icons are one-color glyphs that take the color of the text next to them.
    val tint = LocalIconTint.current.takeOrElse { MaterialTheme.colorScheme.onSurface }
    Image(
        bitmap = app.icon,
        contentDescription = null,
        modifier = Modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}

/** Color for monochrome app icons; rows set it to their text color. */
val LocalIconTint = compositionLocalOf { Color.Unspecified }

/** A folder-style tile showing up to four of the folder's icons in a 2×2 grid. */
@Composable
fun FolderIcon(apps: List<AppEntry>) {
    val mini = (IconSize - 8.dp) / 2
    Box(
        Modifier
            .size(IconSize)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(3.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            apps.take(4).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    CompositionLocalProvider(LocalIconTint provides MaterialTheme.colorScheme.onSecondaryContainer) {
                        row.forEach { AppIcon(it, mini) }
                    }
                }
            }
        }
    }
}
