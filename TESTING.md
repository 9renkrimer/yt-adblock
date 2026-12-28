# How to test, step by step

Build the APK with the GitHub Actions workflow, then install it. Each step
tests one feature. Do them in order, because the later steps use the earlier
ones.

## Step 1: The page loads and the script hides ad boxes

1. Open **YT Adblock**.
2. Accept the YouTube cookie banner if it appears.
3. Wait for the home page to load.
4. Look for "Sponsored" cards, banner ads or a promoted video in the feed.

**Pass:** the home page shows normal videos and no ad cards.
**Fail:** if the page does not load at all, check the Actions log and the
WebView/network. If only ad boxes remain, the selectors in
`adblock/selectors.json` need an update for the current mobile layout.

## Step 2: Video ads are skipped

1. Search for a video that usually shows an ad before it, for example a
   popular music video.
2. Tap the video.
3. Watch the start of the video.

**Pass:** the pre-roll ad is skipped, or the ad video jumps to its end, and
the real video plays. The app is not left muted after the ad.

You can also open Chrome on a computer, connect the phone with USB, enable
USB debugging, open `chrome://inspect` on the computer, and inspect the app's
WebView. On the console, run:

```js
document.getElementById('ytadblock-style') !== null
```

It must return `true`.

## Step 3: In-page navigation keeps the script active

Do not close the app between these checks:

1. Open a video from the home page.
2. Tap a related video.
3. Use search and open a result.
4. Press Back two or three times.
5. Pull down to reload the page.

**Pass:** every new page has no ad boxes and the video ads are still skipped.
The script is re-injected after a reload and stays active after in-page
navigation.
**Fail:** if only the first page works, check that the WebView is not opening
links in a new window. The script is installed on the main WebView.

## Step 4: Fullscreen and Back

1. Open any video.
2. Tap the fullscreen button in the YouTube player.
3. Turn the phone sideways if it does not rotate by itself.
4. Tap the screen to show the controls and exit fullscreen, then enter
   fullscreen again.
5. Press the Android Back button or use the Back gesture.
6. Press Back again outside fullscreen.

**Pass:** the video fills the screen with the system bars hidden. Back leaves
fullscreen first and keeps the app running. Back outside fullscreen returns
to the previous YouTube page.
**Fail:** if the screen is black, check `adb logcat -s YTAdBlock` for the
fullscreen error. If Back closes the app, update Tauri to 2.13 or newer (the
workflow uses the latest 2.x).

## Step 5: Request blocking with the Rust adblock crate

This step checks that requests are blocked, not only that the page hides ads.

1. Install `adb` on a computer and connect the phone with USB debugging.
2. Run:

   ```bash
   adb logcat -c
   adb logcat -s YTAdBlock
   ```

3. Open the app and play a video that has an ad.
4. Watch the terminal.

**Pass:** lines like `blocked https://www.youtube.com/api/stats/ads?...` and
`blocked https://googleads.g.doubleclick.net/...` appear. Normal videos still
play and thumbnails still load.
**Fail:** if no `blocked` lines appear, the JNI library did not load. Search
the full logcat for `Rust adblock is not available` and `UnsatisfiedLinkError`.

To test a single rule, add a fake URL to `src-tauri/rules/adblock.txt`, rebuild,
and open a video. The rule shows up in logcat when a matching request occurs.

## Step 6: The APK artifact

1. Open the repository on GitHub.
2. Open **Actions**, then the **Android debug APK** run.
3. Scroll to **Artifacts**.

**Pass:** `yt-adblock-debug-apk` contains an `.apk` file. Download it, copy it
to the phone, and install it. The app name is **YT Adblock**. The workflow APK
is for ARM64 phones.
