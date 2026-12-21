package com.bigbaudioconverter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private val Charcoal = Color(0xFF121614)
private val MutedGreen = Color(0xFF8CAF98)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BigBTheme { ScaffoldScreen() } }
    }
}

@Composable
private fun BigBTheme(content: @Composable () -> Unit) { MaterialTheme(content = content) }

@Composable
private fun ScaffoldScreen() {
    Surface(modifier = Modifier.fillMaxSize(), color = Charcoal) {
        Column(
            modifier = Modifier.fillMaxSize().background(Charcoal).padding(horizontal = 24.dp, vertical = 36.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text("BIGB", color = MutedGreen, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("AUDIO CONVERTER", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(36.dp))
            Text("Native Android edition", color = MutedGreen, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Text(
                "The app foundation is ready. Conversion features will appear here as the native audio engine and file workflows are implemented.",
                color = Color(0xFFBBC4BE), style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}
