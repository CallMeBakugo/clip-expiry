<img src="docs/launcher.png" alt="Clip Expiry Android launcher icon" width="104" height="104">

# Clip Expiry

Clear the Android system clipboard with one tap or on a recurring 30, 60, or 120 minute timer. If a clear comes due while the phone is locked, it waits for you to unlock it. You can see the next scheduled clear in the app. Requires Android 9 or later.

## Keyboard clipboard history limitation

Manual and timed clears remove the current item from Android’s system clipboard. Keyboards such as FUTO can save their own copies. Those entries, including pinned clips, remain available to paste from the keyboard’s history after Clip Expiry runs.

In **FUTO Keyboard**, open the clipboard panel and tap **× → Clear** to delete unpinned entries. To erase pinned entries too, tap **× → Unpin**, then **× → Clear**. Once the panel is empty, tap **× → Disable** to stop FUTO from saving future copies. [FUTO’s clipboard controls](https://github.com/futo-org/android-keyboard/blob/0.1.30/java/src/org/futo/inputmethod/latin/uix/actions/clipboard/ClipboardHistoryAction.kt#L1058-L1106)

## Install with Obtainium

In Obtainium, open **Add App** and paste `https://github.com/CallMeBakugo/clip-expiry`. Select **Add** and install the signed APK. You can also download it from [GitHub Releases](https://github.com/CallMeBakugo/clip-expiry/releases/latest).

## Use

- Tap **Clear clipboard now** to remove the current item immediately.
- For a recurring clear, choose an interval and turn on **Automatic clearing**. On Android 12 and later, allow **Alarms & reminders** if prompted. The app displays the next scheduled clear or tells you when the timer needs permission.
- The timer starts when you enable automatic clearing or change the interval. Each scheduled clear removes whatever is on the clipboard at that moment, including something you just copied. Manual clears leave the schedule in place.
- If the screen is off or the phone is locked, the clear remains due. The app checks again at one-minute intervals while the phone is awake. Its alarms let a sleeping phone stay asleep. After a reboot the selected interval starts afresh. If you force-stop the app, reopen it to resume the existing timer. A clear already due on the same boot runs once the phone is awake and unlocked.

Clip Expiry only calls Android's clipboard clearing API. It never reads or stores copied content. It saves timer settings, the deadline, the Android boot count for that deadline, and the time of the last clear locally. The APK requests no network, accessibility, or keyboard access. Android may also clear the clipboard earlier using its own timeout.

## Build

Install JDK 17 or later, Android SDK Platform 36, Android Build Tools 36.0.0 and the `zip` command. Set `ANDROID_HOME` to the SDK and run `./build.sh`. The unsigned APK is written to `dist/clip-expiry-unsigned.apk`. Set `BUILD_TOOLS` to use another compatible build tools directory.

Official releases use a dedicated signing certificate. Its SHA-256 fingerprint is `c370c7f29aee647c444248b829c538b4d77e6f95b9e4805eaefef20af318458d`.
