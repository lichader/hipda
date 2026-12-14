# TD-44: UI, persistence, parsing, and account state are tightly coupled

Category: Build, architecture, and product quality. Status: partly addressed; the rest open.

**P3 · Maintenance.** ThreadDetailFragment has 1,601 lines, HiSettingsHelper 1,139, and MainFrameActivity 960. UI classes coordinate network jobs, static state, parsing outcomes, drafts, dialogs, and navigation. Multiple asynchronous mechanisms make result ownership difficult to track; several parsers mutate settings or launch notification work as side effects.

Source: [ThreadDetailFragment.java](../../hipda/src/main/java/com/lichader/hipdanext/ui/ThreadDetailFragment.java), [HiSettingsHelper.java](../../hipda/src/main/java/com/lichader/hipdanext/bean/HiSettingsHelper.java), [HiParserThreadList.java:21](../../hipda/src/main/java/com/lichader/hipdanext/utils/HiParserThreadList.java#L21).

**Improve:** Extract account/session, forum repository, parser, draft/outbox, and image responsibilities incrementally. Keep parsers pure and expose immutable state through lifecycle-aware models. **Verify:** Move one responsibility at a time behind behavior tests; preserve existing Java/XML flows.

**Update 2026-12-02 (re-check against `28f2dac7`):** the v1 layering ([plan](../architecture-layering-plan.md)) moved every forum page request and parser into the `:forum` module and put repositories and ViewModels between it and the screens. The parsers there are pure, and EventBus and the job queue are gone. Still open: `ThreadDetailFragment` (1,573 lines), `HiSettingsHelper` (1,082) and `MainFrameActivity` (985) are still large.

**Decision 2026-12-02:** the rest is deferred to v2. The remaining large classes are the View-based screens and the settings they read, which the Compose redesign (decision D1) replaces one screen at a time on the layers v1 built.

**Update 2026-12-13 (re-check against `43d64916`):** `ThreadDetailFragment` and `MainFrameActivity` are gone, and `HiSettingsHelper` is down to 602 lines. Still open: `MainScreenActivity` has 1,117 lines and still coordinates navigation, account, notifications, outbox and history reads itself (it reads `seenReplies` from the history database in `onResume()`), and `ThreadScreenViewModel` has 926. Splitting them is a large refactor, one responsibility at a time, as the layering plan does.

**Update 2026-12-14 (`MainScreenActivity`, first part):** three responsibilities left the activity, which went from 1,161 lines to 1,065, with no change a user can see and no change in what is asked of the forum. The history reads and writes behind the lists' read marks (threads opened, replies seen, how far each is read) are in `ReadMarksViewModel`, through `HistoryRepository` (`seenReplies`, `saveVisit`), so the activity no longer touches `HistoryDao`. The current and saved accounts, the login sheet opened for the last account, logging out with or without forgetting the account, and dropping refused login details are in `LoginViewModel`, so the activity no longer reads or writes the account's settings. The saved instance state is `MainScreenSaved`, which writes and reads the bundle in one place. Tests: `ReadMarksViewModelTest`, new `LoginViewModelTest` cases and `MainScreenSavedTest`. Still in the activity: navigation between its pages and their lists, the unread counts it reads from `NotiHelper`, the forum, thread type, sort and sticky settings, the post results (`onPostEvent`), and which screen a list item opens. Of these, moving the forum and list settings into `ThreadListViewModel` would help most, but it changes where that state lives through a rotation, so it needs its own careful change.

[Review context, evidence definitions, and priorities](README.md).
