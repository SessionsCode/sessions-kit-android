# `SessionsMemberCard`

“You at <business>”: the signed-in viewer’s next place, the pass they’d use next and their challenge. Draws nothing signed out; its links open in a sheet.

The web element: [`<sessions-account-card>`](https://go.sessions.website/build/embeds/account-card). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/account-card/android)

## Usage

```kotlin
Column(Modifier.verticalScroll(rememberScrollState())) {
    SessionsMemberCard()
    // …your own home screen
}
```

Sized to its content.

## Parameters

- **`modifier`** (`Modifier`): Size and place it, as with any composable.
- **`theme`** (`SessionsTheme?`): Overrides the theme for this element: `SessionsTheme.Business`, `SessionsTheme.App` or `SessionsTheme.custom(…)`. Defaults to the provider’s.

## In Android Views

```xml
<website.sessions.kit.SessionsElementView
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    app:sessionsElement="memberCard" />
```

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.
- `schedule-url`: Not needed: links open in a sheet over your screen.
- `products-url`: Not needed: links open in a sheet over your screen.
