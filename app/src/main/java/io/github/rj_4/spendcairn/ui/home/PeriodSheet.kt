package io.github.rj_4.spendcairn.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.SummaryFilter
import io.github.rj_4.spendcairn.data.SummaryPeriod
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme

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
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeriodSheet(
    filter: SummaryFilter,
    onChoose: (SummaryFilter) -> Unit,
    onCustom: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TaxiTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bg,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .selectableGroup()
                .padding(bottom = 8.dp),
        ) {
            Text(
                text = stringResource(R.string.filter_period),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                color = colors.ink,
                modifier = Modifier.padding(horizontal = 18.dp).semantics { heading() },
            )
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
}

/**
 * One period of the panel. The chosen one has a tick and bolder words.
 *
 * Throws no exceptions.
 *
 * @param text its name.
 * @param selected whether Home shows it.
 * @param onClick called when the user taps it.
 */
@Composable
private fun Choice(text: String, selected: Boolean, onClick: () -> Unit) {
    val colors = TaxiTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 18.dp, vertical = 6.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = colors.ink,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
