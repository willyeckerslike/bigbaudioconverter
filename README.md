# BigB Audio Converter — native Android scaffold

This repository contains the initial Kotlin and Jetpack Compose Android application scaffold for BigB Audio Converter. The app currently displays its native entry screen; conversion, JNI/FFmpeg, SAF file access, metadata, queue, and library functionality are not implemented yet.

## Android build

The Gradle project targets API 29+, compiles against Android API 36, and configures ARM64-v8a and x86_64. Versions are pinned in `android/build.gradle` and `android/app/build.gradle`.

The GitHub Actions workflow builds a debug APK on a hosted Android runner. Open **Actions → Android debug APK → Run workflow**. The APK and SHA-256 checksum are uploaded as a workflow artifact for 14 days. This debug APK is not a signed release.

## Project status

This is the first native scaffold milestone, not a usable audio converter. Native FFmpeg/JNI conversion and the remaining workflows still need to be implemented.
