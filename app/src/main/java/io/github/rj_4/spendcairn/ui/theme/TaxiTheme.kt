package io.github.rj_4.spendcairn.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R

/** For headings and large amounts. */
val Laila = FontFamily(Font(R.font.laila_bold, FontWeight.Bold))

/** For everything else. */
val Hind = FontFamily(
    Font(R.font.hind_regular, FontWeight.Normal),
    Font(R.font.hind_semibold, FontWeight.SemiBold),
)

private val LocalTaxiColors = staticCompositionLocalOf { LightTaxiColors }

/** Gives composables the Taxi colours of the current mode. */
object TaxiTheme {
    /**
     * The colours, by their design names. Light colours outside [TaxiTheme].
     *
     * Throws no exceptions.
     */
    val colors: TaxiColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTaxiColors.current
}

/**
 * Applies the Taxi theme: its colours and fonts.
 *
 * Throws no exceptions.
 *
 * @param dark whether to use the dark colours. Follows the phone by default.
 * @param content the screens to draw with the theme.
 */
@Composable
fun TaxiTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkTaxiColors else LightTaxiColors
    CompositionLocalProvider(LocalTaxiColors provides colors) {
        MaterialTheme(
            colorScheme = colors.toColorScheme(dark),
            typography = TaxiTypography,
            content = content,
        )
    }
}

/**
 * Hands the Taxi colours to the Material components, so that none of them shows a Material default
 * colour.
 *
 * Throws no exceptions.
 *
 * @param dark whether these are the dark colours.
 * @return the Material colour scheme.
 */
internal fun TaxiColors.toColorScheme(dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = act,
        onPrimary = on,
        primaryContainer = act,
        onPrimaryContainer = on,
        inversePrimary = on,
        secondary = act,
        onSecondary = on,
        secondaryContainer = soft,
        onSecondaryContainer = ink,
        tertiary = act,
        onTertiary = on,
        tertiaryContainer = pc,
        onTertiaryContainer = onpc,
        background = bg,
        onBackground = ink,
        surface = bg,
        onSurface = ink,
        surfaceVariant = soft,
        onSurfaceVariant = mute,
        surfaceTint = act,
        surfaceBright = sf,
        surfaceDim = soft,
        surfaceContainerLowest = bg,
        surfaceContainerLow = sf,
        surfaceContainer = sf,
        surfaceContainerHigh = soft,
        surfaceContainerHighest = soft,
        inverseSurface = ink,
        inverseOnSurface = bg,
        error = red,
        onError = bg,
        errorContainer = dg,
        onErrorContainer = ondg,
        outline = edge,
        outlineVariant = line,
        scrim = LightTaxiColors.ink,
    )
}

/**
 * Text sizes from `designs/final/app.css`, where one CSS pixel is 1 sp. Styles that no screen uses
 * yet keep the Material sizes, with the design fonts.
 */
internal val TaxiTypography = Typography().let { base ->
    Typography(
        displayLarge = base.displayLarge.heading(),
        displayMedium = base.displayMedium.heading(),
        displaySmall = base.displaySmall.heading(),
        headlineLarge = base.headlineLarge.heading(),
        headlineMedium = base.headlineMedium.heading().copy(fontSize = 27.sp, lineHeight = 1.25.em),
        headlineSmall = base.headlineSmall.heading(),
        titleLarge = base.titleLarge.heading(),
        titleMedium = base.titleMedium.text(),
        titleSmall = base.titleSmall.text(),
        bodyLarge = base.bodyLarge.text().copy(fontSize = 17.sp, lineHeight = 1.4.em),
        bodyMedium = base.bodyMedium.text().copy(fontSize = 15.sp, lineHeight = 1.4.em),
        // In em like bodyLarge. The label of a text field moves between the two, and Compose
        // crashes when one line height is in sp and the other in em.
        bodySmall = base.bodySmall.text().copy(lineHeight = 1.33.em),
        labelLarge = base.labelLarge.text().copy(
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 1.2.em,
        ),
        labelMedium = base.labelMedium.text(),
        labelSmall = base.labelSmall.text(),
    )
}

/**
 * Turns a Material text style into a design style in Hind. The design has no space between letters,
 * so the Material spacing is removed.
 *
 * Throws no exceptions.
 *
 * @return the style with the text font.
 */
private fun TextStyle.text(): TextStyle = copy(fontFamily = Hind, letterSpacing = 0.sp)

/**
 * Turns a Material text style into a heading style in Laila, also without letter spacing.
 *
 * Throws no exceptions.
 *
 * @return the style with the heading font and weight.
 */
private fun TextStyle.heading(): TextStyle =
    text().copy(fontFamily = Laila, fontWeight = FontWeight.Bold)
