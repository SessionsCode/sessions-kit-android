// Sessions Kit for Android: the public SDK a business adds to its OWN app to
// show its Sessions schedule, booking, products, checkout and account — the
// native twin of the web embeds. A thin public facade
// (`website.sessions.kit`) over the buyer screens Sessions Go and Blueprint
// share (`buyer`) and the Android core (`android-core`):
// never copies of them.
//
// Like those two it is not a build of its own: a build includes it as the
// `:kit` project next to `:buyer` and `:android-core` and it compiles against
// that build's version catalog — the example app, and the public repository
// (SessionsCode/sessions-kit-android) that JitPack publishes.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "website.sessions.kit"
    compileSdk = 37

    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all { test ->
            // The fixtures both platforms' tests share (`packages/sessions-kit`
            // here, `fixtures/` in the published copy), and the buyer
            // screens' sources, whose every navigation the kit has to catch.
            val fixtures = file("../sessions-kit").takeIf { it.isDirectory } ?: file("../fixtures")
            test.systemProperty("sessionsKit.fixtures", fixtures.absolutePath)
            test.systemProperty("sessionsKit.buyerSources", project(":buyer").projectDir.resolve("src/main/java").absolutePath)
        }
    }
}

androidComponents {
    beforeVariants { variant ->
        variant.enableAndroidTest = false
    }
}

// AGP 9's built-in Kotlin. Explicit API mode: every public symbol says so and
// carries KDoc; everything else is internal.
kotlin {
    explicitApi()
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    // A business's own app gets Sessions' screens, not its push: the kit
    // registers no FirebaseMessagingService and never asks for a token, so
    // Firebase stays out of the host's dependencies (consumer-rules.pro
    // silences R8 about the push code that never runs).
    implementation(project(":android-core")) { exclude(group = "com.google.firebase") }
    implementation(project(":buyer")) { exclude(group = "com.google.firebase") }

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    // The public API speaks Compose (Modifier, Color, Dp, FontFamily).
    api(platform(libs.androidx.compose.bom))
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.coil.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.coroutines.test)
}
