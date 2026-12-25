# TD-40: The target-30 build needs a staged platform upgrade

Category: Storage, navigation, and platform compatibility. Status: build upgrade done (AGP 9, compile and target SDK 37); device validation is tracked in the [device checks](../device-checks.md), and the code follow-ups in the [to-do list](../architecture.md#next-work).

**P1 · Migration.** AGP 7.2.2, Gradle 7.3.3, and compile/target 30 are behind the intended Android 17 target. Missing namespaces, non-final resource-ID switch cases, BuildConfig generation, old variant/ProGuard APIs, exported declarations, PendingIntent mutability, and notification permissions all need review when upgrading. These are not all current target-30 runtime failures.

Source: [build.gradle](../../build.gradle), [hipda/build.gradle](../../hipda/build.gradle), [AndroidManifest.xml](../../hipda/src/main/AndroidManifest.xml).

**Improve:** Finish the remaining [device checks](../device-checks.md), deciding the minimum supported OS before taking dependency updates that raise it. **Verify:** Run those checks on the devices in its matrix.

**Update 2026-12-13:** the migration document now has the device matrix and an ordered release checklist, and records what the API 37 emulator covered: start-up, lists, threads, pictures, saving, rotation, both navigation modes, the dark theme, an unfolded-size window, process death and offline. Still open: the other API levels, a real foldable or tablet, and the checks only the owner can do on the real account (login, posting, messages, notifications, upgrade, backup and restore).

[Index, evidence definitions and priorities](README.md).
