# TD-44: UI, persistence, parsing, and account state are tightly coupled

Category: Build, architecture, and product quality. Status: partly addressed; the rest open.

**P3 · Maintenance.** ThreadDetailFragment has 1,601 lines, HiSettingsHelper 1,139, and MainFrameActivity 960. UI classes coordinate network jobs, static state, parsing outcomes, drafts, dialogs, and navigation. Multiple asynchronous mechanisms make result ownership difficult to track; several parsers mutate settings or launch notification work as side effects.

Source: [ThreadDetailFragment.java](../../hipda/src/main/java/com/lichader/hipdanext/ui/ThreadDetailFragment.java), [HiSettingsHelper.java](../../hipda/src/main/java/com/lichader/hipdanext/bean/HiSettingsHelper.java), [HiParserThreadList.java:21](../../hipda/src/main/java/com/lichader/hipdanext/utils/HiParserThreadList.java#L21).

**Improve:** Extract account/session, forum repository, parser, draft/outbox, and image responsibilities incrementally. Keep parsers pure and expose immutable state through lifecycle-aware models. **Verify:** Move one responsibility at a time behind behavior tests; preserve existing Java/XML flows.

**Update 2026-12-02 (re-check against `28f2dac7`):** the v1 layering ([plan](../architecture-layering-plan.md)) moved every forum page request and parser into the `:forum` module and put repositories and ViewModels between it and the screens. The parsers there are pure, and EventBus and the job queue are gone. Still open: `ThreadDetailFragment` (1,573 lines), `HiSettingsHelper` (1,082) and `MainFrameActivity` (985) are still large.

**Decision 2026-12-02:** the rest is deferred to v2. The remaining large classes are the View-based screens and the settings they read, which the Compose redesign (decision D1) replaces one screen at a time on the layers v1 built.

**Update 2026-12-13 (re-check against `43d64916`):** `ThreadDetailFragment` and `MainFrameActivity` are gone, and `HiSettingsHelper` is down to 602 lines. Still open: `MainScreenActivity` has 1,117 lines and still coordinates navigation, account, notifications, outbox and history reads itself (it reads `seenReplies` from the history database in `onResume()`), and `ThreadScreenViewModel` has 926. Splitting them is a large refactor, one responsibility at a time, as the layering plan does.

**Update 2026-12-14 (`ThreadScreenViewModel`):** split from 973 lines to 798, with no change a user can see and no change in the requests. Where pages come from, the forum or the device (without a network, or once a request failed while the forum is down), and the thread author's uid for 只看楼主 without a network, are in `data/thread/ThreadPageSource`. Telling the thread lists a thread's reply count from its last page is `ThreadUpdates.lastPageRead`. In `ui/thread`, `ReadingPlace` keeps the reading position and decides where a thread opens; `QuotePeeks` shows quoted floors and keeps the pages loaded for them; `AuthorActions` holds the blacklist and a user's warnings. Each has its own tests, except `AuthorActions`, which the view model's tests cover. Still in the view model: the run of loaded pages (opening, jumping, the pages before and after, reloading, refreshing), the check for new replies, the author filter, the unread divider's floor, drafts and the poll vote. The pages are the core of the screen and share its jobs, so a further split there is riskier; turning the page merges in `reload` and `loadBeside` into pure functions would be the next low-risk step.

[Review context, evidence definitions, and priorities](README.md).
