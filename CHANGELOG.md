# Changelog

## Unreleased

- Recorded the native Android migration plan and project development rules.
- Replaced Android Gradle configuration with a pinned Kotlin and Jetpack Compose application scaffold targeting API 29+ and ARM64/x86_64.
- Added a native Compose entry screen and removed Android network permission.
- Android APK build remains unverified because this environment has no Android SDK; Gradle reports `SDK location not found`.
- Added a GitHub Actions debug APK build and artifact workflow with SHA-256 output.
- Published the native scaffold and workflow to the GitHub repository; hosted debug APK build passed on run 2.


## Unreleased — native conversion slice

- Added SAF single-file input and output selection, format selection, progress, and cancellation.
- Added a JNI FFmpeg engine build pinned to upstream FFmpeg 9.1, with GPL/non-free disabled and runtime output-encoder detection.
- Added initial FLAC, AAC/M4A, and 16/24-bit WAV output paths; embedded artwork and broader codecs remain unsupported.
- Added source-build and license inventory documentation.
- Verified C++ JNI source syntax and host real-audio conversion (FLAC, AAC/M4A, 16/24-bit WAV outputs; FLAC, MP3, Ogg Vorbis, WMA, AIFF, and M4A inputs). ffprobe confirmed output codec and duration.
- GitHub Actions run 15 cross-compiled FFmpeg 9.1 for ARM64/x86_64 and produced a debug APK. Real Android-device and SAF flow verification remain pending.
