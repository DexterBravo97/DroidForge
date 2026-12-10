# DroidForge

**Android Engineering Toolkit — Decode. Edit. Rebuild.**

> Independent project by Sheheran Nazar — Sri Lankan Android Developer.

DroidForge is an offline-first Android APK engineering toolkit built with Kotlin and Jetpack Compose. It opens into a device-storage file manager, can extract installed base/split APKs, decodes APK manifests and compiled XML, provides DEX ↔ Smali engineering, and uses an Android-native code editor for text files.

## Current functionality — v0.6.1 (Professional Editor & Device Engineering)

- Startup opens the DroidForge device file manager after the branded splash screen; the project library remains a separate screen.
- Browse shared internal storage manually after granting Android's special all-files access permission on Android 11+.
- Search the current folder, filter APK/DEX/XML/Smali/text/archive files, sort, inspect properties and create folders.
- Tap APK files to open them directly in the decoder; tap supported text files to open the Sora-based editor.
- Open the separate private APK project library without mixing it with device shared storage.
- Browse installed applications through Android PackageManager, search user apps and optionally include system apps.
- Extract the installed base APK and all readable split APKs into DroidForge private storage, then send the base APK to the decoder.
- Use Sora Editor 0.24.4 for an Android-native editing surface with its own text buffer and viewport renderer; file loading and saving run off the UI thread.
- Edit supported UTF-8 text files up to 12 MB in this build; use undo, redo, save and unsaved-change confirmation.
- The first save of an edited file creates a `.droidforge-backup` copy beside the original.
- The app includes the Material3 experimental API opt-in correction for the DEX Engineering screen.

## Existing functionality retained from v0.6.0

- Access the private APK project library from the Projects shortcut in the device file manager.
- Open APKs directly from the device file manager; the Projects screen also retains Android's document picker.
- Import APKs and other files into the project library; tapping an imported `.apk` starts decoding.
- Browse previously decoded APK projects in the separate private project library.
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
- The Sora editor integration currently provides core text editing, undo/redo and safe save. TextMate XML/Smali grammars, multi-tab editing and advanced find/replace UI are not yet integrated into this editor screen.
- Open a DEX Engineering workspace by selecting `.dex` files from the project file manager.
- Discover multiple DEX files (`classes.dex`, `classes2.dex`, etc.) within a decoded project.
- Inspect DEX header/version, file size, strings, types, fields, methods and class-definition counts.
- Disassemble selected or all discovered DEX files into editable Smali source using Google's smali/baksmali engine.
- Search generated Smali source by class/file path and open files in the Sora-based editor.
- Assemble an edited Smali source directory into a new DEX file under `dex-output/`.
- Keep original DEX files unchanged; generated Smali projects persist under `.droidforge-smali/` and rebuilt DEX outputs are stored separately.
- Run DEX inspection, disassembly, assembly and Smali indexing on background IO dispatchers.
- Keep processing on-device; the decoder and workspace do not upload APK contents.

### Current decoder and editor boundaries

This is an incremental decoder and workspace, not yet a full Apktool replacement. `resources.arsc` and other non-XML binary assets are extracted unchanged; resource IDs are not yet resolved to symbolic names. DEX files are extracted and can be disassembled into Smali and reassembled into a separate DEX file. The rebuilt DEX is not yet repackaged into the original APK. Some unusual or vendor-modified AXML files may not decode. Sora Editor is integrated as the core Android-native text editor, but this release does not yet register XML/Smali TextMate grammars or language servers. Editable files are limited to 12 MB as a device-memory guardrail. File reads, saves, workspace indexing and APK extraction run on background dispatchers. The workspace search result is capped at 5,000 entries for responsiveness. XML formatting can normalize whitespace or namespace presentation, so review changes and use Undo if needed. APK rebuild, alignment and signing are not implemented yet.

The decoder applies extraction safeguards: a maximum of 30,000 ZIP entries, 256 MB per non-XML entry, 8 MB per XML entry decoded in memory (larger resource XML is extracted unchanged with a warning; an oversized manifest is rejected), and 1 GB total expanded content. Unsafe ZIP paths are rejected. The Sora editor is limited to 12 MB per editable UTF-8 file in this release; device memory and encoding still affect practical limits.

## v0.6.1 Professional Editor & Device Engineering

- Replaced the previous Compose `BasicTextField` whole-document renderer with Sora Editor 0.24.4. Sora owns its text buffer and viewport rendering, avoiding the previous full-document Compose transformation on every keystroke.
- Increased the editor input limit from 1 MB to 12 MB and moved file reads/saves to IO dispatchers.
- Added Sora undo/redo, save status, unsaved-change confirmation and a first-save backup copy.
- Added a dedicated device-storage file manager as the startup screen, with manual folder navigation, search, APK/DEX/XML/Smali/text/archive filters, sorting, file information and folder creation.
- Added a separate Installed Applications screen. It extracts the base APK and readable split APKs through Android PackageManager into private app storage.
- Updated the decoder to accept local `file://` APK paths as well as Android content URIs.
- Added `MANAGE_EXTERNAL_STORAGE` and `QUERY_ALL_PACKAGES` for the sideloaded engineering build. Android restrictions still prevent access to other apps' private data directories. Google Play distribution requires a policy review for these restricted permissions.
- Applied the missing Material3 experimental API opt-in to the DEX screen.

### v0.6.1 known boundaries

Sora Editor is integrated as its base editor module. This build does not yet register XML/Smali TextMate grammars, language servers or semantic analysis. The 12 MB limit is a guardrail rather than a guarantee of smooth editing on all devices. The new file manager browses user-accessible shared storage; it does not bypass Android's protected app-private directories. Installed-app extraction copies the base APK and readable split APK files, but does not automatically merge split packages into a universal APK.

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
- Sora Editor 0.24.4 for Android-native code editing (LGPL-2.1-or-later)
- Google smali/baksmali 3.0.10 for DEX ↔ Smali
- Google apksig 8.7.3 for APK signing and verification (Apache-2.0)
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
- [x] Import/export, bookmarks, recent files and file properties in the private project workspace
- [x] Sora-based Android-native code editor with viewport rendering, undo/redo and save recovery
- [ ] Semantic code intelligence, completion, refactoring and large-file streaming
- [ ] Full `resources.arsc` parsing and symbolic resource resolution
- [x] DEX disassembly to Smali
- [x] Smali assembly to a separate DEX output
- [ ] Resource replacement and manifest editing
- [ ] APK rebuild pipeline
- [ ] APK alignment, signing and signature verification
- [ ] Optional Zword-based binary analysis integration, subject to Android/NDK compatibility
- [ ] Release signing and automated device/integration tests

## Upstream projects and licensing

DroidForge currently implements its AXML reader in Kotlin and does not bundle Apktool, Apktool M, or Zword code/binaries. Sora Editor is a separately licensed dependency; see `THIRD_PARTY_NOTICES.md` and `licenses/LGPL-2.1.txt`. Any future integration will be reviewed for Android compatibility and licence requirements before distribution.

- Zword: https://github.com/sai2fast/zword
- Apktool M updates: https://github.com/Maximoff/Apktool-M-updates
- Official Apktool: https://github.com/iBotPeaches/Apktool

The uploaded Apktool M archive includes its own restrictive licence. DroidForge does not copy or redistribute Apktool M implementation, source, binaries or assets. We implement comparable user-facing workflows independently using appropriately licensed components. The Apktool M updates repository is not the complete Apktool M application source.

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

## v0.7.0 — Resource Workspace & APK Engineering (beta)

- Added an APK Engineering screen accessible from the active decoded-project toolbar.
- Added a resource inventory for files under `res/`, including folder category and file size.
- Added a bounded `resources.arsc` table-header inspector that reports the declared package count and package IDs/names when the package chunks are readable. This is an inventory aid, not a full resource-name resolver or editor.
- Added safe replacement for supported image and raw resource files. The first original version is backed up under `.droidforge-backups/resources/` and internal backup files are excluded from APK output.
- Added an unsigned APK repackager. It excludes DroidForge working folders and old JAR signature files, restores original compiled AXML from `.droidforge-original/`, includes ordinary changed resource files, and replaces a DEX entry with the latest assembled output when a matching Smali source marker exists.
- Added APK signing from an imported JKS or PKCS12 keystore using Google's Apache-2.0 `apksig` library. The signing operation enables v1/v2/v3 and disables v4 sidecar generation in this release. Keystore passwords are held only in screen state during the operation and are not written to preferences.
- Added signature verification and display of verified schemes, signer subject, errors and warnings.
- Added unit tests for APK repackaging, original binary XML restoration, DEX replacement, exclusion of internal/signature files, and basic `resources.arsc` package-header inspection.

### v0.7.0 scope and important limitations

- This is an APK repackaging and signing beta, not yet a complete AAPT2 rebuild pipeline.
- Edited decoded XML source files are **not** compiled back into binary XML in v0.7.0. The builder deliberately restores the original compiled manifest and resource XML to avoid producing an invalid APK. The UI displays this warning.
- `resources.arsc` is preserved unchanged. Resource-table editing, symbolic resource-ID resolution, AAPT2 resource compilation/linking, manifest re-encoding and full framework-resource support remain future work.
- Resource replacement is limited to supported image/raw file types with a matching file extension. Replacing XML, nine-patch semantic data, adaptive icon XML or compiled resource-table values is not supported by this screen.
- The builder uses the decoded workspace and `.droidforge-original` backups. If those original compiled XML backups are missing, the build stops rather than silently packaging readable source XML as compiled AXML.
- DEX replacement uses the most recently modified assembled DEX output associated with a `.droidforge-source-dex` marker. Always inspect the build output and test the signed APK on a test device before distribution.
- Signing with a new certificate changes the APK signing identity. An APK signed with a different key generally cannot update an installation signed with the original developer key.
- APK signing and verification are performed locally. Imported keystore copies are stored in the app cache for the current session; keep the original keystore and passwords backed up securely.

### v0.7.0 verification status

Source-level implementation and unit tests are included. A successful Android Gradle build, runtime signing test, resource replacement test on a physical device, and install test have not yet been claimed. Run **DroidForge Android Build** in GitHub Actions, then test with an APK you own or are authorised to modify.
