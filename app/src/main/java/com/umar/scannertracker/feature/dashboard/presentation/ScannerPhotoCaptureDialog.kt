package com.umar.scannertracker.feature.dashboard.presentation

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.umar.scannertracker.ui.icon.HeroIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

private const val MAX_PHOTO_DIMENSION_PX = 1280
private val WATERMARK_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss 'UTC+7'", Locale.US)
        .withZone(ZoneOffset.ofHours(7))

private class CapturedScannerPhoto(
    val previewBitmap: Bitmap,
    val pngBytes: ByteArray
)

@Composable
fun ScannerPhotoCaptureDialog(
    action: ScannerAction,
    onPhotoConfirmed: (ByteArray) -> Unit,
    onTimestampRequested: suspend () -> String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val scope = rememberCoroutineScope()

    val isCheckout = action == ScannerAction.CheckOut
    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var canSwitchCamera by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var isCameraReady by remember { mutableStateOf(false) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var capturedPhoto by remember { mutableStateOf<CapturedScannerPhoto?>(null) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    DisposableEffect(lensFacing, previewView, lifecycleOwner, capturedPhoto == null) {
        if (capturedPhoto != null) {
            return@DisposableEffect onDispose { }
        }

        var disposed = false
        var boundProvider: ProcessCameraProvider? = null
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)

        cameraProviderFuture.addListener(
            {
                if (disposed) return@addListener
                runCatching {
                    val cameraProvider = cameraProviderFuture.get()
                    boundProvider = cameraProvider

                    val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
                    val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    canSwitchCamera = hasFront && hasBack

                    val selectedSelector = when {
                        lensFacing == CameraSelector.LENS_FACING_FRONT && hasFront ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        lensFacing == CameraSelector.LENS_FACING_BACK && hasBack ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        hasFront -> {
                            lensFacing = CameraSelector.LENS_FACING_FRONT
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        }
                        hasBack -> {
                            lensFacing = CameraSelector.LENS_FACING_BACK
                            CameraSelector.DEFAULT_BACK_CAMERA
                        }
                        else -> throw IllegalStateException("No camera available on this device.")
                    }

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build()

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        selectedSelector,
                        preview,
                        capture
                    )

                    imageCapture = capture
                    isCameraReady = true
                    cameraError = null
                }.onFailure { error ->
                    imageCapture = null
                    isCameraReady = false
                    cameraError = error.message ?: "Unable to start camera."
                }
            },
            mainExecutor
        )

        onDispose {
            disposed = true
            isCameraReady = false
            imageCapture = null
            boundProvider?.unbindAll()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            val photo = capturedPhoto
            if (photo == null) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    bitmap = photo.previewBitmap.asImageBitmap(),
                    contentDescription = if (isCheckout) "Captured checkout photo" else "Captured return photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Top bar
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = HeroIcons.ChevronLeft,
                        contentDescription = "Cancel",
                        tint = Color.White
                    )
                }
                Text(
                    text = if (isCheckout) "Checkout photo" else "Return photo",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                if (photo == null && canSwitchCamera) {
                    IconButton(
                        enabled = !isCapturing,
                        onClick = {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_FRONT) {
                                CameraSelector.LENS_FACING_BACK
                            } else {
                                CameraSelector.LENS_FACING_FRONT
                            }
                        }
                    ) {
                        Icon(
                            imageVector = HeroIcons.ArrowPath,
                            contentDescription = "Switch camera",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.6f))
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                cameraError?.let { error ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (photo == null) {
                    Text(
                        text = if (isCheckout) {
                            "A photo is required to check out this scanner."
                        } else {
                            "A photo is required to return this scanner."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )

                    val capture = imageCapture
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(4.dp, Color.White, CircleShape)
                            .clickable(
                                enabled = isCameraReady && capture != null && !isCapturing,
                                role = Role.Button,
                                onClick = {
                                    val activeCapture = imageCapture ?: return@clickable
                                    isCapturing = true
                                    cameraError = null
                                    val mirrorPhoto = lensFacing == CameraSelector.LENS_FACING_FRONT

                                    scope.launch {
                                        try {
                                            val trustedTimestamp = onTimestampRequested()
                                            activeCapture.takePicture(
                                                mainExecutor,
                                                object : ImageCapture.OnImageCapturedCallback() {
                                                    override fun onCaptureSuccess(image: ImageProxy) {
                                                        scope.launch {
                                                            val result = runCatching {
                                                                withContext(Dispatchers.Default) {
                                                                    image.use { proxy ->
                                                                        encodeCapturedPhoto(
                                                                            proxy,
                                                                            mirrorPhoto,
                                                                            trustedTimestamp
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            isCapturing = false
                                                            result
                                                                .onSuccess { capturedPhoto = it }
                                                                .onFailure {
                                                                    cameraError = it.message
                                                                        ?: "Failed to process photo."
                                                                }
                                                        }
                                                    }

                                                    override fun onError(exception: ImageCaptureException) {
                                                        isCapturing = false
                                                        cameraError = exception.message
                                                            ?: "Failed to capture photo."
                                                    }
                                                }
                                            )
                                        } catch (error: Exception) {
                                            isCapturing = false
                                            cameraError = error.message
                                                ?: "Could not get trusted server time."
                                        }
                                    }
                                }
                            )
                            .semantics {
                                contentDescription = "Take photo"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCapturing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(30.dp),
                                color = Color.White,
                                strokeWidth = 3.dp
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(CircleShape)
                                    .background(if (isCameraReady) Color.White else Color.White.copy(alpha = 0.4f))
                            )
                        }
                    }
                } else {
                    Text(
                        text = if (isCheckout) {
                            "Use this photo to complete checkout?"
                        } else {
                            "Use this photo to complete return?"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                cameraError = null
                                capturedPhoto = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Retake", color = Color.White)
                        }
                        Button(
                            onClick = { onPhotoConfirmed(photo.pngBytes) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Use photo")
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

private fun encodeCapturedPhoto(
    imageProxy: ImageProxy,
    mirrorHorizontally: Boolean,
    trustedTimestamp: String
): CapturedScannerPhoto {
    val sourceBitmap = imageProxy.toBitmap()
    val rotationDegrees = imageProxy.imageInfo.rotationDegrees.toFloat()

    val matrix = Matrix().apply {
        if (rotationDegrees != 0f) {
            postRotate(rotationDegrees)
        }
        if (mirrorHorizontally) {
            postScale(-1f, 1f)
        }
    }

    val transformed = if (!matrix.isIdentity) {
        Bitmap.createBitmap(sourceBitmap, 0, 0, sourceBitmap.width, sourceBitmap.height, matrix, true)
    } else {
        sourceBitmap
    }

    val maxDim = max(transformed.width, transformed.height)
    val finalBitmap = if (maxDim > MAX_PHOTO_DIMENSION_PX) {
        val scale = MAX_PHOTO_DIMENSION_PX.toFloat() / maxDim.toFloat()
        val targetWidth = (transformed.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (transformed.height * scale).toInt().coerceAtLeast(1)
        transformed.scale(targetWidth, targetHeight)
    } else {
        transformed
    }

    if (transformed !== sourceBitmap && transformed !== finalBitmap) {
        transformed.recycle()
    }
    if (sourceBitmap !== finalBitmap && sourceBitmap !== transformed) {
        sourceBitmap.recycle()
    }

    val watermarkedBitmap = drawTimestampWatermark(finalBitmap, trustedTimestamp)
    if (watermarkedBitmap !== finalBitmap) {
        finalBitmap.recycle()
    }

    val outputStream = ByteArrayOutputStream()
    watermarkedBitmap.compress(Bitmap.CompressFormat.PNG, 100, outputStream)
    val pngBytes = outputStream.toByteArray()
    Log.d(
        "ScannerTrackerApi",
        "Captured PNG photo: ${watermarkedBitmap.width}x${watermarkedBitmap.height}, ${pngBytes.size} bytes (mirrored=$mirrorHorizontally, rotation=$rotationDegrees)"
    )
    return CapturedScannerPhoto(
        previewBitmap = watermarkedBitmap,
        pngBytes = pngBytes
    )
}

private fun drawTimestampWatermark(source: Bitmap, trustedTimestamp: String): Bitmap {
    val result = if (source.isMutable) source else source.copy(Bitmap.Config.ARGB_8888, true)
    val timestamp = WATERMARK_FORMATTER.format(Instant.parse(trustedTimestamp))
    val canvas = android.graphics.Canvas(result)
    val minDimension = minOf(result.width, result.height).toFloat()
    val textSize = (minDimension * 0.036f).coerceIn(22f, 44f)
    val horizontalPadding = textSize * 0.6f
    val verticalPadding = textSize * 0.35f
    val margin = minDimension * 0.035f
    val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        this.textSize = textSize
        typeface = android.graphics.Typeface.create(
            android.graphics.Typeface.MONOSPACE,
            android.graphics.Typeface.BOLD
        )
    }
    val backgroundPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(150, 0, 0, 0)
    }
    val textWidth = textPaint.measureText(timestamp)
    val fontMetrics = textPaint.fontMetrics
    val textHeight = fontMetrics.descent - fontMetrics.ascent
    val right = result.width - margin
    val bottom = result.height - margin
    val left = right - textWidth - horizontalPadding * 2f
    val top = bottom - textHeight - verticalPadding * 2f
    val cornerRadius = textSize * 0.35f

    canvas.drawRoundRect(
        android.graphics.RectF(left, top, right, bottom),
        cornerRadius,
        cornerRadius,
        backgroundPaint
    )
    canvas.drawText(
        timestamp,
        left + horizontalPadding,
        top + verticalPadding - fontMetrics.ascent,
        textPaint
    )
    return result
}
