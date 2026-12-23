# Zip Gallery (জিপ গ্যালারি)

A native Android app built with **Kotlin**, **Jetpack Compose**, and **Material 3** that extracts image ZIP archives into neatly organized, desktop file-manager-style gallery sections so photos never get scrambled.

## মূল বৈশিষ্ট্য / Features

- **একাধিক ZIP আমদানি (Import ZIPs):** Multi-select ZIP picker using Android Storage Access Framework (SAF), plus an in-app **Downloads folder scanner** (scoped storage compliant, no legacy storage permission hacks).
- **নিরাপদ এক্সট্র্যাকশন (Safe Extraction):** Extracts each ZIP into its own private folder under app storage on a background coroutine with live progress. Supports **Unicode & Bengali file names** (UTF-8 + Info-ZIP `0x7075` extra field + NFC normalization), skips non-image files and macOS junk (`__MACOSX`, `._*`, `.DS_Store`), and strictly blocks **zip-slip** path traversal attacks.
- **সারিবদ্ধ ৩-কলাম গ্যালারি (Uniform 3-Column Grid):** One section per ZIP file with sticky headers showing the ZIP name and image count. Fixed 3 columns, equal-size square tiles, uniform spacing, rows left-to-right, top-to-bottom. No staggered/masonry layout.
- **সঠিক ক্রম (Natural Sort Order):** Inside each section, files sort naturally (`image2.jpg` before `image10.jpg`, `ছবি২.png` before `ছবি১০.png`). Sections sort by import date or ZIP name.
- **দ্রুত থাম্বনেইল (Fast Thumbnails):** Coil with memory + disk caching and downsampling inside `LazyVerticalGrid`.
- **ফুল-স্ক্রিন ভিউয়ার (Full-Screen Viewer):** Swipe left/right within the same section, pinch to zoom (1×–5×), double-tap to zoom, image details dialog.
- **ম্যানেজমেন্ট (Manage):** Long-press images or section headers to multi-select, delete, share (via `FileProvider`), or save to your phone's Gallery (`Pictures/Zip Gallery/<ZIP Name>` via `MediaStore`).
- **স্থায়ী মেমোরি (Persistence):** Room database + DataStore preferences remember all imported ZIP sections, sort order, language, and granted Downloads folder across app restarts.
- **বাংলা ও ইংরেজি (Bengali Default + English):** Bundled offline **Noto Sans Bengali** font, automatic light/dark theme following system settings.

## Tech Stack

- **Language:** Kotlin 2.0.21
- **UI:** Jetpack Compose (BOM 2025.05.00), Material 3, Noto Sans Bengali
- **Architecture:** MVVM (`ViewModel` + `StateFlow` + `Repository`)
- **Database & Prefs:** Room 2.6.1 (KSP), DataStore Preferences
- **Images:** Coil 2.7.0
- **SDK:** `minSdk = 24` (Android 7.0), `targetSdk = 36` (Android 16)

## Build Debug APK & Install on Phone

### Option 1: Using Android Studio
1. Open **Android Studio** and choose **Open** → select the `ZipGallery` folder.
2. Wait for Gradle Sync to finish.
3. Click **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
4. When finished, click **locate** in the notification to find:
   `app/build/outputs/apk/debug/app-debug.apk`
5. Transfer the APK to your phone and tap it to install (allow *Install unknown apps* if prompted).

### Option 2: Using Command Line (Gradle)
```bash
cd ZipGallery
./gradlew testDebugUnitTest assembleDebug
```
The installable APK is generated at:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Option 3: Install directly via ADB (USB debugging enabled)
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Project Structure

```
ZipGallery/
├── app/src/main/java/com/zipgallery/app/
│   ├── ZipGalleryApp.kt
│   ├── MainActivity.kt
│   ├── data/
│   │   ├── db/            # Room entities, DAO, database
│   │   ├── model/         # Domain & UI state models
│   │   ├── preferences/   # DataStore (language, sort order, Downloads URI)
│   │   ├── repository/    # ZipGalleryRepository
│   │   ├── storage/       # MediaStore export, Downloads scan, FileProvider share
│   │   └── zip/           # ZipExtractor & ZipPathSecurity (zip-slip + Unicode)
│   ├── ui/
│   │   ├── components/    # Sticky header, grid tile, empty state, progress, Downloads sheet
│   │   ├── i18n/          # Bengali (default) & English strings
│   │   ├── screens/       # GalleryScreen & FullScreenViewer
│   │   ├── theme/         # Material 3 light/dark theme + Noto Sans Bengali typography
│   │   └── viewmodel/     # ZipGalleryViewModel
│   └── util/              # NaturalSortComparator & Formatters
├── app/src/main/res/font/ # Bundled Noto Sans Bengali TTF fonts (400/500/600/700)
└── app/src/test/          # Unit tests for natural sort, zip-slip, Unicode decoding
```
