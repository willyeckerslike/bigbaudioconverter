package com.bigbaudioconverter.app.audio

object NativeAudioEngine {
    init { System.loadLibrary("bigb_audio") }

    interface ProgressCallback {
        fun onProgress(percent: Int)
        fun isCancelled(): Boolean
    }

    external fun nativeCapabilities(): String
    external fun nativeConvert(
        inputPath: String,
        outputPath: String,
        encoderName: String,
        muxerName: String,
        bitrate: Int,
        callback: ProgressCallback
    ): String
}
