package io.github.rj_4.spendcairn.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.ui.expense.Choice
import io.github.rj_4.spendcairn.ui.expense.ChoiceSheet

/**
 * The panel from the bottom with the periods of Home (HOME-1). The shown one is marked, unless the
 * arrows went further back than "previous".
 *
 * Throws no exceptions.
 *
 * @param filter the period that Home shows.
 * @param onChoose called with a named period that the user taps.
 * @param onCustom called when the user taps "Custom date range".
 * @param onDismiss called when the user closes the panel without choosing.
 */
@Composable
internal fun PeriodSheet(
    filter: SummaryFilter,
    onChoose: (SummaryFilter) -> Unit,
    onCustom: () -> Unit,
    onDismiss: () -> Unit,
) {
    ChoiceSheet(stringResource(R.string.filter_period), onDismiss) {
        PeriodOption.entries.forEach { option ->
            Choice(stringResource(option.label), option.filter == filter) {
                onChoose(option.filter)
            }
        }
        Choice(
            stringResource(R.string.home_custom_range),
            filter.period == SummaryPeriod.CUSTOM,
            onCustom,
        )
    }
}
