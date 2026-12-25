package io.github.rj_4.spendcairn.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** Keeps the Material components in the Taxi colours. */
class TaxiColorSchemeTest {
    /**
     * Checks that every role which `toColorScheme` sets has its Taxi colour, in both modes. Roles
     * that it does not set are not checked.
     *
     * @throws AssertionError if one of these roles has another colour.
     */
    @Test
    fun `material components get the taxi colours in both modes`() {
        for ((colors, dark) in listOf(LightTaxiColors to false, DarkTaxiColors to true)) {
            val scheme = colors.toColorScheme(dark)

            // Each role of the scheme: its name, its colour and the Taxi colour it must have.
            listOf(
                Triple("primary", scheme.primary, colors.act),
                Triple("onPrimary", scheme.onPrimary, colors.on),
                Triple("primaryContainer", scheme.primaryContainer, colors.act),
                Triple("onPrimaryContainer", scheme.onPrimaryContainer, colors.on),
                Triple("inversePrimary", scheme.inversePrimary, colors.on),
                Triple("secondary", scheme.secondary, colors.act),
                Triple("onSecondary", scheme.onSecondary, colors.on),
                Triple("secondaryContainer", scheme.secondaryContainer, colors.soft),
                Triple("onSecondaryContainer", scheme.onSecondaryContainer, colors.ink),
                Triple("tertiary", scheme.tertiary, colors.act),
                Triple("onTertiary", scheme.onTertiary, colors.on),
                Triple("tertiaryContainer", scheme.tertiaryContainer, colors.pc),
                Triple("onTertiaryContainer", scheme.onTertiaryContainer, colors.onpc),
                Triple("background", scheme.background, colors.bg),
                Triple("onBackground", scheme.onBackground, colors.ink),
                Triple("surface", scheme.surface, colors.bg),
                Triple("onSurface", scheme.onSurface, colors.ink),
                Triple("surfaceVariant", scheme.surfaceVariant, colors.soft),
                Triple("onSurfaceVariant", scheme.onSurfaceVariant, colors.mute),
                Triple("surfaceTint", scheme.surfaceTint, colors.act),
                Triple("surfaceBright", scheme.surfaceBright, colors.sf),
                Triple("surfaceDim", scheme.surfaceDim, colors.soft),
                Triple("surfaceContainerLowest", scheme.surfaceContainerLowest, colors.bg),
                Triple("surfaceContainerLow", scheme.surfaceContainerLow, colors.sf),
                Triple("surfaceContainer", scheme.surfaceContainer, colors.sf),
                Triple("surfaceContainerHigh", scheme.surfaceContainerHigh, colors.soft),
                Triple("surfaceContainerHighest", scheme.surfaceContainerHighest, colors.soft),
                Triple("inverseSurface", scheme.inverseSurface, colors.ink),
                Triple("inverseOnSurface", scheme.inverseOnSurface, colors.bg),
                Triple("error", scheme.error, colors.red),
                Triple("onError", scheme.onError, colors.bg),
                Triple("errorContainer", scheme.errorContainer, colors.dg),
                Triple("onErrorContainer", scheme.onErrorContainer, colors.ondg),
                Triple("outline", scheme.outline, colors.edge),
                Triple("outlineVariant", scheme.outlineVariant, colors.line),
                // The scrim darkens what is behind a dialog, so it is dark in both modes.
                Triple("scrim", scheme.scrim, LightTaxiColors.ink),
            ).forEach { (role, actual, expected) ->
                assertEquals("$role, dark mode: $dark", expected, actual)
            }
        }
    }
}
