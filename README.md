# DroidForge

**Android Engineering Toolkit — Decode. Edit. Rebuild.**

> Independent project by Sheheran Nazar — Sri Lankan Android Developer.

DroidForge is an offline-first Android APK inspection workspace built with Kotlin and Jetpack Compose. Stage 3 adds a dedicated offline workspace and basic text editor on top of the on-device APK decoder.

## Current functionality — v0.3.0 (Stage 3 workspace)

- Select an APK using Android's document picker.
- Read package metadata through Android's package parser (application label, package name, version, SDK levels, permissions and activities).
- Safely extract APK ZIP entries into an app-private workspace.
- Decode `AndroidManifest.xml` from Android binary XML (AXML) into readable XML.
- Decode compiled XML files under `res/` where supported by the built-in AXML parser.
- Preserve original binary XML files in the hidden `.droidforge-original/` workspace folder for future rebuild work.
- Browse all extracted files in a dedicated workspace with folder navigation and breadcrumb paths.
- Search file and folder names across the decoded project.
- Filter by all files, text, XML, Smali, images, archives and binary files.
- Sort entries by name, size or modified time.
- Multi-select files and folders; copy, cut, paste, rename and delete within the private workspace.
- Create folders and blank text files; import files from Android's document picker and export individual files.
- Bookmark folders/files and reopen recently edited files.
- Inspect file properties including path, type, size, modified time and access flags.
- Edit UTF-8 text files including XML, Smali, JSON, properties, Java/Kotlin, HTML, CSS, YAML and Markdown (up to 2 MB per file).
- Editor includes basic find, replace-all, undo/redo, save and unsaved-change confirmation.
- Keep processing on-device; the decoder and workspace do not upload APK contents.

### Current decoder boundaries

This is an incremental decoder and workspace, not yet a full Apktool replacement. `resources.arsc` and other non-XML binary assets are extracted unchanged; resource IDs are not yet resolved to symbolic names. DEX files are extracted but are not yet disassembled into Smali. Some unusual or vendor-modified AXML files may not decode. The current editor is a plain UTF-8 text editor without language-aware syntax highlighting, code completion or structural XML validation. It limits individual files to 2 MB. APK rebuild, alignment and signing are not implemented yet.

The decoder applies extraction safeguards: a maximum of 30,000 ZIP entries, 256 MB per non-XML entry, 32 MB per compiled XML entry, and 1 GB total expanded content. Unsafe ZIP paths are rejected.

## Developer

**Sheheran Nazar**  
Sri Lankan Android Developer

Have an idea for an Android application? Contact me:

- Facebook: https://www.facebook.com/share/1EP5SnaXpD/
- WhatsApp: https://wa.me/94717071807 — +94 71 707 1807

## Technology

- Kotlin
- Jetpack Compose / Material 3
- Android SDK 35; minimum SDK 26
- Android PackageManager for APK metadata
- Built-in Kotlin AXML decoder for binary Android XML
- Java ZIP APIs for local APK extraction
- JDK 17, Gradle 8.9 and Android Gradle Plugin 8.7.3
- GitHub Actions for automated debug APK builds and unit tests

## Build with GitHub Actions

1. Commit the contents of this project to the repository's `main` branch.
2. Open **Actions → DroidForge Android Build**.
3. Run the workflow manually or push a commit to `main`.
4. After a successful run, download the `DroidForge-debug-<commit>` artifact.
5. Install `app-debug.apk` on an Android device (the debug build uses the `.debug` application ID suffix).

## Build locally

1. Install Android Studio, JDK 17 and Android SDK 35.
2. Open this project in Android Studio and allow Gradle sync.
3. Run the `app` configuration on a device/emulator, or run `gradle assembleDebug` from the project root if Gradle is installed.
4. Find the APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Roadmap

- [x] APK selection and package metadata inspection
- [x] Safe APK archive extraction to a private workspace
- [x] Binary `AndroidManifest.xml` decoding
- [x] Compiled XML resource decoding (supported AXML structures)
- [x] Extracted file list and text/XML preview
- [x] Advanced workspace with search, type filters and sorting
- [x] Multi-select, copy/cut/paste, rename, delete and create operations
- [x] Import/export, bookmarks, recent files and file properties
- [x] Basic UTF-8 text editor with find/replace, undo/redo and save
- [ ] Syntax-highlighted editor, line numbers, XML-aware editing and large-file streaming
- [ ] Full `resources.arsc` parsing and symbolic resource resolution
- [ ] DEX disassembly to Smali
- [ ] Smali assembly
- [ ] Resource replacement and manifest editing
- [ ] APK rebuild pipeline
- [ ] APK alignment, signing and signature verification
- [ ] Optional Zword-based binary analysis integration, subject to Android/NDK compatibility
- [ ] Release signing and automated device/integration tests

## Upstream projects and licensing

DroidForge currently implements its AXML reader in Kotlin and does not bundle Apktool, Apktool M, or Zword code/binaries. Any future integration will be reviewed for Android compatibility and licence requirements before distribution.

- Zword: https://github.com/sai2fast/zword
- Apktool M updates: https://github.com/Maximoff/Apktool-M-updates
- Official Apktool: https://github.com/iBotPeaches/Apktool

The Apktool M updates repository is not the complete Apktool M application source. Do not redistribute proprietary Apktool M components or create a derivative without the required permission.

## Responsible use

Use DroidForge only with APKs you own or are authorised to inspect and modify. Respect copyright, software licences, privacy and applicable laws. Modifying an APK can invalidate its original signature and may break updates, integrity checks or app functionality.

## Licence

Apache License 2.0. See [LICENSE](LICENSE).
