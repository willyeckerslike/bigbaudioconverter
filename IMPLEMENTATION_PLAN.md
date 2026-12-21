# BigB Audio Converter implementation plan

## Current state

The repository currently contains a React/Vite browser application and a Capacitor Android wrapper. The Android target is not the Kotlin/Compose/native application described in the master specification. The browser project will remain available, but the Android target will be migrated to a native implementation.

## Milestones

1. **Native Android scaffold** — replace the Capacitor Android app with a Kotlin Gradle project, Compose entry point, API 29 minimum, pinned toolchain, ARM64 plus emulator ABI configuration, and an installable debug APK.
2. **Native engine foundation** — reproducible pinned FFmpeg source build using an LGPL-only configuration, JNI lifecycle and capability reporting, and license/source inventory. Advertise only codecs verified in the built engine.
3. **Single-file conversion** — SAF input/output, format and encoder configuration model, streaming native conversion, progress, cancellation, safe temporary output, and useful errors.
4. **Batch and folders** — recursive SAF traversal, filename templates, structure preservation, collision policies, and safe batch processing.
5. **Metadata** — source inspection, supported tag/artwork mapping, output verification, and explicit reporting for unsupported fields.
6. **Persistent processing** — Room queue/history, recoverable job state, user-initiated foreground processing and notification, cancellation, retry, and controlled concurrency.
7. **Music library** — user-selected folder indexing, Room catalogue, search, sorting, and audio property display.
8. **Encoding preferences** — validated format-specific controls, presets, DataStore preferences, and responsive settings UI.
9. **Reliability and performance** — automated real-file tests, interruption/storage tests, memory and large-file checks, and ARM64 device verification.
10. **Release** — CI build workflow, release documentation, externally supplied signing configuration, APK checksum generation, and licensing/source distribution materials.

## Initial implementation decisions

- Use a single native Android application module first; split the engine into a dedicated Gradle module once its build inputs and JNI boundary are stable.
- Use the Android Storage Access Framework and avoid broad storage/media permissions.
- Use CMake/NDK for JNI and a pinned, reproducible FFmpeg build. No prebuilt wrapper binaries or WebAssembly conversion path will be used in Android.
- Keep default queue concurrency at one.
- Do not claim production acceptance until real ARM64 device, native conversion, metadata, restart recovery, and release-signing criteria have been verified.

## Active implementation slice

The current native vertical slice adds SAF single-file selection, SAF output selection, a JNI engine built from pinned FFmpeg 9.1 source, compiled-encoder detection, and FLAC/AAC-M4A/WAV output. It streams through cache files rather than reading full audio into memory, reports packet-based progress, supports cancellation, preserves source files, and maps basic format metadata. Embedded artwork, multi-file queueing, and broader output codecs remain later work. This slice is not considered done until the native cloud build succeeds and real audio fixtures produce decodable outputs.

## Milestone status

- [ ] 1. Native Android scaffold (cloud debug APK built; native app features remain incomplete)
- [ ] 2. Native engine foundation (pinned FFmpeg 9.1 source cross-build and APK link pass in GitHub Actions for ARM64/x86_64; Android device runtime verification pending)
- [ ] 3. Single-file conversion (SAF path and JNI libav pipeline implemented; host real-audio smoke tests pass; Android device and SAF integration verification pending)
- [ ] 4. Batch and folders
- [ ] 5. Metadata
- [ ] 6. Persistent processing
- [ ] 7. Music library
- [ ] 8. Encoding preferences
- [ ] 9. Reliability and performance
- [ ] 10. Release
