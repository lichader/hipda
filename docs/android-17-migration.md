# Android 17 Migration

Status: build migration done; device validation and some code follow-ups remain. The app compiles and targets API 37 (`compileSdk` and `targetSdk` 37, `minSdk` 24). The API 37 emulator has been checked; other API levels and real devices have not (see [Release Gate](#release-gate)).

## Done

| Area | Change |
| --- | --- |
| Tooling | AGP 9 and Gradle 9 (versions in `CLAUDE.md`), JDK 21 pinned through the Gradle daemon JVM criteria; CI builds debug and minified release APKs, runs unit tests and lint |
| AGP 8/9 DSL | Namespaces and version metadata in Gradle, `buildConfig` enabled, `proguard-android-optimize.txt`, menu `switch` on resource IDs replaced with `if` chains; release APK is `hipda-release-unsigned.apk` (the renaming hook used a removed variant API) |
| Release shrinking | `-dontwarn` for absent optional OkHttp TLS providers and Tink's errorprone annotations |
| Dependencies | AppCompat 1.7.0, Material 1.12.0, Preference 1.2.1, WorkManager 2.10.0 (`androidx.work`), OkHttp 4.12.0, ViewPump 2.1.0 |
| WorkManager | `WorkManager.getInstance(context)`; unique work name `noti_work` and the worker class unchanged |
| Manifest | Launcher activity and link alias exported; `IntentActivity` not exported; `POST_NOTIFICATIONS` declared; `WRITE_EXTERNAL_STORAGE` limited to API 28 |
| Notifications | `PendingIntent` uses `FLAG_IMMUTABLE` on API 23+; permission requested on Android 13+ when notifications are enabled |
| Storage | No storage permission check on API 29+ for downloads, save and share; `saveImageQ()` writes only the bytes read, closes streams, uses `IS_PENDING` and cleans up failed inserts |
| Back navigation | Activity Back handling uses `OnBackPressedDispatcher` callbacks in `BaseActivity`, `MainFrameActivity` and `ImageViewerActivity` |
| Edge-to-edge | On Android 15+, `BaseActivity` pads the content view with system bar, cutout and keyboard insets |
| Tests | Robolectric smoke tests in `hipda/src/test/` (see `CLAUDE.md`) |

The application ID is `com.lichader.hipdanext`, so installs of the original `net.jejer.hipda.ng` build cannot upgrade in place. The upgrade checks below apply only to earlier `com.lichader.hipdanext` builds.

## Remaining Code Work

- [x] Retire the hidden `convertFromTranslucent`/`convertToTranslucent` reflection in `SwipeUtils`, reconcile swipe-back with predictive Back, and review the Back animation. Done in #50: the custom swipe-back is removed and Back is the system's predictive back. See [swipe-back flash](swipe-back-flash.md).
- [x] Replace deprecated `SYSTEM_UI_FLAG_*` handling in `UIUtils` with AndroidX window APIs; consider per-screen inset handling instead of the blanket `BaseActivity` padding. Both are gone with the old screens: no code sets `SYSTEM_UI_FLAG_*`, and each Compose screen handles its own insets.
- [x] Replace the screen-height and status-bar heuristics in `EmojiPopup` and `AndroidBug5497Workaround` with inset-aware sizing. Both are gone: `AndroidBug5497Workaround` with the old screens, `EmojiPopup` with the `emoji` module (2026-12-05). The Compose editor and conversation open their smiley panel as high as the keyboard was, from the IME insets.
- [x] Narrow [FileProvider paths](../hipda/src/main/res/xml/provider_paths.xml) ([TD-04](technical-debt/td-04-fileprovider-permits-an-unnecessarily-broad-external-path.md)): it now shares only `share/` in the external cache and `Pictures/HiPDA/`.
- [x] Resolve the `tools:overrideLibrary="androidx.security"` minimum-SDK override in the [manifest](../hipda/src/main/AndroidManifest.xml) explicitly ([TD-02](technical-debt/td-02-credential-storage-silently-falls-back-to-plaintext.md)): removed in #58, since the minimum is now API 24 and `security-crypto` needs 23; credentials no longer fall back to plaintext preferences.
- [x] Review the fixed orientations set in `BaseActivity`: API 37 ignores orientation, aspect-ratio and resizability restrictions on large screens. `BaseActivity` is gone, and neither the manifest nor the code fixes an orientation.
- [ ] Restore keyboard visibility after rotation where the composer needs it; Android 17 no longer restores IME visibility after activity recreation.
- [ ] Profile memory on long image-heavy threads. [UploadImgHelper](../hipda/src/main/kotlin/com/lichader/hipdanext/async/UploadImgHelper.kt) now decodes thumbnails downsampled ([TD-32](technical-debt/td-32-image-upload-decodes-full-resolution-images-for-thumbnails.md)).
- [ ] Add parser fixtures and byte-for-byte file-copy regression tests (sizes that are not multiples of 1 KB). Keep account data and cookies out of fixtures.
- [x] Decide whether to raise `minSdk`: raised to 24 on 2026-12-02, ahead of the Compose redesign that needs it (D1), to remove the API 21–22 plaintext-credential branch ([TD-02](technical-debt/td-02-credential-storage-silently-falls-back-to-plaintext.md)). WorkManager 2.11+ and hilt-work 1.3+, which need API 23, can now be taken as separate upgrades.

## Release Gate

### Device matrix

Each row is a device to run the checks below on. Updated 2026-12-13.

| Device | API | Form factor | Navigation | Who | Status |
| --- | --- | --- | --- | --- | --- |
| Emulator `hipda-api37` | 37 | Phone, 1080 × 2400, 420 dpi | Gesture and three-button | Agent | Checked 2026-12-13, see below |
| Emulator `hipda-api37`, display resized with `wm size 1840x2208` (420 and 280 dpi) | 37 | Unfolded-size window, about 700 dp and 1050 dp wide | Three-button | Agent | Layouts only: the one-pane and two-pane main screen. Not a real foldable: no hinge, no fold posture |
| Phone or emulator | 24 (minimum) | Phone | Three-button | Owner, or an agent with an API 24 image | Not done |
| Phone or emulator | 31 | Phone | Gesture | Owner, or an agent with an API 31 image | Not done |
| Phone or emulator | 33 | Phone | Gesture | Owner, or an agent with an API 33 image | Not done: first version that asks for the notification permission |
| Phone or emulator | 34 | Phone | Gesture | Owner, or an agent with an API 34 image | Not done |
| Phone or emulator | 35 | Phone | Gesture | Owner, or an agent with an API 35 image | Not done: first version that enforces edge-to-edge |
| Phone or emulator | 36 | Phone | Gesture | Owner, or an agent with an API 36 image | Not done |
| Real foldable or tablet | 35 or later | Foldable or tablet | Either | Owner | Not done: fold and unfold, tabletop, split screen |
| Owner's own phone | Its own | Phone | Its own | Owner | Not done: real notifications, a real upgrade, backup and restore |

Of the levels above, only API 37 has a system image on the agents' machine (the API 21 image there is below the minimum); the others need their images first.

### Device checks

What the API 37 emulator covered on 2026-12-13 (debug build of master at `43d64916` with #294's change, the owner's account, reading only):

- [x] Start-up with the saved login; thread list, avatars; a thread with pictures; the picture viewer; saving a picture (it lands in `Pictures/HiPDA/` in full). Browsing and both image hosts load under Android 17's default certificate-transparency enforcement, without bypassing certificate checks.
- [x] Rotation to landscape and back on the thread screen; the dark theme switched while the app was open; three-button navigation; the unfolded-size window above, from one pane to two without the app restarting.
- [x] Edge-to-edge: the top bars, the floating 发帖 and reply buttons, the thread's reading controls and the picture viewer clear the status bar and both kinds of navigation bar.
- [x] Backgrounding and process death (`am kill` while in the background): the thread screen comes back where it was, over the main screen.
- [x] Offline and reconnected: without a network, 检查 on a thread says 没查到，没有网络 and asks nothing; with the network back, the banner's 重试 loads the page once. Nothing retries by itself.
- [x] 清除图片缓存 and back: the main screen starts afresh in the same process (TD-46).

Still to do, on the devices in the matrix:

- [ ] API 24, 31, 33, 34, 35 and 36, a real foldable or tablet (fold and unfold, tabletop), and split-screen resizing.
- [ ] Login, logout and account switching. An agent can't submit a login on the owner's account.
- [ ] Replies, new posts and polls, sending messages, image upload in a post, and attachment downloads. Agents may not post or message anyone; these are the owner's.
- [ ] GIFs, emoji input, and 自定义字体 with an imported font.
- [ ] Denied permissions, the notification permission above all, and notifications: their arrival and opening the app from one. 消息通知 is off on the emulator, and turning it on would poll the forum while the emulator runs.
- [ ] Scheduled polling survives process death, reboot and an app upgrade without a second `noti_work` (it is enqueued with `ExistingPeriodicWorkPolicy.KEEP`; not checked on a device).
- [ ] Composer and smiley-panel placement over the keyboard, and the keyboard after rotation (see Remaining Code Work).

### Release checklist

Before each release, in this order:

1. [ ] The Build workflow passed on master's commit: debug and release APKs, unit tests, lint.
2. [ ] The checks above that the release's changes touch, on the API 37 emulator at least, and on a real phone for anything about notifications, posting or login.
3. [ ] The minified release APK, tested apart from the debug build: install the latest alpha build (it is the release build, signed with the release key) and open the main screen, a thread, the picture viewer and the settings.
4. [ ] An in-place upgrade from the previous release (`hipda-next-N.apk` from the Releases page) to the alpha build, with the release key on both, keeping the login, drafts, history, preferences and scheduled work. An old 5.0.x or debug build has another signature and can't be upgraded in place ([versioning](versioning.md)).
5. [x] The version comparison: `UpgradeMigration.isNewer()` compares the dot-separated numbers in order (fixed in #34, [TD-46](technical-debt/td-46-crash-handling-obsolete-code-and-setup-documentation-need-cleanup.md)), so the whole-number versions are compared correctly.
6. [ ] Review backup and restore rules for encrypted preferences and cookies ([TD-03](technical-debt/td-03-backup-rules-omit-encrypted-credentials-and-session-data.md)): the rules are in place for every Android version; a real restore onto another device is still to be tried.
7. [ ] Run the Release workflow ([versioning](versioning.md)), which writes the version metadata and the release notes, and builds, signs and checks the APK.

References: [Android 17 behavior changes for apps targeting it](https://developer.android.com/about/versions/17/behavior-changes-17), [changes affecting all apps](https://developer.android.com/about/versions/17/behavior-changes-all), [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16).
