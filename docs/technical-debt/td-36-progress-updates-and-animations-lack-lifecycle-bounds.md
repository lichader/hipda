# TD-36: Progress updates and animations lack lifecycle bounds

Category: Images, memory, and caching. Status: fixed.

**P2 · Confirmed.** Every network read publishes an EventBus progress update; unknown content lengths are still divided into a percentage. `DownloadProgressBar` creates an infinite ValueAnimator, but finish/error/idle transitions and detachment do not consistently end it. Detached or completed views can retain animation work.

Source: [MyGlideModule.java:81](../../hipda/src/main/java/com/lichader/hipdanext/glide/MyGlideModule.java#L81), [DownloadProgressBar.java:386](../../hipda/src/main/java/com/lichader/hipdanext/ui/widget/DownloadProgressBar.java#L386), [DownloadProgressBar.java:760](../../hipda/src/main/java/com/lichader/hipdanext/ui/widget/DownloadProgressBar.java#L760).

**Improve:** Throttle progress, use indeterminate state for missing lengths, and stop/restart animators according to state and attachment. **Verify:** Test chunked responses and repeated attach/detach while measuring UI callbacks and active animators.

**Update 2026-12-02 (re-check against `28f2dac7`):** still open. EventBus is gone, but every network read still sends a `GlideImageEvent` through `ImageEvents`, whose flow buffers without limit, and an unknown content length (-1) is still divided into a percentage.

**Decision 2026-12-02:** deferred to v2. The owner decided not to fix findings in the View-based screens that the Compose redesign (decision D1 in the [layering plan](../architecture-layering-plan.md)) replaces. Check the redesigned screen against this finding instead, so that it does not come back. The non-UI half, one `GlideImageEvent` per network read and a percentage computed from an unknown length, belongs to the image pipeline the redesign keeps; fix it there if it shows up in profiling.

**Update 2026-12-05:** `DownloadProgressBar` and its animator are deleted; no screen used them after the old screens went. The image pipeline's half stands.

**Update 2026-12-13 (fix):** the image pipeline's half. A percentage from an unknown length was already gone (#267): a response sent in chunks reports only its end. Each download now gets its own progress listener (`MyGlideModule.progress()`), which sends a percent only when it changes, so a picture sends at most about a hundred `GlideImageEvent`s instead of one per network read, and `ImageEvents`' buffer holds no more than that per picture while the picture viewer, the one screen listening, catches up. What the viewer shows is unchanged. `ImageProgressTest` reads a 1 MB picture in 2 KB parts and gets each percent once, then the end; the old listener sent one event per read, about 490.

[Review context, evidence definitions, and priorities](README.md).
