import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.aion.calculator.designsystem"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.haze.glass)

    // The two tooling artifacts are not interchangeable, and this module had only one of them.
    // `ui-tooling-preview` carries the `@Preview` annotation, so a gallery compiles and looks
    // correct. `ui-tooling` carries `ComposeViewAdapter`, the class layoutlib instantiates to
    // render anything at all — without it every preview in this module died with
    // `ClassNotFoundException: androidx.compose.ui.tooling.ComposeViewAdapter` during inflation,
    // before a line of this module ran. That is not a design-system defect and no source change
    // fixes it. `debugImplementation` so it is never in a release artifact, which is the same scope
    // `:app` already declares.
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
}
