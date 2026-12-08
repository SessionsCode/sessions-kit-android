# Sessions Kit for Android

Sessions Kit puts the embeds inside your business's own Android app as Jetpack Compose elements: the same schedule, booking, products, checkout and account, drawn with Material's own navigation, sheets, controls and type, and themed to match your app.

> This repository is generated from the Sessions monorepo on every release, so pull requests can't be merged here; issues are welcome. The full guide is at [go.sessions.website/build/embeds/android](https://go.sessions.website/build/embeds/android). This is version 0.1.2; what changed is in the [changelog](CHANGELOG.md).

## Install

Add the library from JitPack. It needs Android 8.0 (API 26) or later and Jetpack Compose.

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories { google(); mavenCentral(); maven("https://jitpack.io") }
}

// app/build.gradle.kts
dependencies {
    implementation("com.github.SessionsCode.sessions-kit-android:kit:v0.1.2")
}
```

## Name your business once

Your app names its business in one place, and every element inside reads it, the way the embeds read `<sessions-context>`.

Add the website.sessions.BUSINESS meta-data to your manifest, or wrap your screens in SessionsProvider(business = …). Pass googlePayMerchant to offer Google Pay at checkout.

```kotlin
// AndroidManifest.xml, inside <application>:
// <meta-data android:name="website.sessions.BUSINESS" android:value="your-handle" />

// …or in code, around any Sessions element:
SessionsProvider(business = "your-handle", googlePayMerchant = "Example Studio") {
    SessionsSchedule()
}
```

A value set in code wins over the manifest, and an inner SessionsProvider wins over an outer one, so one app can show different locations on different screens.

[Every option, and the sign-in, booking and purchase callbacks](docs/context.md).

## Elements

Each web embed has a matching element. Open one for its parameters and an example.

| Jetpack Compose | Web embed |
| --- | --- |
| [`SessionsProvider`](docs/context.md) | [`<sessions-context>`](https://go.sessions.website/build/embeds/context) |
| [`SessionsSchedule`](docs/schedule.md) | [`<sessions-schedule>`](https://go.sessions.website/build/embeds/schedule) |
| [`SessionsAppointments`](docs/appointments.md) | [`<sessions-appointments>`](https://go.sessions.website/build/embeds/appointments) |
| [`SessionsSheet`](docs/sheet.md) | [`<sessions-sheet>`](https://go.sessions.website/build/embeds/sheet) |
| [`SessionsProducts`](docs/products.md) | [`<sessions-products>`](https://go.sessions.website/build/embeds/products) |
| [`SessionsProductSheet`](docs/product-sheet.md) | [`<sessions-product-sheet>`](https://go.sessions.website/build/embeds/product-sheet) |
| [`SessionsReservations`](docs/reservations.md) | [`<sessions-reservations>`](https://go.sessions.website/build/embeds/reservations) |
| [`SessionsAccount`](docs/account.md) | [`<sessions-account>`](https://go.sessions.website/build/embeds/account) |
| [`SessionsPasses`](docs/active-products.md) | [`<sessions-active-products>`](https://go.sessions.website/build/embeds/active-products) |
| [`SessionsAccountButton`](docs/account-menu.md) | [`<sessions-account-menu>`](https://go.sessions.website/build/embeds/account-menu) |
| [`SessionsMemberCard`](docs/account-card.md) | [`<sessions-account-card>`](https://go.sessions.website/build/embeds/account-card) |

Elements bring their behaviour with them. Tapping a session opens its sheet for booking, spot picking, contracts and checkout, over your screen and without touching your app's navigation. When an action needs an account, the sign-in sheet opens on its own.

## Theming

Every element takes one of three theme sources, set on SessionsProvider for the whole app, or with theme = on a single element.

- Business (the default): your Sessions brand, as on your Sessions page and the embeds.
- App: follow your app: your MaterialTheme's colour scheme (including dynamic colour), type and shapes.
- Custom: set the accent, background, surface and text colours, the corner style and the font in code. Text on your accent is always given an ink with enough contrast to read.

```kotlin
SessionsProvider(theme = SessionsTheme.App) { … }        // your MaterialTheme, incl. dynamic colour

SessionsProducts(
    theme = SessionsTheme.custom(accent = Color(0xFF0F766E), corners = SessionsCorners.Pill),
)
```

## Accounts and events

People sign in with a code sent to their email, and stay signed in to your business on that device. Passkeys aren't offered, because your app, not Sessions, holds its signing identity.

If your app has its own login, hand the Kit a Sessions token with setAuthToken, the way the embeds take auth.

Callbacks tell your app when someone signs in, books or buys, the way the embeds dispatch sessions:* events.

```kotlin
SessionsProvider(
    onSignIn = { user -> analytics.identify(user.id) },
    onBooked = { booking -> showConfetti() },
    onPurchased = { purchase -> log(purchase.productName) },
) { App() }

val sessions = LocalSessionsKit.current
// sessions?.user, sessions?.signIn(), sessions?.signOut(),
// sessions?.setAuthToken(token), sessions?.handle(uri)
```

## Android Views

Apps not built with Compose can place any element in a layout as a view.

```xml
<!-- Android Views: the business comes from the manifest. -->
<website.sessions.kit.SessionsElementView
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:sessionsElement="schedule"
    app:sessionsThemeSource="app" />
```

## License

Apache License 2.0: see [LICENSE](LICENSE) and [NOTICE](NOTICE). The licence covers this code, not the Sessions name or marks, and using the Kit is subject to the [Sessions terms](https://go.sessions.website/terms).
