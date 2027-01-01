# DAZIX CAR OS — Futuristic Premium Pink

A launcher for the K2001N-NWD head unit (Allwinner T3, Android 7.1.1, 1024×600).

## Status — read first
* **No APK is included yet.** It was written where no Android SDK was available. Build it using step 1.
* Checked: all XML parses, resource references resolve, and the Java compiles against hand-written
  stand-ins for the Android classes. That is **not** a real Android build.
* **Not tested on any device or emulator.** Use the checklist at the end.

## 1. Build the APK

### Option A: GitHub (no Android Studio)
1. Create a **private** repository and upload the contents of this folder, including `.github`.
   If the hidden `.github` folder does not upload, use *Add file → Create new file*, name it
   `.github/workflows/build-apk.yml` and paste in the contents.
2. Open the **Actions** tab, run **Build DAZIX APK**, wait for it to finish.
   The repository root must be the folder that holds `settings.gradle`.
   If a run fails, open it: the summary lists the errors, and **DazixCarOS-build-logs** has the full log.
3. Download the **DazixCarOS-apk** artifact and unzip it to get `app-debug.apk`.

### Option B: Android Studio
Open the folder, let it sync, then *Build → Build APK(s)*.
Output: `app/build/outputs/apk/debug/app-debug.apk`.
Command line: `./gradlew assembleDebug`.

### Build environment
| Item | Version |
|---|---|
| JDK | 17 |
| Gradle | 8.9 (wrapper included) |
| Android Gradle Plugin | 8.7.3 |
| compileSdk | 35 (build only) |
| Android Build Tools | 35.0.0 |
| minSdk / targetSdk | 25 / 25 |
| Third-party libraries | none |

### Signing
No key or password is in this repository. Each GitHub build uses a new temporary debug key, so
**uninstall the old DAZIX before installing a newer build** (this resets its settings).
To keep one key, add two repository secrets (*Settings → Secrets and variables → Actions*):
`DAZIX_KEYSTORE_BASE64` (your keystore, base64 encoded) and `DAZIX_KEYSTORE_PASSWORD`.
The key alias must be `dazix`, and the key password the same as the store password.

## 2. Install
1. Copy `app-debug.apk` to a USB stick and plug it into the head unit.
2. On the unit: *Settings → Security → Unknown sources* → on.
3. Open the APK with the file manager and tap *Install*.

With ADB instead: `adb install -r app-debug.apk`

## 3. First set-up
1. Open **DAZIX CAR OS** from the app list and try it **before** making it the default.
2. Check you can leave it: *Settings → Open original launcher*.
3. Make it default: press **Home** and choose *DAZIX CAR OS → Always*, or use
   *Settings → Default Home app*.
4. Song details: tap *SHOW SONG INFO* and allow DAZIX. If that screen is missing:
   `adb shell settings put secure enabled_notification_listeners com.dazix.caros/com.dazix.caros.MediaListenerService`
   This **replaces** the list. Read it first with
   `adb shell settings get secure enabled_notification_listeners` and join existing entries with `:`.
5. Weather: *Settings → Weather location → Search for a city* (needs internet).
6. Shortcuts: long-press a Home tile to pick which app it opens. Check **Radio** in particular.

After a reboot, Android opens whichever Home app is set as default.

## 4. Restore the original launcher
Any one of these:
* *Android Settings → Apps → gear icon → Home app* → choose the original.
* *Android Settings → Apps → DAZIX CAR OS → Open by default → Clear defaults*, then press Home.
* Uninstall DAZIX CAR OS: *Settings → Apps → DAZIX CAR OS → Uninstall*, or `adb uninstall com.dazix.caros`.

## 5. Hardware compatibility and limits
| Area | Behaviour |
|---|---|
| CPU | Java only, no native code, so ARMv7 32-bit needs nothing special |
| Screen | Scales itself to 1024 dp wide whatever density the firmware reports |
| Reverse camera, CANBUS, steering keys, radio | Not touched. No boot receiver, overlay or OEM API |
| Default launcher | Some head-unit firmware forces its own launcher or hides the chooser. Unverified on K2001N-NWD |
| Bluetooth icon | Many units use a separate Bluetooth module Android cannot see; the icon may stay dim |
| Music / radio | Only players that publish an Android media session show title, art and progress |
| Brightness | Opens Android display settings; the factory may control brightness elsewhere |
| Weather | Open-Meteo, free for **non-commercial** use, CC BY 4.0. Celsius. HTTPS needs a correct device date |
| Device location | Needs a GPS or network provider; choosing a city is more reliable |

No root, firmware, bootloader or system-partition changes. The original launcher is not disabled.

## 6. Test checklist (on the head unit)
- [ ] Dashboard fits without overlap, with the unit's navigation bar showing
- [ ] Clock: 12 h, 24 h, correct date
- [ ] HOME / MUSIC / NAVIGATION / APPS / SETTINGS
- [ ] Apps: list, search, frequent, refresh after installing something
- [ ] All six shortcuts open the right app
- [ ] Music: play, pause, previous, next, title, artwork, progress
- [ ] Weather: city, no internet, location permission denied
- [ ] Wallpaper, including your own picture
- [ ] Reverse camera, steering wheel buttons, radio and phone calls with DAZIX as Home
- [ ] Reboot and ACC off/on return to DAZIX
