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
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.rj_4.spendcairn.data.CollectionRepository
import io.github.rj_4.spendcairn.data.ExpenseFilter
import io.github.rj_4.spendcairn.data.ExpenseRepository
import io.github.rj_4.spendcairn.data.ProfileRepository
import io.github.rj_4.spendcairn.data.paymentModeStore
import io.github.rj_4.spendcairn.ui.analysis.AnalysisRoute
import io.github.rj_4.spendcairn.ui.chat.ChatScreen
import io.github.rj_4.spendcairn.ui.collection.CollectionOver
import io.github.rj_4.spendcairn.ui.collection.CollectionRoute
import io.github.rj_4.spendcairn.ui.collection.rememberCollectionHost
import io.github.rj_4.spendcairn.ui.collections.CollectionsRoute
import io.github.rj_4.spendcairn.ui.expense.ExpensesTab
import io.github.rj_4.spendcairn.ui.expenseform.AddExpenseRoute
import io.github.rj_4.spendcairn.ui.expenseform.EditExpenseRoute
import io.github.rj_4.spendcairn.ui.home.HomeRoute
import io.github.rj_4.spendcairn.ui.list.ExpenseListRoute
import io.github.rj_4.spendcairn.ui.list.ExpenseListViewModel
import io.github.rj_4.spendcairn.ui.list.initialOf
import io.github.rj_4.spendcairn.ui.profile.AccountDeletion
import io.github.rj_4.spendcairn.ui.profile.ProfileRoute
import java.util.UUID

/** Key of the shown screen, Home, the list, Analysis or Chat, in the saved state. */
private const val TAB_KEY = "tab"

/** Key of the tab of the Expenses page, in the saved state. */
private const val EXPENSES_TAB_KEY = "expensesTab"

/** Key of whether Profile is open, in the saved state. */
private const val PROFILE_KEY = "profileOpen"

/** Key of the session's ID in the saved state, see [SavedForThisSession]. */
private const val SESSION_KEY = "session"

/**
 * Everything a user who is in sees. The main screens plug in here: Home, the list, Analysis and
 * Chat in [MainTabs], and the expense form over them in [ExpenseScreens]. Home is the first screen.
 * The add button of the bottom bar opens the form for a new expense, and a tap on a row of the list the
 * form of that expense. A tap on the avatar opens Profile over them.
 *
 * A ViewModel made here or below lives until the user is no longer in.
 *
 * Throws no exceptions.
 *
 * @param displayName the user's name.
 * @param expenses the user's expenses, for the screens.
 * @param profiles the user's profile, for the Profile screen.
 * @param collections the user's collections, for the screens that show them.
 * @param drafts saved state that keeps what is typed, and which main screen is shown, when
 *   Android ends the process. Logout empties it, so the next session also gets nothing that the
 *   screens kept with `rememberSaveable`, such as the open form.
 * @param installedVersion version name of the app, for the Profile screen.
 * @param onLogOut called when the user chooses "Log out".
 * @param deletion deletes the account, for the Profile screen.
 * @param modifier changes the size or place of the screen.
 */
@Composable
fun SignedInScreen(
    displayName: String,
    expenses: ExpenseRepository,
    profiles: ProfileRepository,
    collections: CollectionRepository,
    drafts: SavedStateHandle,
    installedVersion: String,
    onLogOut: () -> Unit,
    deletion: AccountDeletion,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val paymentModes = remember(context) { paymentModeStore(context) }
    // Where the ViewModels of the main screens live.
    val owner = checkNotNull(LocalViewModelStoreOwner.current)
    SavedForThisSession(drafts) {
        ProfileOver(
            saved = drafts,
            main = { onProfile ->
                // Above the form, so that an open collection keeps its place under it.
                val collectionHost = rememberCollectionHost(drafts)
                ExpenseScreens(
                    main = { onAdd, onOpen ->
                        CollectionOver(
                            host = collectionHost,
                            collection = { id, onClose ->
                                CollectionRoute(
                                    id = id,
                                    expenses = expenses,
                                    collections = collections,
                                    drafts = drafts,
                                    onOpen = onOpen,
                                    onClose = onClose,
                                    modifier = modifier,
                                )
                            },
                        ) { onOpenCollection, onNewCollection ->
                            MainTabs(
                                saved = drafts,
                                onAdd = onAdd,
                                onNewCollection = onNewCollection,
                                home = { bottomBar, showExpenses ->
                                    HomeRoute(
                                        displayName = displayName,
                                        expenses = expenses,
                                        onAdd = onAdd,
                                        onCategory = { filter ->
                                            filterList(owner, expenses, drafts, filter)
                                            showExpenses()
                                        },
                                        onProfile = onProfile,
                                        bottomBar = bottomBar,
                                        modifier = modifier,
                                    )
                                },
                                list = { bottomBar, showCollections ->
                                    ExpenseListRoute(
                                        displayName = displayName,
                                        expenses = expenses,
                                        drafts = drafts,
                                        onOpen = onOpen,
                                        onProfile = onProfile,
                                        bottomBar = bottomBar,
                                        modifier = modifier,
                                        onShowCollections = showCollections,
                                    )
                                },
                                collections = { bottomBar, showList ->
                                    CollectionsRoute(
                                        displayName = displayName,
                                        collections = collections,
                                        drafts = drafts,
                                        onOpen = onOpenCollection,
                                        onShowExpenses = showList,
                                        onProfile = onProfile,
                                        bottomBar = bottomBar,
                                        modifier = modifier,
                                    )
                                },
                                analysis = { bottomBar ->
                                    AnalysisRoute(
                                        displayName = displayName,
                                        expenses = expenses,
                                        drafts = drafts,
                                        onProfile = onProfile,
                                        bottomBar = bottomBar,
                                        modifier = modifier,
                                    )
                                },
                                chat = { bottomBar ->
                                    ChatScreen(
                                        initial = initialOf(displayName),
                                        onProfile = onProfile,
                                        bottomBar = bottomBar,
                                        modifier = modifier,
                                    )
                                },
                            )
                        }
                    },
                    form = { id, onClose ->
                        if (id == null) {
                            AddExpenseRoute(expenses, collections, drafts, paymentModes, onClose, modifier)
                        } else {
                            EditExpenseRoute(id, expenses, collections, drafts, onClose, modifier)
                        }
                    },
                )
            },
            profile = { onClose ->
                ProfileRoute(
                    displayName = displayName,
                    profiles = profiles,
                    drafts = drafts,
                    installedVersion = installedVersion,
                    deletion = deletion,
                    onLogOut = onLogOut,
                    onClose = onClose,
                    modifier = modifier,
                )
            },
        )
    }
}

/**
 * Gives [content] what it kept with `rememberSaveable` only in the session that kept it. Android
 * gives that state back after it ended the process, also when the session is over by then and
 * another account logs in. So it is filed under a random ID of the session, which [drafts] holds:
 * logout empties [drafts], and the next session gets a new ID.
 *
 * Throws no exceptions.
 *
 * @param drafts saved state that logout empties.
 * @param content the screens of the session.
 */
@Composable
private fun SavedForThisSession(drafts: SavedStateHandle, content: @Composable () -> Unit) {
    val session = remember(drafts) {
        drafts.get<String>(SESSION_KEY)
            ?: UUID.randomUUID().toString().also { drafts[SESSION_KEY] = it }
    }
    rememberSaveableStateHolder().SaveableStateProvider(session, content)
}

/**
 * Makes the expense list show a filter, for a category that was tapped on Home (HOME-5). The list
 * may not have been opened yet.
 *
 * Throws no exceptions.
 *
 * @param owner where the list's ViewModel lives.
 * @param expenses the user's expenses.
 * @param drafts saved state that logout empties, for a list that is not there yet.
 * @param filter which expenses.
 */
private fun filterList(
    owner: ViewModelStoreOwner,
    expenses: ExpenseRepository,
    drafts: SavedStateHandle,
    filter: ExpenseFilter,
) {
    var opened = false
    // A new one starts with the filter, so that nothing else is asked for first.
    val factory = viewModelFactory {
        initializer {
            opened = true
            ExpenseListViewModel(expenses, drafts, initial = filter)
        }
    }
    val list = ViewModelProvider(owner, factory)[ExpenseListViewModel::class.java]
    // One that was just opened is asking for the filter already.
    if (!opened) list.show(filter)
}

/**
 * Shows the main screens, or Profile on top of them. A plain state says which one.
 *
 * As under the expense form, the main screens keep their ViewModels and their saved state, so
 * Profile goes back to where the user was. Each opening of Profile gets new ViewModels, which are
 * gone when it closes. The back button closes Profile, unless Profile handles it itself.
 *
 * Whether it is open is kept in [saved], as the typed name is. So both are there again after the
 * user accepted a new privacy notice that a save asked for, and logout forgets both.
 *
 * Throws no exceptions.
 *
 * @param saved saved state that logout empties.
 * @param main the screens under Profile. It calls `onProfile` to open it.
 * @param profile the Profile screen. It calls `onClose` when the user goes back.
 */
@Composable
private fun ProfileOver(
    saved: SavedStateHandle,
    main: @Composable (onProfile: () -> Unit) -> Unit,
    profile: @Composable (onClose: () -> Unit) -> Unit,
) {
    val opened = remember(saved) { saved.getStateFlow(PROFILE_KEY, false) }
    val open by opened.collectAsStateWithLifecycle()
    val kept = rememberSaveableStateHolder()
    if (open) {
        val close = { saved[PROFILE_KEY] = false }
        BackHandler(onBack = close)
        CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner()) {
            profile(close)
        }
    } else {
        kept.SaveableStateProvider("under") { main { saved[PROFILE_KEY] = true } }
    }
}

/**
 * Home, the expense list, Analysis and Chat, switched by the bottom bar. A plain state says which
 * one. The back button on any of them but Home goes to Home, unless that screen has something of its
 * own to close first.
 *
 * Each keeps its saved state, such as the scroll position, while the other is shown.
 *
 * Which of them is shown is kept in [saved], which survives the end of the process and which
 * logout empties.
 *
 * The Expenses page has two tabs, the list and the collections (COL-4). Which of them is shown is
 * kept in [saved] too, and each keeps its own saved state.
 *
 * Throws no exceptions.
 *
 * @param saved saved state that logout empties.
 * @param onAdd called when the user taps the add button of the bar, except on the collections.
 * @param home the first screen. It shows `bottomBar` and calls `showExpenses` to go to the list
 *   with a new filter.
 * @param list the expense list. It shows `bottomBar` and calls `showCollections` for the other tab.
 * @param collections the list of collections. It shows `bottomBar` and calls `showExpenses` for the
 *   other tab.
 * @param onNewCollection called when the user taps the add button on the collections.
 * @param analysis the Analysis screen. It shows `bottomBar`.
 * @param chat the Chat screen. It shows `bottomBar`.
 */
@Composable
fun MainTabs(
    saved: SavedStateHandle,
    onAdd: () -> Unit,
    home: @Composable (bottomBar: @Composable () -> Unit, showExpenses: () -> Unit) -> Unit,
    list: @Composable (bottomBar: @Composable () -> Unit, showCollections: () -> Unit) -> Unit,
    collections: @Composable (bottomBar: @Composable () -> Unit, showExpenses: () -> Unit) -> Unit,
    onNewCollection: () -> Unit,
    analysis: @Composable (bottomBar: @Composable () -> Unit) -> Unit,
    chat: @Composable (bottomBar: @Composable () -> Unit) -> Unit,
) {
    // Survives a turned phone, the form and the end of the process, and starts at Home after a
    // logout.
    val tabs = remember(saved) { saved.getStateFlow(TAB_KEY, Tab.HOME) }
    val tab by tabs.collectAsStateWithLifecycle()
    val pages = remember(saved) { saved.getStateFlow(EXPENSES_TAB_KEY, ExpensesTab.EXPENSES) }
    val page by pages.collectAsStateWithLifecycle()
    val onCollections = tab == Tab.EXPENSES && page == ExpensesTab.COLLECTIONS
    val kept = rememberSaveableStateHolder()
    val bottomBar: @Composable () -> Unit = {
        BottomBar(
            selected = tab,
            onSelect = { saved[TAB_KEY] = it },
            addsCollection = onCollections,
            onAdd = if (onCollections) onNewCollection else onAdd,
        )
    }
    // Before the screens, so that theirs, such as closing the filter screen, come first.
    BackHandler(enabled = tab != Tab.HOME) { saved[TAB_KEY] = Tab.HOME }
    // The collections keep a saved state of their own, beside that of the list.
    kept.SaveableStateProvider(if (onCollections) ExpensesTab.COLLECTIONS else tab) {
        when (tab) {
            Tab.HOME -> home(bottomBar) {
                // A new filter starts at the top of the list.
                kept.removeState(Tab.EXPENSES)
                saved[EXPENSES_TAB_KEY] = ExpensesTab.EXPENSES
                saved[TAB_KEY] = Tab.EXPENSES
            }
            Tab.EXPENSES -> if (onCollections) {
                collections(bottomBar) { saved[EXPENSES_TAB_KEY] = ExpensesTab.EXPENSES }
            } else {
                list(bottomBar) { saved[EXPENSES_TAB_KEY] = ExpensesTab.COLLECTIONS }
            }
            Tab.ANALYSIS -> analysis(bottomBar)
            Tab.CHAT -> chat(bottomBar)
        }
    }
}

/**
 * Shows the main screens, or the expense form on top of them. A plain state says which one, so no
 * navigation library is needed.
 *
 * The main screens keep their ViewModels and their saved state, such as the scroll position, while
 * the form is open. Each opening of the form gets new ViewModels, which are gone when it closes.
 * The back button closes the form, unless the form handles it itself.
 *
 * Throws no exceptions.
 *
 * @param main Home, the list, Analysis and Chat. It calls `onAdd` for a new expense and `onOpen` with the ID of
 *   one to edit.
 * @param form the expense form. Its `id` is `null` for a new expense. It calls `onClose` when it
 *   is done.
 */
@Composable
fun ExpenseScreens(
    main: @Composable (onAdd: () -> Unit, onOpen: (id: String) -> Unit) -> Unit,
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
        kept.SaveableStateProvider("main") {
            main(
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
