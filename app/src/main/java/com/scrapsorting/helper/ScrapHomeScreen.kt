package com.scrapsorting.helper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrapHomeScreen(
    worker: WorkerProfile,
    language: ScrapLanguage,
    onLanguageChange: (ScrapLanguage) -> Unit,
    records: List<ScrapRecord>,
    onOpenCamera: () -> Unit,
    onGalleryBitmapSelected: (Bitmap) -> Unit,
    onOpenRecords: () -> Unit,
    onOpenGuide: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        onGalleryBitmapSelected(bmp)
                    }
                }
            } catch (_: Exception) {
                // Ignore unreadable stream gracefully
            }
        }
    }

    val sortedCount = records.count { !it.material.isDangerous }
    val hazardCount = records.count { it.material.isDangerous }

    Scaffold(
        containerColor = ScrapColors.MintSurface,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ScrapColors.ForestPrimary,
                    titleContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Recycling,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Scrap Sorting Helper",
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp
                        )
                    }
                },
                actions = {
                    LanguageSelectorRow(
                        selected = language,
                        onSelect = onLanguageChange,
                        onDarkBackground = true
                    )
                    IconButton(onClick = onSignOut) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Sign Out"
                        )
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Worker Welcome & Hero Card (matches Activity Book Screen 1)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = ScrapColors.CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    ScrapColors.ForestContainer.copy(alpha = 0.55f),
                                    ScrapColors.CardWhite
                                )
                            )
                        )
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = CircleShape,
                        color = ScrapColors.ForestPrimary.copy(alpha = 0.12f),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Recycling,
                                contentDescription = null,
                                tint = ScrapColors.ForestPrimary,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "AI-based Scrap Sorting Helper",
                        style = MaterialTheme.typography.headlineSmall,
                        color = ScrapColors.InkDark,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Find the material. Get a warning for dangerous items before touching.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ScrapColors.InkMuted,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // Live Today Summary Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StatMiniCard(
                            label = "Sorted Today",
                            value = sortedCount.toString(),
                            accent = ScrapColors.ForestPrimary,
                            bg = ScrapColors.ForestContainer.copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f)
                        )
                        StatMiniCard(
                            label = "Hazards Flagged",
                            value = hazardCount.toString(),
                            accent = ScrapColors.DangerRed,
                            bg = ScrapColors.DangerBg,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Primary Action: Take Photo (Camera) — big touch target for workers
            Button(
                onClick = onOpenCamera,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ScrapColors.ForestPrimary
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Take Photo (Camera)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Secondary Actions matching Page 20 Home Screen
            HomeActionTile(
                title = "Choose from Gallery",
                subtitle = "Pick a scrap pile photo from your phone",
                icon = Icons.Default.PhotoLibrary,
                iconBg = Color(0xFFE3F2FD),
                iconTint = Color(0xFF1565C0),
                onClick = { galleryLauncher.launch("image/*") }
            )

            HomeActionTile(
                title = "Saved Records",
                subtitle = "Digital register • ${records.size} items saved today",
                icon = Icons.Default.History,
                iconBg = ScrapColors.ForestContainer,
                iconTint = ScrapColors.ForestDark,
                badgeText = "${records.size}",
                onClick = onOpenRecords
            )

            HomeActionTile(
                title = "How to Use & Bin Guide",
                subtitle = "Step-by-step instructions, bin colours & safety rules",
                icon = Icons.Default.Info,
                iconBg = ScrapColors.CautionBg,
                iconTint = ScrapColors.CautionAmber,
                onClick = onOpenGuide
            )

            // Mandatory Safety Disclaimer from Activity Book
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = ScrapColors.CardWhite,
                border = BorderStroke(1.dp, ScrapColors.BorderSoft)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = ScrapColors.CautionAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "The worker always takes the final decision.",
                            style = MaterialTheme.typography.labelLarge,
                            color = ScrapColors.InkDark,
                            fontSize = 13.sp
                        )
                        Text(
                            text = "The app never says an item is \"safe\". Signed in as ${worker.name} (${worker.role}).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ScrapColors.InkMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMiniCard(
    label: String,
    value: String,
    accent: Color,
    bg: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = bg
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = ScrapColors.InkMuted
            )
        }
    }
}

@Composable
private fun HomeActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = ScrapColors.CardWhite),
        border = BorderStroke(1.dp, ScrapColors.BorderSoft),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = iconBg,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = ScrapColors.InkDark
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = ScrapColors.InkMuted,
                    fontSize = 13.sp
                )
            }
            if (badgeText != null) {
                Surface(
                    shape = CircleShape,
                    color = ScrapColors.ForestPrimary
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = ScrapColors.InkMuted
            )
        }
    }
}
