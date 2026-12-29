# YT Adblock

An Android app for personal use. It opens `m.youtube.com` in a Tauri 2 WebView
and blocks video ads and ad boxes.

## What is in the app

- **Tauri 2 (Rust)** loads the page and injects the ad script at document
  start on every navigation.
- **Rust `adblock` crate** checks every WebView request. A small Kotlin
  `WebViewClient` wrapper sends each request URL to Rust through JNI and
  returns an empty response when a rule matches.
- **Kotlin** is used only for the two things Android requires: wrapping the
  WebView clients for request blocking and fullscreen video.
- **Separate data files**:
  - `adblock/selectors.json`: page selectors to hide and skip buttons to click.
  - The injected script reads this file, so selectors are not in the code.
  - `adblock/inject.js`: the injection logic. It does not contain selectors.
  - `src-tauri/rules/adblock.txt`: network block rules in Adblock Plus syntax.
- **Back button**: Tauri's Android back callback uses the WebView history, so
  Back goes back inside YouTube. In fullscreen, Back leaves fullscreen first.
- **GitHub Actions** builds a debug APK. A tag that starts with `v` publishes
  a GitHub release with the APK attached.

## Download the app

Open the [Releases](../../releases) page and download the newest
`yt-adblock-v*-arm64-debug.apk` file. The APK is for ARM64 phones and is
signed with a debug key, not a store key.

1. Uninstall any older YT Adblock app first. Each build uses a new debug key,
   so Android blocks the update on top of an old install.
2. Open the APK on the phone and allow "install unknown apps".
3. Install and open **YT Adblock**.

## Make a new release

The workflow publishes a release when you push a tag that starts with `v`:

```bash
# set the same version in src-tauri/tauri.conf.json first
git tag v0.1.0
git push origin v0.1.0
```

GitHub Actions builds the APK, creates the release for that tag, and attaches
`yt-adblock-v0.1.0-arm64-debug.apk` to it.

## Build the APK

1. Put this project in a GitHub repository.
2. Open the **Actions** tab and run **Android debug APK** (or push to `main`).
3. Wait for the job to finish.
4. Download the `yt-adblock-debug-apk` artifact.
5. On the phone, open the APK and allow "install unknown apps" for the app
   that opens it. Install and open **YT Adblock**.

The workflow does these steps on a fresh Ubuntu runner:

```text
npm install
npx tauri icon src-tauri/icons/icon.png # makes every icon from icon.png
npm run android:init          # creates src-tauri/gen/android
bash scripts/apply-android.sh # copies our Kotlin files into it
npm run android:build         # tauri android build --debug --apk --target aarch64
```

The workflow builds an ARM64 APK so the job stays short. Almost all phones
made since 2017 are ARM64.

This workspace built an ARM64 debug APK with the same steps. I could not
install or run it on a phone here, so use [TESTING.md](TESTING.md) for the
on-device test steps.

### Build on a computer (optional)

You need JDK 17, Android SDK platform `android-37.0`, build-tools 36 or 37,
NDK `27.0.12077973`, and the Android Rust targets. Then run:

```bash
npm install
npx tauri icon src-tauri/icons/icon.png
npm run android:init
bash scripts/apply-android.sh
npx tauri android build --debug --apk --target aarch64
```

The APK is at `src-tauri/gen/android/app/build/outputs/apk/universal/debug/app-universal-debug.apk`.
It is for ARM64 phones only. Copy it to the phone and install it.

## Change the block lists

Edit `adblock/selectors.json` for page elements and skip buttons. Edit
`src-tauri/rules/adblock.txt` for network rules. Both files are compiled into
the app, so rebuild the APK after a change.

Selectors use normal CSS. Network rules use Adblock Plus syntax, one per line.
Keep `||domain^` for whole domains and `||domain/path` for one path.

## Notes

- The injection script is built as one string: the selectors JSON, then
  `adblock/inject.js`. Tauri injects it on every top-level navigation.
- In-page YouTube navigation does not reload the page, so the script also
  watches DOM changes, history changes and YouTube navigation events.
- Request blocking is the second layer, after the injected script. wry
  installs its own WebView clients just after `onWebViewCreate`, so
  `MainActivity` wraps them in a posted task. Requests that start in the first
  moment of the first page may get through; the script still hides those ads.
- Android 8.0 (API 26) is the minimum for request blocking because the app
  reads the existing client with `WebView.getWebViewClient()`.
- This app is not affiliated with YouTube. Use it for personal use only.
