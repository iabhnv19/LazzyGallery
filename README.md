<div align="center">

# Lazzy Gallery

### Fast, smooth, privacy-first, and native-powered photo & video gallery for Android.

Lazzy Gallery is a high-performance, open-source media management application built with Jetpack Compose, Material 3, and a native Rust core for zero-lag performance and butter-smooth scrolling.

![Platform](https://img.shields.io/badge/platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/language-Kotlin-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Native](https://img.shields.io/badge/core-Rust%20NDK-000000?style=for-the-badge&logo=rust&logoColor=white)
![UI](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Storage](https://img.shields.io/badge/storage-Room%20%26%20MediaStore-6DB33F?style=for-the-badge)
![License](https://img.shields.io/badge/license-Apache%202.0-red?style=for-the-badge)

</div>

---

## Why this exists

Managing large photo and video collections (10,000+ items) on mobile devices often suffers from scroll stutter, memory spikes, and privacy intrusions from cloud sync apps. A smooth gallery keeps the scroll path cheap: bounded queries, pre-rendered thumbnails, stable list state, and background work that never competes with frames.

Lazzy Gallery is built around that idea. It combines Paging3, Room, direct MediaStore thumbnails, and a native **Rust core** (`rust_core`) for decoding, downscaling, EXIF extraction, and OCR preprocessing. Everything stays local: no tracking, no advertising SDKs, and no cloud upload.

The project is designed around a fast, predictable workflow:

```text
Open app -> Fast first grid page -> Smooth scroll -> Native fallback decode -> Local edit or share
```

There is no account system, sign-in flow, advertising SDK, cloud upload requirement, analytics service, or tracking endpoint.

## What it provides

| Capability | Description |
|------------|-------------|
| Native Rust Core | Accelerates fallback thumbnail decoding, full EXIF extraction, OCR preprocessing, and duplicate hashing |
| Fast Startup | Bounded Room queries with MediaStore sync and face work deferred until after the grid is interactive |
| Smooth Grid Scrolling | Direct MediaStore thumbnails, tuned Paging3 pages, SQL-side filtering, and stable grid state |
| OCR Text Search | Search photos by text contained within them using ML Kit & Rust contrast enhancement |
| People & Faces | ML Kit face detection with on-device MobileFaceNet embeddings and embedding-based clustering |
| Customizable Navigation | Customize the bottom-right navigation action to open Favorites, Camera, or File Manager |
| Expressive Theming | Dynamic Light & Dark themes with custom accent color blending across top headers |
| Local Privacy & Trash | Local bin recovery, hidden folder vault, and zero internet permission |
| Baseline Profile | Generated startup and grid-scroll profiles for release builds |

## Features

### Native Rust Engine

- Low-overhead fallback thumbnail decoding via raw file descriptors (`ParcelFileDescriptor`)
- Fast native downscaling when the system thumbnail cache has no usable entry
- Full EXIF metadata extraction (`rexif`) for camera, lens, aperture, ISO, exposure, and focal length
- High-contrast grayscale OCR preprocessing with a 1600px cap before ML Kit
- Parallel batch perceptual hashing for duplicate detection

### People & Faces

- ML Kit face detection in accurate mode, with EXIF rotation handling
- On-device MobileFaceNet embeddings from the bundled `app/src/main/assets/mobilefacenet.tflite`
- Embedding-based clustering (L2 threshold) instead of position-based grouping
- Face embeddings and person centroids stored in Room
- Pending face scans are processed in the background and marked complete per media item
- Existing position-based groups are discarded on upgrade so the new embedding clustering can rebuild them

### Library & Recent Timeline

- Fast first grid page with no full-library in-memory pipeline
- Chronological timeline grouping by date added
- Customizable grid layout (2 to 6 columns for photos, 1 to 3 columns for albums)
- Range drag selection for batch sharing, trashing, or favoriting

### Albums & Folder Management

- Group photos and videos by storage folder/bucket
- Pin important albums to the top of the grid
- Hide sensitive folders from the main timeline view
- Create new album folders directly from the app

### Customizable Navigation Bar

- Floating, blurred bottom navigation bar
- Quick access to Library, Albums, Trash, and Search
- Customizable 3rd action button: toggle between **Favorites**, **Camera**, or **File Manager** in Settings

### Full-Screen Viewer & Video Player

- Smooth pinch-to-zoom and pan gestures
- Hardware-accelerated video playback powered by Media3 ExoPlayer
- Ambient backdrop blur effect behind full-screen media
- EXIF details inspector panel (resolution, aperture, ISO, exposure, focal length, camera model)

### Privacy & Recycle Bin

- Local Trash bin with soft-delete recovery and permanent deletion options
- Hidden media vault to shield sensitive photos from the timeline
- Operates 100% offline without the `INTERNET` permission

## Quick start

### Requirements

- Android Studio (Ladybug or newer recommended)
- Android SDK 35 (minSdk 24, targetSdk 35, compileSdk 37)
- JDK 17 or higher
- Rust toolchain (`rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android`)
- `cargo-ndk` (`cargo install cargo-ndk`)
- Android NDK installed via Android Studio SDK Manager

### Clone the repository

```bash
git clone https://github.com/iabhnv19/LazzyGallery.git
cd LazzyGallery
```

### Open in Android Studio

1. Open Android Studio.
2. Select **Open** and choose the `LazzyGallery` repository directory.
3. Wait for Gradle sync to finish.
4. Connect a physical Android device or start an emulator.
5. Select the `app` run configuration.
6. Press **Run**.

The app launches instantly without any registration or account requirements.

## Build and test

### Windows

Build a debug APK (automatically compiles `rust_core` via `cargo-ndk`):

```bat
gradlew.bat assembleDebug
```

Run unit tests:

```bat
gradlew.bat testDebugUnitTest
```

### macOS and Linux

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The debug APK is generated at:

```text
app/build/outputs/apk/debug/app-debug.apk
```

### Build variants

| Variant | Purpose |
|---------|---------|
| `debug` | Local development with debug logging and native debug symbols |
| `release` | Minified release build using ProGuard and optimized Rust release binary |

Build a release APK with:

```bash
./gradlew assembleRelease
```

For Windows, use `gradlew.bat assembleRelease`.

### Baseline Profile

The `:baselineprofile` module generates a startup profile and a scroll profile for the library grid.
Generation requires a connected device/emulator on API 33+ (or a rooted device) with media files present.

```bash
# Generate and copy the profile into app/src/release/generated/baselineProfiles
./gradlew :app:generateReleaseBaselineProfile

# Then build the release APK that ships the profile
./gradlew assembleRelease
```

On Windows, use `gradlew.bat` instead of `./gradlew`.

`RecentPhotosScreen` calls `ReportDrawnWhen` once the first page is drawn, so the profile includes the
initial grid population path. The generated profile is packaged by `profileinstaller` into release builds.

## Performance design

The scrolling path is intentionally kept cheap:

- **Paging3 grid** loads 30 items at a time with a 12-item prefetch distance.
- **Hidden media and folders are filtered in SQL**, so pages stay dense and no post-paging filter work runs on each page.
- **Direct MediaStore thumbnails** are returned as bitmaps, avoiding a compress/decode roundtrip on first scroll.
- **Native Rust decoding is a fallback** only when the system thumbnail cache misses.
- **Full EXIF is parsed in Rust and cached in Room** during background sync, so the detail inspector avoids reopening originals.
- **OCR preprocessing downscales in Rust** before grayscale/contrast and ML Kit, avoiding full-resolution work.
- **Duplicate hashing batches images in Rust** with Rayon instead of decoding files one-by-one.
- **Search and detail views use bounded, indexed Room queries** instead of materializing and filtering the whole library in memory.
- **MediaStore sync and face scanning are deferred/throttled** so they do not compete with initial rendering.
- **Grid cells use stable keys and stable click lambdas**; drag-selection updates only when the selected range changes.
- **Returning from the viewer uses a stored pager index** instead of scanning every loaded grid item.
- **`ReportDrawnWhen`** marks the grid as fully drawn after the first real page, so the Baseline Profile captures actual grid population.

## How to use

### Customize Bottom-Right Nav Button

1. Open **Settings** from the overflow menu in Albums or Library.
2. Tap **Bottom Right Nav Button**.
3. Cycle between **Favorites (Default)**, **Camera**, or **File Manager**.
4. The floating bottom navigation bar immediately updates its icon and action.

### Search Text in Photos (OCR)

1. Open **Settings** -> tap **Start OCR Scanning**.
2. Wait for the native Rust preprocessor and ML Kit to index text in your photos.
3. Navigate to **Search** screen and type any text (e.g., "receipt", "contract", "notes") to find matching photos instantly.

### Hide or Pin Albums

1. Open the **Albums** tab.
2. Long-press any album card.
3. Select **Pin folder to top** or **Hide folder**.

## Media Data Model

The app represents media items with this data structure:

```text
MediaModel
├── id
├── uri
├── displayName
├── dateAdded
├── dateModified
├── albumName
├── isVideo
├── duration
├── size
├── width & height
├── mimeType
├── isFavorite
├── isTrashed
└── ocrText?
```

Room Database (`media_index` table) maintains indexed columns on `dateAdded`, `isTrashed`, `isHidden`, and `albumName` for B-tree query speeds.

## Privacy and permissions

Lazzy Gallery is an offline-first application.

### Permissions Used

- `READ_MEDIA_IMAGES` & `READ_MEDIA_VIDEO` (Android 13+) / `READ_EXTERNAL_STORAGE` (Android 12 & lower)
- `READ_MEDIA_VISUAL_USER_SELECTED` (Android 14+)

### Security & Privacy Features

- Zero network calls (No `INTERNET` permission in `AndroidManifest.xml`).
- No advertising SDKs.
- No analytics or crash reporting servers.
- All media processing, OCR indexing, thumbnail generation, and EXIF extraction happen locally on-device.

## Architecture

```mermaid
flowchart TD
    A[MainActivity] --> B[GalleryNavigation]
    B --> C[RecentPhotosScreen]
    B --> D[AlbumsScreen]
    B --> E[FavoritesScreen]
    B --> F[SearchScreen]
    B --> G[SettingsScreen]
    C --> H[MediaViewModel]
    D --> H
    E --> H
    F --> H
    G --> H
    H --> I[MediaRepository]
    I --> J[Room MediaDao]
    I --> K[MediaStore ContentResolver]
    I --> L[RustBridge JNI]
    L --> M[rust_core Native Lib]
```

### Component Responsibilities

| Component | Responsibility |
|-----------|----------------|
| `MainActivity` | Configures activity window, status bar icon theme, and Compose root |
| `GalleryNavigation` | Manages screen transitions and shared element animations |
| `MediaViewModel` | Exposes paged/scoped media flows, sorting, selection, and preferences |
| `MediaRepository` | Coordinates bounded Room queries, MediaStore sync observers, and Rust JNI |
| `RustBridge` | JNI wrapper executing native fallback thumbnail decoding, OCR contrast preprocessing, and EXIF parsing |
| `rust_core` | Native Rust crate (`cdylib`) compiling high-performance C-ABI functions for Android |
| `MediaStoreThumbnailFetcher` | Custom Coil fetcher returning system thumbnails directly, with native fallback |
| `GalleryApplication` | Configures bounded Coil memory/disk caches and clears them under memory pressure |
| `BaselineProfileGenerator` | Macrobenchmark test that captures startup and grid-scroll critical paths |

## Project structure

```text
LazzyGallery/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/lazzy/gallery/
│       │   │   ├── data/                        # Repository, Coil fetcher, and Rust JNI bridge
│       │   │   │   ├── local/                   # Room database, entity, and DAO
│       │   │   │   └── worker/                  # Background sync workers
│       │   │   ├── ui/
│       │   │   │   ├── components/              # Floating nav bar, media grid items, video player
│       │   │   │   ├── navigation/              # App navigation routes
│       │   │   │   ├── screens/                 # Compose screens (Recent, Albums, Detail, Search, etc.)
│       │   │   │   └── theme/                   # Material 3 colors, typography, and palette generator
│       │   │   ├── GalleryApplication.kt        # Coil cache configuration
│       │   │   └── MainActivity.kt              # Main Activity entry point
│       │   └── res/                             # Icons, themes, strings, and XML resources
├── baselineprofile/                             # Baseline Profile generator module
│   └── src/main/java/com/lazzy/gallery/baselineprofile/
│       └── BaselineProfileGenerator.kt         # Startup + grid-scroll CUJs
├── rust_core/                                   # Native Rust crate
│   ├── Cargo.toml
│   └── src/
│       └── lib.rs                               # JNI functions (image decoding, OCR prep, EXIF)
├── .github/
│   ├── ISSUE_TEMPLATE/                          # Bug report & feature request templates
│   └── PULL_REQUEST_TEMPLATE.md                 # PR template
├── CODE_OF_CONDUCT.md
├── CONTRIBUTING.md
├── LICENSE
├── README.md
└── SECURITY.md
```

## Dependencies

| Library | Purpose |
|---------|---------|
| Jetpack Compose | Declarative UI toolkit |
| Material 3 | Modern Material Design components |
| Coil | Reactive image loading pipeline |
| Media3 ExoPlayer | Hardware-accelerated video playback |
| Room | Local SQLite database ORM |
| Paging3 | Bounded, paged library grid |
| Baseline Profile / Profile Installer | Precompiled critical paths in release builds |
| Macrobenchmark | Generates and measures Baseline Profiles |
| ML Kit Text Recognition | On-device OCR text extraction |
| Rust `image` & `rexif` & `imageproc` | Native image downscaling, EXIF extraction, & image processing |

## Troubleshooting

<details>
<summary><b>Cargo-NDK build fails or command not found</b></summary>

Install `cargo-ndk` via Cargo: `cargo install cargo-ndk`. Ensure Android NDK is installed via Android Studio SDK Manager and `ANDROID_NDK_HOME` or `ndk.dir` is set.
</details>

<details>
<summary><b>Thumbnails take a moment to load on first launch</b></summary>

Thumbnails are requested from the system MediaStore thumbnail cache first. On first launch that cache may need to fill, so a few images can take a moment; afterward Coil serves them from RAM and a 300 MB disk cache. The native Rust decoder is used only when no system thumbnail is available.
</details>

<details>
<summary><b>Status bar icons are hard to see in Light Mode</b></summary>

The app automatically controls system bar contrast (`isAppearanceLightStatusBars`). If custom ROMs override system bar styling, toggle Dark Theme in Settings.
</details>

## Known limitations

- Cloud backup integration (e.g. Google Drive / Nextcloud) is intentionally excluded to preserve 100% local privacy.
- RAW camera image files (.CR2, .NEF) are downscaled using Android system decoders if the native Rust decoder misses.
- A Baseline Profile must be generated on a device/emulator before it can be included in release builds.

## Contributing

Contributions are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) before opening issues or pull requests.

## License

Lazzy Gallery is released under the [Apache License 2.0](LICENSE).

## Developer

Developed By
<div align="center">

<table>
  <tr>
    <td align="center">
      <a href="https://github.com/iabhnv19">
        <img src="https://github.com/iabhnv19.png" width="80" height="80" alt="Abhinav's GitHub profile picture" />
        <br />
        <strong>Abhinav</strong>
        <br />
        @iabhnv19
      </a>
    </td>
  </tr>
</table>
</div>

<div align="center">

**Built with Kotlin, Rust, and Jetpack Compose for a blazing-fast, privacy-first gallery experience.**

</div>
"