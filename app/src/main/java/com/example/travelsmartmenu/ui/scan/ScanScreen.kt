package com.example.travelsmartmenu.ui.scan

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.travelsmartmenu.ui.AppViewModelProvider
import com.example.travelsmartmenu.ui.common.LocationBar
import com.example.travelsmartmenu.ui.common.t
import com.example.travelsmartmenu.ui.theme.Cream
import com.example.travelsmartmenu.ui.theme.DarkGreen

/** Fraction of the camera image read for text: the white frame on screen. */
private const val FRAME_WIDTH = 0.9f
private const val FRAME_HEIGHT = 0.7f

@Composable
fun ScanScreen(
    onResults: () -> Unit,
    onTypeName: () -> Unit,
    viewModel: ScanViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val location by viewModel.location.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val lastScan by viewModel.lastScan.collectAsStateWithLifecycle()

    var hasCamera by remember { mutableStateOf(context.granted(Manifest.permission.CAMERA)) }
    val imageCapture = remember {
        ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build()
    }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        hasCamera = result[Manifest.permission.CAMERA] == true || context.granted(Manifest.permission.CAMERA)
        viewModel.refreshLocation()
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.scan(uri)
    }

    LaunchedEffect(Unit) {
        val missing = listOf(
            Manifest.permission.CAMERA,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ).filterNot(context::granted)
        if (missing.isNotEmpty()) permissions.launch(missing.toTypedArray()) else viewModel.refreshLocation()
    }
    LaunchedEffect(Unit) { viewModel.done.collect { onResults() } }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCamera) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).also { previewView ->
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener({
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                            try {
                                provider.unbindAll()
                                provider.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture)
                            } catch (e: Exception) {
                                Log.e("ScanScreen", "Camera binding failed", e)
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
            Surface(
                color = Color.Transparent,
                border = BorderStroke(2.dp, Color.White.copy(alpha = 0.85f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(FRAME_WIDTH)
                    .fillMaxHeight(FRAME_HEIGHT * 0.8f),
            ) {}
        } else {
            Column(
                Modifier.fillMaxSize().background(Cream).padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    t("Allow the camera to scan menus, or pick a photo of a menu.",
                        "Permite camera pentru a scana meniuri sau alege o poză cu un meniu."),
                    color = DarkGreen, fontSize = 16.sp, textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { permissions.launch(arrayOf(Manifest.permission.CAMERA)) },
                    colors = ButtonDefaults.buttonColors(containerColor = DarkGreen),
                ) { Text(t("Allow camera", "Permite camera")) }
            }
        }

        // Top: GPS location (sensor) and the last scanned menu.
        Column(
            Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LocationBar(
                state = location,
                manualProvince = settings.manualProvince,
                regions = state.regions,
                dark = hasCamera,
                modifier = Modifier.clickable { viewModel.refreshLocation() },
            )
            lastScan?.let { last ->
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onResults) {
                    Icon(Icons.Default.History, contentDescription = null, tint = if (hasCamera) Color.White else DarkGreen)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        t("Last menu (${last.lines.size} dishes)", "Ultimul meniu (${last.lines.size} preparate)"),
                        color = if (hasCamera) Color.White else DarkGreen,
                    )
                }
            }
        }

        // Bottom controls.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.7f))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val message = when (state.message) {
                ScanMessage.NO_TEXT -> t("No dish names found. Get closer, hold steady, and keep the menu flat.",
                    "Nu am găsit preparate. Apropie-te, ține telefonul nemișcat și meniul drept.")
                ScanMessage.FAILED -> t("Could not read the photo. Please try again.", "Nu am putut citi poza. Încearcă din nou.")
                null -> t("Fit the dish names inside the frame", "Încadrează numele preparatelor")
            }
            Text(message, color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !state.processing,
                    border = BorderStroke(1.5.dp, Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).height(54.dp),
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text(t("Photo", "Poză"), color = Color.White, fontWeight = FontWeight.SemiBold)
                }
                if (hasCamera) {
                    Button(
                        onClick = { capture(context, imageCapture, viewModel) },
                        enabled = !state.processing,
                        colors = ButtonDefaults.buttonColors(containerColor = DarkGreen),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1.4f).height(54.dp),
                    ) {
                        if (state.processing) {
                            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t("Reading…", "Se citește…"), color = Color.White)
                        } else {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White)
                            Spacer(Modifier.width(6.dp))
                            Text(t("Scan menu", "Scanează"), color = Color.White, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            TextButton(onClick = onTypeName) {
                Icon(Icons.Default.Keyboard, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(t("Handwritten menu? Type or draw the name", "Meniu scris de mână? Scrie sau desenează numele"),
                    color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

private fun Context.granted(permission: String) =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

private fun capture(context: Context, imageCapture: ImageCapture, viewModel: ScanViewModel) {
    imageCapture.takePicture(
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageCapturedCallback() {
            override fun onCaptureSuccess(image: ImageProxy) {
                val bitmap = try {
                    image.toRotatedCroppedBitmap(FRAME_WIDTH, FRAME_HEIGHT)
                } finally {
                    image.close()
                }
                viewModel.scan(bitmap)
            }

            override fun onError(exception: ImageCaptureException) {
                Log.e("ScanScreen", "Photo capture failed", exception)
            }
        },
    )
}
