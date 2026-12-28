package io.github.rj_4.spendcairn.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences

/** Name under which the last used payment mode is stored. */
private const val LAST_MODE = "lastPaymentMode"

/** Remembers on the phone how the last expense was paid, to preselect it (EXP-2). */
interface PaymentModeStore {
    /**
     * The mode to preselect.
     *
     * Throws no exceptions.
     *
     * @return the mode of the last saved expense, or UPI if there is none yet.
     */
    fun lastUsed(): PaymentMode

    /**
     * Remembers the mode of an expense that was saved.
     *
     * Throws no exceptions.
     *
     * @param mode how it was paid.
     */
    fun remember(mode: PaymentMode)

    /**
     * Forgets the mode, for when the session ends: the next account on this phone did not use it.
     *
     * Throws no exceptions.
     */
    fun forget()
}

/**
 * Keeps the last used payment mode in the app's preferences.
 *
 * @property preferences where it is kept.
 */
class PreferencesPaymentModeStore(private val preferences: SharedPreferences) : PaymentModeStore {
    /**
     * Reads the stored mode.
     *
     * Throws no exceptions.
     *
     * @return the stored mode, or UPI if none is stored or the app no longer knows the stored name.
     */
    override fun lastUsed(): PaymentMode {
        val name = preferences.getString(LAST_MODE, null)
        return PaymentMode.entries.firstOrNull { it.name == name } ?: PaymentMode.UPI
    }

    /**
     * Stores the mode, in the background.
     *
     * Throws no exceptions.
     *
     * @param mode how it was paid.
     */
    @SuppressLint("UseKtx") // The KTX library is not one the app declares, for one line.
    override fun remember(mode: PaymentMode) =
        preferences.edit().putString(LAST_MODE, mode.name).apply()

    /**
     * Removes the stored mode, in the background.
     *
     * Throws no exceptions.
     */
    @SuppressLint("UseKtx") // As in remember.
    override fun forget() = preferences.edit().remove(LAST_MODE).apply()
}

/**
 * The store of the real app.
 *
 * Throws no exceptions.
 *
 * @param context any context of the app.
 * @return a store that keeps the mode in the preferences of the expense form.
 */
fun paymentModeStore(context: Context): PaymentModeStore = PreferencesPaymentModeStore(
    context.getSharedPreferences("expense_form", Context.MODE_PRIVATE),
)
