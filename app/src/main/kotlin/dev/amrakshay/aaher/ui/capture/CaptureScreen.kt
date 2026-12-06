package dev.amrakshay.aaher.ui.capture

import android.content.Context
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.amrakshay.aaher.data.EntryKind
import dev.amrakshay.aaher.data.PhotoAnalysis
import dev.amrakshay.aaher.data.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

private val Marigold = Color(0xFFE8A317)
private val Keep = Color(0xFF2E7D4F)

@Composable
fun CaptureScreen(
    viewModel: CaptureViewModel,
    photos: PhotoStore,
    onDone: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Bound once, here, and never rebound between shots — not even while the
    // review screen is up, so Retake returns to a live viewfinder instantly.
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    // The shutter is dead until CameraX has actually bound: a tap in the second
    // before that threw "Not bound to a valid Camera" and lost the envelope.
    var cameraReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val provider = context.cameraProvider()
        val preview = Preview.Builder().build()
            .also { it.surfaceProvider = previewView.surfaceProvider }
        provider.unbindAll()
        provider.bindToLifecycle(
            lifecycleOwner,
            androidx.camera.core.CameraSelector.DEFAULT_BACK_CAMERA,
            preview,
            imageCapture,
        )
        cameraReady = true
    }

    LaunchedEffect(state.finished) {
        if (state.finished) onDone()
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        val stage = state.stage
        if (stage is CaptureStage.Review) {
            ReviewOverlay(
                number = state.nextNumber,
                suspectBlurry = stage.suspectBlurry,
                isCash = stage.kind == EntryKind.CASH,
                isRetake = state.isRetake,
                onKeep = viewModel::onKeep,
                onRetake = viewModel::onRetake,
                onCancel = viewModel::onCancel,
            )
        } else {
            ViewfinderOverlay(
                state = state,
                cameraReady = cameraReady,
                onShutter = {
                    if (viewModel.onShutterPressed()) {
                        takePhoto(photos, imageCapture, viewModel)
                    }
                },
                onCash = {
                    if (viewModel.onCashPressed()) {
                        takePhoto(photos, imageCapture, viewModel)
                    }
                },
                onUndo = viewModel::onUndo,
                onBack = onDone,
            )
        }

        state.error?.let { message ->
            Text(
                message,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 90.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xCCB3261E))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun ViewfinderOverlay(
    state: CaptureUiState,
    cameraReady: Boolean,
    onShutter: () -> Unit,
    onCash: () -> Unit,
    onUndo: () -> Unit,
    onBack: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        // A white envelope in daylight makes white-on-nothing unreadable. The
        // controls get their own gradient so they stay legible whatever the
        // camera is pointed at, without dimming the envelope itself.
        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xB3000000)),
                    ),
                ),
        )

        Row(
            Modifier.fillMaxWidth().padding(16.dp).align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Pill("‹  ${state.function?.name ?: ""}", onClick = onBack)
            Pill("${state.keptCount} done")
        }

        Column(
            Modifier
                .align(Alignment.Center)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x8C000000))
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Deliberately dim and small: the number is written on the envelope
            // AFTER Keep, from the review screen. A prominent number here would
            // invite writing it before the shot is kept, and a Cancel would then
            // orphan a marked envelope.
            Text(
                if (state.isRetake) "RE-SHOOTING" else "NEXT NUMBER",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                state.nextNumber,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
            )
            state.justKept?.let {
                Text(
                    "saved $it",
                    color = Marigold,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A retake is about one envelope that already has its number. Cash
            // and Undo belong to the main loop and would only be mis-taps here.
            if (state.isRetake) {
                SideButton("✕", "Cancel\nkeep old", onBack)
            } else {
                SideButton("₹", "Cash\nno envelope", onCash, enabled = cameraReady && !state.isBusy)
            }
            Shutter(enabled = cameraReady && !state.isBusy, onClick = onShutter)
            if (!state.isRetake) {
                SideButton("↩", "Undo\nlast", onUndo, enabled = state.canUndo)
            } else {
                // Keeps the shutter centred without drawing a dead button the
                // operator would try to press.
                Spacer(Modifier.size(66.dp))
            }
        }
    }
}

@Composable
private fun ReviewOverlay(
    number: String,
    suspectBlurry: Boolean,
    isCash: Boolean,
    isRetake: Boolean,
    onKeep: () -> Unit,
    onRetake: () -> Unit,
    onCancel: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color(0xE6000000))) {
        Column(
            Modifier.align(Alignment.TopCenter).padding(top = 56.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                when {
                    isRetake -> "REPLACES THE PHOTO OF"
                    isCash -> "CASH — NO ENVELOPE"
                    else -> "WRITE THIS ON THE ENVELOPE"
                },
                color = Color.White.copy(alpha = 0.75f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                number,
                color = Color.White,
                fontSize = 56.sp,
                fontWeight = FontWeight.ExtraBold,
            )
            if (suspectBlurry) {
                Text(
                    "⚠  Looks blurry — retake?",
                    color = Color(0xFF4A3708),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(top = 18.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(Marigold)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                )
            }
        }

        Row(
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SideButton("⟳", "Retake\nsame number", onRetake)
            // Keep sits exactly where the shutter was, so the common path is two
            // taps in one place rather than a dialog.
            Box(
                Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(Keep)
                    .clickableNoRipple(onKeep),
                contentAlignment = Alignment.Center,
            ) {
                Text("✓", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
            }
            SideButton("✕", "Cancel\ndrop it", onCancel)
        }
    }
}

@Composable
private fun Shutter(enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(88.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 1f else 0.4f))
            .clickableNoRipple { if (enabled) onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(66.dp).clip(CircleShape).background(Marigold))
    }
}

@Composable
private fun SideButton(
    glyph: String,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Column(
        Modifier.size(width = 74.dp, height = 84.dp).clickableNoRipple { if (enabled) onClick() },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val alpha = if (enabled) 1f else 0.35f
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f * alpha)),
            contentAlignment = Alignment.Center,
        ) {
            Text(glyph, color = Color.White.copy(alpha = alpha), fontSize = 21.sp)
        }
        Text(
            label,
            color = Color.White.copy(alpha = 0.9f * alpha),
            fontSize = 10.sp,
            lineHeight = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun Pill(text: String, onClick: (() -> Unit)? = null) {
    Text(
        text,
        color = Color.White,
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(Color.Black.copy(alpha = 0.45f))
            .then(if (onClick != null) Modifier.clickableNoRipple(onClick) else Modifier)
            // 48dp is the smallest thing a hurried thumb hits reliably. It sits
            // in the top corner, away from where the hand rests on the shutter,
            // so a bigger target here does not mean more accidental exits.
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 14.dp, vertical = 14.dp),
    )
}

/**
 * No ripple: these controls are pressed fast and repeatedly in bright light, and
 * a ripple animation on a 88dp circle reads as lag rather than feedback.
 */
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier =
    this.clickable(interactionSource = null, indication = null, onClick = onClick)

/**
 * Takes the photo and reports back.
 *
 * The UI thread is not kept waiting: CameraX writes the file on its own
 * executor, and the blur check runs on IO before the review screen is told. The
 * whole path is a few hundred milliseconds, and the operator is about to spend
 * several seconds writing a number anyway.
 */
private fun takePhoto(
    photos: PhotoStore,
    imageCapture: ImageCapture,
    viewModel: CaptureViewModel,
) {
    val target = photos.newStagingFile(System.currentTimeMillis())
    val output = ImageCapture.OutputFileOptions.Builder(target).build()

    imageCapture.takePicture(
        output,
        // Not the main executor: onImageSaved decodes a thumbnail for the blur
        // check, and that must not land on the UI thread between two guests.
        analysisExecutor,
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(results: ImageCapture.OutputFileResults) {
                val sharpness = runCatching { PhotoAnalysis.sharpnessOf(target) }.getOrNull()
                viewModel.onPhotoTaken(target, sharpness)
            }

            override fun onError(exception: ImageCaptureException) {
                viewModel.onCaptureFailed(
                    exception.message ?: "The camera could not take that photo.",
                )
            }
        },
    )
}

/** One thread, shared by every capture: the work is short and strictly ordered. */
private val analysisExecutor: Executor = Executors.newSingleThreadExecutor()

private suspend fun Context.cameraProvider(): ProcessCameraProvider =
    withContext(Dispatchers.Main) {
        suspendCoroutine { cont ->
            val future = ProcessCameraProvider.getInstance(this@cameraProvider)
            future.addListener(
                { cont.resume(future.get()) },
                Executor { it.run() },
            )
        }
    }
