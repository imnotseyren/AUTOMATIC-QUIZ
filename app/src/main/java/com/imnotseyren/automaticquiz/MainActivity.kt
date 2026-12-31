package com.imnotseyren.automaticquiz

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ChromeOverlaySetupScreen() }
    }
}

@Composable
private fun ChromeOverlaySetupScreen() {
    val context = LocalContext.current
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var usageAllowed by remember { mutableStateOf(hasUsageAccess(context)) }

    val overlaySettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        overlayAllowed = Settings.canDrawOverlays(context)
    }
    val usageSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        usageAllowed = hasUsageAccess(context)
    }

    MaterialTheme {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                Modifier.fillMaxSize().padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("AUTOMATIC QUIZ", style = MaterialTheme.typography.labelLarge)
                Text("Chrome practice overlay", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Enable the two Android permissions below. The floating controls are shown only while Google Chrome is the foreground app."
                )

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (overlayAllowed) "✓ Display over other apps enabled" else "1. Allow display over other apps")
                        Button(onClick = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            overlaySettings.launch(intent)
                        }) { Text("Open overlay permission") }
                    }
                }

                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(if (usageAllowed) "✓ Usage access enabled" else "2. Allow usage access")
                        Text("Usage access is used only to detect whether Chrome is currently open.")
                        Button(onClick = {
                            usageSettings.launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                        }) { Text("Open usage access settings") }
                    }
                }

                Button(
                    onClick = {
                        context.startActivity(Intent(context, BackendSettingsActivity::class.java))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Configure Gemini backend") }

                Button(
                    onClick = {
                        overlayAllowed = Settings.canDrawOverlays(context)
                        usageAllowed = hasUsageAccess(context)
                        if (!overlayAllowed || !usageAllowed) {
                            Toast.makeText(context, "Enable both permissions first.", Toast.LENGTH_LONG).show()
                        } else {
                            val serviceIntent = Intent(context, ChromeOverlayService::class.java)
                            try {
                                ContextCompat.startForegroundService(context, serviceIntent)
                                Toast.makeText(context, "Chrome overlay service started.", Toast.LENGTH_SHORT).show()
                            } catch (error: Exception) {
                                Toast.makeText(
                                    context,
                                    "Could not start overlay: " + (error.message ?: error.javaClass.simpleName),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Enable Chrome overlay") }

                Button(
                    onClick = {
                        context.stopService(Intent(context, ChromeOverlayService::class.java))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Stop overlay") }

                Spacer(Modifier.height(4.dp))
                Text(
                    "START requests Android screen-capture permission, captures one frame, and runs OCR on-device. If a Gemini backend is configured, only recognized question text and choices are sent for a suggested answer. The app never taps or submits answers for you."
                )
            }
        }
    }
}

private fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
    } else {
        @Suppress("DEPRECATION")
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName
        )
    }
    return mode == AppOpsManager.MODE_ALLOWED
}
