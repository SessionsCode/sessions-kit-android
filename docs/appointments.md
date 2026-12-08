# `SessionsAppointments`

What the business takes appointments for. Picking one opens its booking — times, add-ons, checkout — in a sheet over your screen.

The web element: [`<sessions-appointments>`](https://go.sessions.website/build/embeds/appointments). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/appointments/android)

## Usage

```kotlin
SessionsAppointments(modifier = Modifier.fillMaxSize())
```

It scrolls by itself: give it the height to fill.

## Parameters

- **`modifier`** (`Modifier`): Size and place it, as with any composable.
- **`theme`** (`SessionsTheme?`): Overrides the theme for this element: `SessionsTheme.Business`, `SessionsTheme.App` or `SessionsTheme.custom(…)`. Defaults to the provider’s.

## In Android Views

```xml
<website.sessions.kit.SessionsElementView
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:sessionsElement="appointments" />
```

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.

Not on Android yet: `activity`, `length`, `services`, `view`

## Events

- `sessions:sheet-close`: `onDismiss` runs.

Not on Android yet: `sessions:activities-load`, `sessions:activity-change`, `sessions:selection-change`, `sessions:booking-complete`
