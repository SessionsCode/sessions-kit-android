# `SessionsProducts`

The business’s passes, memberships, gift cards and goods on its price board. Each opens in a sheet with its terms and checkout.

The web element: [`<sessions-products>`](https://go.sessions.website/build/embeds/products). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/products/android)

## Usage

```kotlin
SessionsProducts(modifier = Modifier.fillMaxSize())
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
    app:sessionsElement="products" />
```

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.

Not on Android yet: `type`, `media`, `heading-style`
