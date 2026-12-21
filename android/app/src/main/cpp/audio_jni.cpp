#include <jni.h>
#include <algorithm>
#include <string>
#include <vector>
#include <cstring>

extern "C" {
#include <libavcodec/avcodec.h>
#include <libavformat/avformat.h>
#include <libavutil/channel_layout.h>
#include <libavutil/audio_fifo.h>
#include <libavutil/samplefmt.h>
#include <libavutil/error.h>
#include <libavutil/mathematics.h>
#include <libavutil/opt.h>
#include <libswresample/swresample.h>
}

static std::string errorText(int code) {
    char buffer[AV_ERROR_MAX_STRING_SIZE];
    av_strerror(code, buffer, sizeof(buffer));
    return std::string(buffer);
}

static bool cancelled(JNIEnv *env, jobject callback, jmethodID method) {
    return env->CallBooleanMethod(callback, method) == JNI_TRUE || env->ExceptionCheck();
}

static void reportProgress(JNIEnv *env, jobject callback, jmethodID method, int percent) {
    env->CallVoidMethod(callback, method, percent);
    if (env->ExceptionCheck()) env->ExceptionClear();
}

static int writePackets(AVFormatContext *output, AVCodecContext *encoder, AVStream *stream) {
    AVPacket *packet = av_packet_alloc();
    if (!packet) return AVERROR(ENOMEM);
    int result = 0;
    while ((result = avcodec_receive_packet(encoder, packet)) >= 0) {
        av_packet_rescale_ts(packet, encoder->time_base, stream->time_base);
        packet->stream_index = stream->index;
        result = av_interleaved_write_frame(output, packet);
        av_packet_unref(packet);
        if (result < 0) break;
    }
    av_packet_free(&packet);
    return result == AVERROR(EAGAIN) || result == AVERROR_EOF ? 0 : result;
}

static int encodeFrame(AVFormatContext *output, AVCodecContext *encoder, AVStream *stream, AVFrame *frame) {
    int result = avcodec_send_frame(encoder, frame);
    if (result < 0 && result != AVERROR_EOF) return result;
    return writePackets(output, encoder, stream);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_bigbaudioconverter_app_audio_NativeAudioEngine_nativeCapabilities(JNIEnv *env, jobject) {
    const char *names[] = {"flac", "aac", "pcm_s16le", "pcm_s24le"};
    std::string result;
    for (const char *name : names) {
        if (avcodec_find_encoder_by_name(name)) {
            if (!result.empty()) result.push_back('\n');
            result += name;
        }
    }
    return env->NewStringUTF(result.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_bigbaudioconverter_app_audio_NativeAudioEngine_nativeConvert(
        JNIEnv *env, jobject, jstring inputPath, jstring outputPath, jstring encoderName,
        jstring muxerName, jint bitrate, jobject callback) {
    const char *inputChars = env->GetStringUTFChars(inputPath, nullptr);
    const char *outputChars = env->GetStringUTFChars(outputPath, nullptr);
    const char *encoderChars = env->GetStringUTFChars(encoderName, nullptr);
    const char *muxerChars = env->GetStringUTFChars(muxerName, nullptr);
    const AVCodec *decoder = nullptr;
    AVFormatContext *input = nullptr;
    AVFormatContext *output = nullptr;
    AVCodecContext *decoderContext = nullptr;
    AVCodecContext *encoderContext = nullptr;
    SwrContext *resampler = nullptr;
    AVAudioFifo *fifo = nullptr;
    AVPacket *packet = nullptr;
    AVFrame *decoded = nullptr;
    AVFrame *converted = nullptr;
    AVStream *audioStream = nullptr;
    AVStream *outputStream = nullptr;
    std::string failure;
    int audioIndex = -1;

    jclass callbackClass = env->GetObjectClass(callback);
    jmethodID progressMethod = env->GetMethodID(callbackClass, "onProgress", "(I)V");
    jmethodID cancelMethod = env->GetMethodID(callbackClass, "isCancelled", "()Z");

    int status = avformat_open_input(&input, inputChars, nullptr, nullptr);
    if (status < 0) failure = "Could not open the selected audio file: " + errorText(status);
    if (failure.empty()) {
        status = avformat_find_stream_info(input, nullptr);
        if (status < 0) failure = "Could not read audio information: " + errorText(status);
    }
    if (failure.empty()) {
        for (unsigned int i = 0; i < input->nb_streams; ++i) {
            if (input->streams[i]->codecpar->codec_type == AVMEDIA_TYPE_AUDIO) { audioIndex = (int)i; break; }
        }
        if (audioIndex < 0) failure = "No audio stream was found in this file.";
    }
    if (failure.empty()) {
        audioStream = input->streams[audioIndex];
        decoder = avcodec_find_decoder(audioStream->codecpar->codec_id);
        if (!decoder) failure = "This input codec is not included in the native engine.";
    }
    if (failure.empty()) {
        decoderContext = avcodec_alloc_context3(decoder);
        status = decoderContext ? avcodec_parameters_to_context(decoderContext, audioStream->codecpar) : AVERROR(ENOMEM);
        if (status >= 0) status = avcodec_open2(decoderContext, decoder, nullptr);
        if (status < 0) failure = "Could not initialize the audio decoder: " + errorText(status);
    }
    if (failure.empty()) {
        status = avformat_alloc_output_context2(&output, nullptr, muxerChars, outputChars);
        if (status < 0 || !output) failure = "Could not create the requested output container.";
    }
    const AVCodec *encoder = failure.empty() ? avcodec_find_encoder_by_name(encoderChars) : nullptr;
    if (failure.empty() && !encoder) failure = "The requested encoder is not included in this native build.";
    if (failure.empty()) {
        outputStream = avformat_new_stream(output, nullptr);
        encoderContext = avcodec_alloc_context3(encoder);
        if (!outputStream || !encoderContext) failure = "Not enough memory to start conversion.";
    }
    if (failure.empty()) {
        int rate = decoderContext->sample_rate > 0 ? decoderContext->sample_rate : 44100;
        encoderContext->sample_rate = rate;
        const void *supported = nullptr;
        int supportedCount = 0;
        if (avcodec_get_supported_config(encoderContext, encoder, AV_CODEC_CONFIG_SAMPLE_RATE, 0,
                                         &supported, &supportedCount) >= 0 && supported && supportedCount > 0) {
            const auto *rates = static_cast<const int *>(supported);
            int bestRate = rates[0];
            for (int i = 1; i < supportedCount; ++i)
                if (std::abs(rates[i] - rate) < std::abs(bestRate - rate)) bestRate = rates[i];
            encoderContext->sample_rate = bestRate;
        }
        if (decoderContext->ch_layout.nb_channels > 0)
            av_channel_layout_copy(&encoderContext->ch_layout, &decoderContext->ch_layout);
        else
            av_channel_layout_default(&encoderContext->ch_layout, 2);
        supported = nullptr;
        supportedCount = 0;
        if (avcodec_get_supported_config(encoderContext, encoder, AV_CODEC_CONFIG_SAMPLE_FORMAT, 0,
                                         &supported, &supportedCount) >= 0 && supported && supportedCount > 0)
            encoderContext->sample_fmt = static_cast<const AVSampleFormat *>(supported)[0];
        else
            encoderContext->sample_fmt = AV_SAMPLE_FMT_FLTP;
        encoderContext->bit_rate = bitrate > 0 ? bitrate : 192000;
        encoderContext->time_base = AVRational{1, encoderContext->sample_rate};
        if (output->oformat->flags & AVFMT_GLOBALHEADER) encoderContext->flags |= AV_CODEC_FLAG_GLOBAL_HEADER;
        status = avcodec_open2(encoderContext, encoder, nullptr);
        if (status < 0) failure = "Could not initialize the selected encoder: " + errorText(status);
    }
    if (failure.empty()) {
        status = avcodec_parameters_from_context(outputStream->codecpar, encoderContext);
        outputStream->time_base = encoderContext->time_base;
        av_dict_copy(&output->metadata, input->metadata, 0);
        av_dict_copy(&outputStream->metadata, audioStream->metadata, 0);
        if (status < 0) failure = "Could not configure the output stream: " + errorText(status);
    }
    if (failure.empty() && !(output->oformat->flags & AVFMT_NOFILE)) {
        status = avio_open(&output->pb, outputChars, AVIO_FLAG_WRITE);
        if (status < 0) failure = "Could not open the temporary output file: " + errorText(status);
    }
    if (failure.empty()) {
        status = avformat_write_header(output, nullptr);
        if (status < 0) failure = "Could not write the output header: " + errorText(status);
    }
    if (failure.empty()) {
        status = swr_alloc_set_opts2(&resampler, &encoderContext->ch_layout, encoderContext->sample_fmt,
                                     encoderContext->sample_rate, &decoderContext->ch_layout,
                                     decoderContext->sample_fmt, decoderContext->sample_rate, 0, nullptr);
        if (status >= 0) status = swr_init(resampler);
        if (status < 0) failure = "Could not prepare audio conversion: " + errorText(status);
    }
    if (failure.empty()) {
        packet = av_packet_alloc(); decoded = av_frame_alloc(); converted = av_frame_alloc();
        fifo = av_audio_fifo_alloc(encoderContext->sample_fmt, encoderContext->ch_layout.nb_channels,
                                   std::max(encoderContext->frame_size, 1024));
        if (!packet || !decoded || !converted || !fifo) failure = "Not enough memory to start conversion.";
    }

    int64_t nextPts = 0;
    int64_t duration = input && input->duration > 0 ? input->duration : 0;
    auto encodeQueued = [&](bool final) -> int {
        int result = 0;
        const int frameSize = encoderContext->frame_size;
        int available = av_audio_fifo_size(fifo);
        while (available > 0 && (frameSize <= 0 || available >= frameSize || final)) {
            int samples = frameSize > 0 ? std::min(available, frameSize) : available;
            int encodedSamples = samples;
            if (frameSize > 0 && samples < frameSize && !(encoderContext->codec->capabilities & AV_CODEC_CAP_SMALL_LAST_FRAME))
                encodedSamples = frameSize;
            AVFrame *frame = av_frame_alloc();
            if (!frame) return AVERROR(ENOMEM);
            frame->format = encoderContext->sample_fmt;
            frame->sample_rate = encoderContext->sample_rate;
            frame->nb_samples = encodedSamples;
            av_channel_layout_copy(&frame->ch_layout, &encoderContext->ch_layout);
            result = av_frame_get_buffer(frame, 0);
            if (result >= 0) result = av_audio_fifo_read(fifo, (void **)frame->extended_data, samples);
            if (result >= 0 && encodedSamples > samples)
                result = av_samples_set_silence(frame->extended_data, samples, encodedSamples - samples,
                                                encoderContext->ch_layout.nb_channels, encoderContext->sample_fmt);
            if (result < 0) { av_frame_free(&frame); return result; }
            frame->pts = nextPts;
            nextPts += encodedSamples;
            result = encodeFrame(output, encoderContext, outputStream, frame);
            av_frame_free(&frame);
            if (result < 0) return result;
            available = av_audio_fifo_size(fifo);
        }
        return 0;
    };

    auto convertDecoded = [&]() -> int {
        int result = 0;
        while ((result = avcodec_receive_frame(decoderContext, decoded)) >= 0) {
            int samples = (int)av_rescale_rnd(swr_get_delay(resampler, decoderContext->sample_rate) + decoded->nb_samples,
                                               encoderContext->sample_rate, decoderContext->sample_rate, AV_ROUND_UP);
            av_frame_unref(converted);
            converted->format = encoderContext->sample_fmt;
            converted->sample_rate = encoderContext->sample_rate;
            converted->nb_samples = samples;
            av_channel_layout_copy(&converted->ch_layout, &encoderContext->ch_layout);
            result = av_frame_get_buffer(converted, 0);
            if (result < 0) return result;
            result = swr_convert(resampler, converted->data, samples,
                                 (const uint8_t **)decoded->extended_data, decoded->nb_samples);
            if (result < 0) return result;
            converted->nb_samples = result;
            result = av_audio_fifo_realloc(fifo, av_audio_fifo_size(fifo) + result);
            if (result < 0) return result;
            result = av_audio_fifo_write(fifo, (void **)converted->extended_data, converted->nb_samples);
            if (result < 0) return result;
            result = encodeQueued(false);
            if (result < 0) return result;
            av_frame_unref(decoded);
        }
        return result == AVERROR(EAGAIN) || result == AVERROR_EOF ? 0 : result;
    };

    int readResult = 0;
    if (failure.empty()) {
        while ((readResult = av_read_frame(input, packet)) >= 0) {
            if (cancelled(env, callback, cancelMethod)) { failure = "Conversion cancelled."; av_packet_unref(packet); break; }
            if (packet->stream_index == audioIndex) {
                status = avcodec_send_packet(decoderContext, packet);
                if (status >= 0) status = convertDecoded();
                if (status < 0) { failure = "Audio processing failed: " + errorText(status); av_packet_unref(packet); break; }
                if (duration > 0 && packet->pts != AV_NOPTS_VALUE)
                    reportProgress(env, callback, progressMethod,
                                   std::clamp((int)(av_rescale_q(packet->pts, audioStream->time_base, AV_TIME_BASE_Q) * 100 / duration), 0, 99));
            }
            av_packet_unref(packet);
        }
    }
    if (failure.empty() && readResult != AVERROR_EOF && readResult < 0)
        failure = "Could not read the complete audio file: " + errorText(readResult);
    if (failure.empty()) {
        status = avcodec_send_packet(decoderContext, nullptr);
        if (status >= 0 || status == AVERROR_EOF) status = convertDecoded();
        if (status < 0) failure = "Could not finish decoding: " + errorText(status);
    }
    if (failure.empty()) {
        int pending = (int)swr_get_delay(resampler, encoderContext->sample_rate);
        while (pending > 0) {
            av_frame_unref(converted);
            converted->format = encoderContext->sample_fmt;
            converted->sample_rate = encoderContext->sample_rate;
            converted->nb_samples = pending;
            av_channel_layout_copy(&converted->ch_layout, &encoderContext->ch_layout);
            status = av_frame_get_buffer(converted, 0);
            if (status < 0) { failure = "Could not flush the audio resampler: " + errorText(status); break; }
            status = swr_convert(resampler, converted->data, pending, nullptr, 0);
            if (status < 0) { failure = "Could not flush the audio resampler: " + errorText(status); break; }
            if (status == 0) break;
            converted->nb_samples = status;
            status = av_audio_fifo_realloc(fifo, av_audio_fifo_size(fifo) + status);
            if (status >= 0) status = av_audio_fifo_write(fifo, (void **)converted->extended_data, converted->nb_samples);
            if (status >= 0) status = encodeQueued(false);
            if (status < 0) { failure = "Could not encode the final audio samples: " + errorText(status); break; }
            pending = (int)swr_get_delay(resampler, encoderContext->sample_rate);
        }
    }
    if (failure.empty()) {
        status = encodeQueued(true);
        if (status < 0) failure = "Could not encode the final audio frame: " + errorText(status);
    }
    if (failure.empty()) {
        status = avcodec_send_frame(encoderContext, nullptr);
        if (status >= 0 || status == AVERROR_EOF) status = writePackets(output, encoderContext, outputStream);
        if (status < 0) failure = "Could not finish encoding: " + errorText(status);
    }
    if (failure.empty()) {
        status = av_write_trailer(output);
        if (status < 0) failure = "Could not finish the output file: " + errorText(status);
    }
    reportProgress(env, callback, progressMethod, failure.empty() ? 100 : 0);

    if (output && output->pb && !(output->oformat->flags & AVFMT_NOFILE)) avio_closep(&output->pb);
    if (converted) av_frame_free(&converted);
    if (decoded) av_frame_free(&decoded);
    if (packet) av_packet_free(&packet);
    if (fifo) av_audio_fifo_free(fifo);
    if (resampler) swr_free(&resampler);
    if (encoderContext) avcodec_free_context(&encoderContext);
    if (decoderContext) avcodec_free_context(&decoderContext);
    if (output) avformat_free_context(output);
    if (input) avformat_close_input(&input);
    env->ReleaseStringUTFChars(inputPath, inputChars);
    env->ReleaseStringUTFChars(outputPath, outputChars);
    env->ReleaseStringUTFChars(encoderName, encoderChars);
    env->ReleaseStringUTFChars(muxerName, muxerChars);
    return env->NewStringUTF(failure.c_str());
}
