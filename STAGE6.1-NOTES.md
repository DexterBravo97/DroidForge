# DroidForge v0.6.1 — Professional Editor & Device Engineering

Version: 0.6.1 (versionCode 11)
Application ID: com.droidforge
Minimum Android: API 26
Build target: JDK 17 / Android SDK 35 / Gradle 8.9

## Source changes in this update

### Editor performance foundation

- Replaced the Compose `BasicTextField` full-document renderer with the Android-native Sora Editor (`io.github.rosemoe:editor:0.24.4`).
- Sora owns the editable text buffer and viewport renderer; Compose no longer performs whole-document regex syntax transformation and line-number recomposition on each keystroke.
- File reading and saving run on `Dispatchers.IO`.
- Increased the supported editable UTF-8 file size from 1 MB to 12 MB, subject to device memory and file encoding.
- Added editor undo/redo controls, save status, unsaved-change confirmation and a one-time backup file (`<filename>.droidforge-backup`) before the first overwrite.
- Sora editor resources are released when the editor view leaves composition.
- The current v0.6.1 integration uses Sora's base editor without TextMate language grammars. XML and Smali open as text; incremental XML/Smali syntax grammars are a follow-up task.

### Device file manager

- Changed application startup after splash to a dedicated internal shared-storage file browser.
- Added manual folder navigation from the shared-storage root, current-folder search, APK/DEX/XML/Smali/text/archive filters, sorting, file details and folder creation.
- APK files open directly in the existing APK decoder.
- Supported text files open in the new Sora-based editor.
- Added Android 11+ `MANAGE_EXTERNAL_STORAGE` settings flow and runtime read permission flow for older Android versions.
- Kept the private decoded-APK project library as a separate screen.
- The file browser does not access other apps' private `/Android/data` directories. Android restrictions continue to apply.

### Installed applications extractor

- Added an Installed Applications screen using Android `PackageManager`.
- Supports searching user-installed apps and optionally including system apps.
- Extracts the installed base APK and all readable split APKs into DroidForge private storage.
- Saves a small package-info text file alongside the extracted APKs.
- Offers to decode the extracted base APK after extraction.
- APK decoder now accepts `file://` URIs as well as content URIs, enabling the file browser and installed-app extractor to open local APK files.

### DEX engineering hotfix

- Applied the missing `ExperimentalMaterial3Api` opt-in to the DEX engineering screen to address the Material3 compile errors reported in the previous GitHub Actions log.
- Existing DEX ↔ Smali functionality is retained; no claim is made that the full Android build or on-device round-trip has passed until CI and device tests complete.

## Android permissions and distribution notes

- `MANAGE_EXTERNAL_STORAGE` is a special access permission. The user must grant it in Android Settings. Android still blocks access to other apps' private data directories.
- `QUERY_ALL_PACKAGES` is declared so a sideloaded engineering build can enumerate installed packages. Google Play restricts broad package visibility and all-files access to qualifying core use cases; store publication requires a policy review and may require a reduced-permission build.
- For Android versions and devices that deny broad storage access, use the Projects screen's Android document picker for individual APK selection.

## Known boundaries

- This is an editor and file-manager foundation update, not the complete v1.0 APK engineering suite.
- Sora's base editor is integrated; language grammars, semantic analysis and large-file paging beyond 12 MB are not included in this update.
- The 12 MB limit is a guardrail, not a guarantee of smooth editing on every device.
- Resource table parsing, full AXML encoding, resource compilation, APK rebuilding, alignment, signing and verification remain future milestones.
- Installed APK extraction is limited to package paths exposed by Android and readable by the app; split APKs are copied separately.
- Do not use the tool to bypass licensing, access controls or protections on software you are not authorised to analyse.

## Third-party components

- Sora Editor 0.24.4 — LGPL-2.1-or-later. See `licenses/LGPL-2.1.txt` and `THIRD_PARTY_NOTICES.md`.
- Google smali/baksmali 3.0.10 — BSD-3-Clause. See `THIRD_PARTY_NOTICES.md`.

## Developer

Sheheran Nazar — Sri Lankan Android Developer
Facebook: https://www.facebook.com/share/1EP5SnaXpD/
WhatsApp: https://wa.me/94717071807
