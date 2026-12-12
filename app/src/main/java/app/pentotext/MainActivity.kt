package app.pentotext

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Setup screen: permissions, battery, model download, and the button that opens the floating pad. */
class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF6965DB))) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFFFFFDF7)) { SetupScreen(resumeTick) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
    }

    private fun openOverlaySettings() {
        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
    }

    @SuppressLint("BatteryLife")
    private fun askBatteryExemption() {
        startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
    }

    private fun openAppInfo() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
    }

    @Composable
    private fun SetupScreen(tick: Int) {
        val scope = rememberCoroutineScope()
        var overlayOk by remember { mutableStateOf(false) }
        var notificationsOk by remember { mutableStateOf(false) }
        var batteryOk by remember { mutableStateOf(false) }
        var modelOk by remember { mutableStateOf<Boolean?>(null) }
        var downloading by remember { mutableStateOf(false) }
        var downloadError by remember { mutableStateOf<String?>(null) }
        var showLicence by remember { mutableStateOf(false) }

        val notificationPermission = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission(),
        ) { notificationsOk = it }

        LaunchedEffect(tick) {
            overlayOk = Settings.canDrawOverlays(this@MainActivity)
            notificationsOk = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            batteryOk = getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)
            modelOk = runCatching { Recognizer.isModelDownloaded() }.getOrDefault(false)
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Pen to Text", fontSize = 30.sp, fontFamily = Excalifont)
                Text("Download the handwriting model once. Then write in Excalidraw, or use the floating pad in other apps.")

                Step(
                    "1. Handwriting model (English)",
                    when {
                        downloading -> "Downloading, about 20 MB. Keep Wi-Fi on…"
                        downloadError != null -> "Download failed: $downloadError"
                        else -> "Downloaded once, then recognition works with no internet."
                    },
                    done = modelOk == true,
                ) {
                    Button(
                        enabled = !downloading,
                        onClick = {
                            downloading = true
                            downloadError = null
                            scope.launch {
                                try {
                                    Recognizer.downloadModel()
                                    modelOk = Recognizer.isModelDownloaded()
                                } catch (e: Exception) {
                                    downloadError = e.message ?: e.javaClass.simpleName
                                } finally {
                                    downloading = false
                                }
                            }
                        },
                    ) { Text("Download") }
                }

                Button(
                    enabled = modelOk == true,
                    onClick = { startActivity(Intent(this@MainActivity, ExcalidrawActivity::class.java)) },
                ) { Text("Write in Excalidraw", fontSize = 18.sp) }
                Text(
                    "Also on your home screen as \"Pen Excalidraw\". Write with the pencil tool, then tap Convert to text.",
                    color = Color.Gray,
                    fontSize = 14.sp,
                )

                Spacer(Modifier.padding(6.dp))
                Text("Floating pad for other apps", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("Only needed to write into notes, documents or chat.", color = Color(0xFF555555))

                Step(
                    "2. Display over other apps",
                    "Needed for the floating pad. On the next screen, turn on the switch for Pen to Text, then come back.",
                    done = overlayOk,
                ) { Button(onClick = ::openOverlaySettings) { Text("Open setting") } }

                Step(
                    "3. Notifications",
                    "Shows a small \"pad is running\" notification with Show pad, Hide pad and Quit buttons.",
                    done = notificationsOk,
                ) {
                    Button(onClick = { notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                        Text("Allow")
                    }
                }

                Step(
                    "4. Battery",
                    "Stops Android and ZUI from closing the pad in the background. Choose Allow. " +
                        "Then, in App info → Battery, choose Unrestricted if ZUI offers it. " +
                        "Also lock Pen to Text in Recents so \"Clear all\" doesn't close it.",
                    done = batteryOk,
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = ::askBatteryExemption) { Text("Allow") }
                        OutlinedButton(onClick = ::openAppInfo) { Text("App info") }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        enabled = overlayOk && modelOk == true,
                        onClick = {
                            PadService.show(this@MainActivity)
                            moveTaskToBack(true)
                        },
                    ) { Text("Open floating pad", fontSize = 18.sp) }
                    OutlinedButton(onClick = { PadService.stop(this@MainActivity) }) { Text("Close pad") }
                }
                if (!overlayOk || modelOk != true) {
                    Text("Finish steps 1 and 2 to open the pad.", color = Color.Gray, fontSize = 14.sp)
                }

                TextButton(onClick = ::openAppInfo) { Text("App info (battery and other ZUI settings)") }
                TextButton(onClick = { showLicence = true }) { Text("Excalifont font licence (SIL OFL 1.1)") }
            }
        }

        if (showLicence) {
            val licence = remember { assets.open("Excalifont-OFL.txt").bufferedReader().readText() }
            AlertDialog(
                onDismissRequest = { showLicence = false },
                confirmButton = { TextButton(onClick = { showLicence = false }) { Text("Close") } },
                title = { Text("Excalifont licence") },
                text = { Text(licence, fontSize = 12.sp, modifier = Modifier.verticalScroll(rememberScrollState())) },
            )
        }
    }

    @Composable
    private fun Step(title: String, body: String, done: Boolean, action: @Composable () -> Unit) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                Text(
                    if (done) "✓ Done" else "Not yet",
                    color = if (done) Color(0xFF2E7D32) else Color(0xFFB26A00),
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(body, fontSize = 14.sp, color = Color(0xFF555555))
            if (!done) action()
        }
    }
}
