package com.lateralnord.sonetlauncher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lateralnord.sonetlauncher.R
import com.lateralnord.sonetlauncher.data.AppListStyle

/**
 * A new user's first look at the home screen: its parts fade in one by one, each a little
 * slower than the one before.
 * With [play] everything is invisible until [play] is called; otherwise there's no entrance.
 */
@Stable
class Entrance(play: Boolean) {
    var finished by mutableStateOf(!play)
        private set
    /** When each part fades in; null before the entrance starts. */
    private var fades by mutableStateOf<Map<Any, EntranceFade>?>(null)
    private var elapsed by mutableFloatStateOf(0f)

    /** Fades in the parts with [keys], in that order. */
    suspend fun play(keys: List<Any>) {
        val times = entranceFades(keys.size)
        fades = keys.zip(times).toMap()
        val length = times.lastOrNull()?.let { it.start + it.duration } ?: 0
        // Follows the system's animation speed: with animations off, everything is there at once.
        animate(0f, length.toFloat(), animationSpec = tween(length, easing = LinearEasing)) { value, _ -> elapsed = value }
        finished = true
    }

    fun alphaOf(key: Any): Float {
        if (finished) return 1f
        val fades = fades ?: return 0f
        // Not on screen when the entrance started: just there.
        val fade = fades[key] ?: return 1f
        val t = ((elapsed - fade.start) / fade.duration).coerceIn(0f, 1f)
        return t * t * (3 - 2 * t)
    }
}

/** Part [key] of the home screen, as far as the [entrance] has got. */
fun Modifier.entrance(entrance: Entrance, key: Any): Modifier =
    if (entrance.finished) this else graphicsLayer { alpha = entrance.alphaOf(key) }

/** When a part of the home screen starts to fade in, and how long that takes, in milliseconds. */
internal data class EntranceFade(val start: Int, val duration: Int)

/**
 * The fades of [count] parts. The entrance slows down evenly: each part waits a little longer
 * after the one before than that one did, and takes a little longer to fade in. After the first [SlowingParts] the pace
 * stays the same, so a long list doesn't take forever.
 */
internal fun entranceFades(count: Int): List<EntranceFade> {
    var start = 0
    return List(count) { i ->
        val slowed = i.coerceAtMost(SlowingParts - 1)
        if (i > 0) start += FirstDelayMillis + (slowed - 1) * DelayGrowthMillis
        EntranceFade(start, FirstFadeMillis + slowed * FadeGrowthMillis)
    }
}

internal const val SlowingParts = 20
private const val FirstDelayMillis = 175
private const val DelayGrowthMillis = 28
private const val FirstFadeMillis = 500
private const val FadeGrowthMillis = 48

/** What the welcome at the end of the list says. */
enum class WelcomeText { Hint, Greeting, None }

/**
 * The welcome, at the end of the list: how to customize the home screen, with a button to dismiss
 * it ([onDismiss]), then a greeting. Takes no space in the list: it's drawn in the empty space
 * kept below the last row, so nothing moves when it goes away. [modifier] is for what's drawn, not
 * for the list item: fading something without a height would cut off all of it.
 */
@Composable
fun WelcomeItem(text: WelcomeText, style: RowStyle, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val listStyle = LocalAppListStyle.current
    val centered = listStyle == AppListStyle.Centered
    val align = if (centered) TextAlign.Center else TextAlign.Start
    val color = style.text.copy(alpha = WelcomeAlpha)
    val textStyle = MaterialTheme.typography.bodyLarge.copy(
        fontSize = 18.sp,
        lineHeight = 25.sp,
        letterSpacing = 0.sp,
        shadow = style.textShadow,
        textAlign = align,
    )
    Box(Modifier.fillMaxWidth().height(0.dp)) {
        AnimatedContent(
            targetState = text,
            // One after the other, as the two texts would be unreadable on top of each other.
            transitionSpec = {
                val fadeOut = if (targetState == WelcomeText.None) GreetingFadeOutMillis else WelcomeFadeMillis
                (fadeIn(tween(WelcomeFadeMillis, delayMillis = fadeOut)) togetherWith fadeOut(tween(fadeOut))).using(null)
            },
            contentAlignment = if (centered) Alignment.TopCenter else Alignment.TopStart,
            label = "welcome",
            modifier = Modifier
                .wrapContentHeight(Alignment.Top, unbounded = true)
                .then(modifier)
                .fillMaxWidth()
                .padding(
                    top = WelcomeGap,
                    // In line with the icons' shapes, which are a little inside their edges.
                    start = if (centered) WelcomeButtonsSpace else sideMargin(RowHorizontalPadding, listStyle) + if (listStyle.showsIcons) 3.dp else 0.dp,
                    // Clear of the round buttons.
                    end = WelcomeButtonsSpace,
                ),
        ) { shown ->
            when (shown) {
                WelcomeText.Hint -> Column(horizontalAlignment = if (centered) Alignment.CenterHorizontally else Alignment.Start) {
                    Text(stringResource(R.string.welcome_hint), style = textStyle, color = color)
                    Text(
                        stringResource(R.string.welcome_dismiss),
                        style = textStyle.copy(fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline),
                        color = color,
                        modifier = Modifier
                            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onDismiss)
                            // Easier to hit than just the words.
                            .padding(end = if (centered) 0.dp else 32.dp, bottom = 24.dp),
                    )
                }
                WelcomeText.Greeting -> Text(
                    stringResource(R.string.welcome_greeting),
                    style = textStyle,
                    color = color,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                WelcomeText.None -> Box(Modifier)
            }
        }
    }
}

private const val WelcomeAlpha = 0.65f
private val WelcomeGap = 26.dp
private val WelcomeButtonsSpace = 84.dp
private const val WelcomeFadeMillis = 400
private const val GreetingFadeOutMillis = 1000
/** How long the greeting stays, with its fade-in. */
const val GreetingMillis = 4500L
