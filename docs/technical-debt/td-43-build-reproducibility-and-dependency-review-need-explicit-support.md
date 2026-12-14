# TD-43: Build reproducibility and dependency review need explicit support

Category: Build, architecture, and product quality. Status: fixed; no CVE or licence audit was run.

**P2 · Maintenance.** Required project Gradle settings are ignored, JitPack and flatDir repositories remain broadly configured, the wrapper has no distribution checksum, and there is no dependency locking/verification configuration. Dependencies are old, but this review did not run a CVE or license audit and does not establish specific vulnerabilities from age alone.

Source: [.gitignore](../../.gitignore), [build.gradle:12](../../build.gradle#L12), [gradle-wrapper.properties](../../gradle/wrapper/gradle-wrapper.properties).

**Improve:** Track non-secret project settings, pin the JDK/toolchain, constrain repositories, add dependency/wrapper verification, and review dependency upgrades in compatible groups. **Verify:** Build from a clean checkout and fresh cache in CI; record the resolved dependency graph and audit results.

**Update 2026-12-02 (re-check against `28f2dac7`):** `gradle.properties` is tracked (non-secret settings only), the Gradle JDK is pinned in `gradle/gradle-daemon-jvm.properties`, the `flatDir` repository is gone, and the wrapper sets `validateDistributionUrl`. Still open: JitPack is still a project repository with no content filter, the wrapper has no `distributionSha256Sum`, and there is no dependency locking or verification metadata.

**Update 2026-12-02 (fix):**
- JitPack is limited to the one group that needs it, `com.github.MasayukiSuda` (BubbleLayout), so no other dependency can be served from it. Glide's `com.github.bumptech` artifacts come from Maven Central.
- The wrapper pins `distributionSha256Sum` to the checksum Gradle publishes for 9.6.0, so a different download is refused.

**Update 2026-12-11:** BubbleLayout is no longer used, so the JitPack repository is gone: every dependency comes from Maven Central or Google's repository.

Still open: dependency locking and verification metadata (`gradle/verification-metadata.xml`). Both make every dependency update regenerate a file, so they wait for the owner's decision. No CVE or licence audit was run.

**Update 2026-12-13 (fix, decided by the owner the same day):**
- Dependency locking covers every configuration of `:hipda` and `:forum` (`gradle.lockfile` in each) and the plugin classpath (`buildscript-gradle.lockfile`). A dependency that resolves to a version other than the locked one fails the build. Locking isn't strict, because AGP resolves internal configurations that only some tasks use; the lockfiles also hold those that CI's tasks resolve.
- `gradle/verification-metadata.xml` holds the SHA-256 of every file the CI tasks download, from the plugins to AAPT2 and lint's checks, so a changed or unknown file fails the build. Checksums only, no PGP keys. AAPT2's macOS and Windows jars are added by hand, and sources and javadoc jars, which only IDEs download, are trusted.
- Checked by running every task CI runs with an empty Gradle cache, after deleting the build folders.
- [docs/dependencies.md](../dependencies.md) gives the commands that update both files after a dependency change.

Not done: a CVE or licence audit of the dependencies. The resolved graph is now recorded in the lockfiles, which such an audit can start from.

[Review context, evidence definitions, and priorities](README.md).
