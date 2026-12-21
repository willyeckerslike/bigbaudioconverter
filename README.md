# BigB Audio Converter

A local first audio conversion PWA built with React, Vite and FFmpeg.wasm. Conversion runs in the browser on the selected device; audio files are not uploaded. The default FFmpeg core is the single threaded `@ffmpeg/core` build, so SharedArrayBuffer and cross-origin isolation are not required for conversion. The dev and preview servers send COOP/COEP headers, which also enable cross origin isolation for future optional multithreaded builds.

## Install and run in Termux

```sh
pkg update
pkg install nodejs-lts
cd ~/Projects/BigB-Audio-Converter
npm install
npm run dev -- --host 0.0.0.0
```

Open the Vite URL on the device. For testing from another device on the same network, use the Termux device's LAN IP and Vite's printed port. Use HTTPS for production installation and browser APIs such as directory access. `npm run build` creates `dist/`; deploy the complete directory to a static HTTPS host. COOP and COEP must be set on production responses as shown in `vite.config.js` when using cross origin isolated features. The single threaded converter does not need them.

The first successful online visit downloads and caches the app shell and local FFmpeg JavaScript/WASM files through the PWA service worker. Open the app online once before relying on offline conversion. The WASM core is bundled locally at `public/ffmpeg` during build, never fetched from a third party at conversion time. Vite's development server does not run the production service worker.

## Formats and settings

Opus output uses the bundled `@audio/encode-opus` libopus WebAssembly encoder and its Ogg Opus muxer; Opus defaults to 192 kbps with VBR enabled. This avoids a known stack overflow in the published FFmpeg WASM core's `libopus` encoder. The app probes source tags with FFmpeg and writes supported Vorbis comments to Opus. The other formats use FFmpeg: `libmp3lame` for MP3, `libvorbis` for OGG Vorbis, native AAC in an M4A container, FLAC for lossless FLAC, and PCM encoders for WAV. FFmpeg metadata mapping and optional attached-picture mapping preserve supported tags/artwork for those targets. Metadata behavior varies by format.

The selected `@ffmpeg/core` build is the standard single threaded distribution. The upstream FFmpeg.wasm project traced a `libopus` WASM trap to insufficient C stack space and merged a 5 MB stack fix, but the published npm core still has the old build; this app avoids that encoder path. See the [upstream report](https://github.com/ffmpegwasm/ffmpeg.wasm/issues/591) and [stack-size fix](https://github.com/ffmpegwasm/ffmpeg.wasm/pull/824). Runtime FFmpeg encoder verification still runs before queue processing. Conversion errors are reported per file and do not stop later queue entries. This project does not claim that every metadata field is representable in every output format.

## Saving files

A chosen output directory uses the File System Access API when available and permission is granted. Other browsers use individual downloads. ZIP mode collects converted outputs and downloads one archive; ZIP contents preserve relative paths when the folder-structure option is on. ZIP mode holds converted output blobs until the archive is assembled, so for very large batches use a writable output folder or individual downloads to reduce peak memory. Browser sandbox rules do not allow ordinary downloads to create nested directories.

Folder selection uses `webkitdirectory` when available. Duplicate selections are ignored. Output path segments are sanitized before writing or zipping. Queue processing is sequential; cancellation is cooperative at the current file boundary so a conversion can finish and clean up its virtual files safely. Pause takes effect between files.


## Native Android application

The Android target is being migrated from the previous Capacitor wrapper to a native Kotlin and Jetpack Compose application. The native Gradle project uses pinned AGP/Kotlin/Compose versions, supports API 29 and later, and configures ARM64-v8a plus x86_64. Its current screen is only the app foundation; native FFmpeg conversion, file workflows, and production features have not yet been implemented.

Build with Android SDK Platform 36, Java 21, and a compatible Android NDK installed: from `android/`, run `./gradlew assembleDebug`. The debug APK will be written to `android/app/build/outputs/apk/debug/app-debug.apk`. Do not treat this scaffold APK as a usable converter.

This environment has Java 21 but no installed Android SDK. The Gradle build currently stops with `SDK location not found`; an APK has not been produced here. See [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) for the native migration milestones.

A GitHub Actions workflow is defined at `.github/workflows/android-debug-apk.yml`. After this project is pushed to GitHub, open **Actions → Android debug APK → Run workflow**. The run builds `app-debug.apk`, calculates its SHA-256 checksum, and uploads both as a 14-day artifact. Pushes and pull requests affecting `android/` also trigger the workflow. This is a debug build and is not a signed release APK. The native conversion path is still under verification; artwork preservation, batch queueing, full library, background processing, and several target encoders are not implemented yet.

## PWA installation

On Android Chromium, visit the deployed HTTPS address, open the browser menu, and choose **Install app** or **Add to Home screen**. The manifest provides a standalone display mode and responsive portrait/landscape layout. Other browsers can use the app as a website and receive individual downloads where their APIs differ.

## Troubleshooting

- **Engine did not load:** connect once while online, refresh, and confirm `/ffmpeg/ffmpeg-core.js` and `/ffmpeg/ffmpeg-core.wasm` load successfully. Rebuild if either asset is missing.
- **Offline engine unavailable:** offline startup works after the service worker has completed its first successful cache. Vite dev mode intentionally disables the service worker; use a production build and preview/deployment for offline checks.
- **Folder chooser missing:** the browser may not implement `showDirectoryPicker`, or the page may not be in a secure context. Browser downloads remain available.
- **Codec or damaged input error:** inspect Diagnostics. The queue marks only the affected file as failed; use Retry failed after resolving the input/settings issue.
- **Memory pressure:** process smaller batches, close other tabs, and avoid ZIP mode for large collections. Android browsers impose device-specific memory limits.
- **No download appeared:** check browser download prompts, storage permissions, and the browser's download list. File System Access API support varies by browser and Android version.

## Verification status

Verified in this environment: pinned dependencies install; `npm run build` succeeds and generates a service worker and manifest that precaches the app shell, dynamic Opus encoder chunk, icons, and 31 MB FFmpeg WASM core; the bundled WASM contains encoder registrations for libmp3lame, libopus, libvorbis, AAC, FLAC, and the requested PCM encoders. A Termux FFmpeg 9 command-line smoke test successfully generated and probed FLAC→Opus/MP3/M4A/WAV/OGG, MP3→Opus, WAV→FLAC, and Opus→FLAC. These conversions used the Termux FFmpeg binary, not the browser WASM core. The dedicated libopus-WASM path was exercised through the conversion utility with synthetic PCM and a mocked AudioContext; native ffprobe confirmed valid Ogg Opus output, bitrate settings, and tags. This does not test Firefox's actual MP3 decode path. No physical Android browser is available here, so Firefox playback decoding, PWA offline startup, folder/download interactions, home-screen install, and real-device memory behavior still need device testing.

Exact pinned dependency installation (equivalent to the checked-in `package.json`):

```sh
npm install --save-exact react@18.3.1 react-dom@18.3.1 @ffmpeg/ffmpeg@0.12.15 @ffmpeg/util@0.12.2 @ffmpeg/core@0.12.10 @audio/encode-opus@1.3.2 jszip@3.10.1
npm install --save-dev --save-exact vite@5.4.21 @vitejs/plugin-react@4.3.4 vite-plugin-pwa@0.21.1
```

## Native conversion status

The Android app copies selected SAF input to a temporary cache file and uses a JNI bridge to FFmpeg. Conversion runs offline on an I/O worker and writes to a temporary local output before copying to the user-selected SAF document. The original source is left untouched. The initial engine configuration contains native FLAC, AAC, and PCM encoders only; the UI queries the compiled engine before showing those outputs. Basic supported metadata is mapped, but embedded artwork is not preserved yet. See [docs/licenses/FFmpeg.md](docs/licenses/FFmpeg.md) for the pinned source and configuration.
