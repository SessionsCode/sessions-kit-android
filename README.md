# Sessions Kit for Android

Sessions Kit puts your Sessions schedule, booking, products, checkout and account inside **your own Android app**. It is the native twin of the [Sessions embeds](https://go.sessions.website/build/embeds): one Jetpack Compose element per embed, drawn with Material's navigation, sheets, controls and type, and themed to match your app.

> This repository is generated from the Sessions monorepo on every release. Issues are welcome; pull requests can't be merged here.

Full guide: [go.sessions.website/build/embeds/android](https://go.sessions.website/build/embeds/android)

## Install

Requires Android 8.0 (API 26) and Jetpack Compose. Releases are published through JitPack:

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories { google(); mavenCentral(); maven("https://jitpack.io") }
}

// app/build.gradle.kts
dependencies {
    implementation("com.github.SessionsCode.sessions-kit-android:kit:v0.1.0")
}
```

## Name your business once

Add your handle to the manifest, and every element reads it:

```xml
<application …>
    <meta-data android:name="website.sessions.BUSINESS" android:value="your-handle" />
</application>
```

Or say it in code; an inner `SessionsProvider` overrides an outer one:

```kotlin
MyAppTheme {
    SessionsProvider(theme = SessionsTheme.App, googlePayMerchant = "Example Studio", onBooked = { … }) {
        Scaffold(topBar = { TopAppBar(title = { Text("Schedule") }, actions = { SessionsAccountButton() }) }) { padding ->
            SessionsSchedule(modifier = Modifier.padding(padding))
        }
    }
}
```

## Elements

| Web embed                    | Jetpack Compose                                                                             |
| ---------------------------- | ------------------------------------------------------------------------------------------- |
| `<sessions-context>`         | `SessionsProvider(business, theme, googlePayMerchant, onSignIn, onBooked, onPurchased) { }` |
| `<sessions-schedule>`        | `SessionsSchedule(view, location)`                                                          |
| `<sessions-appointments>`    | `SessionsAppointments()`                                                                    |
| `<sessions-sheet>`           | `SessionsSheet(session, onDismiss)`, `SessionsSheet(activity, start, onDismiss)`            |
| `<sessions-products>`        | `SessionsProducts()`                                                                        |
| `<sessions-product-sheet>`   | `SessionsProductSheet(product, onDismiss)`                                                  |
| `<sessions-account>`         | `SessionsAccount()`                                                                         |
| `<sessions-account-menu>`    | `SessionsAccountButton()` — for a top app bar                                               |
| `<sessions-account-card>`    | `SessionsMemberCard()`                                                                      |
| `<sessions-reservations>`    | `SessionsReservations()`                                                                    |
| `<sessions-active-products>` | `SessionsPasses()`                                                                          |
| Android Views                | `SessionsElementView` with `app:sessionsElement`, themed by `Theme.Sessions`                |

Elements bring their behaviour: tapping a session opens its sheet (booking, spot picking, contracts, checkout) over your screen without touching your navigation, and sign-in opens on its own when an action needs an account.

## Theming

- `SessionsTheme.Business` (default): your Sessions brand.
- `SessionsTheme.App`: follow your `MaterialTheme` — colour scheme (dynamic colour included), typography and shapes.
- `SessionsTheme.custom(accent, background, surface, text, corners, font)`: your own values.

Set it on `SessionsProvider(theme = …)` for everything inside, or pass `theme =` to one element.

## Accounts and events

People sign in with a code sent to their email and stay signed in to your business on that device. If your app has its own login, hand the Kit a Sessions token with `LocalSessionsKit.current.setAuthToken(token)`. `onSignIn`, `onBooked` and `onPurchased` tell your app what happened.

## License

Apache License 2.0: see [LICENSE](LICENSE) and [NOTICE](NOTICE). The licence covers this code, not the Sessions name or marks, and using the Kit is subject to the [Sessions terms](https://go.sessions.website/terms).
