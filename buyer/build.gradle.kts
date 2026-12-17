// The buyer app, shared by Sessions Blueprint (the white-label app) and
// Sessions Go — the Kotlin twin of swift-core's
// SessionsVerticals, SessionsHomeBlocks and SessionsAccount: the public API's
// repositories and documents, the business home page and its blocks, the
// schedule and session page, booking and checkout, leagues, appointments,
// showtimes, challenges, reviews, alerts and the account screens.
//
// Screens read the business they are about from `LocalBusiness`: the white
// label provides its one pinned business, Go provides each business it opens.
//
// Like android-core it is not a build of its own: an app includes it
// as the `:buyer` project (see its settings.gradle.kts) next to
// `:android-core`, and it compiles against that app's version catalog. Keep
// the aliases used here present in both buyer apps' gradle/libs.versions.toml.
plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "website.sessions.buyer"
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
        // `BuildConfig.DEBUG` shows the developer settings entry on Account;
        // the library's debug variant builds with the app's.
        buildConfig = true
    }
}

// No instrumented tests here; the apps carry those.
androidComponents {
    beforeVariants { variant ->
        variant.enableAndroidTest = false
    }
}

// AGP 9's built-in Kotlin: no kotlin-android plugin, compiler options here.
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":android-core"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.coil.compose)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    // The next-booking Home Screen widget.
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.androidx.security.crypto)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.androidx.browser)
    implementation(libs.stripe.android)
    // Draws the check-in QR the door scanner reads.
    implementation(libs.zxing.core)
    // Scans a gift card's QR code into its field: Google's own scanner UI from Play services,
    // so no camera permission or CameraX in the buyer apps (Blueprint stays lean).
    implementation(libs.play.services.code.scanner)
    implementation(libs.firebase.messaging)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
