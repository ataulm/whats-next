# What's Next — Ideas

A backlog of bugs, accessibility improvements, features, and cleanup to pick from. For what the app does today, see [spec.md](spec.md).

## Accessibility & inclusive design

The README calls out inclusive design as a core focus, and `RatingsDistribution` already sets a high bar. Bringing the rest of the app up to that standard:

- **Make star ratings usable with TalkBack.** The 5 star targets currently have no content description, role, or state, and their touch targets are `26.dp` (well below the 48 dp minimum). Expose the current rating, support custom accessibility actions or an adjustable/stepper control, and enlarge touch targets.
- **Report toggle state on Watched and Liked.** Announce whether each toggle is on or off (e.g. `toggleable` / `stateDescription`), not just "Watched" / "Liked".
- **Clean up Home grid tile announcements.** Merge each tile into a single clickable semantics node and mark the poster decorative so TalkBack doesn't read the film title twice.
- **Fix decorative image descriptions on Film Details.** Backdrop and Poster currently read as "Backdrop" and "Poster"; mark them decorative (`contentDescription = null`) or give them meaningful descriptions.
- **Large font & contrast pass.** Check the Sign In card, Film Details metadata/cast rows, and Bottom "stories" bar at 200% font scale and verify colour contrast across muted text (`#5D6370`, `#888E9E`).
- **Haptic feedback.** Subtle tactile feedback when toggling Watched/Liked or stepping through half-stars.
- **Custom TalkBack & long-press quick actions.** Let users act on film tiles directly (e.g. mark watched or add to watchlist) without having to open Film Details first.
- **Reduce motion & adaptive layouts.** Respect the system "Reduce motion" setting and support landscape, tablet, and foldable screens cleanly.

## Bugs & UX polish

- **Fix people search.** The placeholder says "Search films, directors, or cast...", but `SearchController` filters out everything except `FilmSearchItem`. Either support contributor results (paired with a person filmography screen below) or make the placeholder honest until people search is built.
- **Keep search empty/no-results states above the keyboard.** Apply `imePadding()` so "Type to search films..." and "No results found" aren't hidden behind the keyboard.
- **Show errors on failed relationship updates.** If toggling Watched, Liked, or Rating fails, surface a snackbar/message instead of silently reverting.
- **Better sign-in error messages.** Distinguish wrong username/password from network failures instead of always showing "Something went wrong".
- **Use a normal text keyboard for Username** on Sign In (currently `KeyboardType.Email`).
- **Paginate Popular This Week.** Currently fetches only the first 50 films (`cursor = null`).
- **Back button legibility on Film Details.** Check contrast over bright backdrops and scrolled text.
- **Pull-to-refresh & offline cache indicator.** Add pull-to-refresh on Home and Film Details, and show a subtle banner when displaying cached offline data.
- **Optimistic relationship updates.** Update Watched, Liked, and Rating immediately instead of locking the controls while the PATCH is in flight, rolling back with a snackbar if it fails.
- **Manage the bottom "stories" bar.** Allow clearing or removing items from Recently Viewed, and consider showing a subtle watched/rated indicator on posters.

## New features

- **Person / contributor screen.** Make director and cast names on Film Details (and people in Search results) tappable to browse their films.
- **Account details, log in, and log out.** Right now the app only has log in and doesn't show anything about the signed-in account. Fetch `GET /me` (`LetterboxdApi.me()`) to show who you're signed in as (e.g. avatar, display name, username) in an account/profile screen or sheet, wire up log out (`LetterboxdRepository.logout()`), and route back to Sign In when a user logs out or their session is revoked/expired.
- **Watchlist.** Reintroduce adding/removing films on Film Details (`inWatchlist` is already in `FilmRelationship` and `LetterboxdApi.watchList` exists) and a way to browse your watchlist.
- **Diary / logging.** Log a watch with date, rewatch flag, and optional review.
- **More sections on Home.** Expand beyond "Popular This Week" (e.g. Friends' activity, From your watchlist, or genre filters).
- **"More by this director" / related films.** Add a strip at the bottom of Film Details so browsing flows naturally from one film to the next.
- **Expandable cast & key crew.** Cast is currently hard-capped at 10; add a "Show all" option plus key crew (writer, cinematographer, composer).
- **Friends' ratings on Film Details.** Show how friends rated a film, optionally hidden until you rate it (like the audience score).
- **Guest / signed-out browsing.** Popular, Search, Film Details, and Stats only need the client token, so users could browse without signing in and see a "Sign in to track & rate" prompt in the relationship panel.

## Codebase & testing

- **Remove dead View-based legacy code.** `SearchActivity`, `FilmActivity`, `WatchListActivity`, `Navigator`, XML layouts, and unused View/RecyclerView/ConstraintLayout dependencies are still compiled even though nothing launches them.
- **Add tests.** Start with unit tests for `DetailsController`, `SearchController`, `SignInController`, and `LetterboxdRepositoryImpl` caching, plus Compose semantics tests for accessibility regressions.
