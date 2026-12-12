package com.lateralnord.sonetlauncher.ui.theme

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Sonet's font: the rounded Google Sans of Pixels' lock screen and notification shade if the phone
 * has it, else the font of the phone's own interface (its settings, for example), which can be
 * another one than Android's standard font for apps. With neither, it's the standard font.
 */
fun systemFontFamily(context: Context): FontFamily {
    val interfaceFont = interfaceFontName(context)
    // For each weight, the first font that the phone has is used.
    return FontFamily(
        FontWeights.flatMap { weight ->
            listOfNotNull(
                Font(DeviceFontFamilyName(ROUNDED_FONT), weight = weight, variationSettings = roundedSettings(weight)),
                interfaceFont?.let { Font(DeviceFontFamilyName(it), weight = weight) },
            )
        }
    )
}

/** What the phone's maker calls its interface's font, in the theme that system apps use. */
private fun interfaceFontName(context: Context): String? {
    val attributes = context.obtainStyledAttributes(
        android.R.style.TextAppearance_DeviceDefault, intArrayOf(android.R.attr.fontFamily),
    )
    return try {
        attributes.getString(0)?.takeIf { it.isNotBlank() }
    } finally {
        attributes.recycle()
    }
}

/** One of the rounded styles of Google Sans Flex on Pixels. */
private const val ROUNDED_FONT = "variable-headline-small-emphasized"

/**
 * How bold the rounded font is for each weight. Regular text, such as app names, is a little
 * bolder than in other fonts, as it looks light otherwise. Bold is also what Android's "Bold text"
 * setting makes of the others.
 */
private fun roundedWeight(weight: FontWeight): Int = when (weight) {
    FontWeight.Normal -> 450
    FontWeight.Bold -> 800
    else -> weight.weight
}

/** All of the font's settings, as any left out could go back to the font's own defaults. */
private fun roundedSettings(weight: FontWeight) = FontVariation.Settings(
    FontVariation.weight(roundedWeight(weight)),
    FontVariation.width(100f),
    FontVariation.grade(0),
    FontVariation.Setting("ROND", 100f),
    // Drawn for text of about this size: between app names and the smaller texts.
    FontVariation.Setting("opsz", 20f),
)

private val FontWeights = listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold)

/**
 * Material's text styles, in [family]. Without the extra space that Material puts between the
 * letters of its smaller styles, which is meant for Roboto and looks loose in other fonts.
 */
fun typographyIn(family: FontFamily): Typography {
    fun TextStyle.inFamily() = copy(fontFamily = family, letterSpacing = 0.sp)
    return with(Typography()) {
        copy(
            displayLarge = displayLarge.inFamily(),
            displayMedium = displayMedium.inFamily(),
            displaySmall = displaySmall.inFamily(),
            headlineLarge = headlineLarge.inFamily(),
            headlineMedium = headlineMedium.inFamily(),
            headlineSmall = headlineSmall.inFamily(),
            titleLarge = titleLarge.inFamily(),
            titleMedium = titleMedium.inFamily(),
            titleSmall = titleSmall.inFamily(),
            bodyLarge = bodyLarge.inFamily(),
            bodyMedium = bodyMedium.inFamily(),
            bodySmall = bodySmall.inFamily(),
            labelLarge = labelLarge.inFamily(),
            labelMedium = labelMedium.inFamily(),
            labelSmall = labelSmall.inFamily(),
        )
    }
}
