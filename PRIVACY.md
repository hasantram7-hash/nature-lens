# NatureLens Privacy Policy

**Effective Date:** December 2026

NatureLens is built to respect your privacy and operate without mandatory cloud services or user accounts.

## 1. Data Stored Locally on Your Device

NatureLens stores the following **strictly on your device** inside app-private storage:
- Identification history and saved collection items.
- Re-encoded, metadata-free copies of photos you capture or import.
- Custom collection names, personal notes, and local plant care reminders.
- App preferences (theme mode and whether optional public text lookups are enabled).

## 2. No Uploads of Your Photos

All plant and insect image classification runs locally on your Android device using bundled open-source LiteRT models (`plants_v1.tflite` and `insects_v1.tflite`). **NatureLens never uploads your photographs to any server.**

Before saving or processing, images are re-encoded to strip GPS coordinates, camera serial numbers, and other EXIF metadata.

## 3. Optional Public Lookups (Off by Default)

NatureLens does **not** make hidden background network requests. If you explicitly turn on **Optional Public Lookups** in Settings:
- Manual taxonomy searches in Explore send **only the text query** over HTTPS to the public **GBIF API** (`api.gbif.org`).
- Manual "Fetch Public Reference Info" actions on a species detail screen send **only the text species name** over HTTPS to **Wikipedia REST API** (`en.wikipedia.org`) and **GBIF** (`api.gbif.org`).

No personal identifiers, device IDs, locations, or photos are sent with these text requests.

## 4. Permissions Used

- **Camera (`CAMERA`)**: Optional. Requested only when you tap to capture a photo directly. Gallery selection uses Android Photo Picker with **zero storage permissions**.
- **Notifications (`POST_NOTIFICATIONS`)**: Optional (Android 13+). Requested only if you add a local plant care reminder.
- **Network (`INTERNET`, `ACCESS_NETWORK_STATE`)**: Used only when Optional Public Lookups are enabled and triggered by you, or when displaying public reference images.

## 5. Third-Party SDKs & Tracking

NatureLens includes **no Firebase, no analytics SDKs, no crash telemetry services, and no advertising SDKs**.

## 6. Exporting & Deleting Your Data

You control all records locally:
- Export your journal as JSON or CSV anytime from Collection or Settings.
- Delete individual records (immediately removing their private image files).
- Clear unsaved history, clear cached online references, or permanently wipe all local data in Settings.
