# In-app updates and release channels

How HiPDA Next updates itself from inside the app, with a stable channel and an alpha channel: the pipeline that publishes each channel, the check in the app, and the install.

## Channels

| Channel | In the app | Source | Who gets it |
| --- | --- | --- | --- |
| Release | 正式版 | The latest GitHub Release `vN`, made by the Release workflow ([versioning](versioning.md#releases)) | Everyone; the default |
| Alpha | 测试版 | One pre-release tagged `alpha`, replaced by every push to master | Users who opt in |

Alpha builds are published as a single rolling pre-release. A public GitHub Release always has a tag (only drafts don't, and only people with write access can see drafts), so the alpha channel uses one tag, `alpha`, which each master build moves to its commit. Nothing accumulates: there is one `alpha` entry on the Releases page, never marked Latest. Each build is also kept as the `alpha-<commit>` workflow artifact.

Everything is hosted on GitHub for now, although GitHub is slow or blocked for many users in mainland China. The app keeps the channel addresses in one place, so a mirror can be added later.

## Versions and build numbers

Releases are numbered with whole numbers, 1, 2, 3, as Chrome does: each release is the previous one plus 1. [Versioning](versioning.md) describes the scheme.

- The **build number** is the number of commits on master at that build (`git rev-list --count HEAD`). Master's history is linear (pull requests are squash-merged, and rebase merging is off), so it only grows.
- The build number is the APK's `versionCode`. Every build, alpha or release, has its own rising code, and Android itself refuses to install an older build over a newer one.
- Alpha builds are labelled as builds of the next release: after release 1, `2-alpha.240`. A release is just its number, `2`. The full `versionName` adds the commit after `+`.
- `BuildConfig.CHANNEL` records what kind of build an APK is: `release`, `alpha`, or `dev` for local builds. The About screen labels alpha builds 测试版, and the 更新渠道 setting starts on the channel the installed APK came from.
- CI checkouts that build an APK fetch the whole history (`fetch-depth: 0`); a shallow checkout would count 1. Release and alpha builds refuse to build from a shallow checkout.

## The update manifest

Each channel's release carries a small `update.json` next to its APK. The app reads it from a fixed address, which GitHub redirects to the right release, with no API call and no login:

- Release: `https://github.com/lichader/hipda-next/releases/latest/download/update.json`
- Alpha: `https://github.com/lichader/hipda-next/releases/download/alpha/update.json`

```json
{
  "channel": "alpha",
  "version": "2-alpha.240",
  "versionCode": 240,
  "commit": "abc1234",
  "date": "2026-12-10",
  "apk": "hipda-next-alpha.apk",
  "size": 4784870,
  "sha256": "8d6208ec…",
  "notes": [
    { "versionCode": 240, "text": "X 修复图片错误" },
    { "versionCode": 236, "text": "+ 增加夜间模式" }
  ]
}
```

- `apk` is a file in the same release; its address is the manifest's with the file name replaced.
- `notes` for the release channel are that version's 更新记录 lines. For the alpha channel they are the subjects of every commit since the latest release, newest first, so testers see internal changes too; the app shows only those newer than the installed build.

## Pipeline

- **Build workflow, alpha job** (each push to master): build with the alpha channel, then
  - write `update.json` (channel `alpha`);
  - move the `alpha` tag to the commit, create the `alpha` pre-release the first time and edit it afterwards (title `HiPDA Next 2-alpha.240`, notes listing the commits since the latest release), and replace its two files, `hipda-next-alpha.apk` and `update.json`;
  - the job needs `contents: write`. The workflow's existing concurrency group already cancels an older master run when a newer push arrives, so two runs never move the tag at once.
- **Release workflow:** attach `update.json` (channel `release`) to the new release.
- Both workflows write the manifest with `scripts/update-manifest.py`, which reads the version and `versionCode` from the APK itself.

## The app

- **Settings:**
  - 更新渠道: 正式版 or 测试版;
  - 自动检查更新: on by default;
  - 检查更新: shows the installed version and build.
- **Checking**, daily and manual: a daily WorkManager job with a network constraint, which shows a notification when an update exists, and the manual 检查更新. An update exists when the channel's `versionCode` is higher than the installed `BuildConfig.VERSION_CODE`; the same rule works for both channels.
- **Installing**, inside the app:
  1. Show the version, size and notes, with a 下载并安装 button.
  2. Download the APK with a plain OkHttp client (no forum cookies) into the app's cache.
  3. Check its size and SHA-256 against the manifest, and that it is `com.lichader.hipdanext` signed with the app's own certificate. Android refuses an update signed with another key anyway; checking first gives a clear error.
  4. Install it through a `PackageInstaller` session. This needs the `REQUEST_INSTALL_PACKAGES` permission. If the user hasn't allowed HiPDA Next to install apps (`canRequestPackageInstalls()`), the app opens that system setting first. Android asks the user to confirm each install. From Android 12, an app that installed its own last update can ask to skip that confirmation; that can come later.

  A missing APK, a network error, or a file that doesn't match update.json stops the install with a message to try again later; nothing is installed. The downloaded APK is deleted once the installer has it.
- **Switching channels:**
  - from release to alpha, the next check offers the newest alpha;
  - from alpha to release, the app waits for a release with a higher `versionCode` than the installed alpha. Android wouldn't install an older build anyway, and an older build could leave a database newer than its code understands.
- **Debug builds** skip all of this: they are signed with a different key, so no update can install over them.

## The code

- `data/update/`: `UpdateChannel`, `UpdateManifest`, `UpdateChecker`, `UpdateSettings`, `UpdateDownloader` and `UpdateInstaller`.
- `service/`: `UpdateCheckWorker`, the daily check, and `UpdateInstallReceiver`, which receives the install's outcome.
- `ui/setting/`: the settings screen's 更新 group and `UpdateViewModel`.
- `scripts/update-manifest.py` writes `update.json` in both workflows.

## Open points

- A mirror reachable from mainland China, if users report that updates fail.
- Whether the alpha channel should also show the checksum and commit link for testers.
