package com.lateralnord.sonetlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.AppListStyle

/**
 * The name above an open folder's apps, smaller than theirs and in line with them. Tapping it
 * calls [onClick], if there is one. With [input], it's a text field in the same place instead,
 * holding that text; [onDone] is the keyboard's Done. [contentModifier] is for the part that can
 * be touched.
 */
@Composable
fun FolderTitle(
    title: String,
    style: RowStyle,
    horizontalPadding: Dp,
    onClick: (() -> Unit)?,
    input: TextFieldState?,
    onDone: () -> Unit,
    contentModifier: Modifier = Modifier,
) {
    val listStyle = LocalAppListStyle.current
    val centered = listStyle == AppListStyle.Centered
    val margin = sideMargin(horizontalPadding, listStyle)
    // The same padding on both sides of the text, which stays in line with the apps' rows.
    val outerPadding = if (centered) 0.dp else (margin - TitlePadding).coerceAtLeast(0.dp)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        color = style.text,
        fontSize = FolderTitleSize,
        lineHeight = FolderTitleSize * 1.3f,
        shadow = style.textShadow,
    )
    Box(
        Modifier.fillMaxWidth().padding(start = outerPadding),
        contentAlignment = if (centered) Alignment.Center else Alignment.CenterStart,
    ) {
        Box(
            contentModifier
                .clip(CircleShape)
                .then(
                    if (input != null) Modifier.background(style.text.copy(alpha = HighlightAlpha))
                    else if (onClick != null) Modifier.clickable(
                        interactionSource = null,
                        indication = null,
                        onClickLabel = stringResource(R.string.rename),
                        role = Role.Button,
                        onClick = onClick,
                    )
                    else Modifier
                )
                .then(if (input != null) Modifier else Modifier.semantics(mergeDescendants = true) { heading() })
                .heightIn(min = TitleHeight)
                .padding(start = TitlePadding, end = if (input != null) TitlePadding - CursorRoom else TitlePadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (input != null) FolderNameField(input, textStyle, onDone)
            else Text(title, style = textStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** As wide as the text in it, and at least one character; takes the focus when it appears. */
@Composable
private fun FolderNameField(input: TextFieldState, textStyle: TextStyle, onDone: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val measurer = rememberTextMeasurer()
    fun widthOf(text: String) = measurer.measure(text, textStyle, softWrap = false, maxLines = 1).size.width
    val width = maxOf(widthOf(input.text.toString()), widthOf("0"))
    val label = stringResource(R.string.a11y_folder_name)
    BasicTextField(
        state = input,
        inputTransformation = LimitedFolderName,
        textStyle = textStyle,
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(textStyle.color),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        // Not the default action, which would hide the keyboard even if the name can't be saved.
        onKeyboardAction = { onDone() },
        modifier = Modifier
            .width(with(LocalDensity.current) { width.toDp() } + CursorRoom)
            .focusRequester(focus)
            .semantics { contentDescription = label },
    )
}

/** Keeps a folder's name to [MAX_FOLDER_NAME] characters; a longer one can only get shorter. */
private object LimitedFolderName : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!folderNameFits(asCharSequence(), originalText)) revertAllChanges()
    }
}

internal const val MAX_FOLDER_NAME = 24

/** Whether a folder's name can change from [old] to [new] while it's typed. */
internal fun folderNameFits(new: CharSequence, old: CharSequence): Boolean {
    // Emoji and the like count as one.
    fun length(text: CharSequence) = Character.codePointCount(text, 0, text.length)
    return length(new) <= maxOf(MAX_FOLDER_NAME, length(old))
}

private val FolderTitleSize = 16.sp
private val TitleHeight = 48.dp
private val TitlePadding = 16.dp
// Part of the input's end padding, so the cursor fits after the text.
private val CursorRoom = 3.dp
