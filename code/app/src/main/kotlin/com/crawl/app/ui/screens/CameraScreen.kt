package com.crawl.app.ui.screens

import android.Manifest
import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.crawl.app.ui.state.CameraViewModel
import java.io.File

import android.widget.Toast

@Composable
fun CameraScreen(
    crawlId: String? = null,
    onBack: () -> Unit = {},
    onSaveMemoryPhoto: (tempUri: Uri, onComplete: (Boolean) -> Unit) -> Unit = { _, done -> done(true) },
    cameraViewModel: CameraViewModel = viewModel()
) {
    var hasCameraPermission by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
    }

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (hasCameraPermission) {
        CameraPreviewContent(
            crawlId = crawlId,
            onBack = onBack,
            onSaveMemoryPhoto = onSaveMemoryPhoto,
            cameraViewModel = cameraViewModel
        )
    } else {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Camera permission is required to use this feature.")
        }
    }
}

// Camera capture and log logic generated with assistance from Gemini.
@Composable
fun CameraPreviewContent(
    crawlId: String? = null,
    onBack: () -> Unit = {},
    onSaveMemoryPhoto: (tempUri: Uri, onComplete: (Boolean) -> Unit) -> Unit = { _, done -> done(true) },
    cameraViewModel: CameraViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember(context) { ContextCompat.getMainExecutor(context) }
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    var imageCapture: ImageCapture? by remember { mutableStateOf(null) }
    var capturedUri by remember { mutableStateOf<Uri?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var isSavingMemory by remember { mutableStateOf(false) }

    val isMemoryMode = !crawlId.isNullOrBlank()

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }
            },
            update = { previewView ->
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val capture = ImageCapture.Builder().build()
                imageCapture = capture
                val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        capture
                    )
                } catch (exc: Exception) {
                    Log.e("CameraScreen", "Use case binding failed", exc)
                }
            }
        )

        // Top Back Button
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .padding(top = 40.dp, start = 16.dp)
                .align(Alignment.TopStart)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
            }
        }

        // Bottom Capture Button
        Button(
            onClick = {
                // picture taking logic
                val capture = imageCapture ?: return@Button
                if (isCapturing) return@Button

                val photoFile = File(
                    context.cacheDir,
                    "crawl_photo_${System.currentTimeMillis()}.jpg"
                )
                val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
                isCapturing = true

                capture.takePicture(
                    outputOptions,
                    executor,
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            isCapturing = false
                            capturedUri = Uri.fromFile(photoFile)
                        }

                        override fun onError(exception: ImageCaptureException) {
                            isCapturing = false
                            Log.e("CameraScreen", "Photo capture failed: ${exception.message}", exception)
                        }
                    }
                )
            },
            enabled = !isCapturing,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(32.dp)
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Capturing...")
            } else {
                Text("Capture Photo")
            }
        }

        // Photo Preview Dialog Popup
        if (capturedUri != null) {
            var caption by remember { mutableStateOf("Captured on Crawl 🍻") }
            AlertDialog(
                onDismissRequest = {
                    if (!isSavingMemory) {
                        capturedUri = null
                    }
                },
                title = { Text(if (isMemoryMode) "Save Crawl Memory" else "Photo Captured!") },
                text = {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        AsyncImage(
                            model = capturedUri,
                            contentDescription = "Captured photo",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                        if (!isMemoryMode) {
                            Spacer(modifier = Modifier.height(12.dp))
                            OutlinedTextField(
                                value = caption,
                                onValueChange = { caption = it },
                                label = { Text("Add a caption") },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        enabled = !isSavingMemory,
                        onClick = {
                            val uri = capturedUri ?: return@Button
                            if (isMemoryMode) {
                                isSavingMemory = true
                                onSaveMemoryPhoto(uri) { success ->
                                    isSavingMemory = false
                                    if (success) {
                                        capturedUri = null
                                        onBack()
                                    } else {
                                        Toast.makeText(context, "Failed to save photo memory. Please try again.", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } else {
                                cameraViewModel.addPhotoPost(uri.toString(), caption)
                                capturedUri = null
                                onBack()
                            }
                        }
                    ) {
                        if (isSavingMemory) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Saving...")
                        } else {
                            Text(if (isMemoryMode) "Add to Crawl Memory" else "Post to Feed")
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        enabled = !isSavingMemory,
                        onClick = { capturedUri = null }
                    ) {
                        Text("Retake")
                    }
                }
            )
        }
    }
}
