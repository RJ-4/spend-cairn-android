package io.github.rj_4.spendcairn.ui.list

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.expense.PICKER_WIDTH
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.dateFromPicker
import io.github.rj_4.spendcairn.ui.expense.shrunkToFit
import io.github.rj_4.spendcairn.ui.expense.toPickerMillis
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.LocalDate

/**
 * Chooses the first and last day of a custom period, with the Material date range picker. The
 * button waits until both are chosen, and says so.
 *
 * Throws no exceptions.
 *
 * @param from first day chosen before, or `null`.
 * @param to last day chosen before, or `null`.
 * @param onChosen called with both days, the first not after the last.
 * @param onClose called when the user taps the cross.
 * @param modifier changes the size or place of the screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DatesScreen(
    from: LocalDate?,
    to: LocalDate?,
    onChosen: (from: LocalDate, to: LocalDate) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val picker = rememberDateRangePickerState(
        initialSelectedStartDateMillis = from?.toPickerMillis(),
        initialSelectedEndDateMillis = to?.toPickerMillis(),
    )
    val start = picker.selectedStartDateMillis
    val end = picker.selectedEndDateMillis
    Column(
        modifier
            .fillMaxSize()
            .background(TaxiTheme.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(stringResource(R.string.period_custom), onClose)
        DateRangePicker(
            state = picker,
            title = null,
            // Material's headline is a heading size, which breaks its words.
            headline = { Chosen(start, end) },
            colors = DatePickerDefaults.colors(containerColor = TaxiTheme.colors.bg),
            modifier = Modifier.weight(1f).shrunkToFit(PICKER_WIDTH),
        )
        val ready = start != null && end != null
        FootButton(
            text = stringResource(if (ready) R.string.dates_use else R.string.dates_choose),
            onClick = {
                if (start != null && end != null) {
                    onChosen(dateFromPicker(start), dateFromPicker(end))
                }
            },
            enabled = ready,
        )
    }
}

/**
 * The days chosen so far, in words, above the calendar.
 *
 * Throws no exceptions.
 *
 * @param start first day as the picker gives it, or `null`.
 * @param end last day, or `null`.
 */
@Composable
private fun Chosen(start: Long?, end: Long?) {
    val first = start?.let(::dateFromPicker)
    val last = end?.let(::dateFromPicker)
    Text(
        text = when {
            first == null -> stringResource(R.string.dates_none)
            last == null -> stringResource(R.string.dates_from, datesText(first, first))
            else -> datesText(first, last)
        },
        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
        color = TaxiTheme.colors.ink,
        modifier = Modifier.padding(start = 24.dp, end = 12.dp, bottom = 12.dp),
    )
}
