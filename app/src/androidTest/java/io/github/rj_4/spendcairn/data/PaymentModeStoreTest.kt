package io.github.rj_4.spendcairn.data

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the payment mode that is kept in the phone's preferences. */
class PaymentModeStoreTest {
    private val preferences = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("made-up-test", Context.MODE_PRIVATE)

    /** Deletes what the test stored. Throws no exceptions. */
    @After
    fun forget() {
        preferences.edit().clear().commit()
    }

    /**
     * UPI until a mode is remembered, which a new store then reads, and UPI again once it is
     * forgotten. A stored name that the app does not know counts as none.
     *
     * @throws AssertionError if another mode comes back.
     */
    @Test
    fun exp2_theLastModeIsRememberedAndUpiTheFirstTime() {
        forget()
        assertEquals(PaymentMode.UPI, PreferencesPaymentModeStore(preferences).lastUsed())

        PreferencesPaymentModeStore(preferences).remember(PaymentMode.CASH)

        assertEquals(PaymentMode.CASH, PreferencesPaymentModeStore(preferences).lastUsed())
        PreferencesPaymentModeStore(preferences).forget()
        assertEquals(PaymentMode.UPI, PreferencesPaymentModeStore(preferences).lastUsed())
        preferences.edit().putString("lastPaymentMode", "MADE_UP").commit()
        assertEquals(PaymentMode.UPI, PreferencesPaymentModeStore(preferences).lastUsed())
    }
}
