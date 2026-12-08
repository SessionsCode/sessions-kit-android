// Sessions Kit for Android — the public mirror's build (SessionsCode/sessions-kit-android).
// Generated from the Sessions monorepo: android-core/, buyer/ and kit/ are
// copies of packages/android-core, packages/android-buyer and packages/android-kit.
// Change them there, never here.
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "sessions-kit-android"

// Sessions' Android core: auth, the GraphQL client, the design system.
include(":android-core")
project(":android-core").projectDir = file("android-core")

// The buyer screens Sessions' own apps share.
include(":buyer")
project(":buyer").projectDir = file("buyer")

// Sessions Kit: the public API.
include(":kit")
project(":kit").projectDir = file("kit")
