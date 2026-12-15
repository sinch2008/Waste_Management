package com.scrapsorting.helper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dangerous
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/**
 * Screen 2 from Activity Book: Camera Capture & Demo Scan Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrapCameraScreen(
    language: ScrapLanguage = ScrapLanguage.ENGLISH,
    onBack: () -> Unit,
    onBitmapCaptured: (Bitmap) -> Unit,
    onDemoPresetSelected: (DemoScanPreset) -> Unit
) {
    val context = LocalContext.current
    val s = ScrapStrings.of(language)
    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingPhotoFile
        if (success && file != null && file.exists()) {
            val bmp = decodeOrientedBitmapFromFile(file, maxDimension = 1280)
            if (bmp != null) {
                onBitmapCaptured(bmp)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val bmp = decodeOrientedBitmapFromUri(context, uri, maxDimension = 1280)
            if (bmp != null) onBitmapCaptured(bmp)
        }
    }

    Scaffold(
        containerColor = ScrapColors.CameraBackdrop,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScrapColors.CameraBackdrop,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = s.cameraTitle,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Viewfinder Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF2B3530), Color(0xFF1A221E))
                        )
                    )
                    .border(2.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center
            ) {
                // Corner guide brackets
                Canvas(modifier = Modifier.fillMaxSize().padding(22.dp)) {
                    val corner = 34.dp.toPx()
                    val stroke = 4.dp.toPx()
                    val guideColor = Color(0xFF66BB6A)
                    // Top-left
                    drawLine(guideColor, Offset(0f, 0f), Offset(corner, 0f), stroke)
                    drawLine(guideColor, Offset(0f, 0f), Offset(0f, corner), stroke)
                    // Top-right
                    drawLine(guideColor, Offset(size.width, 0f), Offset(size.width - corner, 0f), stroke)
                    drawLine(guideColor, Offset(size.width, 0f), Offset(size.width, corner), stroke)
                    // Bottom-left
                    drawLine(guideColor, Offset(0f, size.height), Offset(corner, size.height), stroke)
                    drawLine(guideColor, Offset(0f, size.height), Offset(0f, size.height - corner), stroke)
                    // Bottom-right
                    drawLine(guideColor, Offset(size.width, size.height), Offset(size.width - corner, size.height), stroke)
                    drawLine(guideColor, Offset(size.width, size.height), Offset(size.width, size.height - corner), stroke)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = s.cameraViewTitle,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = s.cameraViewHint,
                        color = Color.White.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Demo Mode Strip (lets team test all 3 screens anytime!)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.08f)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.demoModeLabel,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DemoPresetChip(
                            label = s.demoMixedDanger,
                            accent = ScrapColors.DangerRed,
                            modifier = Modifier.weight(1f),
                            onClick = { onDemoPresetSelected(DemoScanPreset.MIXED_WITH_DANGER) }
                        )
                        DemoPresetChip(
                            label = s.demoRecyclables,
                            accent = ScrapColors.ForestPrimary,
                            modifier = Modifier.weight(1f),
                            onClick = { onDemoPresetSelected(DemoScanPreset.CLEAN_RECYCLABLES) }
                        )
                        DemoPresetChip(
                            label = s.demoNotClear,
                            accent = ScrapColors.CautionAmber,
                            modifier = Modifier.weight(1f),
                            onClick = { onDemoPresetSelected(DemoScanPreset.UNCLEAR_PHOTO) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Capture Controls Row (matches Activity Book Page 20)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery Picker Shortcut
                Surface(
                    onClick = { galleryLauncher.launch("image/*") },
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.PhotoLibrary,
                            contentDescription = "Choose from Gallery",
                            tint = Color.White
                        )
                    }
                }

                // Big Red Shutter Button
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(ScrapColors.DangerRed)
                        .clickable {
                            try {
                                val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
                                val photoFile = File(dir, "scrap_${System.currentTimeMillis()}.jpg")
                                pendingPhotoFile = photoFile
                                val uri = FileProvider.getUriForFile(
                                    context,
                                    "${context.packageName}.fileprovider",
                                    photoFile
                                )
                                cameraLauncher.launch(uri)
                            } catch (_: Exception) {
                                // Ignore camera launch errors
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = "Capture Photo",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }

                // Spacer to keep shutter centered
                Spacer(modifier = Modifier.size(54.dp))
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = s.tapRedButtonHint,
                color = Color.White.copy(alpha = 0.72f),
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun DemoPresetChip(
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(36.dp),
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.24f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.8f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * Screen 3 from Activity Book: Result Screen with Bounding Boxes,
 * Red Danger Warning Banner, Bin Colour Guide, and Local-Language Voice Alerts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrapResultScreen(
    result: ScanAnalysisResult,
    language: ScrapLanguage,
    onBack: () -> Unit,
    onRetake: () -> Unit,
    onSaveRecords: (List<ScrapRecord>) -> Unit,
    onReportWrongDetection: (DetectedScrapItem, ScrapMaterial) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val s = ScrapStrings.of(language)
    var savedBannerVisible by remember { mutableStateOf(false) }
    var itemBeingCorrected by remember { mutableStateOf<DetectedScrapItem?>(null) }
    var feedbackSavedMessage by remember { mutableStateOf<String?>(null) }

    // Android Text-to-Speech for Kannada / Hindi / English Voice Alerts
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ttsReady by remember { mutableStateOf(false) }

    fun applyTtsLocale(engine: TextToSpeech?, lang: ScrapLanguage) {
        if (engine == null) return
        val primary = Locale.forLanguageTag(lang.ttsLocaleTag)
        val resPrimary = engine.setLanguage(primary)
        if (resPrimary == TextToSpeech.LANG_MISSING_DATA || resPrimary == TextToSpeech.LANG_NOT_SUPPORTED) {
            val baseOnly = Locale(primary.language)
            val resBase = engine.setLanguage(baseOnly)
            if (resBase == TextToSpeech.LANG_MISSING_DATA || resBase == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.forLanguageTag("en-IN"))
            }
        }
    }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                applyTtsLocale(engine, language)
            }
        }
        ttsEngine = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    LaunchedEffect(language, ttsReady) {
        if (ttsReady) {
            applyTtsLocale(ttsEngine, language)
        }
    }

    fun speakAlert() {
        val text = ScrapVoiceAlerts.buildSpeechText(result, language)
        applyTtsLocale(ttsEngine, language)
        ttsEngine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "scrap-alert")
    }

    Scaffold(
        containerColor = ScrapColors.MintSurface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScrapColors.ForestPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = s.scanResultTitle,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    Surface(
                        onClick = { speakAlert() },
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.18f),
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Voice Alert",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = s.speakLabel(language.shortCode),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Photo with Bounding Boxes Overlay
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .background(Color(0xFF423E3B))
                ) {
                    val containerW = maxWidth
                    val containerH = maxHeight

                    if (result.bitmap != null) {
                        Image(
                            bitmap = result.bitmap.asImageBitmap(),
                            contentDescription = "Scanned scrap photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        // Clean simulated scrap-pile canvas when using Demo Mode
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFF5D534A),
                                            Color(0xFF3E4A44),
                                            Color(0xFF4D423A)
                                        )
                                    )
                                )
                        ) {
                            Text(
                                text = "Demo Scrap Pile Preview",
                                color = Color.White.copy(alpha = 0.35f),
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(10.dp)
                            )
                        }
                    }

                    // Draw bounding boxes on Canvas
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        result.items.forEach { item ->
                            val left = item.box.left * size.width
                            val top = item.box.top * size.height
                            val width = (item.box.right - item.box.left) * size.width
                            val height = (item.box.bottom - item.box.top) * size.height
                            val boxStroke = if (item.isDangerous) 4.dp.toPx() else 2.5.dp.toPx()

                            drawRect(
                                color = item.material.boxColor.copy(alpha = 0.16f),
                                topLeft = Offset(left, top),
                                size = Size(width, height)
                            )
                            drawRect(
                                color = item.material.boxColor,
                                topLeft = Offset(left, top),
                                size = Size(width, height),
                                style = Stroke(width = boxStroke)
                            )
                        }
                    }

                    // Floating Label Pills at top-left of each bounding box
                    result.items.forEach { item ->
                        val xOffset = containerW * item.box.left
                        val yOffset = (containerH * item.box.top).coerceAtLeast(4.dp)
                        Surface(
                            modifier = Modifier.offset(x = xOffset, y = yOffset),
                            shape = RoundedCornerShape(6.dp),
                            color = item.material.boxColor
                        ) {
                            Text(
                                text = (if (item.isDangerous) "⚠ " else "") +
                                    "${item.material.labelEn} ${item.confidencePercent}%",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // Prominent RED DANGER WARNING Banner (Activity Book core safety feature!)
            if (result.hasDanger) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = ScrapColors.DangerBg,
                    border = BorderStroke(2.dp, ScrapColors.DangerRed)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = ScrapColors.DangerRed,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Dangerous,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = s.dangerWarningTitle(result.dangerousItems.size),
                                color = ScrapColors.DangerRedDark,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = s.dangerWarningBody,
                                color = ScrapColors.DangerRedDark,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }

            // Detected Materials List + Bin Colour Guide
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ScrapColors.CardWhite),
                border = BorderStroke(1.dp, ScrapColors.BorderSoft)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = s.detectedItemsHeader(result.items.size),
                            style = MaterialTheme.typography.titleMedium,
                            color = ScrapColors.InkDark,
                            modifier = Modifier.weight(1f)
                        )
                        EngineSourceBadge(source = result.engineSource)
                    }

                    result.items.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(item.material.boxColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = item.material.localizedName(language),
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.isDangerous) ScrapColors.DangerRedDark else ScrapColors.InkDark,
                                        fontSize = 14.sp
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${item.confidencePercent}%",
                                        fontWeight = FontWeight.Bold,
                                        color = item.material.boxColor,
                                        fontSize = 14.sp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        onClick = { itemBeingCorrected = item },
                                        shape = RoundedCornerShape(8.dp),
                                        color = ScrapColors.MintSurface,
                                        border = BorderStroke(1.dp, ScrapColors.BorderSoft)
                                    ) {
                                        Text(
                                            text = s.fixButton,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ScrapColors.ForestDark,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            LinearProgressIndicator(
                                progress = { item.confidence },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = item.material.boxColor,
                                trackColor = item.material.boxColor.copy(alpha = 0.14f)
                            )

                            val localizedBin = ScrapStrings.localizedBinName(item.material, language)
                            val binGuideText = if (!item.subLabel.isNullOrBlank()) {
                                "${item.subLabel} → $localizedBin"
                            } else {
                                "→ $localizedBin"
                            }
                            Text(
                                text = binGuideText,
                                fontSize = 12.sp,
                                color = ScrapColors.InkMuted
                            )
                            if (!item.shortTip.isNullOrBlank()) {
                                Text(
                                    text = item.shortTip,
                                    fontSize = 12.sp,
                                    color = if (item.isDangerous) ScrapColors.DangerRedDark else ScrapColors.ForestDark,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }

            // Safety reminder — never says "safe"
            Text(
                text = s.aiMistakeNote,
                style = MaterialTheme.typography.bodyMedium,
                color = ScrapColors.InkMuted,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )

            if (feedbackSavedMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = ScrapColors.CautionBg,
                    border = BorderStroke(1.dp, ScrapColors.CautionAmber)
                ) {
                    Text(
                        text = feedbackSavedMessage.orEmpty(),
                        color = ScrapColors.InkDark,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (savedBannerVisible) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = ScrapColors.ForestContainer
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = ScrapColors.ForestDark
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = s.savedItemsBanner(result.items.size),
                            color = ScrapColors.ForestDark,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Bottom Action Buttons: Retake & Save (matches Activity Book Page 20)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onRetake,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, ScrapColors.ForestPrimary)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = ScrapColors.ForestPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(s.retakeButton, color = ScrapColors.ForestPrimary, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        val newRecords = result.items.map { item ->
                            ScrapRecord(
                                material = item.material,
                                timeLabel = result.capturedAt,
                                statusText = if (item.isDangerous) {
                                    s.statusGiveToInCharge
                                } else {
                                    s.statusSorted
                                }
                            )
                        }
                        onSaveRecords(newRecords)
                        savedBannerVisible = true
                    },
                    enabled = !savedBannerVisible,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ScrapColors.ForestPrimary)
                ) {
                    Icon(Icons.Default.Save, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (savedBannerVisible) s.savedButton else s.saveButton, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }

    val targetItem = itemBeingCorrected
    if (targetItem != null) {
        AlertDialog(
            onDismissRequest = { itemBeingCorrected = null },
            title = {
                Text(
                    text = s.reportWrongTitle,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.reportWrongSubtitle(targetItem.material.localizedName(language), targetItem.confidencePercent),
                        fontSize = 13.sp,
                        color = ScrapColors.InkMuted
                    )
                    ScrapMaterial.entries.forEach { material ->
                        Surface(
                            onClick = {
                                onReportWrongDetection(targetItem, material)
                                feedbackSavedMessage = s.correctionSavedMsg(
                                    targetItem.material.localizedName(language),
                                    material.localizedName(language)
                                )
                                itemBeingCorrected = null
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (material.isDangerous) ScrapColors.DangerBg else ScrapColors.MintSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (if (material.isDangerous) "⚠ " else "• ") + material.localizedName(language),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                fontWeight = FontWeight.SemiBold,
                                color = if (material.isDangerous) ScrapColors.DangerRedDark else ScrapColors.InkDark
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { itemBeingCorrected = null }) {
                    Text(s.cancel)
                }
            }
        )
    }
}

/**
 * Screen 4 from Activity Book: Photo Not Clear Screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrapPhotoNotClearScreen(
    result: ScanAnalysisResult?,
    language: ScrapLanguage = ScrapLanguage.ENGLISH,
    onBack: () -> Unit,
    onRetakePhoto: () -> Unit,
    onManualItemSaved: (ScrapRecord) -> Unit
) {
    val s = ScrapStrings.of(language)
    var showManualDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = ScrapColors.MintSurface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScrapColors.ForestPrimary,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(s.unclearTitle, fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Unclear Photo Preview Box
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF6B6560))
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (result?.bitmap != null) {
                        Image(
                            bitmap = result.bitmap.asImageBitmap(),
                            contentDescription = "Unclear photo",
                            contentScale = ContentScale.Crop,
                            alpha = 0.45f,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = ScrapColors.CautionBg,
                        border = BorderStroke(2.dp, ScrapColors.CautionAmber),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.QuestionMark,
                                contentDescription = null,
                                tint = ScrapColors.CautionAmber,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = s.photoNotClearHeading,
                style = MaterialTheme.typography.headlineSmall,
                color = ScrapColors.InkDark
            )

            if (result != null) {
                EngineSourceBadge(source = result.engineSource)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = ScrapColors.CautionBg,
                border = BorderStroke(1.dp, ScrapColors.CautionBorder)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = ScrapColors.CautionAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (language == ScrapLanguage.ENGLISH) {
                            result?.unclearReason ?: s.defaultUnclearReason
                        } else {
                            s.defaultUnclearReason
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = ScrapColors.InkDark,
                        lineHeight = 21.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Two required buttons from Activity Book: Retake Photo & Sort by Hand
            Button(
                onClick = onRetakePhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ScrapColors.ForestPrimary)
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(10.dp))
                Text(s.retakePhotoButton, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }

            OutlinedButton(
                onClick = { showManualDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, ScrapColors.CautionAmber)
            ) {
                Icon(Icons.Default.PanTool, contentDescription = null, tint = ScrapColors.CautionAmber)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = s.sortByHandButton,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = ScrapColors.CautionAmber
                )
            }
        }
    }

    if (showManualDialog) {
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            title = { Text(s.manualSortDialogTitle, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = s.manualSortDialogPrompt,
                        fontSize = 13.sp,
                        color = ScrapColors.InkMuted
                    )
                    ScrapMaterial.entries.forEach { material ->
                        Surface(
                            onClick = {
                                onManualItemSaved(
                                    ScrapRecord(
                                        material = material,
                                        statusText = if (material.isDangerous) {
                                            s.statusGiveToInCharge
                                        } else {
                                            s.statusSorted
                                        }
                                    )
                                )
                                showManualDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (material.isDangerous) ScrapColors.DangerBg else ScrapColors.MintSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (if (material.isDangerous) "⚠ " else "• ") + material.localizedName(language),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                fontWeight = FontWeight.SemiBold,
                                color = if (material.isDangerous) ScrapColors.DangerRedDark else ScrapColors.InkDark
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showManualDialog = false }) {
                    Text(s.cancel)
                }
            }
        )
    }
}

private fun decodeOrientedBitmapFromFile(file: File, maxDimension: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val exif = ExifInterface(file.absolutePath)
        applyExifOrientation(raw, exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL))
    } catch (_: Exception) {
        null
    }
}

internal fun decodeOrientedBitmapFromUri(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null
        val orientation = context.contentResolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        applyExifOrientation(raw, orientation)
    } catch (_: Exception) {
        null
    }
}

private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var sample = 1
    var w = width
    var h = height
    while (w / 2 >= maxDim || h / 2 >= maxDim) {
        sample *= 2
        w /= 2
        h /= 2
    }
    return sample
}

private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val degrees = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> return bitmap
    }
    val matrix = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
}

@Composable
private fun EngineSourceBadge(source: ScanEngineSource) {
    val (label, bgColor, textColor) = when (source) {
        ScanEngineSource.CLOUD_AI -> Triple("☁ Cloud AI", Color(0xFFE3F2FD), Color(0xFF0D47A1))
        ScanEngineSource.OFFLINE_MODEL -> Triple("Offline Model", ScrapColors.ForestContainer, ScrapColors.ForestDark)
        ScanEngineSource.DEMO -> Triple("Demo Mode", ScrapColors.CautionBg, ScrapColors.InkDark)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = BorderStroke(1.dp, textColor.copy(alpha = 0.25f))
    ) {
        Text(
            text = label,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}
