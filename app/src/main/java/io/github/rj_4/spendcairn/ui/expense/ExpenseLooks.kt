package io.github.rj_4.spendcairn.ui.expense

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import io.github.rj_4.spendcairn.R
import io.github.rj_4.spendcairn.data.Category
import io.github.rj_4.spendcairn.data.PaymentMode
import io.github.rj_4.spendcairn.ui.theme.TaxiColors

/** The name of a category, as the app shows it. Throws no exceptions. */
@get:StringRes
internal val Category.label: Int
    get() = when (this) {
        Category.GROCERIES -> R.string.category_groceries
        Category.DINING -> R.string.category_dining
        Category.BILLS_RECHARGES -> R.string.category_bills_recharges
        Category.FUEL_TRANSPORT -> R.string.category_fuel_transport
        Category.SHOPPING -> R.string.category_shopping
        Category.ENTERTAINMENT -> R.string.category_entertainment
        Category.HEALTH -> R.string.category_health
        Category.INSURANCE -> R.string.category_insurance
        Category.EDUCATION -> R.string.category_education
        Category.TRAVEL -> R.string.category_travel
        Category.OTHER_HOUSEHOLD -> R.string.category_other_household
        Category.TAX_PAYMENTS -> R.string.category_tax_payments
        Category.OTHER -> R.string.category_other
    }

/** The icon of a category. Throws no exceptions. */
@get:DrawableRes
internal val Category.icon: Int
    get() = when (this) {
        Category.GROCERIES -> R.drawable.ic_category_groceries
        Category.DINING -> R.drawable.ic_category_dining
        Category.BILLS_RECHARGES -> R.drawable.ic_category_bills_recharges
        Category.FUEL_TRANSPORT -> R.drawable.ic_category_fuel_transport
        Category.SHOPPING -> R.drawable.ic_category_shopping
        Category.ENTERTAINMENT -> R.drawable.ic_category_entertainment
        Category.HEALTH -> R.drawable.ic_category_health
        Category.INSURANCE -> R.drawable.ic_category_insurance
        Category.EDUCATION -> R.drawable.ic_category_education
        Category.TRAVEL -> R.drawable.ic_category_travel
        Category.OTHER_HOUSEHOLD -> R.drawable.ic_category_other_household
        Category.TAX_PAYMENTS -> R.drawable.ic_category_tax_payments
        Category.OTHER -> R.drawable.ic_category_other
    }

/**
 * The stone colour of a category, as `TONE` in `designs/final/screens.js`. The design has no
 * Insurance and no Education. Insurance gets the second tone, unlike its neighbours Education and
 * Travel. Education gets the third, unlike its neighbours Insurance and Travel.
 *
 * Throws no exceptions.
 *
 * @param colors the colours of the current mode.
 * @return one of the five stone colours.
 */
internal fun Category.tone(colors: TaxiColors): Color = when (this) {
    Category.BILLS_RECHARGES, Category.ENTERTAINMENT, Category.OTHER_HOUSEHOLD -> colors.s1
    Category.SHOPPING, Category.INSURANCE, Category.TAX_PAYMENTS -> colors.s2
    Category.GROCERIES, Category.HEALTH, Category.EDUCATION -> colors.s3
    Category.DINING, Category.TRAVEL -> colors.s4
    Category.FUEL_TRANSPORT, Category.OTHER -> colors.s5
}

/** The name of a payment mode, as the app shows it. Throws no exceptions. */
@get:StringRes
internal val PaymentMode.label: Int
    get() = when (this) {
        PaymentMode.UPI -> R.string.mode_upi
        PaymentMode.CASH -> R.string.mode_cash
        PaymentMode.CREDIT_CARD -> R.string.mode_credit_card
        PaymentMode.DEBIT_CARD -> R.string.mode_debit_card
        PaymentMode.NETBANKING -> R.string.mode_netbanking
        PaymentMode.PREPAID_CARD -> R.string.mode_prepaid_card
        PaymentMode.WALLET_GIFT_CARD -> R.string.mode_wallet_gift_card
    }
