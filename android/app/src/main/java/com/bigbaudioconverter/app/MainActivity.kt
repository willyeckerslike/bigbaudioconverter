package com.bigbaudioconverter.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bigbaudioconverter.app.audio.AudioFormat
import com.bigbaudioconverter.app.audio.ConverterViewModel

private val Charcoal = Color(0xFF121614)
private val Panel = Color(0xFF1B211D)
private val MutedGreen = Color(0xFF8CAF98)

class MainActivity : ComponentActivity() {
    private val converterViewModel by viewModels<ConverterViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val openSource = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
                    uri?.let(converterViewModel::setSource)
                }
                val saveOutput = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/*")) { uri: Uri? ->
                    converterViewModel.setOutput(uri)
                }
                ConverterScreen(
                    model = converterViewModel,
                    onChooseSource = { openSource.launch(arrayOf("audio/*", "application/octet-stream")) },
                    onChooseOutput = { saveOutput.launch(converterViewModel.suggestedOutputName()) }
                )
            }
        }
    }
}

@Composable
private fun ConverterScreen(
    model: ConverterViewModel,
    onChooseSource: () -> Unit,
    onChooseOutput: () -> Unit
) {
    val state by model.state.collectAsState()
    Surface(modifier = Modifier.fillMaxSize(), color = Charcoal) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 30.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Text("BIGB", color = MutedGreen, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Text("AUDIO CONVERTER", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Text("Offline audio conversion", color = Color(0xFFBBC4BE), style = MaterialTheme.typography.bodyMedium)

            Column(
                modifier = Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("SOURCE", color = MutedGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(state.sourceName ?: "No audio file selected", color = Color.White, style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = onChooseSource, enabled = !state.busy) { Text("Choose audio file") }
            }

            Column(
                modifier = Modifier.fillMaxWidth().background(Panel, MaterialTheme.shapes.large).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("OUTPUT FORMAT", color = MutedGreen, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FormatPicker(state.formats, state.format, !state.busy, model::setFormat)
                Text("Only encoders present in the bundled native engine are shown.", color = Color(0xFF9FAAA2), style = MaterialTheme.typography.bodySmall)
            Text("Basic supported tags are mapped. Embedded artwork preservation is not implemented yet.", color = Color(0xFF9FAAA2), style = MaterialTheme.typography.bodySmall)
                OutlinedButton(onClick = onChooseOutput, enabled = !state.busy && state.format != null) {
                    Text(if (state.output == null) "Choose output file" else "Change output file")
                }
                state.outputName?.let { Text(it, color = Color.White, style = MaterialTheme.typography.bodyMedium) }
            }

            if (state.busy) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth())
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Converting · ${state.progress}%", color = Color.White)
                        TextButton(onClick = model::cancel) { Text("Cancel", color = MutedGreen) }
                    }
                }
            } else {
                Button(
                    onClick = model::convert,
                    enabled = state.source != null && state.output != null && state.format != null && state.error?.startsWith("Native audio engine") != true,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) { Text("Convert audio") }
            }

            state.message?.let { Text(it, color = MutedGreen, style = MaterialTheme.typography.bodyMedium) }
            state.error?.let { Text(it, color = Color(0xFFFF9C8F), style = MaterialTheme.typography.bodyMedium) }
            if (state.formats.isEmpty() && state.error == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = MutedGreen, modifier = Modifier.width(22.dp).height(22.dp))
                    Text("Loading native encoder capabilities…", color = Color(0xFFBBC4BE))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Your source file is kept. Conversion runs locally on this device.", color = Color(0xFF909A93), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FormatPicker(
    formats: List<AudioFormat>,
    selected: AudioFormat?,
    enabled: Boolean,
    onSelect: (AudioFormat) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        OutlinedButton(onClick = { expanded = true }, enabled = enabled && formats.isNotEmpty()) {
            Text(selected?.title ?: "No native formats available", color = Color.White)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            formats.forEach { format ->
                DropdownMenuItem(
                    text = { Text(format.title) },
                    onClick = { expanded = false; onSelect(format) }
                )
            }
        }
    }
}
