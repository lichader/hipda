# Architecture layering plan

Status: **done.** Every screen is a Compose activity driven by a ViewModel, every forum request goes through the `:forum` site adapter, and the old plumbing (EventBus, the job queue, `AsyncTask`s, fragments, static URL fields) is gone. This document now holds what new code must follow: the architecture, its rules, the decisions behind them, and the project's [to-do list](#next-work). How the migration went, step by step, is in the git history of this file.

## Architecture

The app is MVVM. The ViewModel holds a screen's state and survives configuration changes; the activity and its composables only render.

```
View          Compose activity and composables: render UiState, forward user actions
                │ collects StateFlow<UiState>, Flow<message>     ▲ user actions
ViewModel     @HiltViewModel per screen: screen state, error → user text
                │ calls suspend functions in viewModelScope
Repository    app module, data/<feature>: combines the site adapter with local storage
                │ (settings, DB, caches) and app policy (blacklist filtering, account scope)
Site adapter  :forum module: the only code that knows about HTML, XML, JSON, URLs and form tokens
                ├ ForumConfig      server, user agent, session key (supplied by the app)
                ├ HiPdaEndpoints   URLs built from ForumConfig
                ├ ForumTransport   OkHttp; each response's charset; cancellable suspend calls; typed errors
                ├ FormhashCache    the forum's form token, scoped to the login session
                ├ SessionGuard     fetches a page that needs a session, logging in again once
                ├ parsers          pure: Document → model
                └ <Feature>Api     interface + HiPda implementation per feature
Model         :forum module: data classes, ForumException (sealed)
```

### Rules

The rules keep their numbers, because code comments cite them.

1. **Only `:forum` may use Jsoup, build forum URLs or touch request and response bodies.** UI, ViewModels and repositories never see HTML, URLs or formhash.
2. **`:forum` is a pure Kotlin/JVM module.** It has no Android SDK, no Hilt and no app classes, and the compiler enforces this. The app module wires it in `di/ForumModule.kt`.
   - Android Lint does not check this module for API levels, so use only `java.*` APIs that exist on API 24. For example, use `URLEncoder.encode(String, String)`, not the `Charset` overload. Animal Sniffer checks the module against the API 24 signatures (`gummy-bears-api-24`, without desugaring) as part of `:forum:check`, which CI runs: a call to a newer API fails the build.
3. **Site adapter functions are main-safe `suspend` functions.** OkHttp runs the request on its own threads; parsing runs on `Dispatchers.Default`. When a coroutine is cancelled, its HTTP call is cancelled too.
4. **Errors are `ForumException` subclasses:** `Network`, `Timeout`, `Http(code)`, `Server(message)` for the forum's own `alert_error` text, `Parse`, and a few for answers the app acts on (`NotLoggedIn`, `Refused`, `PollsNotAllowed`, `RealNameRequired`).
   - The app's `ForumErrorFormatter` turns them into user text, so `:forum` holds no UI text.
   - The forum's own messages pass through unchanged.
5. **ViewModels expose an immutable `StateFlow<UiState>` and a one-shot flow for messages.** The messages come from a buffered `Channel`, so messages sent while the screen is stopped are delivered on return.
6. **Repositories are interfaces with a `Default…` implementation**, so ViewModel tests use plain fakes.
7. **No bridges for callers that can't suspend.** Screens call the repositories through their view models, and workers and services inject them. Work that must outlive its screen runs in the view model under `withContext(NonCancellable)`, or, for sending a post, in `PostSender` on the `@ApplicationScope` scope.
8. **A screen's state lives in its ViewModel**, and what must survive the process in saved instance state. No screen is a fragment. `ActivityLaunchTest` opens every screen and recreates it; new screens get a test there too.
9. **Pages that need a session are fetched with `SessionGuard.page()`.** If a page comes back logged out, the guard logs in again once and fetches it again; form submissions are not retried. A repository that stores a result checks `AccountRepository.generation` before and after the request, and drops the result if the account changed (TD-22). The guard's own login doesn't change the generation: it renews the stored account's session.

### Package layout

| Where | Package | Contents |
| --- | --- | --- |
| `forum/` | `com.lichader.hipdanext.forum` | `ForumConfig`, `HiPdaEndpoints`, `ForumException` |
| | `…forum.http` | `ForumTransport` |
| | `…forum.session` | `FormhashCache`, `SessionGuard` |
| | `…forum.parser` | Shared parsing helpers |
| | `…forum.<feature>` | `XxxApi`, `HiPdaXxxApi`, the feature's parser and models |
| `hipda/src/main/kotlin` | `…data.<feature>` | `XxxRepository`, `DefaultXxxRepository` |
| | `…data` | `SettingsForumConfig`, `ForumErrorFormatter` |
| | `…di` | `ForumModule`, `RepositoryModule`, `ApplicationScope` |
| | `…ui…` | `XxxViewModel` next to its screen |

### Testing

- **`:forum:test`** is plain JUnit with HTML fixtures under `forum/src/test/resources/fixtures/` and OkHttp `MockWebServer`. It needs no device, no Robolectric and no forum access. A parser gets tests against real pages, captured and scrubbed as [capturing forum pages](capturing-forum-pages.md) describes, before it is changed.
- **ViewModel tests** are plain JUnit in `hipda/src/test/kotlin` with fake repositories and `kotlinx-coroutines-test`.
- **The Robolectric smoke tests** (`ActivityLaunchTest`, `AppStartupTest`) keep checking that every screen launches and every service resolves.

## Next work

This is the project's to-do list. Work through **Open** from the top, one item per worktree, branch and PR. Update **Status** while working, and remove an item when its PR is merged: the pull request is its record. Add new findings here instead of leaving them in results or notes.

**Forum account.** The only account is the owner's real one. On the `hipda-api37` emulator, an agent may do anything that affects only the owner:
- read pages, including the owner's own private messages (scrub them before committing anything);
- add or remove favorites and blacklist entries;
- send a private message to the owner's own account. The forum refuses it (您不能给自己发消息), which still checks the send path up to the forum's answer; checking a message that arrives is the owner's job;
- log out and in;
- upload images without posting them.

Never post, edit or delete posts, vote, or message anyone else. For those steps, give the owner a short checklist of what to do and what to expect.

### Open

| ID | Item | Needs from the owner | Status |
| --- | --- | --- | --- |
| A1 | **Switching to another saved account**, in the account menu, has never been tried with two real accounts: each account's session is kept apart by uid | A second forum account | Waits for the owner |

Other open work has its own lists: the open findings in the [technical debt index](technical-debt/README.md#what-is-left), and the device checks and release checklist in the [Android 17 migration](android-17-migration.md).

## Decisions

| Date | Decision |
| --- | --- |
| 2026-11-28 | MVVM (ViewModel as controller) with a site-adapter layer |
| 2026-11-28 | Kotlin with coroutines and `StateFlow` for all new code |
| 2026-11-28 | The site adapter lives in its own pure Kotlin/JVM module, `:forum`, so the compiler enforces the boundary. It stays a plain JVM module, checked against Android's API signatures with Animal Sniffer, since Android Lint skips API checks there |
| 2026-11-28 | Model classes are Kotlin data classes per feature, in `:forum` |
| 2026-11-28 | The formhash is an adapter detail. APIs fetch and cache it themselves, keyed by the `cdb_auth` cookie, so a new login never reuses an old token |
| 2026-11-28 | Thread pages have a structured content model in `:forum` (text runs with styles, links and smilies, images, quotes, attachments, polls), which the thread screen draws directly |
| 2026-11-29 | **D1:** the UI is Compose with Material 3 Expressive, on the current stable Compose line, which needs Android 7.0 (API 24, the app's minimum). The theme is in `ui/theme` (`HiPdaTheme`); `currentWindowLayout()` gives the layout for the window: compact under 840 dp, expanded from 840, large from 1200, and tabletop when half-folded |
| 2026-12-06 | Posts are sent through the outbox in the application scope, without WorkManager: one request per tap, and never sent again by themselves |
