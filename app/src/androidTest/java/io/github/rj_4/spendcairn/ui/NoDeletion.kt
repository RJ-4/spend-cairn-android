package io.github.rj_4.spendcairn.ui

import io.github.rj_4.spendcairn.ui.profile.AccountDeletion
import io.github.rj_4.spendcairn.ui.session.Deletion
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The deletion of the account for tests of screens that do not delete it.
 *
 * Throws no exceptions.
 *
 * @return one that does nothing.
 */
fun noDeletion() = AccountDeletion(MutableStateFlow(Deletion.IDLE), delete = {}, dismiss = {})
