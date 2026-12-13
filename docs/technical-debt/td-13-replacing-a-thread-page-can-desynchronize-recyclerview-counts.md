# TD-13: Replacing a thread page can desynchronize RecyclerView counts

Category: Correctness and user-visible behavior. Status: closed.

**P2 · Confirmed.** When an existing page is replaced, `ThreadDetailAdapter.addDatas()` updates the total count but only calls `notifyItemRangeChanged()` using the new page size. A different number of posts requires structural insert/remove notifications. Same-object mutations are skipped, even if the underlying contents changed.

Source: [ThreadDetailAdapter.java:149](../../hipda/src/main/java/com/lichader/hipdanext/ui/adapter/ThreadDetailAdapter.java#L149).

**Improve:** Use immutable page snapshots with diffing, or emit correct structural updates from old and new counts. **Verify:** Refresh a page after post deletion/insertion and while a neighboring page is visible.

**Decision 2026-12-02:** deferred to v2. The owner decided not to fix findings in the View-based screens that the Compose redesign (decision D1 in the [layering plan](../architecture-layering-plan.md)) replaces. Check the redesigned screen against this finding instead, so that it does not come back. The thread screen should render immutable page snapshots, for example with keyed items, rather than patching adapter ranges.

**Update 2026-12-13 (re-check against `43d64916`):** closed. `ThreadDetailAdapter` went with the old thread screen (#170). The Compose thread screen draws its posts from immutable rows in a `LazyColumn` with a key per row (`ThreadPosts`), so no adapter range is patched.

[Review context, evidence definitions, and priorities](README.md).
