#!/usr/bin/env bash
set -euo pipefail

ABI="${1:?usage: build-ffmpeg-android.sh <arm64-v8a|x86_64>}"
ANDROID_NDK_HOME="${ANDROID_NDK_HOME:-${ANDROID_NDK_ROOT:-}}"
: "${ANDROID_NDK_HOME:?ANDROID_NDK_HOME must point to an installed Android NDK}"

EXTRA_CONFIG=()
case "$ABI" in
  arm64-v8a) ARCH=aarch64; CPU=armv8-a; TARGET=aarch64-linux-android29 ;;
  x86_64) ARCH=x86_64; CPU=x86-64; TARGET=x86_64-linux-android29; EXTRA_CONFIG+=(--disable-x86asm) ;;
  *) echo "Unsupported ABI: $ABI" >&2; exit 2 ;;
esac

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
BUILD_ROOT="$ROOT/android/.ffmpeg-build/$ABI"
SOURCE="$BUILD_ROOT/source"
PREFIX="$BUILD_ROOT/install"
TOOLCHAIN="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/linux-x86_64/bin"
mkdir -p "$BUILD_ROOT"

FFMPEG_COMMIT=74e4393595cf2b5857f0da925c4e0dd74ea306e5
if [[ ! -f "$SOURCE/configure" ]]; then
  mkdir -p "$SOURCE"
  curl --fail --location --retry 3 "https://github.com/FFmpeg/FFmpeg/archive/$FFMPEG_COMMIT.tar.gz" | tar -xz --strip-components=1 -C "$SOURCE"
fi

cd "$SOURCE"
./configure \
  --prefix="$PREFIX" \
  --target-os=android \
  --arch="$ARCH" \
  --cpu="$CPU" \
  --cc="$TOOLCHAIN/${TARGET}-clang" \
  --cxx="$TOOLCHAIN/${TARGET}-clang++" \
  --ar="$TOOLCHAIN/llvm-ar" \
  --nm="$TOOLCHAIN/llvm-nm" \
  --ranlib="$TOOLCHAIN/llvm-ranlib" \
  --strip="$TOOLCHAIN/llvm-strip" \
  --enable-cross-compile \
  --enable-pic \
  --disable-asm \
  --extra-cflags=-fPIC \
  --extra-ldflags=-fPIC \
  --disable-shared \
  --enable-static \
  --disable-gpl \
  --disable-nonfree \
  --disable-programs \
  --disable-doc \
  --disable-debug \
  --disable-network \
  --disable-autodetect \
  --disable-everything \
  --enable-avcodec \
  --enable-avformat \
  --enable-avutil \
  --enable-swresample \
  --enable-protocol=file \
  --enable-demuxer=flac,wav,aiff,mp3,mov,ogg,asf \
  --enable-muxer=flac,wav,ipod \
  --enable-decoder=flac,mp3float,aac,pcm_s16le,pcm_s24le,vorbis,wmav1,wmav2 \
  --enable-encoder=flac,aac,pcm_s16le,pcm_s24le \
  --enable-parser=aac,flac,mpegaudio,vorbis \
  "${EXTRA_CONFIG[@]}"

make -j2
make install
mkdir -p "$ROOT/android/app/src/main/cpp/prebuilt/$ABI"
cp "$PREFIX"/lib/*.a "$ROOT/android/app/src/main/cpp/prebuilt/$ABI/"
mkdir -p "$ROOT/android/app/src/main/cpp/prebuilt/$ABI/include"
cp -R "$PREFIX/include/." "$ROOT/android/app/src/main/cpp/prebuilt/$ABI/include/"
cp "$SOURCE/COPYING.LGPLv2.1" "$ROOT/android/app/src/main/cpp/prebuilt/$ABI/FFmpeg-LGPLv2.1.txt"
