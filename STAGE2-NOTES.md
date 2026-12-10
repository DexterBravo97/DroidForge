# DroidForge Stage 2 notes

Implemented in this increment:

- APK archive import using Android's Storage Access Framework.
- APK package metadata, requested permissions and activity listing.
- Local APK ZIP extraction with path traversal and size safeguards.
- Binary Android XML decoding for `AndroidManifest.xml` and supported `res/**/*.xml` files.
- Preservation of original compiled XML in `.droidforge-original/`.
- Extracted file listing and text/XML preview.

Not implemented yet:

- `resources.arsc` symbolic resource-name resolution.
- DEX-to-Smali disassembly.
- Editing, resource replacement, rebuilding, zipalign or signing.

The decoded workspace is stored in the app's private internal files directory under `decoded-apks/`.
