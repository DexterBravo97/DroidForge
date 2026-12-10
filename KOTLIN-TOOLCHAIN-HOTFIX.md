# DroidForge v0.6.1 Kotlin toolchain hotfix

## Root cause

The build log shows that the project used Kotlin Gradle Plugin 2.0.21 while
Sora Editor 0.24.4 and the resolved Kotlin standard library were built with
Kotlin metadata 2.2.0 / Kotlin 2.2.21.

The Kotlin 2.0.21 compiler cannot read Kotlin 2.2 metadata. This caused
incompatible-metadata errors and an internal compiler exception reported
while analysing DeviceFileManagerScreen.kt:100.

## Change

Both Kotlin plugin declarations in the root build.gradle.kts are aligned to
2.2.21:

- org.jetbrains.kotlin.android
- org.jetbrains.kotlin.plugin.compose

Android Gradle Plugin remains 8.7.3 and the GitHub workflow remains on
Gradle 8.9. These versions are within the published compatibility ranges
for Kotlin Gradle Plugin 2.2.21.

No app feature source files were changed in this hotfix.

## Verification status

- Source ZIP integrity: checked.
- Kotlin plugin declarations: checked.
- Android Gradle build: must be verified by GitHub Actions.
- Device/editor behaviour: requires installation and on-device testing.
