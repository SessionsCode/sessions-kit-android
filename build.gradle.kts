// Sessions Kit for Android — the mirror's root build. Plugin versions live in
// gradle/libs.versions.toml.
//
// Publishing: JitPack (jitpack.yml) builds a tag and publishes all three
// modules, so `com.github.SessionsCode.sessions-kit-android:kit:<tag>` brings the
// kit with the two modules it is built on. `./gradlew publishToMavenLocal`
// does the same locally.
plugins {
    alias(libs.plugins.android.library) apply false
    // Not applied anywhere (AGP 9 compiles Kotlin itself); declaring it puts
    // the catalog's Kotlin Gradle plugin on the classpath, so AGP's built-in
    // Kotlin uses the catalog's Kotlin rather than its bundled one.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

subprojects {
    // JitPack passes -Pgroup / -Pversion; gradle.properties has the local defaults.
    group = rootProject.findProperty("group")?.toString() ?: "com.github.SessionsCode.sessions-kit-android"
    version = rootProject.findProperty("version")?.toString() ?: "0.0.0-local"

    plugins.withId("com.android.library") {
        apply(plugin = "maven-publish")
        extensions.configure<com.android.build.api.dsl.LibraryExtension> {
            publishing {
                singleVariant("release") {
                    withSourcesJar()
                }
            }
        }
        afterEvaluate {
            extensions.configure<PublishingExtension> {
                publications {
                    create<MavenPublication>("release") {
                        from(components["release"])
                        artifactId = project.name
                        pom {
                            name.set(
                                when (project.name) {
                                    "kit" -> "Sessions Kit"
                                    "buyer" -> "Sessions Kit — buyer screens"
                                    else -> "Sessions Kit — core"
                                },
                            )
                            description.set("Sessions' schedule, booking, products, checkout and account inside your own Android app.")
                            url.set("https://github.com/SessionsCode/sessions-kit-android")
                            licenses {
                                license {
                                    name.set("Apache-2.0")
                                    url.set("https://www.apache.org/licenses/LICENSE-2.0")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
