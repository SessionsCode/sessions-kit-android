# `SessionsAccount`

The viewer’s account at the business: “You at <business>”, their bookings, passes, teams and the account’s pages, among them their own Schedule (upcoming and past, searchable, with Add to calendar). Signed out, a sign-in prompt.

The web element: [`<sessions-account>`](https://go.sessions.website/build/embeds/account). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/account/android)

## Usage

```kotlin
SessionsAccount(modifier = Modifier.fillMaxSize())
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
    app:sessionsElement="account" />
```

## From the web element

- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.
