# android-kit — Sessions Kit for Android

Sessions Kit is what a business adds to **its own** Android app to show its Sessions schedule, booking,
products, checkout and account inside it. It is the native twin of the web embeds:
one element per embed, with the same names minus the dash. It is a public
facade (`website.sessions.kit`) over the buyer screens Sessions Go and Blueprint share
(the `buyer` module) and over `android-core`, and never a
copy of those screens. The kit compiles in `explicitApi()` mode: every public symbol carries KDoc, and
everything else is internal.

Like those two modules it is not a build of its own. The example app includes it as `:kit`, and so does
the public repository's root build, which JitPack publishes as `com.github.SessionsCode.sessions-kit-android:kit:<tag>`.

```kotlin
// AndroidManifest.xml: <meta-data android:name="website.sessions.BUSINESS" android:value="my-gym" />
MyTheme {
    SessionsProvider(theme = SessionsTheme.App, onBooked = { … }) {
        Scaffold(topBar = { TopAppBar(title = { … }, actions = { SessionsAccountButton() }) }) { padding ->
            SessionsSchedule(modifier = Modifier.padding(padding))
        }
    }
}
```

| Kit                                                                                         | Web embed                                                |
| ------------------------------------------------------------------------------------------- | -------------------------------------------------------- |
| `SessionsProvider(business, theme, googlePayMerchant, onSignIn, onBooked, onPurchased) { }` | `<sessions-context>`                                     |
| `SessionsSchedule(view, location)`                                                          | `<sessions-schedule>`                                    |
| `SessionsAppointments()`                                                                    | `<sessions-appointments>`                                |
| `SessionsProducts()` / `SessionsProductSheet(product, onDismiss)`                           | `<sessions-products>` / `<sessions-product-sheet>`       |
| `SessionsSheet(session, onDismiss)` / `SessionsSheet(activity, start, onDismiss)`           | `<sessions-sheet>`                                       |
| `SessionsAccount()` / `SessionsAccountButton()` / `SessionsMemberCard()`                    | `<sessions-account>` / `-account-menu` / `-account-card` |
| `SessionsReservations()` / `SessionsPasses()`                                               | `<sessions-reservations>` / `<sessions-active-products>` |
| `SessionsElementView` (`app:sessionsElement`), `Theme.Sessions`                             | Views hosts                                              |

## How it works

- **The host's navigation never moves.** An element draws its one screen on a nav host of its own, without
  that screen's top bar (`ScreenChrome.Embedded`). Every route the screen navigates to is caught by a
  `PresentNavigator` and opens in a `ModalBottomSheet` over the app (`KitRouteSheet`). Anything pushed from
  there stacks inside the sheet, and the sheet's first screen shows the close X (`LocalBackClosesSheet`).
- **One graph per business and environment** (`KitRuntime`, `KitGraph`): an `AppContainer` pinned to the
  handle, with `BuyerBuild` set to `passkeys = false` (a business's app holds its own signing identity)
  and `storagePrefix` set to `sessions_kit.<host>[.preview].<handle>.`. The token, caches, preferences and
  ticket and receipt files are kept per business that way. Push is never configured, and `bootstrap()`
  settles owed sign-outs when the graph starts.
- **One sheet host per graph.** Every provider and standalone element showing a business shares its
  presenter. Only the first provider still on screen draws the sheets, so two elements raise one sign-in
  sheet. A sheet wears the theme of the element that opened it, and sign-in wears the theme of whatever
  the viewer last touched.
- **Tokens from `setAuthToken` are host-owned** (`AuthSession.hostOwned`). They are never renewed, and
  they are forgotten locally, with no server call, when they lapse, are refused, or are set to null.
- **Themes.** Every source resolves to `BrandTheme` tokens (`ThemeTokens`). A background is dark by
  `toneOf`. Text, subdued text and the accent as text are walked until they read at 4.5:1 on the page,
  card and raised surfaces, and derived surfaces step away from the text where they would cost it that.
  Accent ink is white or black. The font reaches every `SessionsType` role through
  `LocalSessionsFontFamily`, for that element and the sheets it opens only.
- **Firebase is excluded** from the kit's dependencies (see `build.gradle.kts` and `consumer-rules.pro`). The
  kit's manifest removes android-buyer's next-booking widget receiver and android-core's
  `POST_NOTIFICATIONS`.
- **Preview hook:** in a debuggable host, `<meta-data android:name="website.sessions.PREVIEW_TOKEN">`
  routes requests to a Sessions preview deployment. It is for Sessions' own testing, not a supported setting.

Copy lives in `src/main/res/values{,-fr,-es}/strings_kit.xml`.

## Tests

JVM unit tests, run through a build that includes the kit:

```sh
./gradlew :kit:testDebugUnitTest
```

They cover:

- the shared fixtures in `sessions-kit/`, which iOS's tests read too:
  `handle-fixtures.json` (handle normalization) and `theme-fixtures.json` (custom theme appearance and
  4.5:1 contrast);
- argument → outer provider → manifest precedence, and drawing nothing when there is no valid business;
- every theme source mapped to brand tokens;
- per-business token storage;
- sign-in versus a resumed session;
- every route a buyer screen navigates to being registered or ignored by the kit (`KitRoutesTest` scans
  android-buyer's sources).

The host-owned token rules are tested in android-core's `HostTokenTest`.
