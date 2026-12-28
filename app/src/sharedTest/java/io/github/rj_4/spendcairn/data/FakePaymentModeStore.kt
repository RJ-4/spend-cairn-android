package io.github.rj_4.spendcairn.data

/**
 * Remembers the payment mode in memory, for the unit tests and the UI tests.
 *
 * @property mode the remembered mode. UPI stands for none, as in the app.
 */
class FakePaymentModeStore(var mode: PaymentMode = PaymentMode.UPI) : PaymentModeStore {
    /**
     * The remembered mode.
     *
     * Throws no exceptions.
     *
     * @return [mode].
     */
    override fun lastUsed() = mode

    /**
     * Keeps the mode.
     *
     * Throws no exceptions.
     *
     * @param mode how it was paid.
     */
    override fun remember(mode: PaymentMode) {
        this.mode = mode
    }

    /** Goes back to no remembered mode. Throws no exceptions. */
    override fun forget() {
        mode = PaymentMode.UPI
    }
}
