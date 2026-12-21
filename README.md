# BigB Audio Converter — native Android application

BigB Audio Converter is a Kotlin and Jetpack Compose Android application. It uses a pinned FFmpeg 9.1 native build through a JNI bridge and the Android Storage Access Framework.

## Implemented

- Select one input file and output file through SAF.
- Convert on-device/offline to FLAC, AAC in M4A, or 16/24-bit WAV, based on runtime encoder detection.
- Show conversion progress and support cancellation.
- Keep the original input file.

The first version maps basic supported tags. Embedded artwork, batch queues, selected-folder library indexing, persistent background jobs, and other output codecs remain under development. The current app has not yet been verified on a physical Android device.

## Build

Open **Actions → Android debug APK** for the latest hosted build. The workflow cross-compiles pinned FFmpeg libraries for ARM64-v8a and x86_64, builds the debug APK, writes its SHA-256 checksum, and uploads both in a 14-day artifact.

Build configuration and FFmpeg licensing are recorded in [docs/licenses/FFmpeg.md](docs/licenses/FFmpeg.md). See [IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md) for remaining work.
