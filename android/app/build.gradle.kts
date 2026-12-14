import java.io.FileInputStream
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    // **After the Android plugin, which is KSP's requirement rather than a preference.**
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.aion.calculator"
    compileSdk = 37
    compileSdkMinor = 1

    defaultConfig {
        applicationId = "com.aion.calculator"
        minSdk = 26
        targetSdk = 37
        versionCode = 2
        versionName = "1.0.1"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // **Release signing is populated only from a `keystore.properties` at the repo root, and its
    // absence is a warning rather than an error.** The `release` signing config below reads
    // `storeFile` (resolved relative to the root dir), `storePassword`, `keyAlias` and
    // `keyPassword` from that file, and the `release` build type applies the config only when the
    // file exists; **when it does not, the release build assembles unsigned and prints
    // `WARNING: release signing not configured — release build will be unsigned`**. Unsigned-with-
    // warning instead of failing, because the key belongs to the owner alone: a clone, a
    // contributor's machine and an audit build can none of them hold it, so a hard failure here
    // would gate every build that is not a release on a secret most builders legitimately cannot
    // have — while a silent unsigned release would be worse than either, an artifact that looks
    // shippable and is not. The warning is the middle course: the build stays boring and always
    // works, and the one time signing matters the log says, at configure time, that this artifact
    // carries no signature. **Debug signing is untouched** and remains whatever AGP provides,
    // because installing a debug build on a device never needed the owner's key.
    //
    // **The properties file lives at the root and is git-ignored, because the build file is tracked
    // and the passwords must never be.** `keystore.properties` holds credentials, so it lives
    // outside any tracked file — at the root, where `storeFile` resolves relative to the root dir
    // regardless of which module is being configured — and `.gitignore` carries `keys/` and
    // `keystore.properties` (plus `*.jks`, `*.keystore`, `*.key`, `*.apk` and `*.aab`) so that a
    // routine `git add -A` cannot sweep the file, or the keystore it points at, into history. A
    // signing key committed even once cannot be un-committed; rotating it breaks updates for
    // every installed copy, so the ignore rules were laid down before the keystore was generated
    // rather than tidied up afterwards.
    //
    // **The keystore itself sits in the `keys/` staging directory until the owner moves it.**
    // Generation writes `calcaion-release.jks` into `keys/` — ignored, and therefore present only
    // on the owner's machine — and the properties file points `storeFile` at that staged copy for
    // now. Staging first means the generation step can never place key material in a tracked
    // location by accident, whatever directory the shell happens to start in; the owner's later
    // move to its permanent home is then a matter of moving the file and updating the one
    // `storeFile` line, while nothing about this build file changes. Until that owner-present
    // step runs, there is deliberately no `keystore.properties` in this tree at all, and this
    // block configures nothing.
    val releaseKeystorePropertiesFile = rootProject.file("keystore.properties")
    val releaseSigningProperties = Properties().apply {
        if (releaseKeystorePropertiesFile.isFile) {
            FileInputStream(releaseKeystorePropertiesFile).use { load(it) }
        }
    }
    val releaseSigningConfigured = releaseKeystorePropertiesFile.isFile

    signingConfigs {
        if (releaseSigningConfigured) {
            create("release") {
                storeFile = rootProject.file(releaseSigningProperties.getProperty("storeFile"))
                storePassword = releaseSigningProperties.getProperty("storePassword")
                keyAlias = releaseSigningProperties.getProperty("keyAlias")
                keyPassword = releaseSigningProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            } else {
                println("WARNING: release signing not configured — release build will be unsigned")
            }
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            // **`isReturnDefaultValues` exists here for `CalculatorViewModelTest` and it is more
            // load-bearing than a first look suggests.** `SavedStateHandleSupport.createSavedStateHandle`
            // reaches the handle through `Bundle.getBundle`, because that is where a restored state would
            // arrive from, so building the real handle in a JVM unit test calls it — and with the default
            // `false` the mockable android.jar throws `Method getBundle in android.os.Bundle not mocked`.
            // **Measured: with this flag false, ten of `CalculatorViewModelTest`'s tests fail that way, and
            // the other 114 tests in this module are unaffected.** The two alternatives were both rejected:
            // `android.os.Bundle` is `final` at `compileSdk 34` so a test-source subclass cannot exist, and
            // a hand-written one would be a fake platform class to keep in step with every method androidx
            // calls on it; Robolectric is a new dependency this plan may not take.
            //
            // **The cost is that the `android.os.Bundle` in this suite is a hollow stub, not a Bundle that
            // returns null from one method.** Measured: `putString` then `size()` is `0`, and `getBundle` is
            // `null` — the writes are discarded, because every android.jar method body is a bare
            // `return default`. **So a JVM test that tried the save → `Bundle` → restore hop *in this
            // module* would pass vacuously**: writes discarded, the rebuilt handle empty, "nothing came
            // back" satisfied by a stub that can never carry anything. This flag is what makes that
            // possible, and it is why the tests here assert against the *handle* — a `SavedStateHandle`
            // built by the real registry — and never against a round trip through platform state.
            //
            // **The hazard is scheduled, not hypothetical.** Spec §8.1 leaves the process-death hop to an
            // androidTest row that is still open; the day that hop is pulled down into `:app`, this flag
            // will hide a broken one behind a green run. `SavedStateHandleStubTest` states the stub's
            // behaviour in an assertion so the assumption is checked rather than remembered, and the hop
            // itself belongs on the other side of the device/emulator boundary.
            //
            // **Part C added a second thing this flag decides, and it is the same kind of thing: a real
            // SQLite.** Room's only `SupportSQLiteOpenHelper.Factory` reachable from a JVM unit test is
            // `FrameworkSQLiteOpenHelperFactory`, which opens a file through a `Context` — and with
            // this flag on, every `android.jar` method body is a bare `return default`, so
            // `context.applicationContext` is `null` and there is no database to open. **So the cap,
            // the eviction and the insert are not testable in this suite, and that is a fact about the
            // flag rather than about Room.** `RoomOnJvmTest` runs the builder and asserts the failure,
            // so the gap is a checked assumption rather than an excuse, and it names what would change
            // it: Robolectric, or the androidTest row, either of which this part may not take.
            isReturnDefaultValues = true
        }
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:engine"))
    implementation(project(":core:designsystem"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // **The one new dependency Part B is allowed, and the reason it is `datastore-preferences` and not
    // `datastore-preferences-core`.** §3.7 puts settings in DataStore Preferences, and the bare core
    // artifact carries the serializer and the `Preferences` type but not the one thing that needs a
    // `Context`: the `preferencesDataStore` delegate and `Context.preferencesDataStoreFile`, which are
    // what give the settings file a location. Taking the Android artifact rather than the core one is
    // the difference between a store this app can build and a serializer it has to place itself.
    //
    // **Version 1.1.1, pinned to this project's era rather than to the newest release available.** Superseded 2026-12-10 by the Haze 2.2 toolchain jump to 1.2.1; what follows is why 1.1.1 was right when it landed.
    // The catalogue pins `lifecycle` 2.8.4, the Compose BOM 2024.09.00 (which is compose-ui 1.7.0) and
    // `agp` 8.7.2 — all of them mid-2024 — and DataStore 1.1.1 is the release contemporaneous with them.
    // The next one, 1.1.2, is a year later and moves its transitive `kotlinx-coroutines` and `okio`
    // requirements forward, so a newest-first habit here would pull a coroutine core past the pinned
    // lifecycle line for a preferences file. **And 1.1.1 is what the Gradle cache already holds**, so the
    // resolution this plan asserts is the resolution that was measured.
    //
    // **No DI framework, no serializer library, no `kotlinx.coroutines` version change, no Room and no
    // annotation processor** — DataStore brings what it needs transitively and Room is Part C's. The
    // plain `kotlinx-coroutines-core` the flow types use is already on this module's classpath through
    // `lifecycle-runtime-compose`.
    implementation(libs.androidx.datastore.preferences)

    // **Part C's four, plus the one the catalogue already held.**
    //
    // **`room-runtime` and `room-ktx`, and `room-ktx` is not redundant with `room-runtime`.** The
    // runtime artifact is the database, the DAO interfaces and `@Database`; the ktx artifact is the
    // `withTransaction` suspend extension on `RoomDatabase` — which is where this part's cap is
    // enforced, because ruling "the eviction belongs in a transaction with the insert" is not
    // expressible with `room-runtime` alone. Taking the runtime without the ktx would put the
    // transaction on a hand-rolled `beginTransaction`/`endTransaction` pair, which is a second way
    // to be right about atomicity in a file that also has the room to be wrong about it.
    //
    // **Version 2.6.1, and it is the spec's own number rather than a newest-first habit.** Superseded 2026-12-10: Haze 2.2's toolchain (compileSdk 37.1) moved Room to 2.7.1; the minCompileSdk arithmetic below is recorded history. §7.2's
    // dependency table pins `Room 2.6.1 / KSP`, and risk R4 says "Room + KSP version must match the
    // Kotlin version" — so the two were chosen together by the plan that wrote this project, and
    // 2.6.1 is the release contemporaneous with `agp` 8.7.2 and `compileSdk 34`. **Measured from the
    // artifact rather than from its release notes: `room-runtime-android-2.6.1.aar`'s
    // `aar-metadata.properties` says `minCompileSdk=34`**, which is this project's `compileSdk`
    // exactly; the next line, 2.7.1, requires 35 and is *also* in the local cache, so a newest-first
    // habit here would fail the build rather than merely be untidy. The cache holding 2.6.1 and the
    // resolution the plan asserts being the resolution that is measured are the same fact.
    //
    // **`navigation-compose` was already pinned here at 2.8.0 and was not on this module's
    // classpath.** Part C is what takes it, because Part C is what owns the settings route and §3.6
    // asks for a `NavHost` with typed route constants. It is the fifth line in this block and not a
    // sixth new dependency.
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    implementation(libs.androidx.navigation.compose)

    // **`room-compiler` through KSP, and KSP is the processor rather than kapt for two reasons that
    // are about this project rather than about KSP.** Kapt is a compiler plugin that rewrites bytecode
    // and runs in the Gradle worker, and Room's own guidance is that it slows the Kotlin compile; KSP
    // is a separate symbol-processing pass that reads the same Kotlin PSI the compiler does. **And
    // KSP 2.0.21-1.0.28 was the release whose version *is* the Kotlin version** — R4's whole condition (KSP moved to its own 2.3.x line with the 2026-12-10 toolchain jump; this project is on 2.3.15),
    // and the reason `2.0.21-1.0.28` rather than a bare `1.0.x`: a mismatched KSP fails with a
    // message about the Kotlin version and no stack trace worth reading. 2.2.21-2.0.5 is also in the
    // local cache and is for a Kotlin this project does not use.
    //
    // **This is the first annotation processor this project has, and the `ksp` plugin exists only for
    // this line.** The two Compose plugins above are compiler plugins and generate nothing at this
    // module's level, and the DataStore round brought no processor at all — which is why its own
    // report could say the graph moved nothing a compiler participates in.
    ksp(libs.androidx.room.compiler)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)

    // **`room-testing`, authorised and then measured to be useless in a JVM suite.** The artifact's
    // entire source surface at 2.6.1 is one file — `androidx/room/testing/MigrationTestHelper.kt`,
    // unpacked from the cached sources jar to check rather than assumed — and it is an
    // `InstrumentationRegistry` helper, so it needs the device boundary `:app` does not have. **It is
    // here because the brief authorises it, not because a test uses it, and nothing references it.**
    // That is a deliberate cost, recorded so the next reader does not go looking for the suite that
    // uses it. **The androidTest row §8.1 leaves open is the only place it would ever be used** — it is
    // a `MigrationTestHelper`, so the suite that needs it is one that migrates a database, and this
    // project has one schema version and no migration to run. **The price of carrying it until then is
    // one uncalled artifact on a test classpath**, and it is not worth moving the line to a source set
    // that does not exist yet to avoid that.
    testImplementation(libs.androidx.room.testing)

    // **What the resolved graph moved, measured by diffing `:app:dependencies
    // --configuration debugRuntimeClasspath` before and after this block: nothing this project pinned.**
    // Room 2.6.1 wants `androidx.sqlite:sqlite` and `androidx.sqlite:sqlite-framework` 2.4.0,
    // `androidx.arch.core:core-runtime` 2.2.0 and `androidx.annotation:annotation-experimental`
    // 1.1.0-rc01. `core-runtime` was already resolved at exactly 2.2.0, and `annotation-experimental`
    // at 1.4.0 — so the annotation line moves *up* from the release candidate Room asks for, never
    // down. `sqlite` and `sqlite-framework` are coordinates nothing else here has an opinion about.
    // `navigation-compose` 2.8.0 asks for `lifecycle-runtime-compose` 2.8.0 and
    // `lifecycle-viewmodel-compose` 2.8.0, and both resolve *up* to the 2.8.4 this project pins —
    // the same direction as the annotation line, and the reason the pins stay where they are.
    // **`kotlinx-coroutines-core` is untouched at 1.7.3**, which is the one line the DataStore round
    // had to argue about and the one neither of these libraries has an opinion on.
}
