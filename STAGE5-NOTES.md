# DroidForge Stage 5 — Workspace-first UI (v0.5.0)

## What changed
- Replaced the card-based landing page with the project file manager as the startup screen.
- Added a branded Compose splash screen retaining the DroidForge dark/neon-green identity.
- Added an Open APK action in the file manager toolbar and home workspace panel.
- Added Import File from the home workspace panel. Imported APKs can be tapped in the file list to decode them.
- Existing decoded projects remain visible because the project library uses the existing `filesDir/decoded-apks` location.
- The app can open APKs selected from Android's Storage Access Framework or APK files already imported into the private project library.
- Added safe display-name lookup for `file://` APK inputs.
- Avoids recursive project-size scanning on the home screen; only immediate library entries are counted at startup.

## Existing functionality retained
- APK metadata inspection and binary XML decoding.
- APK extraction into app-private storage.
- File manager search, filters, sorting, bookmarks, recent files, import/export, copy/cut/paste, rename, delete and file properties.
- Multi-tab editor, syntax colouring, search/replace, undo/redo and save workflow.
- Performance safeguards from v0.4.1.

## Build
Use GitHub Actions workflow `DroidForge Android Build`. App version is 0.5.0 (versionCode 6).

## Verification status
Source package prepared. Run the repository's Android Gradle build and test on a physical Android device. No successful build or device test is claimed until GitHub Actions and on-device testing confirm it.
