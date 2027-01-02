package io.github.rj_4.spendcairn.ui.expenseform

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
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
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.AmountProblem
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.CollectionRef
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.data.PaymentModeStore
import io.github.rj_4.spendcairn.data.RepaymentStatus
import io.github.rj_4.spendcairn.data.formatAmount
import io.github.rj_4.spendcairn.ui.expense.CategoryBadge
import io.github.rj_4.spendcairn.ui.expense.DAY_AND_MONTH
import io.github.rj_4.spendcairn.ui.expense.PICKER_WIDTH
import io.github.rj_4.spendcairn.ui.expense.ScreenHeader
import io.github.rj_4.spendcairn.ui.expense.shrunkToFit
import io.github.rj_4.spendcairn.ui.expense.WHOLE_DATE
import io.github.rj_4.spendcairn.ui.expense.dateFromPicker
import io.github.rj_4.spendcairn.ui.expense.label
import io.github.rj_4.spendcairn.ui.expense.toPickerMillis
import io.github.rj_4.spendcairn.ui.session.FootButton
import io.github.rj_4.spendcairn.ui.theme.TaxiTheme
import java.time.Clock
import java.time.LocalDate

/**
 * The form for a new expense, connected to its ViewModel. It takes the back button, so that a
 * closed form leaves nothing behind. It reads the date again when the app comes back.
 *
 * Throws no exceptions.
 *
 * @param expenses where the expense is stored.
 * @param collections the user's collections, for the panel that ticks them.
 * @param drafts saved state that keeps what was typed when Android ends the process.
 * @param paymentModes remembers the last used payment mode.
 * @param onClose called when the expense is saved, or the user closes the form.
 * @param modifier changes the size or place of the screen.
 * @param clock gives the current moment. Tests replace it.
 */
@Composable
internal fun AddExpenseRoute(
    expenses: ExpenseRepository,
    collections: CollectionRepository,
    drafts: SavedStateHandle,
    paymentModes: PaymentModeStore,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    clock: Clock = Clock.systemUTC(),
) {
    val form = viewModel { ExpenseFormViewModel(expenses, collections, drafts, paymentModes, clock) }
    // Back is taken also while the form cannot close, so that nothing else closes it then.
    val close = { if (form.discard()) onClose() }
    BackHandler(onBack = close)
    LifecycleResumeEffect(form) {
        form.refreshToday()
        onPauseOrDispose {}
    }
    if (form.state.saved) {
        LaunchedEffect(Unit) { onClose() }
    }
    ExpenseFormScreen(
        picker = form.picker,
        state = form.state,
        onChange = form::change,
        onSave = form::save,
        onClose = close,
        onYesterday = form::chooseYesterday,
        onPickDate = form::refreshToday,
        modifier = modifier,
    )
}

/**
 * The expense form, as `add.png`, `err.png` and `off.png` in the design for a new expense, and as
 * `plain.png`, `edit.png` and `less.png` for a stored one. The fields scroll, and "Save" stays at
 * the bottom, above the keyboard.
 *
 * Whatever opens a sheet or a dialog over the form first takes the cursor out of its field. A field
 * that keeps the cursor brings the keyboard back when the window above it closes, and then "Save"
 * moves up while the user goes to tap it.
 *
 * Throws no exceptions.
 *
 * @param state what to show.
 * @param picker the panel that ticks collections.
 * @param onChange called when the user types or chooses something.
 * @param onSave called when the user taps "Save expense" or "Retry".
 * @param onClose called when the user closes the form. It cannot while the expense is sent.
 * @param onYesterday called when the user chooses "Yesterday".
 * @param onPickDate called before the date picker opens, so that [state] has today's date.
 * @param modifier changes the size or place of the screen.
 * @param onDelete called when the user taps the bin of a stored expense, or `null` for a new one.
 * @param scroll where the fields are scrolled to.
 */
@Composable
internal fun ExpenseFormScreen(
    state: ExpenseFormState,
    picker: CollectionPicker,
    onChange: ((ExpenseDraft) -> ExpenseDraft) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onYesterday: () -> Unit,
    onPickDate: () -> Unit,
    modifier: Modifier = Modifier,
    onDelete: (() -> Unit)? = null,
    scroll: ScrollState = rememberScrollState(),
) {
    val stored = onDelete != null
    val colors = TaxiTheme.colors
    val focus = LocalFocusManager.current
    val billFocus = remember { FocusRequester() }
    // A new form starts in the bill amount, with the keyboard, so that adding is quick (EXP-11).
    LaunchedEffect(Unit) {
        if (state.draft.bill.isEmpty()) billFocus.requestFocus()
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        ScreenHeader(
            title = stringResource(if (stored) R.string.edit_expense else R.string.add_expense),
            onClose = onClose,
            enabled = !state.saving,
            back = stored,
        ) {
            if (onDelete != null) {
                DeleteAction(
                    onClick = {
                        focus.clearFocus()
                        onDelete()
                    },
                    enabled = !state.saving && !picker.state.creating,
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scroll)
                .padding(start = 18.dp, end = 18.dp, bottom = 12.dp),
        ) {
            val bill = Modifier.focusRequester(billFocus)
            FormFields(state, picker, stored, onChange, onYesterday, onPickDate, bill)
        }
        state.problem?.let { ProblemBanner(it) }
        FootButton(
            text = stringResource(
                when {
                    state.saving -> R.string.saving
                    state.problem != null -> R.string.retry
                    stored -> R.string.save_changes
                    else -> R.string.save_expense
                },
            ),
            onClick = {
                // The keyboard goes, so that the messages can be seen.
                focus.clearFocus()
                onSave()
            },
            enabled = !state.saving && !picker.state.creating,
        )
    }
}

/**
 * The bin at the top of a stored expense.
 *
 * Throws no exceptions.
 *
 * @param onClick called when the user taps it.
 * @param enabled whether it can be tapped.
 */
@Composable
private fun DeleteAction(onClick: () -> Unit, enabled: Boolean) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        colors = IconButtonDefaults.iconButtonColors(contentColor = TaxiTheme.colors.ink),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_trash),
            contentDescription = stringResource(R.string.delete_expense),
            modifier = Modifier.size(22.dp),
        )
    }
}

/**
 * The fields, in the order of the design. The amounts, category, collections and notes of the
 * collapsed part show only when the form is expanded (EXP-3, COL-12), but the category of a
 * stored expense shows always.
 * A refused "Save" scrolls to the first message, and typing never scrolls to one.
 *
 * Throws no exceptions.
 *
 * @param state what to show.
 * @param picker the panel that ticks collections.
 * @param stored whether the expense is stored already.
 * @param onChange called when the user types or chooses something.
 * @param onYesterday called when the user chooses "Yesterday".
 * @param onPickDate called before the date picker opens.
 * @param modifier for the bill amount, so that the screen can put the cursor there.
 */
@Composable
private fun FormFields(
    state: ExpenseFormState,
    picker: CollectionPicker,
    stored: Boolean,
    onChange: ((ExpenseDraft) -> ExpenseDraft) -> Unit,
    onYesterday: () -> Unit,
    onPickDate: () -> Unit,
    modifier: Modifier,
) {
    val draft = state.draft
    val enabled = !state.saving
    val messages = state.problems.mapValues { (_, problem) -> problem.words() }
    val first = Field.entries.firstOrNull { it in messages }
    val places = remember { Field.entries.associateWith { BringIntoViewRequester() } }
    LaunchedEffect(state.refusals) { first?.let { places.getValue(it).bringIntoView() } }

    /**
     * Shows the message of a field, if it has one.
     *
     * Throws no exceptions.
     *
     * @param field the field.
     */
    @Composable
    fun messageOf(field: Field) {
        messages[field]?.let {
            FieldMessage(it, Modifier.bringIntoViewRequester(places.getValue(field)))
        }
    }

    BillField(
        value = draft.bill,
        onChange = { text -> onChange { it.copy(bill = text) } },
        enabled = enabled,
        problem = messages[Field.BILL],
        modifier = modifier,
    )
    messageOf(Field.BILL)
    if (draft.expanded) {
        Amounts(state, messages, onChange)
        messageOf(Field.PAID)
        messageOf(Field.EXPECTED_BACK)
        if (draft.shared) {
            Label(R.string.repayment_question)
            Choices(
                options = RepaymentStatus.entries.map { stringResource(it.label) },
                selected = draft.status.ordinal,
                onChoose = { index -> onChange { it.copy(status = RepaymentStatus.entries[index]) } },
                enabled = enabled,
                weights = listOf(1f, 1f, 1.35f),
            )
            messageOf(Field.STATUS)
        }
    }
    LineField(
        label = stringResource(R.string.description),
        value = draft.description,
        onChange = { text -> onChange { it.copy(description = text) } },
        enabled = enabled,
        problem = messages[Field.DESCRIPTION],
        oneLine = true,
    )
    messageOf(Field.DESCRIPTION)
    Label(R.string.date)
    DateChoice(
        date = draft.date,
        today = state.today,
        enabled = enabled,
        onChoose = { date -> onChange { it.copy(date = date) } },
        onYesterday = onYesterday,
        onPick = onPickDate,
    )
    messageOf(Field.DATE)
    Label(R.string.payment_mode)
    Choices(
        options = PaymentMode.entries.map { stringResource(it.label) },
        selected = draft.mode.ordinal,
        onChoose = { index -> onChange { it.copy(mode = PaymentMode.entries[index]) } },
        enabled = enabled,
        weights = listOf(1f, 1f, 1f),
    )
    messageOf(Field.MODE)
    if (draft.expanded || stored) {
        CategoryChoice(draft.category, enabled) { category -> onChange { it.copy(category = category) } }
        messageOf(Field.CATEGORY)
    }
    if (draft.expanded) {
        CollectionsChoice(draft.collections, picker, enabled) { made ->
            onChange { it.toggled(made) }
        }
        messageOf(Field.COLLECTIONS)
        LineField(
            label = stringResource(R.string.notes),
            value = draft.notes,
            onChange = { text -> onChange { it.copy(notes = text) } },
            enabled = enabled,
            problem = messages[Field.NOTES],
            oneLine = false,
            placeholder = stringResource(R.string.notes_hint),
        )
        messageOf(Field.NOTES)
    } else {
        MoreRow(if (stored) R.string.form_more_stored else R.string.form_more, enabled) {
            onChange { it.copy(expanded = true) }
        }
    }
}

/**
 * The strip with the amount paid, the expected back and what the user spends.
 *
 * Throws no exceptions.
 *
 * @param state what to show.
 * @param messages what is wrong, by field.
 * @param onChange called when the user types an amount.
 */
@Composable
private fun Amounts(
    state: ExpenseFormState,
    messages: Map<Field, String>,
    onChange: ((ExpenseDraft) -> ExpenseDraft) -> Unit,
) {
    val draft = state.draft
    AmountStrip {
        AmountCell(
            label = stringResource(R.string.amount_paid),
            value = draft.paidText,
            onChange = { text -> onChange { it.copy(paid = text) } },
            enabled = !state.saving,
            problem = messages[Field.PAID],
        )
        AmountCell(
            label = stringResource(R.string.expected_back),
            value = draft.expectedBack,
            onChange = { text -> onChange { it.copy(expectedBack = text) } },
            enabled = !state.saving,
            problem = messages[Field.EXPECTED_BACK],
            empty = "0",
        )
        draft.myExpense()?.let {
            ResultCell(stringResource(R.string.my_expense), formatAmount(it))
        }
    }
}

/**
 * The name above a group of buttons.
 *
 * Throws no exceptions.
 *
 * @param text the name.
 */
@Composable
private fun Label(@StringRes text: Int) {
    Text(
        text = stringResource(text),
        style = labelStyle(),
        modifier = Modifier.padding(top = 12.dp, bottom = 5.dp),
    )
}

/**
 * "Today", "Yesterday" or another day, which a date picker asks for. They are days in India, and
 * none is in the future.
 *
 * Throws no exceptions.
 *
 * @param date the chosen day, or `null` for today.
 * @param today the date in India.
 * @param enabled whether another day can be chosen.
 * @param onChoose called with the chosen day, `null` for today.
 * @param onYesterday called for "Yesterday". The caller works out the day, because [today] may
 *   be old when the form was open past midnight.
 * @param onPick called before the date picker opens.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateChoice(
    date: LocalDate?,
    today: LocalDate,
    enabled: Boolean,
    onChoose: (LocalDate?) -> Unit,
    onYesterday: () -> Unit,
    onPick: () -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val chosen = date ?: today
    val selected = when (chosen) {
        today -> 0
        today.minusDays(1) -> 1
        else -> 2
    }
    Choices(
        options = listOf(
            stringResource(R.string.today),
            stringResource(R.string.yesterday),
            if (selected == 2) dayText(chosen, today) else stringResource(R.string.other_date),
        ),
        selected = selected,
        onChoose = { index ->
            when (index) {
                0 -> onChoose(null)
                1 -> onYesterday()
                else -> {
                    focus.clearFocus()
                    onPick()
                    picking = true
                }
            }
        },
        enabled = enabled,
        weights = listOf(1f, 1f, 1.2f),
        icons = mapOf(2 to R.drawable.ic_calendar),
    )
    if (picking) {
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = chosen.toPickerMillis(),
            yearRange = 1900..today.year,
            selectableDates = object : SelectableDates {
                /**
                 * Says whether a day of the picker can be tapped.
                 *
                 * Throws no exceptions.
                 *
                 * @param utcTimeMillis the start of the day in UTC, which is how the picker names it.
                 * @return `true` for a day that an expense may have.
                 */
                override fun isSelectableDate(utcTimeMillis: Long) =
                    canChoose(dateFromPicker(utcTimeMillis), today)

                /**
                 * Says whether a year of the picker can be tapped.
                 *
                 * Throws no exceptions.
                 *
                 * @param year the year.
                 * @return `true` up to the year of today in India.
                 */
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            modifier = Modifier.shrunkToFit(PICKER_WIDTH),
            confirmButton = {
                TextButton(
                    onClick = {
                        picker.selectedDateMillis?.let { onChoose(dateFromPicker(it)) }
                        picking = false
                    },
                ) { Text(stringResource(R.string.dialog_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        ) {
            // With large text or on a short screen, the calendar scrolls above the buttons.
            DatePicker(picker, modifier = Modifier.verticalScroll(rememberScrollState()))
        }
    }
}

/**
 * A day as the third date button shows it, such as "21 Dec", with the year if it is another one.
 *
 * Throws no exceptions.
 *
 * @param date the day.
 * @param today the date in India.
 * @return the text.
 */
private fun dayText(date: LocalDate, today: LocalDate): String =
    (if (date.year == today.year) DAY_AND_MONTH else WHOLE_DATE).format(date)

/**
 * The row that shows the chosen category and opens the sheet to choose one (CAT-1). A name that
 * does not fit beside the label, as with large text, goes below it, so that neither breaks inside
 * a word (UX-2).
 *
 * Throws no exceptions.
 *
 * @param category the chosen one, or `null`.
 * @param enabled whether another one can be chosen.
 * @param onChoose called with the chosen category.
 */
@Composable
private fun CategoryChoice(category: Category?, enabled: Boolean, onChoose: (Category) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val colors = TaxiTheme.colors
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .bottomLine(colors.line, 1f)
            .clickable(enabled = enabled, role = Role.Button) {
                focus.clearFocus()
                choosing = true
            }
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
    ) {
        Text(
            text = stringResource(R.string.category),
            style = labelStyle(),
            modifier = Modifier.padding(end = 8.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (category != null) CategoryBadge(category)
            Text(
                text = stringResource(category?.label ?: R.string.category_none),
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp),
                color = colors.ink,
                // The arrow is measured first, so that a long name cannot push it away.
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
                painter = painterResource(R.drawable.ic_down),
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    if (choosing) {
        CategorySheet(
            selected = category,
            onChoose = {
                onChoose(it)
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }
}

/**
 * The row that names the first ticked collection and how many more there are, and opens the
 * panel that ticks them (COL-12).
 *
 * Throws no exceptions.
 *
 * @param ticked the ticked collections, by name.
 * @param picker the panel.
 * @param enabled whether they can be changed.
 * @param onToggle called when the user ticks one or takes a tick away.
 */
@Composable
private fun CollectionsChoice(
    ticked: List<CollectionRef>,
    picker: CollectionPicker,
    enabled: Boolean,
    onToggle: (CollectionRef) -> Unit,
) {
    val focus = LocalFocusManager.current
    val colors = TaxiTheme.colors
    val value = MaterialTheme.typography.bodyLarge.copy(fontSize = 16.sp)
    FlowRow(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .bottomLine(colors.line, 1f)
            .clickable(enabled = enabled, role = Role.Button) {
                focus.clearFocus()
                picker.open()
            }
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
    ) {
        Text(
            text = stringResource(R.string.form_collections),
            style = labelStyle(),
            modifier = Modifier.padding(end = 8.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = ticked.firstOrNull()?.name
                    ?: stringResource(R.string.form_collections_none),
                style = value,
                color = colors.ink,
                // The count and the arrow are measured first, so that a long name leaves them.
                modifier = Modifier.weight(1f, fill = false),
            )
            val more = ticked.size - 1
            if (more > 0) {
                val spoken = pluralStringResource(R.plurals.form_collections_more_spoken, more, more)
                Text(
                    text = stringResource(R.string.form_collections_more, more),
                    style = value,
                    color = colors.mute,
                    modifier = Modifier.semantics { contentDescription = spoken },
                )
            }
            Icon(
                painter = painterResource(R.drawable.ic_down),
                contentDescription = null,
                tint = colors.ink,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    if (picker.state.open) {
        WhichCollections(picker, ticked.map { it.id }, onToggle)
    }
}

/**
 * The sheet from the bottom with the 13 categories and their icons. The chosen one has a tick.
 *
 * Throws no exceptions.
 *
 * @param selected the chosen category, or `null`.
 * @param onChoose called with a tapped category.
 * @param onDismiss called when the user closes the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySheet(selected: Category?, onChoose: (Category) -> Unit, onDismiss: () -> Unit) {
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
                text = stringResource(R.string.category),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                color = colors.ink,
                modifier = Modifier.padding(horizontal = 18.dp).semantics { heading() },
            )
            Category.entries.forEach { category ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(category == selected, role = Role.RadioButton) {
                            onChoose(category)
                        }
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                    CategoryBadge(category)
                    Text(
                        text = stringResource(category.label),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontWeight = if (category == selected) {
                                FontWeight.SemiBold
                            } else {
                                FontWeight.Normal
                            },
                        ),
                        color = colors.ink,
                        modifier = Modifier.weight(1f),
                    )
                    if (category == selected) {
                        Icon(
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                            tint = colors.ink,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

/**
 * The row that opens the collapsed part of the form (EXP-3).
 *
 * Throws no exceptions.
 *
 * @param text what it offers.
 * @param enabled whether it can be tapped.
 * @param onClick called when the user taps it.
 */
@Composable
private fun MoreRow(@StringRes text: Int, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        modifier = Modifier
            .padding(top = 8.dp)
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_plus),
            contentDescription = null,
            tint = TaxiTheme.colors.ink,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = stringResource(text),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = TaxiTheme.colors.ink,
            textAlign = TextAlign.Center,
            // Takes only its own width, so that the sign stays beside long text.
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/**
 * The band above the button that says why the expense is not saved, `.toast` in the design.
 * TalkBack reads it when it appears.
 *
 * Throws no exceptions.
 *
 * @param problem why the save did not work.
 */
@Composable
internal fun ProblemBanner(problem: SaveProblem) {
    val colors = TaxiTheme.colors
    val offline = problem == SaveProblem.NO_CONNECTION
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.ink)
            .padding(start = 18.dp, end = 18.dp, top = 11.dp, bottom = 9.dp)
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(
            painter = painterResource(if (offline) R.drawable.ic_offline else R.drawable.ic_warning),
            contentDescription = null,
            tint = colors.bg,
            modifier = Modifier.size(22.dp),
        )
        val style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp, color = colors.bg)
        Column {
            Text(
                text = stringResource(
                    when (problem) {
                        SaveProblem.NO_CONNECTION -> R.string.not_saved_offline
                        SaveProblem.TOO_MANY_TRIES -> R.string.not_saved_too_many
                        SaveProblem.OTHER -> R.string.not_saved_other
                    },
                ),
                style = style.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                text = stringResource(
                    if (problem == SaveProblem.TOO_MANY_TRIES) R.string.rate_limited_text
                    else R.string.typed_stays,
                ),
                style = style,
            )
        }
    }
}

/** The name of a repayment status, as the form shows it. Throws no exceptions. */
@get:StringRes
private val RepaymentStatus.label: Int
    get() = when (this) {
        RepaymentStatus.PENDING -> R.string.repayment_pending
        RepaymentStatus.RECEIVED -> R.string.repayment_received
        RepaymentStatus.NOT_COMING_BACK -> R.string.repayment_not_coming_back
    }

/**
 * What the screen says about a field.
 *
 * Throws no exceptions.
 *
 * @return the message in the words of the app, or of the server.
 */
@Composable
private fun FieldProblem.words(): String = when (this) {
    FieldProblem.BillMissing -> stringResource(R.string.bill_missing)
    FieldProblem.BillZero -> stringResource(R.string.bill_zero)
    FieldProblem.PaidMissing -> stringResource(R.string.paid_missing)
    is FieldProblem.NotAllowed -> stringResource(
        when (problem) {
            AmountProblem.EMPTY, AmountProblem.NOT_AN_AMOUNT -> R.string.amount_not_one
            AmountProblem.TOO_MANY_DECIMALS -> R.string.amount_decimals
            AmountProblem.TOO_LARGE -> R.string.amount_too_large
        },
    )
    is FieldProblem.ExpectedAbovePaid ->
        stringResource(R.string.expected_above_paid, formatAmount(paid))
    FieldProblem.CollectionsGone -> stringResource(R.string.form_collections_gone)
    FieldProblem.DescriptionMissing -> stringResource(R.string.description_missing)
    FieldProblem.DescriptionTooLong -> stringResource(R.string.description_too_long)
    FieldProblem.NotesTooLong -> stringResource(R.string.notes_too_long)
    is FieldProblem.Server -> message
}
