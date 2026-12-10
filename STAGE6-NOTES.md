# DroidForge Stage 6 — DEX & Smali Engineering

Version: 0.6.0
Application ID: com.droidforge
Minimum Android: API 26
Build target: JDK 17 / Android SDK 35 / Gradle 8.9

## Implemented in this source update

- DEX filter in the project file manager.
- Open `.dex` files from the decoded project to launch DEX Engineering.
- Multi-DEX discovery (`classes.dex`, `classes2.dex`, etc.) with hidden workspace directories excluded.
- DEX header validation and header metadata display.
- DEX disassembly to Smali using Google smali/baksmali 3.0.10.
- Sequential disassembly of all DEX files found in a project.
- Smali output search and file browsing.
- Open Smali files in the existing ProfessionalEditorScreen.
- Assemble a Smali output directory into a new DEX under `dex-output/`.
- Disassembled Smali projects are indexed from their local metadata marker after app restarts.\n- Original DEX files are never overwritten.
- DEX parsing, disassembly, assembly and file indexing run on background IO dispatchers.
- Safety limits: 512 MB per input DEX, 100,000 Smali files and 1 GB total Smali source bytes.

## Engine integration

The app depends on:
- `com.android.tools.smali:smali-baksmali:3.0.10`
- `com.android.tools.smali:smali:3.0.10`

The engine adapter uses reflection around the public API to isolate the app from small API signature changes between library versions. If a library API is unavailable at runtime, DroidForge shows an error instead of crashing the application.

## Known boundaries

- This stage provides DEX ↔ Smali, not Java-like decompilation.
- Method/string cross-reference search, CFG visualisation, deodexing, APK repackaging, zip alignment and signing are not included yet.
- DEX outputs are generated separately; they are not inserted into the original APK.
- The full Android Gradle build and on-device DEX round-trip tests must be run through GitHub Actions and on a device.
- Only analyse applications you own or are authorised to inspect.

## Developer

Sheheran Nazar — Sri Lankan Android Developer
Facebook: https://www.facebook.com/share/1EP5SnaXpD/
WhatsApp: https://wa.me/94717071807
