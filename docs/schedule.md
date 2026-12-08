# `SessionsSchedule`

The business’s upcoming classes and events as a list, a week or a month, searchable, with every filter behind one Filter button and the sessions the viewer has booked marked in the brand colour. Tapping a session opens its sheet over your screen; your navigation never moves.

The web element: [`<sessions-schedule>`](https://go.sessions.website/build/embeds/schedule). [Install and set up Sessions Kit for Android](../README.md) · [This page on the web](https://go.sessions.website/build/embeds/schedule/android)

## Usage

```kotlin
SessionsSchedule(
    view = SessionsScheduleView.Week,
    modifier = Modifier.fillMaxSize(),
)
```

It scrolls by itself: give it the height to fill.

## Parameters

- **`view`** (`SessionsScheduleView`): `Auto` (the viewer’s last pick, else the list), `List`, `Week` or `Month`. A view the viewer picks is kept on the device.
- **`location`** (`String?`): One location’s schedule, by its page slug (`downtown` in `/@handle/locations/downtown`). Null shows every location.
- **`modifier`** (`Modifier`): Size and place it, as with any composable.
- **`theme`** (`SessionsTheme?`): Overrides the theme for this element: `SessionsTheme.Business`, `SessionsTheme.App` or `SessionsTheme.custom(…)`. Defaults to the provider’s.

## In Android Views

```xml
<website.sessions.kit.SessionsElementView
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    app:sessionsElement="schedule"
    app:sessionsThemeSource="app" />
```

## From the web element

- `business`: Set once for the app on `SessionsProvider(business =)`, or as `website.sessions.BUSINESS` in the manifest.
- `auth`: Not needed: the Kit signs people in with a code sent to their email and keeps them signed in on the device. An app with its own login hands in a token with `LocalSessionsKit.current?.setAuthToken(token)`.
- `structure`: `structure="booking"` is its own element on native: the appointments element.
- `persist`: Always on: the layout the viewer picks is kept on the device.

Not on Android yet: `week-start-time`, `week-end-time`, `show-price`

## Events

- `sessions:booking-change`: `onBooked = { booking -> … }` on `SessionsProvider`, when someone books a session.

Not on Android yet: `sessions:session-open`, `sessions:session-close`, `sessions:view-change`, `sessions:filters-change`
