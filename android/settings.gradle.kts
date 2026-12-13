pluginManagement {
    repositories {
        // **The two real plugin repositories come first here, and that inverts §7.2's "Aliyun mirrors
        // first" — measured, and the inversion is confined to this block.**
        //
        // Part C adds KSP, and a KSP plugin marker is a **`pom`-only module**: there is no `.jar` for
        // it, and asking for one must be answered with "not here". **The aliyun mirrors answer a
        // request for a missing artifact with `502 Bad Gateway` rather than `404`, and Gradle does not
        // fall through to the next repository after a server error** — it retries three times and then
        // fails the whole resolution. The `--info` log is unambiguous: the marker `.pom` *downloaded*
        // successfully, the `.sha1` GET 502'd and was shrugged off, and then the `.jar` HEAD 502'd
        // three times and the build stopped. `gradlePluginPortal()` and `mavenCentral()` both answer
        // 404 for that jar and 200 for the real artifact beside it (`symbol-processing-gradle-plugin-
        // 2.0.21-1.0.28.jar`, checked), so putting them first makes plugin resolution behave.
        //
        // **The aliyun mirrors are still listed, and still serve everything this project already
        // resolved through them** — the whole of the existing build continues to come from the same
        // three places, and `dependencyResolutionManagement` below is byte-for-byte unchanged, because
        // every Room artifact is on Google's maven and the google mirror answers all four with 200.
        // **This is a deviation from the spec's repository ruling and it is recorded as one** in the
        // part report: the ruling's intent was resolution speed, and two of the three plugin
        // repositories here are the ones a plugin marker lives on.
        gradlePluginPortal()
        mavenCentral()
        maven { url = uri("https://maven.aliyun.com/repository/gradle-plugin") }
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/central") }
        google()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("https://maven.aliyun.com/repository/google") }
        maven { url = uri("https://maven.aliyun.com/repository/central") }
        google()
        mavenCentral()
    }
}

rootProject.name = "AionCalculator"

include(":app")
include(":core:engine")
include(":core:designsystem")
