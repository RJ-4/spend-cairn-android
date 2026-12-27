package io.github.rj_4.spendcairn.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The colours of the Taxi theme, with the names used in `designs/final/theme.css`. That file is the
 * only source of app colours.
 *
 * @property bg page.
 * @property sf raised surface: bottom bar, cards.
 * @property soft filter bar, day headings, icon background.
 * @property ink text.
 * @property mute secondary text.
 * @property line thin rules.
 * @property edge outlines of controls.
 * @property act main button, selection, progress and bars.
 * @property on text and icons on [act].
 * @property acc add button.
 * @property onacc plus on the add button.
 * @property rule strong rule above and below tables.
 * @property pc your own chat messages.
 * @property onpc text on [pc].
 * @property red error text and the Delete account link, nothing else.
 * @property dg delete and block actions.
 * @property ondg text on [dg].
 * @property gr ground under the stones, login panel.
 * @property s1 stone 1, also mixed into category icon backgrounds.
 * @property s2 stone 2.
 * @property s3 stone 3.
 * @property s4 stone 4.
 * @property s5 stone 5.
 * @property h1 calendar shade for the lowest spending.
 * @property h2 calendar shade for low spending.
 * @property h3 calendar shade for high spending.
 * @property h4 calendar shade for the highest spending.
 * @property t3 text on [h3].
 * @property t4 text on [h4].
 */
data class TaxiColors(
    val bg: Color,
    val sf: Color,
    val soft: Color,
    val ink: Color,
    val mute: Color,
    val line: Color,
    val edge: Color,
    val act: Color,
    val on: Color,
    val acc: Color,
    val onacc: Color,
    val rule: Color,
    val pc: Color,
    val onpc: Color,
    val red: Color,
    val dg: Color,
    val ondg: Color,
    val gr: Color,
    val s1: Color,
    val s2: Color,
    val s3: Color,
    val s4: Color,
    val s5: Color,
    val h1: Color,
    val h2: Color,
    val h3: Color,
    val h4: Color,
    val t3: Color,
    val t4: Color,
)

/** The colours for light mode. */
val LightTaxiColors = TaxiColors(
    bg = Color(0xFFFAFAF8),
    sf = Color(0xFFFFFFFF),
    soft = Color(0xFFEEEDE8),
    ink = Color(0xFF1A1A18),
    mute = Color(0xFF57564F),
    line = Color(0xFFD6D5CC),
    edge = Color(0xFF7E7D74),
    act = Color(0xFF1F1F1C),
    on = Color(0xFFFFD22E),
    acc = Color(0xFF1F1F1C),
    onacc = Color(0xFFFFD22E),
    rule = Color(0xFF1F1F1C),
    pc = Color(0xFFFFE07A),
    onpc = Color(0xFF1F1B08),
    red = Color(0xFFB3261E),
    dg = Color(0xFFFFCF24),
    ondg = Color(0xFF1A1A18),
    gr = Color(0xFFFFCF24),
    s1 = Color(0xFF2B2B28),
    s2 = Color(0xFFF2BE1A),
    s3 = Color(0xFF8C8B82),
    s4 = Color(0xFF5A5850),
    s5 = Color(0xFFC9C7BB),
    h1 = Color(0xFFFFF1B8),
    h2 = Color(0xFFFFD84A),
    h3 = Color(0xFF66645A),
    h4 = Color(0xFF1F1F1C),
    t3 = Color(0xFFFFFFFF),
    t4 = Color(0xFFFFD22E),
)

/** The colours for dark mode. */
val DarkTaxiColors = TaxiColors(
    bg = Color(0xFF121211),
    sf = Color(0xFF1D1D1B),
    soft = Color(0xFF2B2B28),
    ink = Color(0xFFF3F2EC),
    mute = Color(0xFFB4B3AA),
    line = Color(0xFF3D3D38),
    edge = Color(0xFF86857B),
    act = Color(0xFFFFCF24),
    on = Color(0xFF1A1A18),
    acc = Color(0xFFFFCF24),
    onacc = Color(0xFF1A1A18),
    rule = Color(0xFFFFCF24),
    pc = Color(0xFF57480C),
    onpc = Color(0xFFFFF3C4),
    red = Color(0xFFFFA99F),
    dg = Color(0xFFFFCF24),
    ondg = Color(0xFF1A1A18),
    gr = Color(0xFF4A3E0C),
    s1 = Color(0xFF6E6D65),
    s2 = Color(0xFFFFCF24),
    s3 = Color(0xFFA3A298),
    s4 = Color(0xFF87857A),
    s5 = Color(0xFFD8D6CA),
    h1 = Color(0xFF332E17),
    h2 = Color(0xFF665410),
    h3 = Color(0xFFD3A812),
    h4 = Color(0xFFFFE99A),
    t3 = Color(0xFF1A1A18),
    t4 = Color(0xFF1A1A18),
)

// The "Continue with Google" button. Google's branding rules fix its colours, and `app.css` of the
// design has the same ones for light and dark.

/** Background of the Google button. */
val GoogleButtonFill = Color(0xFFFFFFFF)

/** Text of the Google button. */
val GoogleButtonText = Color(0xFF1F1F1F)

/** Outline of the Google button. */
val GoogleButtonEdge = Color(0xFF747775)
