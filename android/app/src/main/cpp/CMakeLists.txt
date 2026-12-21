cmake_minimum_required(VERSION 3.22.1)
project(bigb_audio_engine LANGUAGES C CXX)

set(FFMPEG_ROOT "${CMAKE_CURRENT_SOURCE_DIR}/prebuilt/${ANDROID_ABI}")
foreach(component avformat avcodec avutil swresample)
    if(NOT EXISTS "${FFMPEG_ROOT}/lib${component}.a")
        message(FATAL_ERROR "Missing ${FFMPEG_ROOT}/lib${component}.a; run scripts/build-ffmpeg-android.sh ${ANDROID_ABI}")
    endif()
endforeach()

add_library(bigb_audio SHARED audio_jni.cpp)
target_compile_features(bigb_audio PRIVATE cxx_std_17)
target_include_directories(bigb_audio PRIVATE "${FFMPEG_ROOT}/include")
find_library(log-lib log)
find_library(android-lib android)
find_library(z-lib z)
find_library(m-lib m)
target_link_libraries(bigb_audio PRIVATE
    "${FFMPEG_ROOT}/libavformat.a"
    "${FFMPEG_ROOT}/libavcodec.a"
    "${FFMPEG_ROOT}/libswresample.a"
    "${FFMPEG_ROOT}/libavutil.a"
    ${z-lib} ${m-lib} ${android-lib} ${log-lib} atomic dl
)
