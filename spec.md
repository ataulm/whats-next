# What's Next — Spec

This describes what the app does **today**. It was written by reading the code (as of `2ed1bc1`) and checking each screen on a Pixel 10 (Android 17).

- Ideas for future work go in [ideas.md](ideas.md).
- Places where the app doesn't do what it says, or doesn't work, are listed under [Known issues](#known-issues).

## Overview

What's Next is an Android client for [Letterboxd](https://letterboxd.com). It covers part of what Letterboxd does, with a focus on inclusive design. You sign in with your Letterboxd account, browse films that are popular this week, search for films, and see a film's details. From the details page you can mark the film as watched or liked and give it a star rating.

The UI is always dark: background `#14171C`, with an orange accent `#FF9F54`.

## Navigation

The app has a single activity (`MainActivity`) that hosts a Compose `NavHost` with three routes (`NavRoute`):

| Route | Screen | Module |
|---|---|---|
| `sign_in` | Sign in | `:feature:sign-in` |
| `search` | Home (popular films, bottom bar, search overlay) | `:feature:search` |
| `film_detail/{filmId}` | Film details | `:feature:details` |

```mermaid
flowchart LR
    Launch{"User token saved?"} -->|no| SignIn["Sign in"]
    Launch -->|yes| Home
    SignIn -->|success, sign-in removed from back stack| Home
    Home -->|tap Search| Overlay["Search overlay"]
    Overlay -->|back| Home
    Home -->|tap a film| Details["Film details"]
    Overlay -->|tap a result| Details
    Details -->|back| Home
```

### Launch

- The system splash screen stays up until the first screen is shown.
- `SplashController` checks whether a user access token is saved. If one is, the app opens on Home. If not, it opens on Sign in.
- The app doesn't check that the saved token still works before showing Home.

## Screens

### Sign in

- The background is a blurred cinema photo (`cinema_background`) with a dark gradient over it.
- It shows a "Sign In" heading, the title "Film Tracker" and the line "Track films you've watched. Save those you want to see."
- A card holds:
  - **Username** field (placeholder `joeBloggs123`). It uses the email keyboard.
  - **Password** field, with characters hidden. Pressing Done on the keyboard submits the form.
  - **Sign In** button. It's only enabled when both fields have text, and shows a spinner while signing in.
- When sign-in works, the user and refresh tokens are saved and the app goes to Home. Sign in is removed from the back stack.
- When sign-in fails, the card shows "Something went wrong". There's no more detail, such as whether the password was wrong or the network was down.
- There's no way to create an account, reset a password, or continue without signing in.

### Home

The `search` route. It has three layers:

1. **Popular This Week.** A 3-column grid of up to 50 films (`GET films?sort=FilmPopularityThisWeek&perPage=50`). Each tile shows the poster, title (one line) and release year. Tapping a tile opens its details.
   - While loading with nothing cached, it shows a spinner.
   - If loading fails with nothing cached, it shows "Something went wrong" and a **Retry** button.
   - There's only one page. The app never loads more than the first 50.
2. **Bottom bar.** A horizontally scrolling row of round items, like "stories":
   - **Search** (orange ring) opens the search overlay.
   - Then up to 10 **recently viewed** films (newest first), each showing its poster and title. Tapping one opens its details.
3. **Search overlay** (see below). It covers the whole screen, including the bottom bar.

### Search overlay

- Opens with the search field focused and the keyboard up.
- The placeholder reads "Search films, directors, or cast…".
- The leading back arrow, or system back, closes the overlay and clears the search.
- An ✕ button clears the text whenever there is some.
- Typing searches automatically 300 ms after you stop (`GET search?input=…`).
- **Only film results are shown.** Other kinds of results, such as people, are dropped (`type == "FilmSearchItem"`).
- Each result shows a small poster, the title, and "year • Dir: name(s)". Tapping a result opens its details.
- States:
  - With an empty field it shows a search icon and "Type to search films...".
  - While searching it shows a spinner.
  - With no results it shows `No results found for "…"`.
  - On an error it shows "Something went wrong" (no retry button).

### Film details

Loads `GET film/{id}`. Then `GET film/{id}/me` (your relationship to the film) and `GET film/{id}/statistics` load at the same time.

From top to bottom:

- **Backdrop.** 240 dp tall, fading into the background, and drawn behind the status bar.
- A floating **back** button (top left).
- **Poster**, **title**, and "year • N mins".
- **Your panel.** Only shown when your relationship to the film loads, so it needs you to be signed in.
  - **Watched** toggle (✓). Turning watched off also clears your rating.
  - **Liked** toggle (♥).
  - **Star rating**, 0–5 in half stars. Tapping a star sets it to a full star. Tapping that same star again makes it a half star. Tapping a third time clears the rating. Setting any rating also marks the film as watched.
  - Changes are sent with `PATCH film/{id}/me` and the panel then shows what the server returned. While a change is in flight, the controls are disabled. If the change fails, the panel goes back to how it was, with no message.
- **Tagline** (orange italics) and **genre** chips.
- **Synopsis.**
- **Audience score.** Shown if the statistics load.
  - It shows the number of ratings (e.g. "4.8m ratings") and a 10-bar histogram from ½★ to 5★, with a marker at the average (e.g. "3.9 ★").
  - If you haven't rated the film, the chart is hidden behind a Show/Hide toggle so it doesn't sway your own rating. Once you've rated it, the chart always shows.
  - Each bar has a screen-reader description such as "35 percent rated 4 stars".
- **Director(s)** as plain text.
- **Cast.** The first 10 actors, each with their character name. These are plain text and can't be tapped.
- States: a spinner while loading. If loading fails with nothing cached, it shows "Something went wrong" and a **Retry** button.

### Status bar

The app draws edge to edge, with light status and navigation bar icons. A gradient (`StatusBarProtection`) sits behind the status bar on every screen. On film details it gets stronger as you scroll past the backdrop.

## Data and caching

All data comes from the Letterboxd API (`:letterboxd`, Retrofit + Moshi) and is cached in a Room database (`WhatsNextDatabase`, v2):

| Data | Cache | Behaviour |
|---|---|---|
| Popular this week | `popular_films` table | The cache is replaced after every successful load. It's only used if the network request fails. |
| Film details | `film_details` table, keeping the 100 most recently viewed films | Saved after every successful load. It's used if the network request fails, which also bumps the film to most recent. |
| Recently viewed | Read from `film_details`, ordered by last viewed | Shows the 10 most recent. Reloaded each time Home appears. |
| Your relationship, statistics, search | Not cached | Always fetched from the network. |

## Authentication

- Every request carries a Bearer token (`AddAuthorizationInterceptor`):
  - Calls marked `@RequiresAuthenticatedUser` (`me`, `watchlist`, and `film/{id}/me`) use the **user** token.
  - Everything else uses a **client** token.
- When a request comes back 401, `LetterboxdAuthenticator` refreshes the right token, using the refresh token for the user token, and retries. It gives up after 5 attempts.
- Tokens are stored in `EncryptedSharedPreferences` (`LocalTokensStorage`).
- `LetterboxdRepository.logout()` exists, but nothing in the UI calls it.
- The API keys come from Gradle properties (`letterboxd_api_key` and `letterboxd_api_secret`). See the README.

## Accessibility

Here's what each screen does for screen readers today. Gaps are listed under Known issues.

- **Done:**
  - The audience score chart is fully described: the heading, the count, the average, each bar, and the Show/Hide toggle.
  - Icon buttons have labels: Back, Search, Clear, Watched and Liked.
- **Partly done:**
  - Home grid tiles can be tapped, but the poster's description repeats the title.
  - Watched and Liked are labelled, but don't say whether they're on.
- **Not done:** the star rating, the poster and backdrop descriptions, and text size and contrast checks.

## Modules

| Module | Contents |
|---|---|
| `:app` | `MainActivity`, `App` (NavHost and status bar protection), DI. It also still contains the **old View-based screens** (`SearchActivity`, `FilmActivity`, `WatchListActivity`, `Navigator` and the XML layouts). They're declared in the manifest but nothing opens them. |
| `:feature:sign-in`, `:feature:search`, `:feature:details` | Compose screens and their `*Controller` ViewModels (Hilt) |
| `:letterboxd` | API, auth, token storage, Room cache, and `LetterboxdRepository` |
| `:domain` | Models (`FilmRating`, `FilmRelationship`, …) and navigation callbacks |
| `:core` | Coroutine context qualifiers (`@MainContext` and `@IoContext`) |

There are no unit or instrumented tests.

## Known issues

1. **People search doesn't work.** The placeholder promises "directors, or cast", but only film results are kept. For example, "Villeneuve" gives no results.
2. **Screen readers can't use the star rating.** The five star targets have no label, role or state, so TalkBack can't read or change your rating.
3. **Watched and Liked don't report their state.** They're announced as "Watched" or "Liked" whether or not they're on.
4. **Home grid tiles read the title twice** (the poster's description plus the title text), and aren't announced as a single button.
5. **The backdrop and poster on film details are labelled "Backdrop" and "Poster".** They should either describe the image or be ignored by screen readers.
6. **The search overlay's empty and no-results messages sit behind the keyboard.** They're centred in the full height rather than in the space above the keyboard.
7. **Failed relationship changes fail silently.** If marking watched, liked or a rating fails, there's no message.
8. **Sign-in errors are always "Something went wrong"**, whatever went wrong.
9. **You can't sign out**, and an expired or revoked session doesn't send you back to Sign in.
10. **The Username field uses the email keyboard.**
11. **Popular This Week only ever shows the first 50 films.**
12. **The old View-based screens and their dependencies are dead code** that's still compiled.
