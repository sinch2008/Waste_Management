package com.scrapsorting.helper

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object ScrapRoutes {
    const val AUTH = "scrap_auth"
    const val HOME = "scrap_home"
    const val CAMERA = "scrap_camera"
    const val RESULT = "scrap_result"
    const val NOT_CLEAR = "scrap_not_clear"
    const val RECORDS = "scrap_records"
    const val GUIDE = "scrap_guide"
}

/**
 * Root Jetpack Compose entry point for the AI-based Scrap Sorting Helper app.
 * Connects Auth, Home, Camera, Result, Photo Not Clear, Saved Records, and Safety Guide.
 */
@Composable
fun WasteManagementApp() {
    ScrapSortingTheme {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val navController = rememberNavController()

        val detector = remember(context) { ScrapTfliteDetector(context) }
        DisposableEffect(detector) {
            onDispose { detector.close() }
        }
        var isAnalyzing by remember { mutableStateOf(false) }

        val existingUser = remember {
            try {
                FirebaseAuth.getInstance().currentUser
            } catch (_: Exception) {
                null
            }
        }
        var worker by remember {
            mutableStateOf(
                if (existingUser != null) {
                    WorkerProfile(
                        uid = existingUser.uid,
                        name = existingUser.displayName?.takeIf { it.isNotBlank() }
                            ?: existingUser.email?.substringBefore("@")
                            ?: "Sorting Worker",
                        email = existingUser.email.orEmpty(),
                        isGuest = false
                    )
                } else {
                    WorkerProfile()
                }
            )
        }
        var language by remember { mutableStateOf(ScrapLanguage.ENGLISH) }
        var latestScan by remember { mutableStateOf<ScanAnalysisResult?>(null) }

        val savedRecords = remember {
            mutableStateListOf<ScrapRecord>().apply {
                addAll(ScrapDemoAnalyzer.initialSampleRecords())
            }
        }

        fun persistRecordToFirebaseIfSignedIn(record: ScrapRecord) {
            if (worker.isGuest || worker.uid.isBlank()) return
            try {
                val payload = mapOf(
                    "workerUid" to worker.uid,
                    "workerName" to worker.name,
                    "material" to record.material.labelEn,
                    "isDangerous" to record.material.isDangerous,
                    "statusText" to record.statusText,
                    "timeLabel" to record.timeLabel,
                    "createdAtMillis" to System.currentTimeMillis()
                )
                FirebaseFirestore.getInstance()
                    .collection("scrap_records")
                    .document(record.id)
                    .set(payload)
            } catch (_: Exception) {
                // Keep local list responsive even if offline or Firestore rules aren't configured yet
            }
        }

        fun openScanResult(result: ScanAnalysisResult) {
            latestScan = result
            if (result.isUnclear) {
                navController.navigate(ScrapRoutes.NOT_CLEAR)
            } else {
                navController.navigate(ScrapRoutes.RESULT)
            }
        }

        fun analyzeRealPhoto(bitmap: Bitmap) {
            if (isAnalyzing) return
            isAnalyzing = true
            scope.launch {
                val analysis = withContext(Dispatchers.Default) {
                    if (detector.isReady) {
                        detector.analyze(bitmap)
                    } else {
                        ScrapDemoAnalyzer.analyzeRealPhotoDemo(bitmap)
                    }
                }
                isAnalyzing = false
                openScanResult(analysis)
            }
        }

        Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = if (existingUser != null) ScrapRoutes.HOME else ScrapRoutes.AUTH
        ) {
            composable(ScrapRoutes.AUTH) {
                ScrapAuthScreen(
                    language = language,
                    onLanguageChange = { language = it },
                    onAuthenticated = { profile ->
                        worker = profile
                        navController.navigate(ScrapRoutes.HOME) {
                            popUpTo(ScrapRoutes.AUTH) { inclusive = true }
                        }
                    }
                )
            }

            composable(ScrapRoutes.HOME) {
                ScrapHomeScreen(
                    worker = worker,
                    language = language,
                    onLanguageChange = { language = it },
                    records = savedRecords,
                    onOpenCamera = { navController.navigate(ScrapRoutes.CAMERA) },
                    onGalleryBitmapSelected = { bitmap ->
                        analyzeRealPhoto(bitmap)
                    },
                    onOpenRecords = { navController.navigate(ScrapRoutes.RECORDS) },
                    onOpenGuide = { navController.navigate(ScrapRoutes.GUIDE) },
                    onSignOut = {
                        try {
                            FirebaseAuth.getInstance().signOut()
                        } catch (_: Exception) {
                        }
                        worker = WorkerProfile()
                        navController.navigate(ScrapRoutes.AUTH) {
                            popUpTo(ScrapRoutes.HOME) { inclusive = true }
                        }
                    }
                )
            }

            composable(ScrapRoutes.CAMERA) {
                ScrapCameraScreen(
                    onBack = { navController.popBackStack() },
                    onBitmapCaptured = { bitmap ->
                        analyzeRealPhoto(bitmap)
                    },
                    onDemoPresetSelected = { preset ->
                        val analysis = ScrapDemoAnalyzer.analyzePreset(preset)
                        openScanResult(analysis)
                    }
                )
            }

            composable(ScrapRoutes.RESULT) {
                val current = latestScan ?: ScrapDemoAnalyzer.analyzePreset(DemoScanPreset.MIXED_WITH_DANGER)
                ScrapResultScreen(
                    result = current,
                    language = language,
                    onBack = { navController.popBackStack() },
                    onRetake = {
                        navController.popBackStack(ScrapRoutes.CAMERA, inclusive = false)
                    },
                    onSaveRecords = { newItems ->
                        savedRecords.addAll(0, newItems)
                        newItems.forEach { persistRecordToFirebaseIfSignedIn(it) }
                    }
                )
            }

            composable(ScrapRoutes.NOT_CLEAR) {
                ScrapPhotoNotClearScreen(
                    result = latestScan,
                    onBack = { navController.popBackStack() },
                    onRetakePhoto = {
                        navController.popBackStack(ScrapRoutes.CAMERA, inclusive = false)
                    },
                    onManualItemSaved = { record ->
                        savedRecords.add(0, record)
                        persistRecordToFirebaseIfSignedIn(record)
                        navController.navigate(ScrapRoutes.RECORDS) {
                            popUpTo(ScrapRoutes.HOME) { inclusive = false }
                        }
                    }
                )
            }

            composable(ScrapRoutes.RECORDS) {
                ScrapSavedRecordsScreen(
                    records = savedRecords,
                    language = language,
                    onBack = { navController.popBackStack() },
                    onAddRecord = { record ->
                        savedRecords.add(0, record)
                        persistRecordToFirebaseIfSignedIn(record)
                    },
                    onDeleteRecord = { id ->
                        savedRecords.removeAll { it.id == id }
                    }
                )
            }

            composable(ScrapRoutes.GUIDE) {
                ScrapHowToUseScreen(
                    onBack = { navController.popBackStack() }
                )
            }
        }

            if (isAnalyzing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = ScrapColors.CardWhite
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(color = ScrapColors.ForestPrimary)
                            Text(
                                text = "Scanning scrap photo...",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = ScrapColors.InkDark
                            )
                        }
                    }
                }
            }
        }
    }
}
