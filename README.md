# DroidForge v1.0.0

**Private APK Workspace — Decode. Edit. Rebuild. Sign.**

DroidForge is an offline-first Android APK engineering application built with Kotlin and Jetpack Compose.

## v1.0.0 — Branded APK Engineering & Decompile Options

### Launcher identity
- Added DroidForge adaptive and legacy launcher icons using the new green Android/toolkit artwork.
- The same brand artwork is used on the splash screen and private workspace header.

### Installed application browser
- Displays each installed app's actual launcher icon, app label, package name, version and split count.
- Keeps base and split APK extraction in app-private storage.

### Decompile options
- Added an APK decompilation options dialog before selecting or decoding an APK.
- Options include resource XML decoding, root `classes*.dex` disassembly, all nested `*.dex` disassembly, and `.nomedia` creation.
- Added a choice to decode standard Android XML resources or all XML entries in the APK.
- DEX disassembly runs on the background dispatcher and failures are recorded as project warnings.
- Original APK and original compiled XML remain preserved in the private project backup.

### Editor improvements
- Added literal, case-sensitive Find & Replace All to the Sora-based editor.
- Shows the number of matching occurrences before replacement.
- Keeps the existing large-file loading safeguards, background I/O, undo/redo and save backups.

### Resource engineering
- Added resource-path search and category filters.
- Added restore-original for resources previously replaced through DroidForge.
- Original resource backups remain in the private project workspace.

### APK build validation
- The builder validates the generated APK ZIP container before reporting success.
- Checks for a non-empty AndroidManifest.xml, duplicate entry names, unsafe paths and leaked DroidForge workspace data.
- Excludes editor backup and temporary files from APK output.
- Reports APK entry count, DEX count and manifest size.

### Signing and certificate inspection
- Retains JKS and PKCS12 signing with v1/v2/v3 signatures and apksig verification.
- Displays signer subject, issuer, serial number, validity dates and SHA-256 certificate fingerprint.
- Keystore copies are held in app-private cache and deleted when the signing screen is closed or the selected keystore is replaced.

### Important limitations
- Find & Replace is literal and case-sensitive; it is not a regex engine.
- Binary XML edits are not compiled back to AXML yet; the builder restores original compiled XML.
- resources.arsc is inspected and preserved, but full resource-table editing and AAPT2 linking are not implemented.
- The APK builder validates the archive container; it does not guarantee that every modified APK will install or run. Test on a device/emulator.

## v0.8.0 — Private APK Space

This release removes the general-purpose device file manager and the old landing page. After the branded splash screen, DroidForge opens directly into a private APK project space.

### Private project storage

- Decoded projects are stored in the app's internal `filesDir/decoded-apks` directory.
- The untouched original APK is retained under `.droidforge-original/source.apk`.
- Project metadata is stored privately alongside the original APK.
- Existing decoded projects are listed when the application starts.
- Projects can be opened or deleted from the private project list.
- Imported source APKs are copied into app-private storage during decoding.

### APK entry points

- Open an APK using Android's system document picker.
- Extract a base APK and available split APKs from installed applications.
- Decode an extracted APK directly into a private project.

### Project editing

- Browse files inside the selected decoded APK project.
- Edit supported text, XML and Smali files using the Sora-based editor.
- Open DEX files in the DEX engineering screen.
- Open the APK engineering and signing workspace.
- Import resource files into the selected private project through Android's document picker.

### Privacy and permissions

- General shared-storage browsing has been removed.
- `MANAGE_EXTERNAL_STORAGE`, `READ_EXTERNAL_STORAGE` and `WRITE_EXTERNAL_STORAGE` are not requested.
- The app uses Android's document picker for user-selected APKs and imported files.
- Decoded projects and extracted APKs are stored in app-private internal storage.
- `QUERY_ALL_PACKAGES` remains for the installed-app extraction feature. Distribution through Google Play requires compliance with package-visibility policy.

## Current engineering limitations

- Decoded XML editing is not yet compiled back into binary AXML.
- Resource table (`resources.arsc`) editing and AAPT2 resource linking are not implemented.
- APK rebuilding preserves original compiled XML and resource tables.
- DEX replacement is supported only when a matching assembled DEX output is present.
- APK signing and verification are provided through Android `apksig`; test signing and installation on target Android versions before production use.

## Build

Open the `DroidForge` directory in Android Studio or run:

```bash
./gradlew testDebugUnitTest assembleDebug
```

The GitHub Actions workflow at `.github/workflows/android-build.yml` builds the debug APK and runs unit tests.

## Credits

Built by **Sheheran Nazar — Sri Lankan Android Developer**.

Ideas for Android apps:
- Facebook: https://www.facebook.com/share/1EP5SnaXpD/
- WhatsApp: https://wa.me/94717071807
