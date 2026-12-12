package com.lateralnord.sonetlauncher.ui

import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.ui.theme.popupContainer
import com.lateralnord.sonetlauncher.data.ProfileKind
import androidx.core.graphics.drawable.toDrawable
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import com.lateralnord.sonetlauncher.data.AppEntry
import com.lateralnord.sonetlauncher.data.AppListStyle
import com.lateralnord.sonetlauncher.data.AppRepository
import com.lateralnord.sonetlauncher.system.DottedApp
import com.lateralnord.sonetlauncher.system.dotKey

val IconSize = AppRepository.ICON_SIZE_DP.dp
val RowHorizontalPadding = 32.dp

/**
 * The app list style from Launcher preferences, for every list row: the main list and folder
 * popups. Only "Left with icons" shows icons; "Left" gets wider side margins, "Centered" centres
 * the names. The floating buttons don't use it.
 */
val LocalAppListStyle = compositionLocalOf { AppListStyle.LeftWithIcons }

val AppListStyle.showsIcons: Boolean get() = this == AppListStyle.LeftWithIcons

/** Extra side margin for the "Left" style, which has no icons. */
private val LeftStyleExtraMargin = 12.dp

/** Side margin of list content (rows and section lines) for [style]. */
internal fun sideMargin(base: Dp, style: AppListStyle): Dp =
    if (style == AppListStyle.Left) base + LeftStyleExtraMargin else base

/**
 * App names are larger than Material's bodyLarge (16sp) so they read comfortably at a glance:
 * largest in the main list, a bit smaller in folder popups. Sizes are in sp, so the OS
 * font-size setting still scales them.
 */
private val MainListTitleSize = 24.sp
private val PopupTitleSize = 20.sp

/**
 * Row title text. Without icons ("Left" and "Centered"), names are a little larger, since
 * they carry the row on their own. Sizes are in sp, so the system font size still applies.
 */
@Composable
private fun rowTitleStyle(size: TextUnit): TextStyle {
    val scaled = if (LocalAppListStyle.current.showsIcons) size else size * NoIconTitleScale
    return MaterialTheme.typography.bodyLarge.copy(fontSize = scaled, lineHeight = scaled * 1.3f)
}

/** How much larger row titles are in the list styles without icons. */
private const val NoIconTitleScale = 1.15f

/**
 * Text colors and size for a row: on the wallpaper (the main list) they come from
 * [WallpaperContrast], in popups from the theme.
 */
@Immutable
data class RowStyle(
    val text: Color,
    val secondaryText: Color,
    /** Notification dots. */
    val dot: Color,
    val titleSize: TextUnit,
    /** Behind titles on the wallpaper, with "Shadow" on; otherwise none. */
    val textShadow: Shadow? = null,
)

/** The main list's style. [textShadow] adds a soft shadow behind the titles. */
fun WallpaperContrast.rowStyle(textShadow: Shadow? = null) =
    RowStyle(text, secondaryText, dot, MainListTitleSize, textShadow)

/**
 * Rows in popups (folders): names and icons in the same accent tones as the main list, picked
 * for the theme's surface rather than the wallpaper, so they stay readable on it: pale on a dark
 * surface, deep on a light one.
 */
@Composable
fun surfaceRowStyle(): RowStyle {
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    // colorResource, not Context.getColor, so the colour updates with the theme.
    val text = colorResource(if (dark) android.R.color.system_accent1_50 else android.R.color.system_accent1_900)
    return RowStyle(
        text = text,
        secondaryText = text.copy(alpha = if (dark) 0.8f else 0.75f),
        dot = colorResource(if (dark) android.R.color.system_accent3_200 else android.R.color.system_accent3_600).asDot(),
        titleSize = PopupTitleSize,
    )
}

private const val PressedScale = 0.95f
private const val PressedAlpha = 0.7f
private const val HighlightAlpha = 0.14f
/** Room to touch after a row's title. */
private val RowEndPadding = 24.dp
/** And before its icon: less, as an icon fills the row's round end better than text does. */
private val IconStartPadding = 16.dp

/**
 * One line in a list: [leading] icon, [title]. Only those can be touched, with some room around
 * them; the rest of the line is empty space. [contentModifier] is for the part that can be
 * touched, and [modifier] for the whole line. [gestures] goes *after* the
 * click handler so a long press can stop the tap from firing. [menu] is the long-press menu,
 * if there is one.
 *
 * For screen readers and other assistive tech, which can't use the custom gestures: [longClick]
 * is the long press (opening the menu), [accessibilityActions] stand in for dragging, and
 * [onClickLabel] and [stateDescription] describe the row. None of them shows on screen.
 */
@Composable
fun ListRow(
    title: String,
    style: RowStyle,
    onClick: () -> Unit,
    gestures: Modifier,
    leading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    menuOpen: Boolean = false,
    onDismissMenu: () -> Unit = {},
    menu: (@Composable ColumnScope.() -> Unit)? = null,
    contentModifier: Modifier = Modifier,
    highlighted: Boolean = false,
    dimmed: Boolean = false,
    pressed: Boolean = false,
    horizontalPadding: Dp = RowHorizontalPadding,
    onClickLabel: String? = null,
    longClick: (() -> Unit)? = null,
    accessibilityActions: List<CustomAccessibilityAction> = emptyList(),
    stateDescription: String? = null,
    /** A notification dot at the title's top right. */
    dot: Boolean = false,
    /** Right after the title, e.g. an [AppMark]. */
    trailing: @Composable () -> Unit = {},
) {
    val longClickLabel = stringResource(R.string.a11y_show_options)
    // Held (long-pressed, not yet dragged): shrinks and fades a little rather than lighting up.
    val pressScale by animateFloatAsState(if (pressed) PressedScale else 1f, tween(120), label = "pressScale")
    val pressAlpha by animateFloatAsState(if (pressed) PressedAlpha else 1f, tween(120), label = "pressAlpha")
    // Drop-target highlight: a faint wash of the row's own text colour, so it suits both dark
    // and light text and both the wallpaper and popups.
    val highlight = if (highlighted) style.text.copy(alpha = HighlightAlpha) else Color.Transparent
    val listStyle = LocalAppListStyle.current
    val centered = listStyle == AppListStyle.Centered
    val press = rememberPressPosition()
    // The icon or title stays at the list's margin, however much of the space before it is the row's.
    val margin = sideMargin(horizontalPadding, listStyle)
    val startPadding = when {
        centered -> RowEndPadding
        listStyle.showsIcons -> minOf(IconStartPadding, margin - 8.dp)
        else -> margin - 8.dp
    }
    Box(
        modifier
            .fillMaxWidth()
            .padding(start = if (centered) 8.dp else margin - startPadding, end = 8.dp)
            .recordPress(press),
        contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
    ) {
        Row(
            modifier = contentModifier
                .clip(CircleShape)
                .background(highlight)
                // No ripple: it would stay lit for as long as a row is held. Holding shows the
                // shrink-and-fade instead, and a tap launches straight away.
                .clickable(
                    interactionSource = null,
                    indication = null,
                    onClickLabel = onClickLabel,
                    role = Role.Button,
                    onClick = onClick,
                )
                .semantics {
                    longClick?.let { onLongClick(label = longClickLabel) { it(); true } }
                    if (accessibilityActions.isNotEmpty()) customActions = accessibilityActions
                    stateDescription?.let { this.stateDescription = it }
                }
                .then(gestures)
                .padding(start = startPadding, end = RowEndPadding)
                .padding(vertical = 10.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                    alpha = if (dimmed) 0.35f else pressAlpha
                },
            horizontalArrangement = if (centered) Arrangement.Center else Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (listStyle.showsIcons) {
                CompositionLocalProvider(LocalIconTint provides style.text) { leading() }
                Spacer(Modifier.width(16.dp))
            }
            Text(
                text = title,
                style = rowTitleStyle(style.titleSize).copy(shadow = style.textShadow),
                textAlign = if (centered) TextAlign.Center else TextAlign.Start,
                color = style.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).titleDot(dot, style),
            )
            trailing()
        }
        if (menu != null) MenuAtPress(press, expanded = menuOpen, onDismiss = onDismissMenu, content = menu)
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

/** The menu from a long press on a folder's row. */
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
        containerColor = MaterialTheme.colorScheme.popupContainer,
        properties = PopupProperties(focusable = !LocalMenuFingerDown.current),
        content = content,
    )
}

/** Where the last finger went down on a row, across it, so the row's menu can open there. */
@Stable
class PressPosition {
    var x by mutableFloatStateOf(Float.NaN)
}

@Composable
fun rememberPressPosition() = remember { PressPosition() }

/**
 * Notes where each touch on this element starts, into [press]. Only watches: the touch still
 * goes on to the row's own gestures and the list's scrolling.
 */
fun Modifier.recordPress(press: PressPosition): Modifier = pointerInput(press) {
    awaitEachGesture {
        press.x = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position.x
    }
}

/**
 * A [LongPressMenu] for the row it's in (a [BoxScope]), opening where the finger pressed rather
 * than at the row's start: to the right of the finger, or to its left if there's no room.
 * Vertically it's placed against the row as a whole, below it or above it.
 */
@Composable
fun BoxScope.MenuAtPress(
    press: PressPosition,
    expanded: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.matchParentSize()) {
        Box(
            Modifier
                .fillMaxHeight()
                .offset { IntOffset(if (press.x.isNaN()) 0 else press.x.roundToInt(), 0) },
        ) {
            LongPressMenu(expanded = expanded, onDismiss = onDismiss, content = content)
        }
    }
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

/**
 * Takes no space at the start of the list; while an app is dragged into the space above the
 * first app ([active]), shows a line there where its new section would start.
 */
@Composable
fun StartGapRow(active: Boolean, lineOffset: Dp, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(0.dp)) {
        if (active) {
            Box(
                Modifier.fillMaxWidth().requiredHeight(lineOffset * 2).offset(y = -lineOffset),
                contentAlignment = Alignment.Center,
            ) { SectionLine() }
        }
    }
}

@Composable
private fun SectionLine() {
    val color = LocalSectionLineColor.current.takeOrElse { MaterialTheme.colorScheme.primary }
    Box(
        Modifier
            .padding(horizontal = sideMargin(RowHorizontalPadding, LocalAppListStyle.current))
            .fillMaxWidth()
            .height(2.dp)
            .background(color, CircleShape)
    )
}

/**
 * The empty space between sections of the main list ([gestures]: a long press opens the home
 * screen's sheet). It's blank unless [active] (an app held over it to start a section here);
 * then an accent line shows where it will go.
 */
@Composable
fun DividerRow(
    gestures: Modifier,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxWidth()
            .height(DividerHeight)
            .then(gestures),
        contentAlignment = Alignment.Center,
    ) {
        if (active) SectionLine()
    }
}

/**
 * After an app's name: a small briefcase on a work app, or a pause sign on any app that can't be
 * opened for now. Nothing on other apps.
 */
@Composable
fun AppMark(app: AppEntry, style: RowStyle) {
    val icon = when {
        app.paused -> R.drawable.ic_mark_paused
        app.profile.kind == ProfileKind.Work -> R.drawable.ic_mark_work
        else -> return
    }
    // Grows with the name, with the system's font size.
    val size = with(LocalDensity.current) { (style.titleSize * AppMarkScale).toDp() }
    Image(
        painter = painterResource(icon),
        contentDescription = null, // see appState
        modifier = Modifier.padding(start = TitleMarkGap).size(size),
        colorFilter = ColorFilter.tint(style.text),
    )
}

/** Apps with a notification dot; empty with "Notifications" off. */
val LocalDottedApps = compositionLocalOf<Set<DottedApp>> { emptySet() }

@Composable
fun hasDot(app: AppEntry): Boolean = app.dotKey in LocalDottedApps.current

/** How far a notification dot has grown: 0 (none) to 1. */
@Composable
fun dotGrowth(shown: Boolean): State<Float> = animateFloatAsState(if (shown) 1f else 0f, tween(200), label = "dot")

/**
 * A notification dot, if [shown], just past the top end of a row's title. Drawn outside the title's
 * own space, so the title (centred or not) stays where it is.
 */
@Composable
private fun Modifier.titleDot(shown: Boolean, style: RowStyle): Modifier {
    val growth = dotGrowth(shown)
    val fontSize = rowTitleStyle(style.titleSize).fontSize
    val diameter = titleDotSize(style)
    return drawBehind {
        if (growth.value == 0f) return@drawBehind
        val radius = diameter.toPx() / 2
        // Up against where an AppMark would start, so the two never overlap.
        val past = TitleMarkGap.toPx() - radius
        val x = if (layoutDirection == LayoutDirection.Ltr) size.width + past else -past
        // About level with the top of the capitals.
        drawCircle(style.dot, radius * growth.value, Offset(x, fontSize.toPx() * TitleDotTop))
    }
}

/** How big the dot next to a row's title is: it grows with the title, within the gap it fits in. */
@Composable
private fun titleDotSize(style: RowStyle): Dp {
    val fontSize = rowTitleStyle(style.titleSize).fontSize
    return with(LocalDensity.current) { (fontSize * TitleDotScale).toDp() }.coerceAtMost(TitleMarkGap)
}

/** How big the dot is, and how far down the title its middle is, next to the font size. */
private const val TitleDotScale = 0.28f
private const val TitleDotTop = 0.3f

/** Space between a title and its [AppMark]; a notification dot fits in it. */
private val TitleMarkGap = 8.dp

/** How big the mark is, next to the name's font size. */
private const val AppMarkScale = 0.8f

/** What sets [app] apart from an ordinary one, for screen readers; null if nothing does. */
@Composable
fun appState(app: AppEntry): String? = listOfNotNull(
    when (app.profile.kind) {
        ProfileKind.Personal -> null
        ProfileKind.Clone -> stringResource(R.string.a11y_cloned_app)
        ProfileKind.Work -> stringResource(R.string.a11y_work_app)
    },
    if (app.paused) stringResource(R.string.a11y_paused_app) else null,
    if (hasDot(app)) stringResource(R.string.a11y_has_notifications) else null,
).joinToString().ifEmpty { null }

@Composable
fun AppIcon(app: AppEntry, size: Dp = IconSize) {
    // With "Color icons", the whole icon as the system draws it, in the system's icon shape.
    val colored = app.coloredIcon?.takeIf { LocalColoredIcons.current }
    if (colored != null) {
        Image(bitmap = colored, contentDescription = null, modifier = Modifier.size(size))
        return
    }
    // Otherwise icons are one-color glyphs that take the color of the text next to them.
    val tint = LocalIconTint.current.takeOrElse { MaterialTheme.colorScheme.onSurface }
    Image(
        bitmap = app.icon,
        contentDescription = null,
        modifier = Modifier.size(size),
        colorFilter = ColorFilter.tint(tint),
    )
}

/**
 * What follows the finger while an app is dragged: its icon, or its name in the list styles
 * without icons. Centred on the finger, just above it so the finger doesn't cover it.
 * [pointer] is read at layout time, so moving the finger doesn't recompose.
 */
@Composable
fun DragGhost(app: AppEntry, pointer: () -> Offset, style: RowStyle, iconSize: Dp) {
    val lift = with(LocalDensity.current) { (iconSize / 4).roundToPx() }
    Box(
        Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
            layout(0, 0) {
                val at = pointer()
                placeable.place(
                    (at.x - placeable.width / 2f).roundToInt(),
                    (at.y - placeable.height - lift).roundToInt(),
                )
            }
        }
    ) {
        if (LocalAppListStyle.current.showsIcons) {
            CompositionLocalProvider(LocalIconTint provides style.text) { AppIcon(app, iconSize) }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = app.name,
                    style = rowTitleStyle(style.titleSize).copy(shadow = style.textShadow),
                    color = style.text,
                    maxLines = 1,
                )
                AppMark(app, style)
            }
        }
    }
}

/**
 * Colour of the line that shows where a dragged app or section will land; the main list sets
 * it to its text colour, so it follows the wallpaper rather than the system dark mode.
 */
val LocalSectionLineColor = compositionLocalOf { Color.Unspecified }

/**
 * The system's icon shape (the mask adaptive icons are cut to, which follows the device's icon
 * shape setting where it has one), for things that should match the coloured icons.
 */
object SystemIconShape : Shape {
    // Adaptive icon masks are paths in a 100 × 100 box.
    private const val MASK_SIZE = 100f

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val mask = AdaptiveIconDrawable(0.toDrawable(), 0.toDrawable()).iconMask
        val path = android.graphics.Path(mask).apply {
            transform(android.graphics.Matrix().apply { setScale(size.width / MASK_SIZE, size.height / MASK_SIZE) })
        }
        return Outline.Generic(path.asComposePath())
    }
}

/** Whether app icons show in their own colours ("Color icons", with "Left with icons"). */
val LocalColoredIcons = compositionLocalOf { false }

/** Color for monochrome app icons; rows set it to their text color. */
val LocalIconTint = compositionLocalOf { Color.Unspecified }

/**
 * A folder's icon: up to four of its apps' icons in a 2×2 grid, with no background, in the
 * same colour as the app icons around it.
 */
@Composable
fun FolderIcon(apps: List<AppEntry>) {
    val mini = (IconSize - 8.dp) / 2
    Box(
        Modifier
            .size(IconSize)
            .padding(3.dp)
    ) {
        // Centred, so two apps (one row) sit in the middle rather than at the top.
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            apps.take(4).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    row.forEach { AppIcon(it, mini) }
                }
            }
        }
    }
}

