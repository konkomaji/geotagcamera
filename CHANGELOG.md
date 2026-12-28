# Changelog

All notable changes to this project are documented in this file.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and this project follows [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.4.7] - 2026-12-29

Installs over 1.4.x and keeps your photos, projects and settings.

### Added
- **Battery saver** (Settings > Camera and saving): Off, Automatic or On. Automatic starts at 15% charge, or together with the phone's own battery saver. The pages turn dark, movement stops, the location is read less often between photos, and the camera rests after 30 seconds without a touch. A tap wakes it; the shutter wakes it and takes the photo. Photo quality and the signature never change.
- **Pro is a mode**: ISO, shutter, EV, focus and white balance on a ruler below the picture. A value starts from what Auto was using, so the picture does not jump, and each camera keeps its values until the app closes.
- **Copy without the stamp**: the app can save a second photo without the stamp, with the same location data (#42).
- **Seconds** in the stamp's time (#42).
- **Day and night**: Settings > Appearance offers Same as phone, Day and Night.
- **Edit stamp**: tap the picture, and a button opens the stamp's settings above the live camera.
- **Direction on the map**: a blue cone on the stamp's small map shows where the camera pointed, with a north mark. The cone moves live before you take the photo and is printed on it. It shows when Bearing is on (Settings > Stamp). Bearing is now on from the start for new users; your own setting stays as it is.
- **Choose an offline area on a map**: move the map under a frame, set the size from 2 to 300 km, or search for a place. The page shows how much space the area needs. "Every street" can be off for large areas, which are then much smaller.
- **New first pages**: a drawing that shows what the app does, one question about your photos, and the reason for each permission. They follow day and night.
- **14 languages**: Bengali (India), Tamil, Chinese (Simplified), Indonesian, Vietnamese, Japanese, Korean, Spanish, Portuguese (Brazil), French, German, Italian, Russian and Turkish. Choose one in Settings > Appearance and language; the app downloads it once and then works without internet. English is built in.
- **Fast photos in a row**: the camera is ready for the next photo while the last ones are stamped, signed and saved.
- **Exposure graph** in Pro, with a warning when the picture is too bright or too dark.
- **Shortcuts and a widget**: hold the app's icon to go straight to the camera or the gallery, or put the capture widget on the home screen.
- **Weak compass**: near metal or a magnet the app tells you once, and the stamp marks the direction as approximate (~245° SW).

### Changed
- **New camera layout**: one row for the modes (swipe it, or swipe the picture), and flash, ratio, timer and grid show all their choices at once.
- **No bottom bar**: the camera is home. The thumbnail opens the gallery, and the gear opens Settings.
- **Settings are grouped** into short pages, and the stamp page shows a live preview.
- **Back swipe**: the page follows your finger with the round corners of your phone's screen, and shows the page below it.
- **Gallery, photo page and review**: projects come first and one button holds order and dates; the photo's details stand in three groups; Done is the main button after a photo.
- **Every page and popup has the same design**: one set of text sizes, line spaces and margins; choices rise from the bottom, warnings stand in the middle, and a button that deletes is red.
- **Selecting photos**: Share, Move, Report and Delete stand in a bar below the photos, near your thumb.
- **Photo page**: the check of the signature comes first, in plain words. The page checks by itself, so the "Verify again" button is gone.
- **Verify a photo** explains the four answers you can get before you choose a photo.
- **Help and reports** shows your messages and their answers directly. The form no longer asks for an email address, because answers arrive in the app. The button to GitHub is gone; the link to the source code is in About.
- **Country flag on the stamp**: the stamp shows the country's flag beside the place name instead of the letters (IND). The flags of all countries are built into the app, so they need no internet and look the same on every phone.
- **The direction is always saved with the photo**, also when the stamp does not show it. You find it on the photo's page, in its EXIF data and in exports.
- **Sharper photos**: the picture is compressed once, at a higher quality, and keeps more of the camera's pixels. The photo's file also carries more details, such as fractions of a second and the time zone.
- **Return to camera** now goes back at once, while the photo is saved. It waited 4 seconds before.
- **Reports and exports of selected photos** say how many photos they hold, not "All photos".
- **Faster start**: the app's own code is compiled when it is installed.
- Newer versions of the libraries the app is built with.
- **Empty map in open land**: when the small map has no road, water or name to show, it zooms out by itself, up to about 13 km.

### Fixed
- **Wrong direction in some positions**: a photo taken steeply upwards, a sideways photo pointed at the ground, and a front camera photo now show the direction the camera faced.
- **Photo waiting for its location**: when location was off and you switched it on, the waiting photo could stay unsaved until you left the app and came back. It is now saved as soon as the location arrives.
- **Camera permission**: after a "no", the app asked a second time at once, and Android can then block the camera for good. It now waits for you to press "Allow camera".
- **Messages on the camera** stand at the top and no longer cover the stamp.
- **Night mode**: a switch that is off is easy to see, and all text and controls have enough contrast. A test now guards this.
- **Phones with three navigation buttons**: page text no longer runs through the buttons.
- **Map credit on the stamp**: "© OpenStreetMap" is always whole. On a tall stamp its end was cut off.

## [1.4.6] - 2026-12-27

Installs over 1.4.x and keeps your photos, projects and settings.

### Added
- **Stamp photos from other camera apps** (#43): Gallery > Import photos now also takes JPEG photos this app did not take. It makes a stamped copy with the location and date saved in the photo, and leaves the original as it is. The stamp on the copy says "Imported from" with the camera app's folder or the phone model, and "not verified"; no setting hides that. The copy is not signed, because the app did not see the photo being taken. A photo without a location or date in its file is skipped, and the app says so.
- **Note after capture**: open a photo to add a note, change it or remove it. The app keeps it beside the photo and marks it "Added after capture". CSV, KML, GeoJSON and PDF exports include it. The note printed on the photo, and the signature, stay as they were taken.
- **Share with note**: makes a copy with the added note in a strip below the photo. The copy says it is a copy and can't be verified; the original can still be shared as before.
- **Place name can be hidden** on the stamp (Settings > Stamp fields), while the coordinates stay (user report).
- **Search and filters in the gallery**: find photos by place, address, note, organisation or project; filter by date; show newest or oldest first. Exports and reports use what is shown.
- **Photo map**: the photos the gallery shows, as points on the street map. Tap a point to open its photos.
- **Full screen and swipe**: swipe between photos; tap a photo for full screen, then pinch or double-tap to zoom.

### Changed
- **New PDF report layout**: result counts and a full index table on the cover, equal photo cards with a fixed place for the check result, and long notes printed in full at the end. Text no longer runs into the next photo. The cover carries the app's name and a report ID; the same photos always give the same ID.
- **File names say what is inside**: reports and location exports are named after the project, the dates and the number of photos; saved photos also carry the project's name, and copies are marked "imported" or "with_note".
- The gallery uses Android's own thumbnails and lets the database filter, so it reads far less while you scroll.
- The map engine no longer loads while the app is starting, and a compass change redraws only the stamp.
- The app no longer asks at the start for access to the location in your photos. Verify and Import photos ask when they need it.
- The camera picture comes sooner: the camera library starts with the app, and Night and HDR are looked up after the picture is there.
- A photo shot before the location was found, and located more than about a minute later, is saved without a signature: the proof must not claim a place the phone may only have reached later.
- The location chip says "Rough location" when it is less accurate than 100 m, instead of "Location locked".
- Verify and PDF reports say when a photo was signed with another phone's key, and show only the date the signature covers.
- Deleting an imported photo takes it off the list; its file stays where it is.

### Fixed
- **PDF reports show the photos again.** Since 1.4.2 every photo box said the file was not found.
- **Offline maps keep working after the map server publishes new map data.** A saved area is now read with the tile addresses it was saved with. This also repairs areas saved earlier. A download you pause stays paused after a restart.
- **Crash on phones without a file picker** (Verify, Import photos, logo, copy folder): the app now says what is missing. Sharing very many photos no longer crashes either.
- **Location on Android 12 and newer** (GitHub and F-Droid version) asks the satellites directly too, not only the phone maker's combined source, and notices when location is switched on.
- The photo keeps the place where the shutter was pressed, also when you sign or walk on before it is saved.
- The first photo at a new place waits a moment for its map instead of being saved without one.
- Messages such as "Storage is almost full" were gone before they could be read.
- Leaving the app while a photo is being saved no longer loses it. A full phone can no longer leave half a photo.
- Photos on an SD card that is taken out, or in an offline cloud folder, stay in the list with their notes and project.
- Selecting more than about 1,000 photos to delete or move works on Android 10 and 11.
- The map was drawn again and again on phones that can't look up addresses, which cost battery.
- A failed moment in the phone's key store no longer replaces the signing key.
- "Delete all app data" also removes map tiles kept from normal use, and finishes if you leave the page. A report being sent is finished and remembered if you leave the page.
- Every photo could fail on phones set to Chinese (Taiwan or Hong Kong).
- A crash that happened while an older crash report was still waiting is now offered for sending too, instead of being skipped.

## [1.4.5] - 2026-12-09

**Needs Android 10 or newer** (was Android 8). Installs over 1.4.x and keeps your photos, projects and settings.

### Added
- **Pro controls** (the sliders button on the camera, where the camera allows them): white balance presets, ISO, shutter speed and manual focus. A PRO label shows while any is on; Reset to auto puts everything back, and switching lens resets them.
- **Best photo quality** (Settings, Capture): more detail and less noise; the shutter takes a moment longer.
- **Low-light boost** (Settings, Capture): a brighter view and photos in the dark on phones that support it, with the flash off.
- **Night progress**: on phones that report it, a ring round the shutter shows how far the Night shot is; otherwise "Hold still" with a spinner.
- **Stamp date order.** Settings > Stamp date: Phone (follows the phone language), DD/MM/YYYY, MM/DD/YYYY or YYYY-MM-DD. A phone set to English (US) showed 5 December as 12/05/2026, which reads as 12 May in most countries (user reports 2026-12-05). Weekday language and 12/24-hour time still follow the phone.
- **Clearer crash reports.** A crash in native code (Android 12 and newer) now includes the error signal and where it happened, so reports like the ones from a Samsung Galaxy A16 and an Infinix phone can be traced. Still sent only when you press Send.

### Changed
- **Viewfinder like the stock camera** in portrait: the picture is full width, 16:9 and Full sit behind floating bars, and the top bar is 52 dp. Changing ratio rebinds the camera once.
- **Stamp**: a long place name, address or note wraps onto more lines instead of being cut; the Bar card is more compact and aligned.
- **Smoother app**: switching to and from the camera is instant and shows the last camera frame until the live picture is back; Gallery and Settings cross-fade; opened pages slide in and out. Settings opens faster (only the visible part is built). Camera buttons and zoom chips respond to touch; the PHOTO/NIGHT switch keeps the picture on screen while the camera changes mode.
- **Set up for Field / Professional** switches at once with an Undo, instead of asking first.
- In landscape, the location chip and the lock, low-light and PRO labels turn with the stamp.

### Fixed
- Report screens: the keyboard no longer pushes the text field out of view; the camera mode row scrolls instead of wrapping on narrow phones.
- The stamp preview in Settings is no longer covered by the bars; the AE/AF lock label is no longer hidden under the location chip.
- In the Pro sheet, switches that are off are easy to see, and the white balance row opens at the chosen mode.

### Removed
- Support for Android 8 and 9, and the storage permission those versions needed.

## [1.4.4] - 2026-12-02

Camera controls, a way to hear back from the developer, and fixes from user reports and an app-wide review. Installs over 1.4.x and keeps your photos, projects and settings.

### Added
- **Volume keys as shutter.** Press volume up or down (or a hardware camera key) to take the photo while the camera is open. When the camera can't shoot, the keys change the volume as usual.
- **Self-timer** of 3 or 10 seconds, from the top bar. Press the shutter again to cancel the countdown.
- **Focus and exposure lock.** Tap to focus, then the lock button above the exposure slider holds focus, exposure and white balance. Tap the picture again to release it.
- **Level indicator.** The grid button now cycles off, grid, grid with a horizon line that turns green when the phone is level (upright or sideways). How the phone was held is saved in the photo's XMP data.
- **Torch.** The flash button has a fourth step, a constant light for dark rooms, ducts and pits.
- **Camera details kept.** Photos now keep the camera's own EXIF data (maker and model, lens, aperture, shutter speed, ISO, focal length, white balance), which the stamping step used to drop.
- **Copy photos to a folder** (Settings, Capture): every photo is also copied to a folder you pick, which can be on an SD card. Retake and delete remove the copy too.
- **Answers to your reports.** After you send a report, the developer can answer it. You get a notification and can read and reply under Settings, My reports. Only your phone can read the conversation. The app asks for notification permission only after you send a report.

### Fixed
- A freeze on some phones (seen on a Nothing Phone) when switching to or from the phone maker's Night mode while touching the screen.
- On small screens and with large text, the shutter and zoom buttons are never squeezed; the picture gets smaller instead.
- The review screen no longer says "Signed" for a photo that was saved without a signature (mock location, or a broken key store). It now says "Not signed".
- Auto-close review no longer closes the review while the share sheet is open.
- **Gallery** opens faster with many photos: it checks only the photos on screen, remembers results between visits, and no longer re-reads every file each time. The filter chips are no longer covered by the photos, landscape respects the navigation bar, and dialogs and the chosen filter survive rotation.
- **Photo details** now show the note, project, place, altitude and bearing; a photo deleted outside the app shows "Photo file missing" with a way to remove it; a failed delete says so.
- The system delete prompt no longer appears twice after rotating the screen.
- **Verify** never shows the result of an earlier, slower check for a different photo.
- **Report a problem** keeps your attachments and keeps sending when you rotate the phone.
- **Delete all data** now also removes projects, all settings (including the copy folder and its access), saved offline map areas, report conversations, crash details and the app's log, and confirms when it is done.
- **Settings**: a folder is only kept if Android granted access to it; the folder shows as "Internal storage" or "SD card" with its path; a logo that can't be read says so; switching between Field and Professional asks first, because it changes your stamp fields.
- **Offline maps**: asks for location (or opens Settings when it was denied), no duplicate areas from a double tap, and plain-language errors.
- Opening a shared photo or a reply notification works from a cold start; the crash and consent dialogs no longer appear on top of each other.
- Google Play version: the first-run screen no longer says "No analytics"; it says usage statistics are optional and only with your consent.

### Changed
- Kotlin 2.4, MapLibre 13.8, Material 1.14 and other library updates.

## [1.4.3] - 2026-11-11

A small maintenance release. Installs over 1.4.x and keeps your photos, projects and settings.

### Changed
- The contact address for questions and problem reports is now **hello@konkomaji.com**. Reports already sent still reach the developer.
- The privacy policy ([PRIVACY.md](PRIVACY.md), also in the app under About) now covers the website's tester signup and contact forms and how problem reports are stored and deleted.

### Fixed
- The analytics consent screen (Google Play version only) now shows your current choice when you open it again from Settings.

### Google Play version
- Anonymous usage statistics through Google Analytics are switched on in this build, still only if you agree; both options stay off until you choose. The GitHub and F-Droid versions contain no analytics.

## [1.4.2] - 2026-11-09

Fixes from the F-Droid review and GitHub issue #11, a new way to report problems, and a hardening pass so the app never loses a photo or gives a wrong verdict when something goes wrong. Installs over 1.4.0 and 1.4.1 and keeps your photos, projects and settings.

### Fixed
- **Bearing** ([#11](https://github.com/konkomaji/geotagcamera/issues/11)) is now the compass direction the camera faces, read from the phone's orientation sensors and corrected to true north, at the moment you press the shutter. Before, it was the GPS direction of travel, which is empty or wrong when you stand still.
- **Altitude** is now height above sea level. GPS reports height above a mathematical ellipsoid, which was off by up to about 100 m depending on where you are (about 47 m too high in Graz). Works offline.
- **Stamp date and time** follow your phone's language and region, for example "Mittwoch, 14.10.2026, 23:36" in German, instead of a fixed day/month/year and 12-hour clock.
- **Verify** no longer says "Edited" when it simply couldn't check a photo (for example when the phone is low on memory). It says it couldn't read it.
- The **PDF report** says why a photo is missing (deleted, access removed, not enough memory) instead of always "not found".

### Changed
- **Report a problem** sends your report straight to the developer, no email app needed. You can attach up to 3 screenshots and one screen recording; screenshots are cleaned of hidden data, including GPS, before sending. You see everything that's included first, and nothing is sent until you press Send. Email and GitHub still work too.
- The app now also notices freezes and crashes in its native parts (maps, camera drivers) on Android 11 and newer, and offers to report them.
- A photo signed with another phone's key now reads "Matches its signature" in neutral colours instead of a green "Verified": anyone can create a key, so it proves the file is unchanged, not who took it. Photos from your own phone still show Verified.
- **Buy me a coffee** link in Settings and About (GitHub and F-Droid versions).

### Security and reliability
- A location from a mock-location app is never signed; the photo is saved without a signature and the app says why.
- If the phone's secure key store fails, the signing key is renewed automatically; if it still can't sign, the photo is saved unsigned instead of being lost. Low memory while stamping retries at half resolution instead of dropping the shot.
- Disk, database and settings errors no longer crash the app; they're logged and shown as a short message.
- Leftover temporary captures (which contain GPS) are removed when the app starts.

### Google Play version (coming soon)
- The Google Play build can send anonymous usage statistics through Google Analytics, only if you agree; both options are off until you choose, and Settings can change them. The GitHub and F-Droid versions contain no analytics. See [PRIVACY.md](PRIVACY.md).

## [1.4.1] - 2026-10-14

A maintenance release with no new features. It makes the build reproducible, so F-Droid can publish the same signed APK as GitHub. 1.4.1 installs over 1.4.0 and keeps your photos, projects and settings.

### Changed
- **Reproducible builds.** Building this version from source gives a byte-identical APK on any machine. F-Droid can check its own build against ours and ship the app with the same signature as the GitHub release, so you can switch between the two sources without reinstalling. A new CI check rebuilds every release the way F-Droid does and compares it.
- Problem reports and crash details now show the version code of the APK you actually installed (for example 72 for arm64-v8a) instead of a shared one.

## [1.4.0] - 2026-10-14

The first full release. Projects, notes, exports and reports for professional work, a build without Google Play services, and the legal and support pages a published app needs.

### Added
- **Projects.** Pick or create a project under the viewfinder; photos taken go into it. The gallery filters by project, photos can be moved between projects, and projects can be renamed, archived or deleted (photos are never deleted with a project).
- **Note on the stamp.** A sticky note such as "Pole 12, north wall" is burned into every photo until you change it, and saved with the photo.
- **Custom text.** A fixed line on every photo, for example a contract number or inspector name (Settings, Organisation).
- **Export locations** of a project, a selection or all photos as **CSV** (opens in Excel and Sheets, UTF-8), **KML** (Google Earth) or **GeoJSON** (QGIS, ArcGIS).
- **PDF site report**: a cover with an overview map of numbered photo locations and an index, then two photos per page with time, place, address, coordinates, note and a fresh verification of each file.
- **In-app legal pages**: privacy policy, terms of use, open-source notices and every licence, readable offline.
- **Report a problem**: write a report in the app and send it from your email app, with optional device details and app log. After a crash the app offers to send the details; nothing is ever sent automatically.

### Changed
- **No Google Play services.** Location now comes from Android's own location services, so the app runs on phones without Google and qualifies for F-Droid. (A Play Store build will keep using Google's fused location.)
- **Verify** now opens photos through the document picker and asks for photo-location access, so photos picked from the gallery keep their GPS data and the signed location can be checked. The system photo picker always removes it.
- The flash setting is remembered instead of resetting to Auto every time you return to the camera.
- The stamp map is drawn closer (zoom 16) with larger labels, so streets, buildings and road names are readable.

### Signing
- 1.4.0 is signed with the project's permanent release key. Earlier builds used a development key, so Android can't update them in place: **uninstall the old version first, then install 1.4.0.** Photos in your gallery are not affected and still verify. Export your photo locations first if you want to keep the in-app list.

## [1.3.0] - 2026-10-13

A redesign release: a compact stamp, a map that works without a key and offline, a calmer camera, and a choice between a simple and a professional setup. Still a preview: not yet tested on a range of real phones.

### Changed
- **Compact stamp.** Bar is now an inset card that takes about a sixth of a portrait photo instead of more than a third. Every line is a single line (a long address is shortened with an ellipsis instead of wrapping), latitude and longitude share a line, and accuracy, altitude, bearing and weather share the last line with the SIGNED and GEOTAG marks. The map sits beside the card at the card's height.
- The field worker's signature now sits inside the stamp card next to the logo, instead of a large box over the photo.
- **Camera layout.** On phones the camera screen stays upright like the stock camera app: rotating the phone turns only the icons and the live stamp, and the stamp previews along the edge that will be the bottom of the saved photo. Tablets and unfolded foldables keep the side-rail layout.
- Changing the aspect ratio now animates the frame to its new shape and keeps the last frame on screen while the camera switches, instead of flashing black.
- Design system: colours, spacing, corner radii and motion now come from one set of tokens, the two different "verified" greens are one rule, and button and tab labels use Poppins (they were showing in the monospace font by mistake).
- APKs are split per CPU type (arm64-v8a for most phones, armeabi-v7a for older ones, x86_64 for emulators and Chromebooks) plus a universal APK. A typical phone download is about 15 MB.

### Added
- **Map without an API key.** The stamp map is drawn on the phone from OpenStreetMap vector tiles (OpenFreeMap, rendered by MapLibre). It is on by default and now works in the published APKs. Places you shoot in stay available offline.
- **Offline maps** (Settings, More): save a 2, 5, 15 or 30 km area before going somewhere without signal. Shows the expected size, warns before using mobile data, can be paused, resumed and deleted, and resumes by itself if the app was closed mid-download.
- **Field and Professional profiles**, chosen on first launch and changeable in Settings. Field keeps things simple; Professional turns on altitude, accuracy and bearing on the stamp and a required signature, and shows every setting.
- No GPS fix when you press the shutter no longer loses the photo: it is held and saved as soon as a fix arrives (within 60 seconds), or you can keep waiting or discard it.
- Clear messages when storage is almost full or another app takes the camera.

### Fixed
- The location chip no longer keeps saying "Location locked" after the fix goes stale or location is switched off.

### Removed
- Stadia Maps and its build-time API key.

## [1.2.0] - 2026-10-12

A robustness and usability release. Still a preview: not yet tested on a range of real phones.

### Security
- Location and time signing: the signature now also commits to the capture latitude, longitude and time, and verification checks them against the photo's EXIF. Previously the hash ignored all metadata, so EXIF GPS/time could be rewritten without failing verification. Photos taken with 1.1.0 (older proof format) still verify, but only their pixels are covered.
- A photo whose image matches its proof but whose GPS/time metadata is missing (stripped by a sharing app) now shows "Image intact, location not checked" instead of passing.
- Verification wording makes clear that a pass means "unchanged since signing", not proof of who held the phone.

### Changed
- Bar is now the default stamp, showing every enabled field (place, country, address with Plus Code, coordinates, date, time and GMT offset, accuracy/altitude/bearing/weather chips, map, logo, org name, signed mark) and reflowing as fields are turned on or off. The Card layout is removed; Bar and Minimal remain.
- The stamp is moved only by holding and dragging it on the viewfinder. Bar snaps to the top or bottom edge, Minimal to nine positions.
- Every screen is edge-to-edge and padded by the real system bar, cutout and keyboard insets; nothing sits under the status or navigation bar any more.
- All emoji and symbol glyphs replaced with Material icons. Title bars, back arrows, grouped Settings with a live stamp preview.
- The camera adapts to the phone: zoom presets from the real lens range (0.5x only with an ultra-wide), flash only when the camera has one, the phone maker's Auto/Night/HDR/Portrait/Retouch modes when available, exposure compensation after tap-to-focus, and a new Full ratio.
- The saved photo is cropped by CameraX to exactly the on-screen frame for every ratio, and stays upright in any orientation, with or without auto-rotate. Front-camera photos match the mirrored preview.
- The stamp scales by the photo's shorter side, so it covers the same share of portrait and landscape photos.
- Toolchain: compile/target SDK 36, AGP 8.13, Kotlin 2.3, Gradle 8.14, all dependencies updated, version catalog.

### Added
- Delete photos from Gallery (multi-select) and Photo Detail, with the system consent prompt where Android requires it. Retake now discards the photo it replaces.
- Photo Detail: open the location in a maps app, copy coordinates, verify again.
- Verification shows the signing key's fingerprint and whether it is this device's key.
- EXIF: orientation, time-zone offset, GPS accuracy and direction, software tag.
- Gallery groups photos by day and drops entries whose file was deleted elsewhere.
- Open-source project files: CONTRIBUTING, CODE_OF_CONDUCT, SECURITY, PRIVACY, THIRD_PARTY_NOTICES, issue/PR templates, dependabot, release workflow, F-Droid metadata.

### Fixed
- Crash when saving a photo on high-resolution cameras (several full-size bitmap copies, no error handling). Capture is capped at about 12 MP, draws in place, and any failure shows a message instead of crashing.
- Crash or hang when changing stamp settings with a large organisation logo; logos are now downscaled on pick and on load.
- Every Capture to Settings round trip stacked another camera screen; tabs now share one back stack.
- The photo was stamped with the location from when the camera opened. Location now streams while the camera is visible and a fix older than 30 seconds is never used.
- The capture time was taken after the signature sheet closed instead of at the shutter press.
- Capture could hang forever offline on Android 13+ (geocoder error never reported).
- The map was sent your location by default despite being described as off by default. It is now off by default.
- Weather lookups send the position rounded to about 1 km.
- A required signature could be skipped by swiping the sheet away.
- Approximate-only location permission blocked the camera; a permanently denied permission now links to system Settings.
- Two photos in the same minute could overwrite each other on Android 8 and 9.
- Rotating the screen re-opened Verify for a shared photo; share intents with file:// or this app's own URIs are rejected.
- Typing in the organisation name could drop characters; settings writes are now atomic.
- Location history is excluded from cloud backup and device-to-device transfer.

## [1.1.0] - 2026-07-31

A full UI rebuild against a new design system, plus portable verification.

### Added
- Live WYSIWYG viewfinder: the stamp overlay is drawn by the exact same code that burns into the saved photo, so what you frame is what you get. Long-press and drag the stamp to snap it across nine anchor positions.
- Camera controls: pinch and rail zoom, tap-to-focus, flash auto/on/off, front/back switch, aspect ratio 4:3 / 16:9 / 1:1 (a true center crop), and a rule-of-thirds grid.
- Portable photo verification: capture now embeds the hash, signature and public key in EXIF (mirrored in XMP), so any device with the app can verify any photo, offline, even one it never took. New "Verify a photo" screen and an Android share target ("Share → Verify with GeoTag Camera").
- Post-capture review screen with Share as the primary action, an address-derived filename, and a SIGNED · SHA-256 chip.
- Optional OpenStreetMap map thumbnail (via Stadia Maps) and current-weather chip (via Open-Meteo). Both are off by default, on demand, cached, and never block a capture.
- Redesigned stamp: Card / Bar / Minimal templates, country chip, Plus Code, GMT offset, altitude / accuracy / bearing chips, org label and logo.
- Gallery rebuild with per-photo verified/tampered dots, long-press multi-select batch share, and a new Photo Detail screen that reads metadata from live EXIF.
- Restructured Settings: template and position pickers, four surfaced stamp fields with the rest behind "All 14 fields", org logo upload, and capture defaults.
- Launch screen, first-run permission primer, and an About & legal screen (privacy/data-safety copy, licenses, and a type-to-confirm delete-all-data path).
- New brand mark (lens-frame-and-aperture-dot), Poppins + Roboto Mono typography, and a new accent palette.
- Landscape support: orientation unlocked, with rotation-aware layouts for the capture and review screens.

### Changed
- The app now declares the INTERNET permission for the first time, used only by the optional map-tile and weather features. The core capture flow remains fully offline.
- Verification is no longer limited to the capturing device.

### Notes
- Building from source: the map thumbnail needs your own free Stadia Maps API key in `local.properties` as `stadiaMaps.apiKey`. Without it, the stamp reflows without the map.

## [1.0.0] - 2026-07-31

### Added
- Project scaffold: Gradle build, package structure, adaptive app icon
- Room database for captured photos and offline geocode cache
- Fresh-fix location provider on top of Fused Location Provider
- Offline-first reverse geocoding using the device Geocoder with a local cache fallback
- User-toggleable stamp fields (coordinates, address, timestamp, altitude, accuracy, bearing) with DataStore-backed preferences
- Photo stamp renderer (coordinates, address, timestamp, custom organization label)
- EXIF GPS and timestamp writer
- Tamper-evident photo signing: SHA-256 hash signed with an Android Keystore key generated on-device
- Project website with feature showcase, FAQ and SEO/AEO metadata, deployed via GitHub Pages
- Capture screen: CameraX preview, runtime permission gate, shutter-to-saved-row pipeline (fresh GPS fix, reverse geocode, stamp render, EXIF write, keystore sign)
- Captures publish to the device's real Photos/Gallery app via MediaStore (Pictures/GeoTagCamera) instead of an app-private folder
- Gallery screen: grid of captures with a detail dialog for date, coordinates, address and tamper-check verification
- Settings screen: per-field stamp toggles and organization label, backed by DataStore
- Bottom-nav shell wiring capture, gallery and settings
- Field-worker signature overlay: optional draw-to-sign pad shown after capture, burned into the photo before EXIF write and keystore signing
