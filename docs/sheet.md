# `SessionsSheet`

Opens one session — its details, booking, spot picker, forms and checkout — or one appointment’s booking, in a sheet over your screen.

The web element: [`<sessions-sheet>`](https://go.sessions.website/build/embeds/sheet). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/sheet/android)

## Usage

```kotlin
var open by remember { mutableStateOf<String?>(null) }

Button(onClick = { open = sessionId }) { Text("Book") }

open?.let { id ->
    SessionsSheet(session = id, onDismiss = { open = null })
}

// An appointment, opened on a time:
SessionsSheet(activity = activityId, start = tomorrowAtTen, onDismiss = { booking = false })
```

## Parameters

- **`session`** (`String`): The session’s ID.
- **`activity`** (`String`): A bookable activity’s ID, for an appointment.
- **`start`** (`Instant?`): A time to open on, chosen when it is still free. Its length is the service the viewer picks.
- **`onDismiss`** (`() -> Unit`): Runs when the sheet closes. Drop the sheet from composition then.
- **`theme`** (`SessionsTheme?`): Overrides the theme for this element: `SessionsTheme.Business`, `SessionsTheme.App` or `SessionsTheme.custom(…)`. Defaults to the provider’s.

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.
- `end`: Not needed: an appointment’s length is the service the viewer picks.

## Events

- `sessions:sheet-close`: `onDismiss` runs.
