// The Android apps' shared core — the Kotlin twin of the iOS core:
// auth and sign-in, the GraphQL client, the design system (tokens, brand
// theme, components, skeletons, toasts, confirmations, motion) and small
// utilities (Money, dates, load status, UiText).
//
// Not a build of its own: each app includes it as the `:android-core` project
// (see its settings.gradle.kts), so it compiles against that app's version
// catalog. Keep the aliases used here present in every including app's
// gradle/libs.versions.toml.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// What names this build, for the build code an app's settings show
// (`SessionsAppInfo.buildCode`, e.g. "rally-5930"): the commit count, the short
// commit hash and whether the tree had uncommitted changes. The iPhone apps
// stamp the same three into their Info.plist.
fun git(vararg args: String): String = runCatching {
    providers.exec {
        commandLine("git", "-C", rootDir.path, *args)
        isIgnoreExitValue = true
    }.standardOutput.asText.get().trim()
}.getOrDefault("")
val buildCommitCount = git("rev-list", "--count", "HEAD").toIntOrNull() ?: 0
val buildCommit = git("rev-parse", "--short=8", "HEAD")
val buildModified = buildCommit.isNotEmpty() && git("status", "--porcelain", "--untracked-files=no").isNotEmpty()

android {
    namespace = "website.sessions.core"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
        buildConfigField("int", "SESSIONS_BUILD_NUMBER", "$buildCommitCount")
        buildConfigField("String", "SESSIONS_BUILD_COMMIT", "\"$buildCommit\"")
        buildConfigField("boolean", "SESSIONS_BUILD_MODIFIED", "$buildModified")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        // `BuildConfig.DEBUG` gates the debug-only sign-in-link redemption in AuthClient;
        // the library's debug variant builds with the app's.
        buildConfig = true
    }
}

// AGP 9's built-in Kotlin: no kotlin-android plugin, compiler options here.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// No instrumented tests here — the apps carry those — so skip the androidTest
// variant (and the classpath lint would otherwise resolve for it).
androidComponents {
    beforeVariants { variant ->
        variant.enableAndroidTest = false
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    // Pinned to the apps' version so the library's own classpath (which lint
    // resolves) agrees with theirs rather than pulling an older transitive one.
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.coil.compose)
    // Business logos are often SVG marks; `SessionsImageLoader` decodes them.
    implementation(libs.coil.svg)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.credentials)
    // Push registration and drawing (`core.push`), shared by both apps.
    implementation(libs.firebase.messaging)
    implementation(libs.androidx.browser)
    // A brand's webfonts: fetched, and their WOFF2 unpacked (`fonts/`).
    implementation(libs.okhttp)
    implementation(libs.brotli.dec)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
