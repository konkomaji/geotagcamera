<p align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="assets/banner-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="assets/banner-light.svg">
  <img alt="GeoTag Camera" src="assets/banner-light.svg">
</picture>
</p>

<p align="center">
  <b>Free, open source GPS camera for field work.</b><br>
  Stamps location, address and time on every photo, signs it on the phone, and works with no signal.<br>
  No ads. No paywall. No account.
</p>

<p align="center">
  <a href="https://github.com/konkomaji/geotagcamera/releases/latest"><img src="https://img.shields.io/github/v/release/konkomaji/geotagcamera?label=release&color=2E7D32" alt="Latest release"></a>
  <a href="https://github.com/konkomaji/geotagcamera/releases"><img src="https://img.shields.io/github/downloads/konkomaji/geotagcamera/total?label=GitHub%20downloads&color=2E7D32" alt="GitHub downloads"></a>
  <a href="https://f-droid.org/packages/com.geotagcamera.geotagginglocationonphoto/"><img src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2Fkonkomaji%2Fgeotagcamera%2Fstats%2Ffdroid-badge.json" alt="F-Droid downloads"></a>
  <br>
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue" alt="License: GPL-3.0-or-later"></a>
  <img src="https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white" alt="Android 10+">
  <img src="https://img.shields.io/badge/Google%20Play%20services-not%20needed-555" alt="No Google Play services needed">
  <br>
  <a href="https://github.com/konkomaji/geotagcamera/actions/workflows/android-ci.yml"><img src="https://github.com/konkomaji/geotagcamera/actions/workflows/android-ci.yml/badge.svg" alt="Build"></a>
  <a href="https://github.com/konkomaji/geotagcamera/actions/workflows/reproducible.yml"><img src="https://github.com/konkomaji/geotagcamera/actions/workflows/reproducible.yml/badge.svg" alt="Reproducible build check"></a>
</p>

<table align="center">
  <tr>
    <td align="center"><a href="https://github.com/konkomaji/geotagcamera/releases/latest"><img src="site/assets/badges/get-it-on-github.png" alt="Get it on GitHub" height="64"></a><br><b>Available now</b></td>
    <td align="center"><a href="https://f-droid.org/packages/com.geotagcamera.geotagginglocationonphoto/"><img src="site/assets/badges/get-it-on-fdroid.png" alt="Get it on F-Droid" height="64"></a><br><b>Available now</b></td>
    <td align="center"><img src="site/assets/badges/get-it-on-google-play.png" alt="Google Play (coming soon)" height="64"><br>Coming soon</td>
  </tr>
</table>

<p align="center">
  <a href="https://konkomaji.com/geotagcamera/">Website</a> ·
  <a href="#screens">Screens</a> ·
  <a href="#features">Features</a> ·
  <a href="#install">Install</a> ·
  <a href="#how-photo-verification-works">Verification</a> ·
  <a href="#privacy">Privacy</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="#support-the-project">Donate</a>
</p>

<p align="center">
  <img src="assets/readme/demo.gif" alt="Taking a photo: the location stamp is live in the camera, the photo is saved, and its signature is checked" width="300">
</p>

GeoTag Camera shows **where and when a photo was taken**. The place, the time and a small map are printed on the photo and written into its file. The app then signs the photo on your phone, so anyone can check later whether it was changed.

It is made for site inspections, surveys, construction, utility work, NGOs and students. It does not ask for money, an account or permissions it does not need.

| | |
|---|---|
| **Stamp** | Place, address with Plus Code, coordinates, date and time, accuracy, altitude, direction, weather, and a small map that shows where the camera pointed |
| **Proof** | Every photo is signed with a key that stays in your phone. Any copy of the app can check it, without internet |
| **Offline** | Take, stamp, sign and check photos with no signal. Save map areas up to 300 km before a trip |
| **Reports** | PDF site reports, and locations as CSV, KML (Google Earth) or GeoJSON (QGIS, ArcGIS) |
| **Privacy** | No ads and no account. The GitHub and F-Droid versions have no analytics or trackers |
| **Languages** | English, বাংলা, தமிழ், 简体中文, 日本語, 한국어, Bahasa Indonesia, Tiếng Việt, Español, Português, Français, Deutsch, Italiano, Русский, Türkçe |

## Screens

<table align="center">
  <tr>
    <td align="center" width="33%"><img src="assets/readme/camera.webp" alt="Camera with the live stamp" width="240"></td>
    <td align="center" width="33%"><img src="assets/readme/pro.webp" alt="Pro mode with the exposure graph" width="240"></td>
    <td align="center" width="33%"><img src="assets/readme/photo.webp" alt="Photo page: Not changed" width="240"></td>
  </tr>
  <tr>
    <td align="center"><sub>Camera with the live stamp</sub></td>
    <td align="center"><sub>Pro mode with the exposure graph</sub></td>
    <td align="center"><sub>Photo page: "Not changed"</sub></td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="assets/readme/gallery.webp" alt="Gallery with projects" width="240"></td>
    <td align="center" width="33%"><img src="assets/readme/map.webp" alt="Your photos on a map" width="240"></td>
    <td align="center" width="33%"><img src="assets/readme/stamp.webp" alt="Choose what the stamp shows" width="240"></td>
  </tr>
  <tr>
    <td align="center"><sub>Gallery with projects</sub></td>
    <td align="center"><sub>Your photos on a map</sub></td>
    <td align="center"><sub>Choose what the stamp shows</sub></td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="assets/readme/offline.webp" alt="Save a map area" width="240"></td>
    <td align="center" width="33%"><img src="assets/readme/language.webp" alt="15 languages" width="240"></td>
    <td align="center" width="33%"><img src="assets/readme/night.webp" alt="Night pages" width="240"></td>
  </tr>
  <tr>
    <td align="center"><sub>Save a map area</sub></td>
    <td align="center"><sub>15 languages</sub></td>
    <td align="center"><sub>Night pages</sub></td>
  </tr>
</table>

<p align="center"><sub>Real screens of version 1.4.7, with sample photos and test locations in Kolkata. Photos: Biswarup Ganguly, Wikimedia Commons, <a href="https://creativecommons.org/licenses/by/3.0/">CC BY 3.0</a>, cropped (<a href="THIRD_PARTY_NOTICES.md#photos-in-the-screenshots">details</a>).</sub></p>

## Features

### Camera
- **The stamp is live.** What you see in the camera is what is printed on the photo. Hold it and drag to move it.
- **Fast photos in a row.** The camera is ready again while the last photos are stamped, signed and saved.
- **Pro mode** where the camera allows it: ISO, shutter speed, exposure, focus and white balance, with an exposure graph.
- **Photo shapes** 4:3, 16:9, 1:1 and Full, up to 12 megapixels. The saved photo matches the frame you see.
- **Your phone's own modes** (Night, HDR, Portrait) and its real lenses, where the phone offers them to apps.
- Tap to focus, focus lock, grid, level, torch, self-timer, and the volume keys as shutter.

### Stamp
- **Two styles:** Bar shows every field you turn on. Minimal is a small label.
- **Direction:** degrees and compass letters (245° SW), and a cone on the small map.
- **Your details:** organization name and logo, a note such as "Pole 12, north wall", a fixed text line, and a signature by hand.
- **A second photo without the stamp**, if you want one, with the same location data in its file.

### In the field
- **No signal:** everything on the phone keeps working. The stamp uses the nearest saved address, and the Plus Code is worked out on the phone.
- **Offline maps:** move the map under a frame, choose the size from 2 to 300 km, and save it.
- **No GPS yet:** the photo waits and is saved when the location arrives. A location older than 30 seconds is never used.
- **Battery saver:** starts at 15% by itself, if you like. Photo quality and the signature stay the same.
- **Shortcuts and a widget** open the camera from the home screen.

### Gallery and reports
- **Projects** for a site, a job or an assignment. Search, filter by date, and see your photos on a map.
- **Notes after the shot**, kept beside the photo and marked as added later.
- **Photos from other camera apps:** the app makes a stamped copy from the location in the photo and marks it "not verified".
- **PDF report** with a map, an index and a fresh check of every photo.
- **Locations** as CSV, KML or GeoJSON, with each photo's SHA-256.

### Made for you
- **Field or Professional:** a simple start, or every detail. Change it any time.
- **Day, night, or the same as your phone.**
- **15 languages.** The app downloads the one you choose, once.

## Install

| Where | Status |
|---|---|
| [F-Droid](https://f-droid.org/packages/com.geotagcamera.geotagginglocationonphoto/) | **Available now**, with automatic updates. Same signature as the GitHub APK, so you can switch between the two without reinstalling |
| [Obtainium](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/konkomaji/geotagcamera) | **Available now**. A free app that installs GeoTag Camera from this GitHub page and tells you about new versions |
| [GitHub Releases](https://github.com/konkomaji/geotagcamera/releases/latest) | **Available now.** Signed APKs with SHA-256 checksums |
| Google Play | Coming soon |

GeoTag Camera is published only on GitHub, F-Droid and Google Play. Obtainium downloads the same files from GitHub. An APK from any other site is not from this project.

**From F-Droid:** open the [app page](https://f-droid.org/packages/com.geotagcamera.geotagginglocationonphoto/) or search for GeoTag Camera in the F-Droid app.

**With Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium), then open [this link](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/konkomaji/geotagcamera) on your phone and tap Add. If it shows several files, choose `arm64-v8a`, which fits nearly every phone sold in recent years.

**From GitHub:**

1. Download the APK for your phone from the [latest release](https://github.com/konkomaji/geotagcamera/releases/latest):

   | APK | For |
   |---|---|
   | `geotagcamera-vX.Y.Z-arm64-v8a.apk` | Most phones from the last several years |
   | `geotagcamera-vX.Y.Z-armeabi-v7a.apk` | Older or budget phones |
   | `geotagcamera-vX.Y.Z-x86_64.apk` | Emulators and x86 devices |
   | `geotagcamera-vX.Y.Z-universal.apk` | Any phone (bigger download) |

2. Optional: check the file against the `.sha256` next to it on the release page.
3. Open the APK on your phone. The first time, Android asks you to allow installs from your browser or file manager; allow it for that app only.
4. Open GeoTag Camera and allow camera and location.

Requires Android 10 or newer. The GitHub and F-Droid versions don't need Google Play services.

> [!IMPORTANT]
> **Coming from 1.3.0 or older?** Those builds were signed with a development key. Uninstall the old version first, then install the latest. Photos already in your gallery stay there and still verify. From 1.4.0 on, every release uses the same permanent key and updates in place.

> [!NOTE]
> **"App not installed as package conflicts with an existing package"** means the GeoTag Camera already on your phone was signed with a different key, so Android won't update it with this one. This happens when you switch between the **Google Play** version (signed by Google) and the GitHub/F-Droid version, or over a test build. Uninstall the installed copy first, then install. Photos in your gallery stay there and still verify; **Gallery → Import photos** adds them back to the in-app list. Projects and settings are not carried over.

**About the download badges.** GitHub counts every download of a release file. The F-Droid number is a minimum: a [weekly job](.github/workflows/fdroid-downloads.yml) adds up F-Droid's [public metrics](https://fdroid.gitlab.io/metrics/), which leave out mirrors and any file with fewer than 100 requests on a server in a week. The app itself reports nothing.

## First steps

1. **Allow the camera and the location.** The app tells you why it needs each one.
2. **Wait for "Location locked"** in the corner of the picture. It shows the accuracy.
3. **Take the photo.** It goes to your gallery, in Pictures/GeoTagCamera.
4. **Check a photo someone sent you:** Settings > Verify a photo, or share the photo to GeoTag Camera.

## How photo verification works

When you take a photo, the app:

1. Renders the stamp onto the image and saves it as a JPEG.
2. Computes a SHA-256 hash over a canonical view of that JPEG: the image data itself (quantization and Huffman tables, frame header and the compressed scan), with every APPn metadata segment left out. EXIF and XMP live there, so the proof can be written into the file without changing the hash. See [`JpegCanonical.kt`](app/src/main/java/com/geotagcamera/geotagginglocationonphoto/exif/JpegCanonical.kt).
3. Signs that hash together with the capture latitude, longitude and time using an ECDSA P-256 key (SHA256withECDSA) generated in the Android Keystore. The private key cannot be exported. On most phones it is held in secure hardware, but that depends on the device.
4. Embeds the hash, the signed latitude, longitude and time, the signature and the public key in the EXIF UserComment, mirrored in an XMP segment, and writes the same latitude, longitude and time into the normal EXIF GPS fields.

Verifying recomputes the canonical hash, checks it against the embedded hash, checks the signature with the embedded public key, and checks that the EXIF GPS latitude, longitude and time still match what was signed. No network or account is involved. The result also shows a short fingerprint of the signing key (four groups of four hex characters) and whether it is this phone's key.

**A "verified" result means** the image pixels (including the burned-in stamp) and the EXIF GPS latitude, longitude and time have not changed since they were signed by the key embedded in the file.

If the image matches but the copy carries no readable GPS or time metadata (sharing apps often strip it), the result is **Image intact, location not checked**. Photos from 1.1.0 carry an older proof that covers the pixels only.

**It does not prove:**
- **Who signed it, or on which device.** The public key travels inside the photo and is not tied to a person or a certificate authority. Someone can strip the proof from an edited photo and re-sign it with their own key. To check who took a photo, get the photographer's key fingerprint through a channel you trust and compare it.
- **That the location or time is true.** The app records what the phone reported. A spoofed GPS fix or wrong clock is signed like any other.
- **The rest of the metadata.** Only latitude, longitude and capture time are signed. Altitude, accuracy, direction, camera details and the XMP segment can change without breaking verification.

Re-encoding a photo, for example when a messaging app compresses it, changes the pixels, so it no longer verifies. Share the original file when verification matters.

## Privacy

Everything stays on your phone unless you share it or turn on an optional online feature. Full policy: [PRIVACY.md](PRIVACY.md).

**Stored on your device only**
- Your photos, in Pictures/GeoTagCamera
- A small database of captures (file, time, coordinates, altitude, accuracy, bearing, address, organization label, hash and signature)
- Cached addresses, map tiles (up to about 150 MB) and any offline map areas you saved
- Your settings and organization logo
- The signing key, inside the Android Keystore

App data is excluded from Android backup, cloud backup and device-to-device transfer. **Settings > About > Delete app data** removes the database, projects, settings, logo, caches, offline map areas and report conversations. Photos already in your gallery stay until you delete them.

**What leaves your device, and when**

| Feature | Default | What is sent | To |
|---|---|---|---|
| Stamp map | On (can be turned off) | Map tile numbers (an area a few km across) and your IP address | OpenFreeMap |
| Weather | Off | Latitude and longitude rounded to about 1 km, and your IP address | Open-Meteo |
| Language | Off (English is built in) | The name of the language file you choose, and your IP address | konkomaji.com |
| Address lookup | On | Coordinates, through the phone's built-in Android Geocoder (on most phones run by Google) | Your phone's geocoder provider |
| Location | While camera is open | Handled by Android's own location services, which may use Wi-Fi and cell data | Android |
| Sharing a photo | When you choose | The file with its EXIF (exact GPS, altitude, time), stamp and proof | Whoever you send it to |

There are no ads and no automatic crash reporting. The GitHub and F-Droid versions contain no analytics or tracking SDK at all.

The **Google Play version** (coming soon) adds one thing: anonymous usage statistics through Google Analytics for Firebase, **only if you agree** when the app asks. Both options (usage, and approximate demographics) start switched off, and you can change them in Settings. Photos, locations, addresses and anything you type are never sent. Details: [PRIVACY.md](PRIVACY.md#google-play-version-usage-statistics).

**Problem reports** go to the developer only when you press Send, and you see what's included first. Screenshots are cleaned of hidden data (including GPS) before sending. The developer can answer: while a report is open, the app checks the same website every few hours and shows a notification, and you reply under **Settings > Help and reports**. Only your phone can read that conversation.

## Permissions

| Permission | Why |
|---|---|
| Camera | To take the photo |
| Location (fine and coarse) | GPS for the stamp and EXIF, only while the camera screen is visible, never in the background. Approximate-only still works |
| Location in photos (media location) | Lets **Verify a photo** read the GPS stored in a photo. Android hides it from apps without this permission |
| Internet, network state | Stamp map and offline downloads (OpenFreeMap), optional weather (Open-Meteo). Network state lets the app warn before a big download on mobile data |
| Notifications (Android 13+) | Only to tell you the developer answered a report you sent. Asked only after you send one |
| Run in background, after restart | Added by Android's WorkManager, used only to check for answers while a report conversation is open |
| Folder access (optional) | Only the one folder you pick to copy photos to |

That is the complete list. No contacts, no broad storage access on modern Android, no background location.

## Next

- Satellite picture on the stamp's map, if a free source with a fitting licence allows it
- Batch mode with numbered notes
- A web page that checks a photo without the app
- Before and after photo pairs

Ideas are welcome in the [issues](https://github.com/konkomaji/geotagcamera/issues).

## Building from source

**Built with:** Kotlin · Jetpack Compose · Material 3 · CameraX and CameraX Extensions · Android location services (no Google Play services) · Android Geocoder · Room and DataStore · Android Keystore · Coil · MapLibre Native with OpenFreeMap vector tiles

You need JDK 17 and the Android SDK with platform 37.1.

```
git clone https://github.com/konkomaji/geotagcamera.git
cd geotagcamera
./gradlew lintFossDebug testFossDebugUnitTest assembleFossDebug
```

The debug APKs are in `app/build/outputs/apk/foss/debug/`. Minimum SDK 29 (Android 10), target SDK 36. Gradle 9.9.4 (wrapper), Android Gradle Plugin 9.5.3, Kotlin 2.5. No API keys are needed.

Release builds are reproducible: building a tagged version from source gives a byte-identical APK. CI checks every release on Debian with OpenJDK 17 and 21 ([reproducible.yml](.github/workflows/reproducible.yml)).

## Contributing

Found a bug? Use **Settings > Help and reports** in the app (it goes straight to the developer, screenshots and screen recordings welcome), or [open an issue](https://github.com/konkomaji/geotagcamera/issues).

Issues and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first, and for a larger change open an issue so we can agree on the approach before you put the work in. Everyone taking part follows the [Code of Conduct](CODE_OF_CONDUCT.md).

Found a security problem, such as a way to make an edited photo verify or a location leak? Please don't open a public issue. See [SECURITY.md](SECURITY.md).

Fonts, map data and libraries are credited in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

## Support the project

GeoTag Camera is free, with no ads and no paid version, built by one person in their spare time. If it's useful to you, a coffee helps keep it going. It's optional and doesn't unlock anything.

<a href="https://www.buymeacoffee.com/konko" target="_blank"><img src="https://cdn.buymeacoffee.com/buttons/v2/default-yellow.png" alt="Buy Me a Coffee" height="60" width="217"></a>

## Star history

<p align="center">
<a href="https://www.star-history.com/#konkomaji/geotagcamera&Date">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=konkomaji/geotagcamera&type=Date&theme=dark" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=konkomaji/geotagcamera&type=Date" />
    <img width="600" alt="Star history chart for konkomaji/geotagcamera" src="https://api.star-history.com/svg?repos=konkomaji/geotagcamera&type=Date" />
  </picture>
</a>
</p>

<p align="center">
<sub>If GeoTag Camera is useful to you, a star helps other people find it.</sub>
</p>

## License

GeoTag Camera is licensed under the [GNU General Public License v3.0 or later](LICENSE). You are free to use, study, modify and share it under the same terms.

Built by [Konko Maji](https://github.com/konkomaji).
