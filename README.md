# NatureLens

**NatureLens** is a privacy-first, offline-first Android field guide and species identifier built with Kotlin, Jetpack Compose, Material 3, Room, CameraX, and bundled on-device **LiteRT** models. It operates at **zero mandatory cost**—no Firebase, no accounts, no paid APIs, no ads, and no tracking SDKs.

## Key Features

- **Real On-Device Identification (Offline)**
  - **Plants**: Google AIY `plants_v1.tflite` (`4.9 MB`, **2,101 plant species** + background class)
  - **Insects**: Google AIY `insects_v1.tflite` (`3.5 MB`, **1,021 insect species** + background class)
  - Runtime: Google AI Edge **LiteRT 1.4.2** (Apache 2.0) running completely off the main thread.
  - Honest 3-tier confidence calibration (*Likely match*, *Possible match*, *Uncertain*) with background-class suppression and recapture guidance.
- **CameraX + Zero-Permission Gallery**
  - Live viewfinder, optional flashlight toggle, framing reticle, and Android Photo Picker (`PickVisualMedia`) requiring zero broad storage permissions.
  - Automatic EXIF orientation correction, GPS/camera metadata stripping, memory-safe downsampling, and deterministic local image quality checks (brightness + blur variance).
- **Editorial 5-Tab Interface**
  - **Home**: Quick Plant/Insect launchers, Camera/Photo Library actions, daily field note, care reminders preview, recent scans, saved collection preview.
  - **Explore**: Search + 10 categories (Flowers, Trees, Indoor Plants, Outdoor Plants, Herbs, Fruits, Butterflies, Beetles, Common Insects, Pollinators) + optional opt-in live GBIF search.
  - **Collection**: Favorites, custom groups (create/rename/delete), plant/insect filter, sort by name/date, JSON & CSV export via Storage Access Framework, and local plant care reminders (`WorkManager`).
  - **History**: Search, filter, sort newest/oldest, save to collection, delete individual items, clear unsaved history.
  - **Settings**: Persisted Light / Dark / System theme, Optional Public Lookups toggle (OFF by default), model details, open-source licenses, privacy policy, storage meter, cache/history/data wipe, feedback share intent.
- **Verified Safety & Disclaimers**
  - Clear separation between model prediction and bundled reference information.
  - Toxicity cautions for known toxic species and safety guidance against handling unknown insects.

## Privacy Policy Summary

See [PRIVACY.md](PRIVACY.md) for the complete transparency policy.

- **No Firebase, no analytics, no advertising SDKs, no accounts.**
- **Photos never leave the device.** All inference runs locally via LiteRT.
- **Optional Public Lookups (OFF by default):** When enabled, manual searches/reference fetches send only the **text species name** over HTTPS to GBIF (`api.gbif.org`) or Wikipedia REST (`en.wikipedia.org`).

## Models & Licensing

| Asset | Source | Classes | Format / Input | License |
| --- | --- | --- | --- | --- |
| `app/src/main/assets/models/plants_v1.tflite` | Google AIY Vision (TF Hub `plants_V1/3`) | 2,101 species + `None` | `UINT8 [1,224,224,3]` | Apache 2.0 |
| `app/src/main/assets/models/insects_v1.tflite` | Google AIY Vision (TF Hub `insects_V1/3`) | 1,021 species + `None` | `UINT8 [1,224,224,3]` | Apache 2.0 |
| `Newsreader` & `Plus Jakarta Sans` fonts | Google Fonts (bundled `.ttf`) | — | Static TTF | SIL OFL 1.1 |

## Building via GitHub Actions (Recommended)

Every push to `main`/`master` runs `.github/workflows/android-ci.yml`:
1. Validates Gradle wrapper.
2. Runs unit and Robolectric tests (`./gradlew :app:testDebugUnitTest`).
3. Builds the debug APK (`./gradlew :app:assembleDebug`).
4. Uploads `app/build/outputs/apk/debug/app-debug.apk` as a downloadable artifact (`naturelens-debug-apk`).

### Release Signing (Secrets Required)

Push a tag matching `v*.*.*` after configuring these GitHub repository secrets:
- `RELEASE_KEYSTORE_BASE64` — base64-encoded `.jks` upload keystore
- `STORE_PASSWORD`
- `KEY_PASSWORD`

No keystore files or credentials are committed to this repository.

## Building in Termux (Best-Effort)

Direct on-device builds in Termux depend on available RAM, ARM64 `aapt2`, and matching Android SDK build-tools:

```bash
pkg update && pkg upgrade
pkg install git

git clone YOUR_GITHUB_REPOSITORY
cd NatureLens

chmod +x gradlew
./gradlew assembleDebug
```

Expected APK output:
`app/build/outputs/apk/debug/app-debug.apk`

**Termux compatibility notes:**
- Standard AGP downloads Linux `x86_64` `aapt2` binaries which fail on ARM64 devices. Install native `aapt2` (`pkg install aapt2`) and pass `-Pandroid.aapt2FromMavenOverride=/data/data/com.termux/files/usr/bin/aapt2`.
- Keep the project inside Termux internal storage (`~/NatureLens`), not `/sdcard`.
- On low-RAM phones, add `org.gradle.daemon=false` and `org.gradle.jvmargs=-Xmx2048m` to `gradle.properties`.
- If Termux's packaged `aapt2` lags behind the project's `compileSdk`, use **GitHub Actions** above to generate the installable APK reliably.

## Known Limitations

- Bundled models cover **2,101 plants** and **1,021 insects**. Rare species, houseplants outside the trained list, cultivars, seedlings, and larvae may return low confidence.
- Visual leaf disease diagnosis is **not** performed automatically; consult local agricultural extension services for crop or plant disease issues.
- Local bundled reference profiles are provided for a curated set of common trained species; enable *Optional Public Lookups* in Settings to query additional names from GBIF/Wikipedia.
