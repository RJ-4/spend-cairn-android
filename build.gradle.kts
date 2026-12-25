// Plugin versions for all modules. Each module applies the plugins it needs.
plugins {
    alias(libs.plugins.android.application) apply false
    // Kotlin support is built into the Android plugin. These two also set the Kotlin version it uses.
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kover) apply false
}
