# `SessionsAccountButton`

For your top bar: the viewer’s photo or initials, opening their account in a sheet. Signed out, a Sign in button.

The web element: [`<sessions-account-menu>`](https://go.sessions.website/build/embeds/account-menu). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/account-menu/android)

## Usage

```kotlin
TopAppBar(
    title = { Text("Studio") },
    actions = { SessionsAccountButton() },
)
```

Drawn in your MaterialTheme, like the bar around it, so it takes no theme.

## Parameters

- **`modifier`** (`Modifier`): Size and place it, as with any composable.

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.
- `schedule-url`: Not needed: links open in a sheet over your screen.
