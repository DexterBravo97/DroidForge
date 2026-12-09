# DroidForge

**Android Engineering Toolkit — Decode. Edit. Rebuild.**

DroidForge is an Android-first, offline-oriented APK inspection and editing workspace. This repository contains the initial Android Studio project scaffold and GitHub Actions build pipeline.

> **Current status:** Stage 1 starter project. The current app provides the branded dashboard and APK file picker. APK decoding, resource/Smali editing, rebuilding, signing, and Zword integration are planned modules and are not implemented yet.

## Developer

**Sheheran Nazar**  
Sri Lankan Android Developer

Have an idea for an Android application? Contact me:

- Facebook: https://www.facebook.com/share/1EP5SnaXpD/
- WhatsApp: https://wa.me/94717071807 — +94 71 707 1807

## Technology

- Kotlin
- Jetpack Compose
- Android SDK (compile/target SDK 35; minimum SDK 26)
- Gradle 8.9 / Android Gradle Plugin 8.7.3
- GitHub Actions for automated debug APK builds

## Build locally

1. Install Android Studio with Android SDK 35 and JDK 17.
2. Open this folder in Android Studio.
3. Allow Gradle to sync and download dependencies.
4. Run the `app` configuration on an Android device/emulator, or run:

   ```bash
   gradle assembleDebug
   ```

5. Find the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Build with GitHub Actions

1. Create a GitHub repository named `DroidForge`.
2. Upload/push the contents of this project to the repository's `main` branch.
3. Open **Actions → DroidForge Android Build**.
4. Wait for the workflow to finish successfully.
5. Open the workflow run and download the `DroidForge-debug-<commit>` artifact.

The workflow also runs on pushes to `develop`, pull requests targeting `main`, and manual `workflow_dispatch` runs.

## Planned roadmap

- [ ] APK selection, metadata and safe workspace import
- [ ] APK decoding using a compatible, properly licensed Apktool-based engine
- [ ] Decoded file browser
- [ ] XML, JSON, text and Smali editor
- [ ] Resource replacement and manifest inspection/editing
- [ ] APK rebuild pipeline
- [ ] APK alignment, signing and signature verification
- [ ] Optional Zword-based binary analysis integration, subject to Android/NDK compatibility
- [ ] Automated tests and release builds

## Upstream projects and licensing

DroidForge does not bundle code or binaries from the following projects in this starter scaffold. Any future integration must be reviewed for compatibility and licensing before distribution.

- Zword: https://github.com/sai2fast/zword
- Apktool M updates: https://github.com/Maximoff/Apktool-M-updates
- Official Apktool: https://github.com/iBotPeaches/Apktool

The Apktool M updates repository is not the complete Apktool M application source. Do not redistribute Apktool M proprietary components or use them to create a derivative without the required permission. Prefer appropriately licensed upstream components and preserve their notices.

## License

No project-wide open-source licence has been selected yet. Add a licence before publishing or accepting third-party contributions. Third-party components retain their own licences and notices.

## Responsible use

Use DroidForge only with APKs you own or are authorised to inspect and modify. Respect copyright, software licences, privacy, and applicable laws. Modifying an APK can invalidate its original signature and may break updates, integrity checks, or app functionality.

## Project status

This is an early development scaffold, not yet a functional APK decompiler/recompiler. Features will be implemented incrementally and verified through the GitHub Actions build pipeline.
