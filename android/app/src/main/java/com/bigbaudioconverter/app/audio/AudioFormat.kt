package com.bigbaudioconverter.app.audio

data class AudioFormat(
    val title: String,
    val encoder: String,
    val muxer: String,
    val extension: String,
    val mimeType: String,
    val bitrate: Int = 0
)

fun availableFormats(encoderNames: Set<String>): List<AudioFormat> = buildList {
    if ("flac" in encoderNames) add(AudioFormat("FLAC", "flac", "flac", "flac", "audio/flac"))
    if ("aac" in encoderNames) add(AudioFormat("AAC (M4A)", "aac", "ipod", "m4a", "audio/mp4", 192_000))
    if ("pcm_s16le" in encoderNames) add(AudioFormat("WAV · 16-bit", "pcm_s16le", "wav", "wav", "audio/wav"))
    if ("pcm_s24le" in encoderNames) add(AudioFormat("WAV · 24-bit", "pcm_s24le", "wav", "wav", "audio/wav"))
}
