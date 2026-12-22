package com.example.feature.identify

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.core.data.NatureLensRepository
import com.example.core.data.SeedCatalog
import com.example.core.model.ConfidenceTier
import com.example.core.model.IdentificationOutcome
import com.example.core.model.IdentificationRecord
import com.example.core.model.Kingdom
import com.example.core.model.SafetyLevel
import com.example.core.ui.ConfidenceBadge
import com.example.core.ui.GroupedCard
import com.example.core.ui.HairlineDivider
import com.example.core.ui.SafetyBanner
import com.example.core.ui.ScientificSubtitle
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

sealed interface IdentifyUiState {
    data object Capturing : IdentifyUiState
    data object Analyzing : IdentifyUiState
    data class Result(
        val record: IdentificationRecord,
        val outcome: IdentificationOutcome
    ) : IdentifyUiState
    data class Error(val message: String) : IdentifyUiState
}

@Composable
fun IdentifyScreen(
    repository: NatureLensRepository,
    initialKingdom: Kingdom,
    launchGalleryImmediately: Boolean,
    onClose: () -> Unit,
    onOpenRecordDetails: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var selectedKingdom by remember { mutableStateOf(initialKingdom) }
    var uiState by remember { mutableStateOf<IdentifyUiState>(IdentifyUiState.Capturing) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionDeniedOnce by remember { mutableStateOf(false) }
    var torchEnabled by remember { mutableStateOf(false) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }

    fun analyzeUri(uri: Uri) {
        uiState = IdentifyUiState.Analyzing
        scope.launch {
            runCatching {
                repository.identifyFromUri(uri, selectedKingdom)
            }.onSuccess { (record, outcome) ->
                uiState = IdentifyUiState.Result(record, outcome)
            }.onFailure { err ->
                uiState = IdentifyUiState.Error(
                    err.message ?: "Unable to process this image. Please try another photo."
                )
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (!granted) permissionDeniedOnce = true
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            analyzeUri(uri)
        }
    }

    LaunchedEffect(launchGalleryImmediately) {
        if (launchGalleryImmediately) {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { boundCamera?.cameraControl?.enableTorch(false) }
        }
    }

    when (val state = uiState) {
        is IdentifyUiState.Capturing -> {
            if (!hasCameraPermission) {
                CameraPermissionScreen(
                    selectedKingdom = selectedKingdom,
                    onKingdomChange = { selectedKingdom = it },
                    deniedBefore = permissionDeniedOnce,
                    onGrantCamera = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenSettings = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                        )
                    },
                    onPickGallery = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onClose = onClose
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            val previewView = PreviewView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }
                            val providerFuture = ProcessCameraProvider.getInstance(ctx)
                            providerFuture.addListener({
                                runCatching {
                                    val provider = providerFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = previewView.surfaceProvider
                                    }
                                    val capture = ImageCapture.Builder()
                                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                        .build()
                                    imageCapture = capture
                                    provider.unbindAll()
                                    val camera = provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        capture
                                    )
                                    boundCamera = camera
                                }.onFailure {
                                    uiState = IdentifyUiState.Error("Camera could not start on this device. Use Photo Library instead.")
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        }
                    )

                    // Subtle center framing reticle
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(260.dp)
                            .border(1.5.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(32.dp))
                    )

                    // Top controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("identify_close_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = stringResource(R.string.back_cd),
                                tint = Color.White
                            )
                        }

                        SingleChoiceSegmentedButtonRow {
                            Kingdom.entries.forEachIndexed { idx, kingdom ->
                                SegmentedButton(
                                    selected = selectedKingdom == kingdom,
                                    onClick = { selectedKingdom = kingdom },
                                    shape = SegmentedButtonDefaults.itemShape(idx, Kingdom.entries.size),
                                    modifier = Modifier.testTag("identify_mode_${kingdom.name.lowercase()}")
                                ) {
                                    Text(kingdom.label)
                                }
                            }
                        }

                        val hasFlash = boundCamera?.cameraInfo?.hasFlashUnit() == true
                        IconButton(
                            onClick = {
                                if (hasFlash) {
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    boundCamera?.cameraControl?.enableTorch(next)
                                }
                            },
                            enabled = hasFlash,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .testTag("identify_torch_button")
                        ) {
                            Icon(
                                if (torchEnabled) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
                                contentDescription = stringResource(R.string.identify_torch_cd),
                                tint = if (hasFlash) Color.White else Color.White.copy(alpha = 0.35f)
                            )
                        }
                    }

                    // Bottom capture bar
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .navigationBarsPadding()
                            .padding(vertical = 20.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.identify_framing_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .testTag("identify_gallery_button")
                            ) {
                                Icon(
                                    Icons.Outlined.PhotoLibrary,
                                    contentDescription = stringResource(R.string.identify_pick_gallery),
                                    tint = Color.White,
                                    modifier = Modifier.size(26.dp)
                                )
                            }

                            // Shutter button
                            Surface(
                                modifier = Modifier
                                    .size(76.dp)
                                    .testTag("identify_shutter_button")
                                    .clickable {
                                        val capture = imageCapture ?: return@clickable
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val tmpFile = File(context.cacheDir, "capture_${UUID.randomUUID()}.jpg")
                                        val output = ImageCapture.OutputFileOptions.Builder(tmpFile).build()
                                        capture.takePicture(
                                            output,
                                            ContextCompat.getMainExecutor(context),
                                            object : ImageCapture.OnImageSavedCallback {
                                                override fun onImageSaved(res: ImageCapture.OutputFileResults) {
                                                    analyzeUri(Uri.fromFile(tmpFile))
                                                }

                                                override fun onError(exc: ImageCaptureException) {
                                                    uiState = IdentifyUiState.Error(
                                                        "Capture failed. Hold steady and try again, or pick a photo."
                                                    )
                                                }
                                            }
                                        )
                                    },
                                shape = CircleShape,
                                color = Color.White,
                                border = BorderStroke(4.dp, Color.White.copy(alpha = 0.4f))
                            ) {}

                            Spacer(Modifier.size(56.dp))
                        }
                    }
                }
            }
        }

        is IdentifyUiState.Analyzing -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp
                    )
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = stringResource(R.string.identify_analyzing),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.identify_analyzing_sub),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        is IdentifyUiState.Error -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = { uiState = IdentifyUiState.Capturing }) {
                        Text(stringResource(R.string.identify_retake))
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }) {
                        Text(stringResource(R.string.identify_pick_gallery))
                    }
                }
            }
        }

        is IdentifyUiState.Result -> {
            IdentificationResultView(
                record = state.record,
                outcome = state.outcome,
                onBack = onClose,
                onRetake = { uiState = IdentifyUiState.Capturing },
                onSwitchKingdomAndRerun = { otherKingdom ->
                    val path = state.record.localPhotoPath ?: return@IdentificationResultView
                    selectedKingdom = otherKingdom
                    uiState = IdentifyUiState.Analyzing
                    scope.launch {
                        runCatching { repository.reclassifyFile(path, otherKingdom) }
                            .onSuccess { (rec, out) -> uiState = IdentifyUiState.Result(rec, out) }
                            .onFailure { uiState = IdentifyUiState.Error("Could not re-run model on saved photo.") }
                    }
                },
                onToggleSave = {
                    val newSaved = !state.record.isSavedToCollection
                    scope.launch {
                        repository.setSaved(state.record.id, newSaved)
                        uiState = state.copy(record = state.record.copy(isSavedToCollection = newSaved))
                    }
                },
                onOpenDetails = { onOpenRecordDetails(state.record.id) }
            )
        }
    }
}

@Composable
private fun CameraPermissionScreen(
    selectedKingdom: Kingdom,
    onKingdomChange: (Kingdom) -> Unit,
    deniedBefore: Boolean,
    onGrantCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickGallery: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose, modifier = Modifier.testTag("permission_close_button")) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.back_cd)
                    )
                }
                SingleChoiceSegmentedButtonRow {
                    Kingdom.entries.forEachIndexed { idx, kingdom ->
                        SegmentedButton(
                            selected = selectedKingdom == kingdom,
                            onClick = { onKingdomChange(kingdom) },
                            shape = SegmentedButtonDefaults.itemShape(idx, Kingdom.entries.size)
                        ) {
                            Text(kingdom.label)
                        }
                    }
                }
                Spacer(Modifier.size(48.dp))
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Outlined.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.identify_camera_title),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.identify_camera_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(28.dp))

            Button(
                onClick = if (deniedBefore) onOpenSettings else onGrantCamera,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("grant_camera_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    stringResource(
                        if (deniedBefore) R.string.identify_open_settings else R.string.identify_grant_camera
                    )
                )
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = onPickGallery,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("permission_pick_gallery_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.identify_pick_gallery))
            }

            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun IdentificationResultView(
    record: IdentificationRecord,
    outcome: IdentificationOutcome,
    onBack: () -> Unit,
    onRetake: () -> Unit,
    onSwitchKingdomAndRerun: (Kingdom) -> Unit,
    onToggleSave: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val scroll = rememberScrollState()
    val isUncertain = outcome.confidenceTier == ConfidenceTier.LOW
    val topBundled = SeedCatalog.findByScientificName(record.scientificName)

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("result_back_button")) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.back_cd)
                    )
                }
                Text(
                    text = stringResource(R.string.identify_result_title),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = onToggleSave, modifier = Modifier.testTag("result_save_icon")) {
                    Icon(
                        if (record.isSavedToCollection) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(R.string.identify_save_to_collection),
                        tint = if (record.isSavedToCollection) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scroll)
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Captured photo preview
                record.localPhotoPath?.let { path ->
                    Box {
                        AsyncImage(
                            model = File(path),
                            contentDescription = record.commonName,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(22.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(12.dp),
                            shape = RoundedCornerShape(100.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = stringResource(R.string.identify_exif_stripped),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Header & Confidence
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ConfidenceBadge(
                        tier = outcome.confidenceTier,
                        scorePercent = (outcome.candidates.firstOrNull()?.score?.times(100))?.toInt()
                    )
                    Text(
                        text = record.commonName,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (!isUncertain) {
                        Text(
                            text = record.scientificName,
                            style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${outcome.kingdom.label} · ${outcome.inferenceTimeMs} ms on device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Uncertain honest banner
                if (isUncertain) {
                    SafetyBanner(
                        title = stringResource(R.string.identify_confidence_low),
                        body = stringResource(R.string.identify_uncertain_body),
                        level = SafetyLevel.CAUTION
                    )
                }

                // Image quality warnings
                if (outcome.qualityReport.warnings.isNotEmpty()) {
                    SafetyBanner(
                        title = stringResource(R.string.identify_quality_issue),
                        body = outcome.qualityReport.warnings.joinToString(" "),
                        level = SafetyLevel.CAUTION
                    )
                }

                // Mandatory insect safety banner
                if (outcome.kingdom == Kingdom.INSECT) {
                    SafetyBanner(
                        title = "Insect Safety Reminder",
                        body = topBundled?.safetyGuidance ?: stringResource(R.string.safety_insect_banner),
                        level = topBundled?.safetyLevel?.takeIf { it == SafetyLevel.WARNING || it == SafetyLevel.CAUTION }
                            ?: SafetyLevel.CAUTION
                    )
                }

                // Verified toxicity warning if known
                if (topBundled != null && topBundled.safetyLevel == SafetyLevel.WARNING && outcome.kingdom == Kingdom.PLANT) {
                    SafetyBanner(
                        title = stringResource(R.string.safety_toxicity_title),
                        body = topBundled.toxicityNote.orEmpty(),
                        level = SafetyLevel.WARNING
                    )
                }

                // Primary Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleSave,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("result_save_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            stringResource(
                                if (record.isSavedToCollection) R.string.identify_saved
                                else R.string.identify_save_to_collection
                            )
                        )
                    }
                    OutlinedButton(
                        onClick = onOpenDetails,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("result_details_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("View Details")
                    }
                }

                // Switch model re-run button
                val otherKingdom = if (outcome.kingdom == Kingdom.PLANT) Kingdom.INSECT else Kingdom.PLANT
                OutlinedButton(
                    onClick = { onSwitchKingdomAndRerun(otherKingdom) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("result_switch_model_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(
                        if (otherKingdom == Kingdom.INSECT) Icons.Outlined.BugReport else Icons.Outlined.Eco,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Not a ${outcome.kingdom.label.lowercase()}? Try ${otherKingdom.label} model")
                }

                // Ranked candidates (shows transparent model probabilities)
                if (outcome.candidates.isNotEmpty()) {
                    Text(
                        text = stringResource(R.string.identify_alternatives),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    GroupedCard {
                        outcome.candidates.forEachIndexed { idx, cand ->
                            val pct = (cand.score * 100f).toInt().coerceIn(0, 100)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cand.commonName ?: cand.scientificName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (cand.commonName != null) {
                                            ScientificSubtitle(cand.scientificName)
                                        }
                                    }
                                    Text(
                                        text = "$pct%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { cand.score.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(4.dp)),
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                            }
                            if (idx < outcome.candidates.lastIndex) HairlineDivider(insetStart = false)
                        }
                    }
                }

                // Honest Model Limitations block
                GroupedCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.identify_limitations_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(
                                R.string.identify_model_note,
                                outcome.modelName,
                                outcome.modelVersion
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.identify_limitations_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRetake,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("result_retake_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.identify_retake))
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
