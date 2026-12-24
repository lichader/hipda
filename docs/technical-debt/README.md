# Technical Debt

A review of the code on 2026-11-17 recorded 48 findings, TD-01 to TD-48. Code comments, tests and other documents cite them by ID, so the IDs are stable and every one stays in the table below.

Four findings are still open or partly addressed; each has its own file, with dated notes on what was done and what remains. The other 44 are fixed or closed, and their files were deleted on 2026-12-24: the table keeps only how each ended, and the full text is in the git history of this directory.

## What is left

- **[TD-35](td-35-emoji-rendering-rescans-the-full-draft-on-each-edit.md)** (open): measure typing in a long smiley-heavy draft before changing how the editor rescans it.
- **[TD-40](td-40-the-target-30-build-needs-a-staged-platform-upgrade.md)** (partly addressed): the device checks on the other API levels and real devices, and the owner's checks on the real account; the matrix and the release checklist are in the [Android 17 migration](../android-17-migration.md).
- **[TD-44](td-44-ui-persistence-parsing-and-account-state-are-tightly-coupled.md)** (partly addressed): `MainScreenActivity` (about 1,090 lines) and `ThreadScreenViewModel` (about 730) are still large; split them one responsibility at a time.
- **[TD-45](td-45-accessibility-and-ui-text-need-a-dedicated-pass.md)** (open): move the UI text into resources, and do a TalkBack, keyboard, large-font and contrast pass on a device.

## Priorities and evidence

Priority is the suggested order, not a claim that an incident has occurred:

- **P1:** address before the next substantial release, or as a prerequisite to a safe migration.
- **P2:** important correctness, reliability, security hardening or compatibility work.
- **P3:** incremental design, performance and maintenance improvements.

Each finding file also names its evidence:

- **Probe-confirmed:** reproduced with a focused JVM probe.
- **Confirmed:** established from the source's control flow.
- **Risk:** the source shows a risky design or a missing boundary; the consequence was not reproduced.
- **Migration:** applies to the tooling and target-SDK upgrade.
- **Maintenance:** testing, design, performance, accessibility or delivery improvements.

## Findings

| ID | Priority | Finding | Outcome |
| --- | --- | --- | --- |
| TD-01 | P1 | Auth cookies are attached using URL substring matching | Fixed. One limit: Android's DownloadManager adds request headers again on a redirect, so a forum attachment that redirected off the forum would still carry the cookie; no such redirect has been seen |
| TD-02 | P1 | Credential storage silently falls back to plaintext | Fixed |
| TD-03 | P2 | Backup rules omit encrypted credentials and session data | Fixed in configuration; a real restore onto another device has not been tried (see the [release checklist](../android-17-migration.md#release-checklist)) |
| TD-04 | P2 | FileProvider permits an unnecessarily broad external path | Fixed |
| TD-05 | P2 | Logging and cleartext policies need explicit boundaries | Fixed |
| TD-06 | P1 | Saving an image writes extra bytes | Fixed |
| TD-07 | P1 | EXIF normalization falls through switch cases | Fixed |
| TD-08 | P1 | The report-post action does not submit a report | Closed: the action that did nothing was removed |
| TD-09 | P1 | Every intercepted request pays a 500 ms delay | Fixed |
| TD-10 | P2 | HTTP error and early-return paths leave responses open | Fixed |
| TD-11 | P2 | ProfileComparator violates the comparator contract | Fixed |
| TD-12 | P2 | Thread parsing mixes node counts with element indexing | Fixed |
| TD-13 | P2 | Replacing a thread page can desynchronize RecyclerView counts | Closed: the adapter went with the old thread screen; the Compose screen draws keyed, immutable rows |
| TD-14 | P2 | Click handling uses positions cached at bind time | Closed: no screen uses a `RecyclerView` any more |
| TD-15 | P2 | Posting preflight failures can escape normal error reporting | Fixed |
| TD-16 | P2 | Compressed uploads retain the source MIME type | Fixed |
| TD-17 | P2 | Failed uploads bypass temporary-file cleanup | Fixed |
| TD-18 | P2 | Several 'background' database operations run on the UI thread | Fixed |
| TD-19 | P2 | Database lifetime and migrations are not consistently owned | Fixed |
| TD-20 | P2 | Settings mutate collections returned by SharedPreferences | Fixed |
| TD-21 | P2 | Numeric and imported input validation is incomplete | Fixed |
| TD-22 | P1 | Jobs and caches are not scoped to an account generation | Fixed |
| TD-23 | P1 | Posting has no durable outbox and draft recovery is incomplete | Fixed with complete drafts and the outbox; the process-kill checks on a device are the owner's |
| TD-24 | P2 | Upload completion events can disappear while another screen is visible | Fixed |
| TD-25 | P2 | Retained fragments outlive their view and activity references | Closed: no screen is a fragment |
| TD-26 | P2 | Network cancellation is mostly disconnected from lifecycle cleanup | Closed: forum requests and Glide's fetchers are cancelled with their caller, and the widget that could not cancel is gone |
| TD-27 | P3 | One-shot executors are created without shutdown | Fixed |
| TD-28 | P2 | Notification work reports success regardless of failure | Fixed |
| TD-29 | P2 | Avatar fetcher does not close the file streams it returns | Fixed |
| TD-30 | P2 | DNS cache is shared unsafely and has no expiry | Fixed |
| TD-31 | P2 | Image metadata cannot recover from a stale successful state | Fixed |
| TD-32 | P2 | Image upload decodes full-resolution images for thumbnails | Fixed |
| TD-33 | P2 | Image geometry is cached as portrait-sized global state | Fixed |
| TD-34 | P2 | Emoji thumbnail ownership is global across composers | Closed: each editor's ViewModel holds its own thumbnails |
| TD-35 | P3 | [Emoji rendering rescans the full draft on each edit](td-35-emoji-rendering-rescans-the-full-draft-on-each-edit.md) | **Open** |
| TD-36 | P2 | Progress updates and animations lack lifecycle bounds | Fixed |
| TD-37 | P2 | Downloads depend on an obsolete storage permission | Fixed |
| TD-38 | P2 | MediaStore saves do not have a complete publication lifecycle | Fixed |
| TD-39 | P2 | Cache cleanup bypasses active resource ownership | Fixed |
| TD-40 | P1 | [The target-30 build needs a staged platform upgrade](td-40-the-target-30-build-needs-a-staged-platform-upgrade.md) | **Partly addressed** |
| TD-41 | P1 | There is no automated regression suite or CI | Fixed |
| TD-42 | P2 | Lint and release shrinking hide useful feedback | Fixed |
| TD-43 | P2 | Build reproducibility and dependency review need explicit support | Fixed with dependency locking and verification metadata; no CVE or licence audit was run |
| TD-44 | P3 | [UI, persistence, parsing, and account state are tightly coupled](td-44-ui-persistence-parsing-and-account-state-are-tightly-coupled.md) | **Partly addressed** |
| TD-45 | P2 | [Accessibility and UI text need a dedicated pass](td-45-accessibility-and-ui-text-need-a-dedicated-pass.md) | **Open** |
| TD-46 | P3 | Crash handling, obsolete code, and setup documentation need cleanup | Fixed |
| TD-47 | P2 | Password representation is guessed from its length | Fixed |
| TD-48 | P2 | Navigation and keyboard layout depend on legacy window behavior | Closed: Back is Android's predictive back, and the smiley panel is sized from the IME insets |

## Working on a finding

Fix one finding per pull request, with a regression test where the code allows one. Add a dated note to the finding's file saying what changed and what remains. When a finding is fixed or closed, delete its file and write its outcome in the table.
