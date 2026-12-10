# DroidForge

**Android Engineering Toolkit — Decode. Edit. Rebuild.**

> Independent project by Sheheran Nazar — Sri Lankan Android Developer.

DroidForge is an offline-first Android APK engineering workspace built with Kotlin and Jetpack Compose. It opens directly into a project file manager, includes an integrated multi-tab code editor, decodes APK manifests and compiled XML, and now provides DEX disassembly to Smali plus Smali-to-DEX assembly.

## Current functionality — v0.6.0 (DEX & Smali engineering)

- Launch into the DroidForge project file manager after the branded splash screen.
- Open APKs directly from the file manager using Android's document picker.
- Import APKs and other files into the project library; tapping an imported `.apk` starts decoding.
- Browse previously decoded APK projects from the startup project library.
- Select an APK using Android's document picker.
- Read package metadata through Android's package parser (application label, package name, version, SDK levels, permissions and activities).
- Safely extract APK ZIP entries into an app-private workspace.
- Decode `AndroidManifest.xml` from Android binary XML (AXML) into readable XML.
- Decode compiled XML files under `res/` where supported by the built-in AXML parser.
- Preserve original binary XML files in the hidden `.droidforge-original/` workspace folder for future rebuild work.
- Browse all extracted files in a dedicated workspace with folder navigation and breadcrumb paths.
- Search file and folder names across the decoded project.
- Filter by all files, text, XML, Smali, DEX, images, archives and binary files.
- Sort entries by name, size or modified time.
- Multi-select files and folders; copy, cut, paste, rename and delete within the private workspace.
- Create folders and blank text files; import files from Android's document picker and export individual files.
- Bookmark folders/files and reopen recently edited files.
- Inspect file properties including path, type, size, modified time and access flags.
- Edit UTF-8 text files including XML, Smali, JSON, properties, Java/Kotlin, HTML, CSS, YAML and Markdown (up to 1 MB per file in the current editor).
- Multi-tab editor for supported text files, preserving unsaved document state while switching tabs.
- Syntax colouring for XML, Smali, JSON and common programming/configuration text.
- Line-number gutter, current line status, find next/previous, case matching and regular-expression search.
- Replace all, go to line, undo/redo, automatic indentation, duplicate line and line-comment toggling.
- XML formatting using Android XML Pull Parser/Serializer; review formatting changes and use Undo when needed.
- Per-tab save and unsaved-change confirmation; text-file limit set to 1 MB for stability.
- Open a DEX Engineering workspace by selecting `.dex` files from the project file manager.
- Discover multiple DEX files (`classes.dex`, `classes2.dex`, etc.) within a decoded project.
- Inspect DEX header/version, file size, strings, types, fields, methods and class-definition counts.
- Disassemble selected or all discovered DEX files into editable Smali source using Google's smali/baksmali engine.
- Search generated Smali source by class/file path and open files in the existing multi-tab editor.
- Assemble an edited Smali source directory into a new DEX file under `dex-output/`.
- Keep original DEX files unchanged; generated Smali projects persist under `.droidforge-smali/` and rebuilt DEX outputs are stored separately.
- Run DEX inspection, disassembly, assembly and Smali indexing on background IO dispatchers.
- Keep processing on-device; the decoder and workspace do not upload APK contents.

### Current decoder boundaries

This is an incremental decoder and workspace, not yet a full Apktool replacement. `resources.arsc` and other non-XML binary assets are extracted unchanged; resource IDs are not yet resolved to symbolic names. DEX files are extracted and can now be disassembled into Smali and reassembled into a new DEX file. The rebuilt DEX is not yet repackaged into the original APK. Some unusual or vendor-modified AXML files may not decode. The editor uses lightweight regex-based syntax colouring rather than a full language server. Syntax colouring and line-number rendering are disabled in large-file mode (over 128 KB) to reduce per-keystroke work. Editable files are limited to 1 MB because Compose text fields are not virtualised editors; larger text files remain available in the workspace but are not opened in the full editor yet. Undo snapshots are coalesced and capped to prevent unbounded memory growth. File reads, saves, workspace indexing, project totals, imports, exports, copy/paste and deletes run on background dispatchers. The workspace search result is capped at 5,000 entries for responsiveness. XML formatting can normalize whitespace or namespace presentation, so review changes and use Undo if needed. APK rebuild, alignment and signing are not implemented yet.

The decoder applies extraction safeguards: a maximum of 30,000 ZIP entries, 256 MB per non-XML entry, 8 MB per XML entry decoded in memory (larger resource XML is extracted unchanged with a warning; an oversized manifest is rejected), and 1 GB total expanded content. Unsafe ZIP paths are rejected.

## v0.6.0 DEX & Smali engineering update

- Added Google-maintained smali/baksmali 3.0.10 libraries (BSD-3-Clause) for on-device DEX disassembly and Smali assembly.
- Added a DEX filter and DEX Engineering screen opened by tapping `.dex` files in the project workspace.
- Added multi-DEX discovery and sequential disassembly to reduce memory spikes on large projects.
- Added DEX header validation and summary counts before disassembly.
- Added Smali output browsing, filename/path search and direct opening in the existing editor.
- Added Smali-to-DEX assembly into a separate `dex-output/` folder; original DEX files are never overwritten.
- DEX processing uses a limited worker count and runs away from the UI thread.
- The DEX engine applies safety limits for input DEX size, number of Smali source files and total Smali source bytes.

### Current DEX engineering boundaries

This milestone implements DEX ↔ Smali operations, not Java source decompilation. It does not yet provide Java-like decompilation, method/string cross-reference navigation, full control-flow graphs, APK repackaging, zip alignment or APK signing. The assembler output must be validated and then integrated into a later APK Builder stage. Some vendor-specific or malformed DEX files may be rejected by the parser. Test on APKs you own or are authorised to analyse.

## v0.5.1 workspace-first UI update

- Replaced the feature-card landing page with a file-manager-first startup experience.
- Kept the branded DroidForge splash identity and dark/neon-green theme.
- Added an always-available Open APK action in the file manager.
- Added a prominent Open APK and Import File action panel on the project-library home screen.
- APK files imported into the library can be tapped to start decoding.
- The startup library points to the existing `filesDir/decoded-apks` directory, so previously decoded projects remain visible.
- Home-screen statistics count only immediate project-library entries to avoid recursively scanning large decoded projects during startup.
- Added safe display-name handling for locally imported `file://` APKs.

## v0.4.1 performance and stability update

- Workspace directory listing, recursive search, project file totals and size calculation now run on `Dispatchers.IO`, not during Compose recomposition.
- The workspace no longer recursively walks the full decoded project twice on every UI recomposition.
- Editor initial-file loading, opening additional files, candidate-file indexing and saving run on background dispatchers.
- Large-file editor mode disables regex syntax colouring, line-number generation and repeated full-document status calculations above 128 KB.
- Editable text files are limited to 1 MB for the current Compose-based editor; larger files remain in the file manager and are not loaded into a single in-memory text field.
- Undo snapshots are coalesced during typing and capped at eight snapshots per document to avoid storing a full document for every keystroke.
- Import, export, copy/paste and recursive delete operations run off the UI thread.
- XML entries larger than 8 MB are extracted unchanged instead of being decoded into large in-memory byte arrays. An oversized manifest is rejected with a clear safety message.

These changes target the main-thread file-system scans, repeated text transformations and unbounded undo snapshots that can cause ANRs or memory pressure on large APK projects. They are optimisations, not a guarantee that every APK size/device combination is freeze-free; test on target devices and inspect Android vitals/logcat for remaining ANRs.

## Developer

**Sheheran Nazar**  
Sri Lankan Android Developer

Have an idea for an Android application? Contact me:

- Facebook: https://www.facebook.com/share/1EP5SnaXpD/
- WhatsApp: https://wa.me/94717071807 — +94 71 707 1807

## Technology

- Kotlin
- Jetpack Compose / Material 3
- Google smali/baksmali 3.0.10 for DEX ↔ Smali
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
- [x] Multi-tab syntax-coloured text editor with line numbers, regex search/replace, go-to-line, auto-indent, XML formatting and undo/redo
- [ ] Semantic code intelligence, completion, refactoring and large-file streaming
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


## Stage 5.1 — Device Storage Browser

- Adds a separate Android Storage Access Framework (SAF) browser alongside the private DroidForge project workspace.
- Users choose a folder or storage volume using Android's system folder picker; DroidForge persists the granted folder permission when supported by the provider.
- Browse child folders, search the current folder, filter by APK/text/XML/Smali/images/archives, sort by name/size/modified date, and inspect file details.
- Tapping an APK in the device browser opens it directly in the existing decoder. Other files can be imported into the private workspace.
- External storage is browsed through user-granted SAF locations; Android-protected locations such as parts of `Android/data` and `Android/obb` may be unavailable. This is not unrestricted filesystem access.
- The private APK workspace remains separate in app-private storage.
- Empty-workspace messaging is improved and status notices auto-dismiss.

### Stage 5.1 verification

Source package prepared. Run the GitHub Actions Android build and test folder grants, navigation, APK opening, imports, and revoked-permission recovery on a physical device. A successful build/device test is not claimed until confirmed.
