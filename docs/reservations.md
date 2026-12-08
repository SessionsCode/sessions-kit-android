# `SessionsReservations`

The viewer’s upcoming bookings with the business. Signed out, a sign-in prompt.

The web element: [`<sessions-reservations>`](https://go.sessions.website/build/embeds/reservations). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/reservations/android)

## Usage

```kotlin
Column(Modifier.verticalScroll(rememberScrollState())) {
    Text("Your classes", style = MaterialTheme.typography.titleLarge)
    SessionsReservations()
}
```

Sized to its content: put it in your own scrolling column.

## Parameters

- **`modifier`** (`Modifier`): Size and place it, as with any composable.
- **`theme`** (`SessionsTheme?`): Overrides the theme for this element: `SessionsTheme.Business`, `SessionsTheme.App` or `SessionsTheme.custom(…)`. Defaults to the provider’s.

## In Android Views

```xml
<website.sessions.kit.SessionsElementView
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    app:sessionsElement="reservations" />
```

## From the web element

- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.

Not on Android yet: `type`, `page-size`
