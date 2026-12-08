# android-buyer

The buyer app's screens and data, shared by the two Android buyer apps: Sessions Blueprint, the white-label app, and Sessions Go. It is the Kotlin twin of swift-core's `SessionsVerticals`, `SessionsHomeBlocks` and `SessionsAccount`, and sits on `android-core` (auth, GraphQL client, design system).

Like android-core it is not a build of its own: each app includes it as the `:buyer` project (see the app's `settings.gradle.kts`) and it compiles against that app's version catalog. Sessions Kit (`kit`), the SDK a business puts in its own app, is the third host. It builds its graph with `BuyerBuild(passkeys = false, storagePrefix = …)`, registers `buyerDestinationList` in its sheets, embeds screens with `LocalScreenChrome` set to `ScreenChrome.Embedded`, and hears bookings and purchases through `LocalBuyerEvents`. It also offers Google Pay through `LocalGooglePay`. Keep these working when a screen changes. The kit's mirror publishes this module too, so its catalog aliases must also be present in the mirror's `gradle/libs.versions.toml`.

| Package | What                                                                                                                                                                                 |
| ------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `app`   | `AppContainer` (manual DI, `BuyerBuild` from the app's `BuildConfig`), `AppSession` (sign-in, push, the white label's pinned business), `BusinessChromes` (Go's per-business chrome) |
| `data`  | The public API's documents, DTOs and repositories (sessions, booking, checkout, leagues, appointments, showtimes, challenges, reviews, alerts, account, home blocks)                 |
| `ui`    | Every buyer screen, `Routes`, `buyerDestinations` (the screens an app pushes) and `LocalBusiness`                                                                                    |
| `core`  | `AppEnvironment` (the Go host, a preview's `?debug=`), passkey creation, `BuyerMessagingService` (FCM)                                                                               |

## Which business a screen is about

A screen about a business reads it from `LocalBusiness` (`BusinessScope(handle, chrome)`), never from the app:

- **The white label** provides its one pinned business at the root of `MainActivity`.
- **Go** provides it per back-stack entry (`GoBusinessScope`): a business page's own `{handle}`, or the business of the entry beneath, so a session opened from a business page belongs to it. Go's own tabs provide none, and account screens (Purchases, reviews, alerts) then list every business.

## GraphQL documents

Every document here is registered with the server's persisted operations, so it is validated against the public schema and gets the first-party view. Moving or adding a source directory means registering it there too.
