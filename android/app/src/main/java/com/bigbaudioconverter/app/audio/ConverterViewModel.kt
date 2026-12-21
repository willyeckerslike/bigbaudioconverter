package com.bigbaudioconverter.app.audio

import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

 data class ConverterState(
    val source: Uri? = null,
    val sourceName: String? = null,
    val output: Uri? = null,
    val outputName: String? = null,
    val format: AudioFormat? = null,
    val formats: List<AudioFormat> = emptyList(),
    val progress: Int = 0,
    val busy: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

class ConverterViewModel(application: Application) : AndroidViewModel(application) {
    private val _state = MutableStateFlow(ConverterState())
    val state: StateFlow<ConverterState> = _state.asStateFlow()
    private val cancellation = AtomicBoolean(false)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val encoders = runCatching { NativeAudioEngine.nativeCapabilities().lines().filter(String::isNotBlank).toSet() }
            val formats = encoders.getOrNull()?.let(::availableFormats).orEmpty()
            val error = encoders.exceptionOrNull()?.let { "Native audio engine could not load: ${it.message}" }
                ?: if (formats.isEmpty()) "No supported output encoders were found in the native engine." else null
            _state.value = _state.value.copy(formats = formats, format = formats.firstOrNull(), error = error)
        }
    }

    fun setSource(uri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        val displayName = queryDisplayName(resolver, uri) ?: "Selected audio"
        runCatching { resolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        _state.value = _state.value.copy(source = uri, sourceName = displayName, output = null, message = null, error = null)
    }

    fun setFormat(format: AudioFormat) {
        _state.value = _state.value.copy(format = format, output = null, message = null, error = null)
    }

    fun suggestedOutputName(): String {
        val state = _state.value
        val sourceBase = (state.sourceName ?: "converted_audio").substringBeforeLast('.', state.sourceName ?: "converted_audio")
        return "${sourceBase}.${state.format?.extension ?: "audio"}"
    }

    fun setOutput(uri: Uri?) {
        val name = uri?.let { queryDisplayName(getApplication<Application>().contentResolver, it) }
        _state.value = _state.value.copy(output = uri, outputName = name, message = null, error = null)
    }

    fun cancel() { cancellation.set(true) }

    fun convert() {
        val start = _state.value
        val source = start.source ?: return setError("Choose an audio file first.")
        val destination = start.output ?: return setError("Choose where to save the converted file.")
        val format = start.format ?: return setError("No output format is available.")
        cancellation.set(false)
        _state.value = start.copy(busy = true, progress = 0, error = null, message = null)
        viewModelScope.launch {
            var inputTemp: File? = null
            var outputTemp: File? = null
            try {
                withContext(Dispatchers.IO) {
                    val app = getApplication<Application>()
                    val resolver = app.contentResolver
                    inputTemp = File.createTempFile("bigb-input-", ".source", app.cacheDir)
                    outputTemp = File(app.cacheDir, "bigb-${System.nanoTime()}.${format.extension}")
                    copyUriToFile(resolver, source, inputTemp!!)
                    val inputPath = inputTemp!!.absolutePath
                    val outputPath = outputTemp!!.absolutePath
                    val failure = NativeAudioEngine.nativeConvert(
                        inputPath, outputPath, format.encoder, format.muxer, format.bitrate,
                        object : NativeAudioEngine.ProgressCallback {
                            override fun onProgress(percent: Int) {
                                _state.value = _state.value.copy(progress = percent.coerceIn(0, 100))
                            }
                            override fun isCancelled() = cancellation.get()
                        }
                    )
                    if (failure.isNotBlank()) throw ConversionException(failure)
                    if (!outputTemp!!.isFile || outputTemp!!.length() == 0L)
                        throw ConversionException("The native engine returned an empty output file.")
                    resolver.openOutputStream(destination, "wt")?.use { output ->
                        outputTemp!!.inputStream().use { input -> input.copyTo(output, DEFAULT_BUFFER_SIZE * 8) }
                    } ?: throw ConversionException("Could not open the selected output location for writing.")
                }
                _state.value = _state.value.copy(busy = false, progress = 100, message = "Conversion complete. Original file was kept.", error = null)
            } catch (e: Exception) {
                val message = if (cancellation.get()) "Conversion cancelled. The original file was kept." else e.message ?: "Conversion failed."
                _state.value = _state.value.copy(busy = false, progress = 0, error = message)
            } finally {
                inputTemp?.delete()
                outputTemp?.delete()
            }
        }
    }

    private fun setError(message: String) { _state.value = _state.value.copy(error = message, message = null) }

    private fun queryDisplayName(resolver: ContentResolver, uri: Uri): String? = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()

    private fun copyUriToFile(resolver: ContentResolver, uri: Uri, destination: File) {
        resolver.openInputStream(uri)?.use { input ->
            FileOutputStream(destination).use { output -> input.copyTo(output, DEFAULT_BUFFER_SIZE * 8) }
        } ?: throw ConversionException("Android could not read the selected source file.")
    }
}

private class ConversionException(message: String) : Exception(message)
