package io.github.rj_4.spendcairn.ui.signedin

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.paymentModeStore
import io.github.rj_4.spendcairn.ui.expenseform.AddExpenseRoute
import io.github.rj_4.spendcairn.ui.session.MessageScreen
import io.github.rj_4.spendcairn.ui.session.Pile

/**
 * Everything a user who is in sees. The screens of the expenses plug in here: the list and the
 * expense form in [ExpenseScreens]. Until the list is built, it shows the name, "Add expense" and
 * "Log out".
 *
 * A ViewModel made here or below lives until the user is no longer in.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name.
 * @param expenses the user's expenses, for the screens.
 * @param drafts saved state that keeps what is typed when Android ends the process.
 * @param onLogOut called when the user taps "Log out".
 * @param modifier changes the size or place of the screen.
 */
@Composable
fun SignedInScreen(
    displayName: String,
    expenses: ExpenseRepository,
    drafts: SavedStateHandle,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val paymentModes = remember(context) { paymentModeStore(context) }
    ExpenseScreens(
        list = { onAdd, _ ->
            MessageScreen(
                pile = Pile.LoggedIn,
                title = stringResource(R.string.logged_in_title, displayName),
                paragraphs = listOf(stringResource(R.string.logged_in_text)),
                modifier = modifier,
                button = stringResource(R.string.add_expense),
                onClick = onAdd,
                second = stringResource(R.string.log_out),
                onSecond = onLogOut,
            )
        },
        // Editing, plan step 3.7, will use the ID. Nothing opens the form with one yet.
        form = { id, onClose ->
            if (id == null) AddExpenseRoute(expenses, drafts, paymentModes, onClose, modifier)
        },
    )
}

/**
 * Shows the list, or the expense form on top of it. A plain state says which one, so no navigation
 * library is needed.
 *
 * The list keeps its ViewModels and its saved state, such as the scroll position, while the form
 * is open. Each opening of the form gets new ViewModels, which are gone when it closes. The back
 * button closes the form, unless the form handles it itself.
 *
 * Throws no exceptions.
 *
 * @param list the first screen. It calls `onAdd` for a new expense and `onOpen` with the ID of one
 *   to edit.
 * @param form the expense form. Its `id` is `null` for a new expense. It calls `onClose` when it
 *   is done.
 */
@Composable
fun ExpenseScreens(
    list: @Composable (onAdd: () -> Unit, onOpen: (id: String) -> Unit) -> Unit,
    form: @Composable (id: String?, onClose: () -> Unit) -> Unit,
) {
    // Both survive a turned phone.
    var formOpen by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val kept = rememberSaveableStateHolder()
    if (formOpen) {
        val close = { formOpen = false }
        BackHandler(onBack = close)
        CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner()) {
            form(editing, close)
        }
    } else {
        kept.SaveableStateProvider("list") {
            list(
                {
                    editing = null
                    formOpen = true
                },
                { id ->
                    editing = id
                    formOpen = true
                },
            )
        }
    }
}
