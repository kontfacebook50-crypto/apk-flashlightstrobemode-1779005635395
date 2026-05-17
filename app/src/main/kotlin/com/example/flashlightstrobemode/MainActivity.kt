We need to write a Kotlin Jetpack Compose MainActivity with flashlight app strobe mode and brightness control. Need to keep only valid code, no explanation. Start with package line. Import statements only from androidx.* (no third-party). We need to control camera flashlight. In Android, we use CameraManager to toggle flashlight. Must handle permission? Need CAMERA? Actually flashlight requires camera permission? For torch mode, need android.permission.CAMERA or android.permission.FLASHLIGHT? There's FLAGE? Use android.permission.CAMERA? Or CAMERA? For API 23+. We'll request CAMERA permission. Also for brightness control, global brightness? Use Settings.System.update? Requires WRITE_SETTINGS. That is tricky. Might just simulate brightness control using a slider to adjust brightness scaling of image overlay? But brightness control usually brightness of flashlight cannot be changed; but we can adjust screen brightness? Yes, we can adjust screen brightness via WindowManager.LayoutParams. Could allow brightness slider for screen brightness. But the app's main goal is flashlight strobe mode, brightness maybe the flashlight brightness can't be changed easily; but we can set on/off pattern.

Implement Compose UI with a toggle button for flashlight; a slider for strobe interval; a button or slider for strobe (maybe toggle). Use CoroutineScope for toggling. When strobe enabled, we go into coroutine repeating toggle.

Also need to handle runtime permission.

Let's implement:

class MainActivity : ComponentActivity() {
    private lateinit var cameraManager: CameraManager
    private var cameraId: String = ""
    private var isFlashlightOn = false

    @ObsoleteApi // no? it's fine.

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraManager = getSystemService(Context.CAMERA_SERVICE) as CameraManager
        cameraId = cameraManager.cameraIdList.first { id -> cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) ?: false }
        setContent { AppContent() }
    }

    @Composable
    fun AppContent() {
        var isFlashOn by remember { mutableStateOf(false) }
        var isStrobe by remember { mutableStateOf(false) }
        var interval by remember { mutableStateOf(200f) } // ms
        var brightness by remember { mutableStateOf(1f) } // bias for screen brightness
        val scope = rememberCoroutineScope()

        // Handle strobe effect
        LaunchedEffect(isStrobe, interval, isFlashOn) {
            if (isStrobe) {
                while (isStrobe) {
                    toggleFlashlight(isFlashOn)
                    delay(interval.toLong())
                    toggleFlashlight(!isFlashOn)
                    delay(interval.toLong())
                    isFlashOn = !isFlashOn
                }
            }
        }

        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                //Flashlight toggle button
                Button(onClick = {
                    isFlashOn = !isFlashOn
                    toggleFlashlight(isFlashOn)
                }) {
                    Text(text = if (isFlashOn) "Flashlight Off" else "Flashlight On")
                }

                Spacer(modifier = Modifier.height(16.dp))

                Switch(
                    checked = isStrobe,
                    onCheckedChange = { checked ->
                        isStrobe = checked
                        if (!checked) {
                            toggleFlashlight(isFlashOn) // keep current state
                        }
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = MaterialTheme.colorScheme.primary)
                )
                Text("Strobe Mode")

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                Text("Strobe Interval: ${interval.toInt()} ms")
                Slider(
                    value = interval,
                    onValueChange = { interval = it },
                    valueRange = 50f..1000f,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Divider(modifier = Modifier.padding(vertical = 8.dp))

                Text("Screen Brightness")
                Slider(
                    value = brightness,
                    onValueChange = {
                        brightness = it
                        this@MainActivity.window.attributes = this@MainActivity.window.attributes.apply {
                            screenBrightness = brightness
                        }
                    },
                    valueRange = 0f..1f,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }

    private fun toggleFlashlight(enable: Boolean) {
        try {
            cameraManager.setTorchMode(cameraId, enable)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

Need imports:

import android.os.Bundle
import android.content.Context
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraCharacteristics
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.material3.*
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

However, using material3 requires androidx.compose.material3.*. Should add imports accordingly.

Need to request camera permission at runtime. Use launcher to request permission. In onCreate:

private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
    if (!isGranted) {
        // maybe show message
    }
}

On toggleFlashlight, we should check permission; if not granted, request.

Simplify: On first toggle, request permission if not already granted.

We can implement a function hasCameraPermission().

private fun hasCameraPermission() = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

Add permission check in toggleFlashlight:

if (!hasCameraPermission()) { permissionLauncher.launch(Manifest.permission.CAMERA); return }

But registerForActivityResult needs to be defined as property, not inside onCreate.

Implement:

private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
    // nothing
}

Now we implement.

Also to preserve state across recreation: use rememberSaveable maybe. But to keep simple, use remember.

Also the strobe coroutine: we started by LaunchedEffect(isStrobe, interval, isFlashOn). But we used input isFlashOn incorrectly; inside loop we toggle.

But we already have toggling logic when strobe is on. We can simply inside LaunchedEffect, check isStrobe. While isStrobe, toggle flash on and off with delay.

Simpler: Currently code does not ensure correct toggling.

Let's restructure:

LaunchedEffect(isStrobe, interval) {
    if (isStrobe) {
        while (isStrobe) {
            toggleFlashlight(true)
            delay(interval.toLong())
            toggleFlashlight(false)
            delay(interval.toLong())
        }
    }
}

This overrides current isFlashOn. Works.

But we still want ability to switch off via button. But if strobe on