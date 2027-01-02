package io.github.rj_4.spendcairn.ui.expense

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.ui.list.LARGE_TEXT
import io.github.rj_4.spendcairn.ui.list.datesText
import io.github.rj_4.spendcairn.ui.session.Corners
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** The first month that can be chosen, that of the earliest date of an expense. */
private val FIRST_MONTH = YearMonth.of(1900, 1)

/** A month of the grid, such as `Dec`. */
private val GRID_MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

/** A day as TalkBack says it, such as `20 November 2026`. */
private val SPOKEN_DAY = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

/**
 * The space beside the calendar's grid. With it a day is 48 dp wide on a 360 dp phone.
 */
private val GRID_SIDE = 12.dp

/** What the rest of the panel is further from the sides than the grid, to stand 18 dp from them. */
private val INSET = 6.dp

/** Corners of a month or a year, as the controls of the design. */
private val CellShape = RoundedCornerShape(8.dp)

/** The name of a kind of period. */
private val PeriodKind.label: Int
    get() = when (this) {
        PeriodKind.MONTH -> R.string.period_month
        PeriodKind.YEAR -> R.string.period_year
        PeriodKind.CUSTOM -> R.string.period_kind_custom
        PeriodKind.ALL_TIME -> R.string.period_all_time
    }

/**
 * The panel from the bottom that chooses a period (HOME-1, LIST-1, COL-5): the kinds at the top,
 * and under them a year with its months, a list of years or a calendar. "All time" needs nothing
 * more, so a tap on it chooses it.
 *
 * Throws no exceptions.
 *
 * @param selected the shown period.
 * @param kinds the kinds that the screen offers, in their order.
 * @param years the years that the Year list shows, in their order.
 * @param today the current date in India. Nothing after it can be chosen.
 * @param onChoose called with the period that the user chooses.
 * @param onDismiss called when the user closes the panel without choosing.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PeriodSheet(
    selected: PeriodChoice,
    kinds: List<PeriodKind>,
    years: List<Int>,
    today: LocalDate,
    onChoose: (PeriodChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = TaxiTheme.colors
    var kind by rememberSaveable { mutableStateOf(selected.kind) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.bg,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = GRID_SIDE, end = GRID_SIDE, bottom = 18.dp),
        ) {
            Inset {
                Text(
                    text = stringResource(R.string.filter_period),
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                    color = colors.ink,
                    modifier = Modifier.semantics { heading() },
                )
                Kinds(kinds, kind) {
                    if (it == PeriodKind.ALL_TIME) onChoose(PeriodChoice.AllTime) else kind = it
                }
                when (kind) {
                    PeriodKind.MONTH -> Months(selected, today, onChoose)
                    PeriodKind.YEAR -> Years(selected, years, onChoose)
                    PeriodKind.CUSTOM, PeriodKind.ALL_TIME -> Unit
                }
            }
            // Outside the inset: its grid needs the width.
            if (kind == PeriodKind.CUSTOM) Calendar(selected, today, onChoose)
        }
    }
}

/**
 * A part of the panel that stands further from the sides than the calendar's grid.
 *
 * Throws no exceptions.
 *
 * @param content what the part holds, one thing under the other.
 */
@Composable
private fun Inset(content: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth().padding(horizontal = INSET),
    ) {
        content()
    }
}

/**
 * The kinds of period side by side, or two to a line for large text, so that no word breaks.
 *
 * Throws no exceptions.
 *
 * @param kinds the offered kinds.
 * @param shown the kind whose choices are shown.
 * @param onKind called with the kind that the user taps.
 */
@Composable
private fun Kinds(kinds: List<PeriodKind>, shown: PeriodKind, onKind: (PeriodKind) -> Unit) {
    val colors = TaxiTheme.colors
    val perLine = if (LocalDensity.current.fontScale >= LARGE_TEXT) 2 else kinds.size
    Column(
        verticalArrangement = Arrangement.spacedBy(1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(Corners)
            .background(colors.edge)
            .border(1.dp, colors.edge, Corners)
            .padding(1.dp)
            .selectableGroup(),
    ) {
        kinds.chunked(perLine).forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            ) {
                line.forEach { kind ->
                    val chosen = kind == shown
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(if (chosen) colors.act else colors.bg)
                            .selectable(chosen, role = Role.RadioButton) { onKind(kind) }
                            .heightIn(min = 48.dp)
                            .padding(4.dp),
                    ) {
                        Text(
                            text = stringResource(kind.label),
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 14.sp,
                                fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (chosen) colors.on else colors.ink,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/**
 * A title between two arrows, which step through years or months.
 *
 * Throws no exceptions.
 *
 * @param title what is shown between them. TalkBack reads it when it changes.
 * @param previous what TalkBack calls the arrow back.
 * @param next what TalkBack calls the arrow forward.
 * @param onPrevious called for the arrow back, or `null` if there is nothing before.
 * @param onNext called for the arrow forward, or `null` if there is nothing after.
 */
@Composable
private fun Steps(
    title: String,
    previous: Int,
    next: Int,
    onPrevious: (() -> Unit)?,
    onNext: (() -> Unit)?,
) {
    val colors = TaxiTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepArrow(R.drawable.ic_back, previous, onPrevious)
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp),
            color = colors.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics {
                heading()
                liveRegion = LiveRegionMode.Polite
            },
        )
        StepArrow(R.drawable.ic_next, next, onNext)
    }
}

/**
 * One arrow of [Steps].
 *
 * Throws no exceptions.
 *
 * @param icon its drawing.
 * @param name what TalkBack calls it.
 * @param onClick called when the user taps it, or `null` to disable it.
 */
@Composable
private fun StepArrow(icon: Int, name: Int, onClick: (() -> Unit)?) {
    IconButton(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        colors = IconButtonDefaults.iconButtonColors(contentColor = TaxiTheme.colors.ink),
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = stringResource(name),
            modifier = Modifier.size(24.dp),
        )
    }
}

/**
 * A year with arrows and its twelve months. Months after the current one cannot be chosen.
 *
 * Throws no exceptions.
 *
 * @param selected the shown period, whose year the panel opens on.
 * @param today the current date in India.
 * @param onChoose called with the month that the user taps.
 */
@Composable
private fun Months(selected: PeriodChoice, today: LocalDate, onChoose: (PeriodChoice) -> Unit) {
    val month = (selected as? PeriodChoice.Month)?.month
    var year by rememberSaveable { mutableIntStateOf(month?.year ?: today.year) }
    val latest = YearMonth.from(today)
    val columns = if (LocalDensity.current.fontScale >= LARGE_TEXT) 3 else 4
    Steps(
        title = year.toString(),
        previous = R.string.analysis_previous_year,
        next = R.string.analysis_next_year,
        onPrevious = if (year > FIRST_MONTH.year) ({ year-- }) else null,
        onNext = if (year < latest.year) ({ year++ }) else null,
    )
    Grid(Month.entries, columns) { entry, modifier ->
        val value = YearMonth.of(year, entry)
        Cell(
            text = GRID_MONTH.format(value),
            said = LONG_MONTH_AND_YEAR.format(value),
            selected = value == month,
            enabled = !value.isAfter(latest),
            onClick = { onChoose(PeriodChoice.Month(value)) },
            modifier = modifier,
        )
    }
}

/**
 * The years that can be chosen, three to a line.
 *
 * Throws no exceptions.
 *
 * @param selected the shown period.
 * @param years the years, in their order.
 * @param onChoose called with the year that the user taps.
 */
@Composable
private fun Years(selected: PeriodChoice, years: List<Int>, onChoose: (PeriodChoice) -> Unit) {
    val year = (selected as? PeriodChoice.Year)?.year
    Grid(years, columns = 3) { value, modifier ->
        Cell(
            text = value.toString(),
            said = value.toString(),
            selected = value == year,
            enabled = true,
            onClick = { onChoose(PeriodChoice.Year(value)) },
            modifier = modifier,
        )
    }
}

/**
 * Items in lines of equal columns.
 *
 * Throws no exceptions.
 *
 * @param T what an item is.
 * @param items the items, in their order.
 * @param columns how many go on a line.
 * @param cell draws one item in the place that the modifier gives.
 */
@Composable
private fun <T> Grid(items: List<T>, columns: Int, cell: @Composable (T, Modifier) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.chunked(columns).forEach { line ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                line.forEach { cell(it, Modifier.weight(1f)) }
                repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * One month or year of the panel. The chosen one is filled and bold. One that is still to come is
 * grey and cannot be tapped.
 *
 * Throws no exceptions.
 *
 * @param text what is written.
 * @param said what TalkBack reads.
 * @param selected whether it is the chosen one.
 * @param enabled whether it can be chosen.
 * @param onClick called when the user taps it.
 * @param modifier gives it its place.
 */
@Composable
private fun Cell(
    text: String,
    said: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = TaxiTheme.colors
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CellShape)
            .background(if (selected) colors.act else colors.soft)
            .selectable(selected, enabled, Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = said }
            .heightIn(min = 48.dp)
            .padding(4.dp),
    ) {
        Text(
            text = text,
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

/**
 * The calendar of custom dates: a month with arrows, its days, and the button that shows the
 * chosen days. One tapped day is enough. Days after today cannot be chosen.
 *
 * Throws no exceptions.
 *
 * @param selected the shown period, whose days the calendar starts with.
 * @param today the current date in India.
 * @param onChoose called with the chosen days.
 */
@Composable
private fun Calendar(selected: PeriodChoice, today: LocalDate, onChoose: (PeriodChoice) -> Unit) {
    val colors = TaxiTheme.colors
    val custom = selected as? PeriodChoice.Custom
    // Kept as numbers of days, which saved state can hold.
    var first by rememberSaveable { mutableStateOf(custom?.from?.toEpochDay()) }
    var last by rememberSaveable { mutableStateOf(custom?.to?.toEpochDay()) }
    var shown by rememberSaveable {
        mutableStateOf(YearMonth.from(custom?.from ?: today).toString())
    }
    val from = first?.let(LocalDate::ofEpochDay)
    val to = last?.let(LocalDate::ofEpochDay)
    val month = YearMonth.parse(shown)
    Inset {
        Steps(
            title = LONG_MONTH_AND_YEAR.format(month),
            previous = R.string.period_previous_calendar_month,
            next = R.string.period_next_calendar_month,
            onPrevious = if (month > FIRST_MONTH) {
                ({ shown = month.minusMonths(1).toString() })
            } else {
                null
            },
            onNext = if (month < YearMonth.from(today)) {
                ({ shown = month.plusMonths(1).toString() })
            } else {
                null
            },
        )
    }
    Column {
        Row {
            DayOfWeek.entries.forEach {
                Text(
                    text = it.getDisplayName(TextStyle.NARROW, Locale.ENGLISH),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.mute,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        // The week starts on Monday, so that many places stay empty before the first day.
        val days: List<LocalDate?> = List(month.atDay(1).dayOfWeek.value - 1) { null } +
            (1..month.lengthOfMonth()).map(month::atDay)
        days.chunked(7).forEach { week ->
            Row {
                week.forEach { day ->
                    if (day == null) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        Day(
                            day = day,
                            from = from,
                            to = to,
                            enabled = !day.isAfter(today),
                            onClick = {
                                val next = pickDay(from, to, day)
                                first = next.first.toEpochDay()
                                last = next.second?.toEpochDay()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    Inset {
        FootButton(
            text = if (from == null) {
                stringResource(R.string.dates_choose)
            } else {
                stringResource(R.string.period_show_dates, datesText(from, to ?: from))
            },
            onClick = { if (from != null) onChoose(PeriodChoice.Custom(from, to ?: from)) },
            enabled = from != null,
        )
    }
}

/**
 * One day of the calendar. The first and last day are filled, the days between them are tinted,
 * and TalkBack says which of these a day is.
 *
 * Throws no exceptions.
 *
 * @param day the day.
 * @param from first chosen day, or `null`.
 * @param to last chosen day, or `null`.
 * @param enabled whether it can be chosen.
 * @param onClick called when the user taps it.
 * @param modifier gives it its place.
 */
@Composable
private fun Day(
    day: LocalDate,
    from: LocalDate?,
    to: LocalDate?,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = TaxiTheme.colors
    val end = day == from || day == to
    val between = from != null && to != null && day > from && day < to
    val role = when (day) {
        from -> stringResource(R.string.period_first_day)
        to -> stringResource(R.string.period_last_day)
        else -> null
    }
    val said = SPOKEN_DAY.format(day)
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(CellShape)
            .background(
                when {
                    end -> colors.act
                    between -> colors.soft
                    else -> colors.bg
                },
            )
            .selectable(end || between, enabled, Role.Button, onClick = onClick)
            .semantics {
                contentDescription = said
                if (role != null) stateDescription = role
            }
            .heightIn(min = 48.dp),
    ) {
        Text(
            text = day.dayOfMonth.toString(),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (end) FontWeight.SemiBold else FontWeight.Normal,
            ),
            color = when {
                end -> colors.on
                enabled -> colors.ink
                else -> colors.mute
            },
        )
    }
}
