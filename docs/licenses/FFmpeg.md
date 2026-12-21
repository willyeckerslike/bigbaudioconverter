# FFmpeg source and license record

The native engine builds FFmpeg from the upstream source commit `74e4393595cf2b5857f0da925c4e0dd74ea306e5` (FFmpeg 9.1). The Android build script downloads that exact commit and builds static libraries for the Android ABI being packaged.

- Upstream project: https://ffmpeg.org/
- Pinned source commit: https://github.com/FFmpeg/FFmpeg/commit/74e4393595cf2b5857f0da925c4e0dd74ea306e5
- Build switches disable GPL, non-free, network protocols, shared libraries, FFmpeg command-line programs, and architecture-specific assembly for portable position-independent static linking.
- Enabled components are FFmpeg libraries `avcodec`, `avformat`, `avutil`, and `swresample`; file protocol; FLAC, WAV, AIFF, MP3, MOV, Ogg, and ASF input demuxers; FLAC, WAV, and iPod/M4A muxers; FLAC, MP3, AAC, PCM, Vorbis, and WMA decoders; FLAC, AAC, and PCM encoders.
- The initial configuration uses FFmpeg's native implementations only and enables no optional external codec libraries.
- FFmpeg is distributed under LGPL 2.1 or later for this configuration. The applicable license text is in the pinned FFmpeg source as `COPYING.LGPLv2.1`.

The initial Android app exposes only FLAC, AAC/M4A, and WAV encoders after querying the compiled native engine. This inventory must be revisited whenever configure flags or external libraries change. Before public release, distribute the corresponding FFmpeg source and build scripts as required by the applicable LGPL terms and complete a legal review of the actual binary and notices.
