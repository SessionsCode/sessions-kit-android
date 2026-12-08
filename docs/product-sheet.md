# `SessionsProductSheet`

Opens one product — its price, terms and checkout — in a sheet over your screen.

The web element: [`<sessions-product-sheet>`](https://go.sessions.website/build/embeds/product-sheet). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/product-sheet/android)

## Usage

```kotlin
var product by remember { mutableStateOf<String?>(null) }

product?.let { id ->
    SessionsProductSheet(product = id, onDismiss = { product = null })
}
```

## Parameters

- **`product`** (`String`): The product’s ID.
- **`onDismiss`** (`() -> Unit`): Runs when the sheet closes. Drop the sheet from composition then.
- **`theme`** (`SessionsTheme?`): Overrides the theme for this element: `SessionsTheme.Business`, `SessionsTheme.App` or `SessionsTheme.custom(…)`. Defaults to the provider’s.

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.
- `step`: Always `product`: the sheet opens on the product, and Buy leads into checkout. Opening straight on checkout isn’t in the Kit yet.

## Events

- `sessions:sheet-close`: `onDismiss` runs.
