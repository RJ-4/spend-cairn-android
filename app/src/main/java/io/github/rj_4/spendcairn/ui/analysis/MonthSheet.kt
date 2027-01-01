package io.github.rj_4.spendcairn.ui.analysis

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.Month
import java.time.YearMonth

/** The first year with months to choose, as the server takes them. */
private const val FIRST_YEAR = 1900

/** Corners of a month, as the controls of the design. */
private val MonthShape = RoundedCornerShape(8.dp)

/**
 * A panel from the bottom that chooses a month: a year with arrows, and its twelve months. Months
 * after the latest one cannot be chosen.
 *
 * Throws no exceptions.
 *
 * @param selected the chosen month, whose year the panel opens on.
 * @param latest the last month that can be chosen.
 * @param onChosen called with the month that the user taps.
 * @param onDismiss called when the user closes the panel without choosing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonthSheet(
    selected: YearMonth,
    latest: YearMonth,
    onChosen: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TaxiTheme.colors
    var year by rememberSaveable { mutableIntStateOf(selected.year) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bg,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.analysis_month),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                color = colors.ink,
                modifier = Modifier.semantics { heading() },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                YearArrow(
                    icon = R.drawable.ic_back,
                    description = R.string.analysis_previous_year,
                    enabled = year > FIRST_YEAR,
                    onClick = { year-- },
                )
                Text(
                    text = year.toString(),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
                    color = colors.ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f).semantics {
                        heading()
                        liveRegion = LiveRegionMode.Polite
                    },
                )
                YearArrow(
                    icon = R.drawable.ic_next,
                    description = R.string.analysis_next_year,
                    enabled = year < latest.year,
                    onClick = { year++ },
                )
            }
            Column(
                Modifier.selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Month.entries.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach {
                            val month = YearMonth.of(year, it)
                            MonthChoice(
                                month = month,
                                selected = month == selected,
                                enabled = !month.isAfter(latest),
                                onClick = { onChosen(month) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * An arrow that steps to another year.
 *
 * Throws no exceptions.
 *
 * @param icon its drawing.
 * @param description what TalkBack calls it.
 * @param enabled whether there is a year that way.
 * @param onClick called when the user taps it.
 */
@Composable
private fun YearArrow(icon: Int, description: Int, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(description),
            tint = if (enabled) TaxiTheme.colors.ink else TaxiTheme.colors.line,
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * One month of the panel. The chosen one is filled and bold. One that is still to come is grey,
 * has no outline and cannot be tapped.
 *
 * Throws no exceptions.
 *
 * @param month the month.
 * @param selected whether it is the chosen one.
 * @param enabled whether it can be chosen.
 * @param onClick called when the user taps it.
 * @param modifier gives it its place.
 */
@Composable
private fun MonthChoice(
    month: YearMonth,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = TaxiTheme.colors
    val said = MONTH_AND_YEAR.format(month)
    val outline = when {
        selected -> colors.act
        enabled -> colors.edge
        else -> colors.bg
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(MonthShape)
            .background(if (selected) colors.act else colors.bg)
            .border(1.dp, outline, MonthShape)
            .selectable(selected, enabled, Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = said }
            .heightIn(min = 48.dp)
            .padding(4.dp),
    ) {
        Text(
            text = SHORT_MONTH.format(month),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = when {
                selected -> colors.on
                enabled -> colors.ink
                else -> colors.mute
            },
        )
    }
}
