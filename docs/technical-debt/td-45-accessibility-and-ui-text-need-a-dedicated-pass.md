# TD-45: Accessibility and UI text need a dedicated pass

Category: Build, architecture, and product quality. Status: open.

**P2 · Maintenance.** Controls such as composer emoji switches and viewer download/share buttons have no local contentDescription; no setContentDescription calls were found in Java. The composer emoji button is 32 dp. Many dialog labels/messages are hard-coded in Java, and custom gesture/click handlers need keyboard and screen-reader testing. A scan found 41 image widgets without local descriptions, including decorative images that need separate classification.

Source: the layouts `fragment_post.xml` and `activity_image_viewer.xml` and `RecyclerItemClickListener`, all gone with the old screens; now the Compose screens under [ui/](../../hipda/src/main/kotlin/com/lichader/hipdanext/ui).

**Improve:** Label actionable icons, mark decorative images appropriately, enlarge touch targets, extract strings/plurals, and support accessible click actions. **Verify:** Test TalkBack, external keyboard navigation, large fonts, contrast, and the unfolded layout.

**Decision 2026-12-02:** deferred to v2. The owner decided not to fix findings in the View-based screens that the Compose redesign (decision D1 in the [layering plan](../architecture-layering-plan.md)) replaces. Check the redesigned screen against this finding instead, so that it does not come back. The redesign should label every actionable icon, keep touch targets at 48 dp, and keep its strings in resources.

**Update 2026-12-13 (re-check against `43d64916`):** the Compose screens label their actionable icons (`contentDescription`), and the old layouts named above are gone. Still open: the UI text is not in resources (about 220 `Text("…")` literals against 9 `stringResource` calls), and no TalkBack, external keyboard, large-font or contrast pass has been done. Moving the strings is large but invisible; the pass needs a device.

[Index, evidence definitions and priorities](README.md).
