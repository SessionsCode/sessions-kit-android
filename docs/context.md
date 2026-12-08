# `SessionsProvider`

Names the business, and sets the theme, Google Pay and callbacks, for every Sessions element inside it. An inner provider overrides an outer one.

The web element: [`<sessions-context>`](https://go.sessions.website/build/embeds/context). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/context/android)

## Usage

```kotlin
// AndroidManifest.xml, inside <application>:
// <meta-data android:name="website.sessions.BUSINESS" android:value="your-handle" />

setContent {
    MaterialTheme {
        SessionsProvider(
            business = "your-handle",
            theme = SessionsTheme.App,
            googlePayMerchant = "Example Studio",
            onBooked = { booking -> Log.i("Studio", "Booked ${booking.title}") },
        ) {
            SessionsSchedule()
        }
    }
}
```

## Parameters

- **`business`** (`String?`): The business’s Sessions handle, with or without `@`. Leave it out to read `website.sessions.BUSINESS` from the manifest.
- **`theme`** (`SessionsTheme?`): `SessionsTheme.Business` (the default, its Sessions brand), `SessionsTheme.App` (your MaterialTheme, including dynamic colour) or `SessionsTheme.custom(…)`.
- **`googlePayMerchant`** (`String?`): Your merchant name, to offer Google Pay at checkout.
- **`onSignIn / onBooked / onPurchased`** (`(SessionsUser) / (SessionsBooking) / (SessionsPurchase) -> Unit`): Called when someone signs in, books or buys anywhere inside. The web element’s `sessions:*` events.
- **`content`** (`@Composable () -> Unit`): Your screens, with Sessions elements anywhere inside.

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.
- `persist`: Always on: a signed-in person stays signed in to this business on the device.

## Events

- `sessions:purchase`: `onPurchased = { purchase -> … }` on `SessionsProvider`.
