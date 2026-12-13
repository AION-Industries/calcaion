plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    // **KSP arrives with Room and is the only annotation processor this project has.** `apply false`
    // like the rest, so the version is decided once here and `:app` asks for it by alias.
    alias(libs.plugins.ksp) apply false
}
