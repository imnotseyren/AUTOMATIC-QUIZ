package com.imnotseyren.automaticquiz

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BackendSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { BackendSettingsScreen() }
    }
}

@Composable
private fun BackendSettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(GeminiBackendClient.savedBaseUrl(context)) }
    var status by remember { mutableStateOf("Backend not tested") }
    var busy by remember { mutableStateOf(false) }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Gemini backend", style = MaterialTheme.typography.headlineMedium)
                Text("Paste the HTTPS URL of the deployed Cloudflare Worker. Never paste your Gemini API key here.")
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it; status = "Not tested" },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Backend URL") },
                    placeholder = { Text("https://your-worker.workers.dev") },
                    singleLine = true
                )
                Button(
                    enabled = !busy && url.startsWith("https://"),
                    onClick = {
                        busy = true
                        status = "Checking backend…"
                        scope.launch {
                            try {
                                val configured = withContext(Dispatchers.IO) {
                                    GeminiBackendClient.checkHealth(url)
                                }
                                GeminiBackendClient.saveBaseUrl(context, url)
                                status = if (configured) {
                                    "Connected. Gemini key is configured."
                                } else {
                                    "Worker is online, but its Gemini key is not configured."
                                }
                            } catch (error: Exception) {
                                status = error.message ?: "Backend check failed."
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text(if (busy) "Testing…" else "Save and test") }
                Text(status, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "This checks backend connectivity and key configuration. Screen capture and OCR run on-device; only extracted question text and choices are sent to the backend. Screenshots are never uploaded.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
