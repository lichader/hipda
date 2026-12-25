# Device checks

Which devices the app has been checked on, what was covered, and what is still to do. The app compiles and targets API 37 (`compileSdk` and `targetSdk` 37, `minSdk` 24). Only the API 37 emulator has been checked; other API levels and real devices have not. The [release checklist](versioning.md#release-checklist) says which of these checks a release needs.

The application ID is `com.lichader.hipda`, so installs of the original `net.jejer.hipda.ng` build and of HiPDA Next (`com.lichader.hipdanext`, up to release 4) cannot upgrade in place. Upgrade checks apply only to earlier `com.lichader.hipda` builds.

## Device matrix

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

## Checks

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
- [ ] Composer and smiley-panel placement over the keyboard, and the keyboard after rotation (A2 in the [to-do list](architecture.md#next-work)).

References: [Android 17 behavior changes for apps targeting it](https://developer.android.com/about/versions/17/behavior-changes-17), [changes affecting all apps](https://developer.android.com/about/versions/17/behavior-changes-all), [Android 16 behavior changes](https://developer.android.com/about/versions/16/behavior-changes-16).
