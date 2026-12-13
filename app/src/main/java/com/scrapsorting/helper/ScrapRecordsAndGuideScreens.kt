package com.scrapsorting.helper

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Screen 5 from Activity Book: Saved Records (Digital Register replacing the paper register).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrapSavedRecordsScreen(
    records: List<ScrapRecord>,
    language: ScrapLanguage,
    onBack: () -> Unit,
    onAddRecord: (ScrapRecord) -> Unit,
    onDeleteRecord: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, SORTED, HAZARD
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(records, searchQuery, filterMode) {
        records.filter { rec ->
            val matchesFilter = when (filterMode) {
                "SORTED" -> !rec.material.isDangerous
                "HAZARD" -> rec.material.isDangerous
                else -> true
            }
            val matchesSearch = searchQuery.isBlank() ||
                rec.material.labelEn.contains(searchQuery, ignoreCase = true) ||
                rec.statusText.contains(searchQuery, ignoreCase = true) ||
                rec.timeLabel.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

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
                title = {
                    Text(
                        text = "Saved Records",
                        fontWeight = FontWeight.Bold
                    )
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = ScrapColors.ForestPrimary,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Manual Record")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search Bar (matches Activity Book Page 20 "Search records")
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search records (e.g. Metal, Battery)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ScrapColors.CardWhite,
                    unfocusedContainerColor = ScrapColors.CardWhite,
                    focusedBorderColor = ScrapColors.ForestPrimary,
                    unfocusedBorderColor = ScrapColors.BorderSoft
                )
            )

            // Filter Chips
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filterMode == "ALL",
                    onClick = { filterMode = "ALL" },
                    label = { Text("All (${records.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ScrapColors.ForestContainer,
                        selectedLabelColor = ScrapColors.ForestDark
                    )
                )
                FilterChip(
                    selected = filterMode == "SORTED",
                    onClick = { filterMode = "SORTED" },
                    label = { Text("Sorted (${records.count { !it.material.isDangerous }})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ScrapColors.ForestContainer,
                        selectedLabelColor = ScrapColors.ForestDark
                    )
                )
                FilterChip(
                    selected = filterMode == "HAZARD",
                    onClick = { filterMode = "HAZARD" },
                    label = { Text("⚠ Hazards (${records.count { it.material.isDangerous }})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ScrapColors.DangerBg,
                        selectedLabelColor = ScrapColors.DangerRedDark
                    )
                )
            }

            Text(
                text = "Today — Digital Register (replaces paper register)",
                style = MaterialTheme.typography.labelLarge,
                color = ScrapColors.InkMuted,
                fontSize = 13.sp
            )

            if (filtered.isEmpty()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = ScrapColors.CardWhite)
                ) {
                    Text(
                        text = "No matching records found.",
                        modifier = Modifier.padding(24.dp),
                        color = ScrapColors.InkMuted
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it.id }) { record ->
                        RecordRowCard(
                            record = record,
                            language = language,
                            onDelete = { onDeleteRecord(record.id) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Digital Record", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScrapMaterial.entries.forEach { material ->
                        Surface(
                            onClick = {
                                onAddRecord(ScrapRecord(material = material))
                                showAddDialog = false
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = if (material.isDangerous) ScrapColors.DangerBg else ScrapColors.MintSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = (if (material.isDangerous) "⚠ " else "• ") + material.labelEn,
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
                TextButton(onClick = { showAddDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun RecordRowCard(
    record: ScrapRecord,
    language: ScrapLanguage,
    onDelete: () -> Unit
) {
    val isHazard = record.material.isDangerous
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isHazard) ScrapColors.DangerBg else ScrapColors.CardWhite
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (isHazard) ScrapColors.DangerBorder else ScrapColors.BorderSoft
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isHazard) ScrapColors.DangerRed else record.material.boxColor.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isHazard) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (isHazard) Color.White else record.material.boxColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.material.localizedName(language),
                    fontWeight = FontWeight.Bold,
                    color = if (isHazard) ScrapColors.DangerRedDark else ScrapColors.InkDark,
                    fontSize = 15.sp
                )
                Text(
                    text = "${record.timeLabel} • ${record.statusText}",
                    color = if (isHazard) ScrapColors.DangerRedDark else ScrapColors.InkMuted,
                    fontSize = 13.sp
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete record",
                    tint = ScrapColors.InkMuted
                )
            }
        }
    }
}

/**
 * How to Use, Bin Colour Guide & Worker Safety Rules Screen
 * (from Activity Book Home Screen button & Ideation Sprint Ideas 2, 5, 10).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrapHowToUseScreen(
    onBack: () -> Unit
) {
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
                title = { Text("How to Use & Safety Guide", fontWeight = FontWeight.Bold) }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 4-Step Guide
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
                    Text(
                        text = "How to Scan Scrap in 4 Steps",
                        style = MaterialTheme.typography.titleLarge,
                        color = ScrapColors.InkDark
                    )
                    GuideStepItem("1", "Take a clear photo", "Hold your phone steady in good light above the scrap pile.")
                    GuideStepItem("2", "Check boxes & voice alert", "Look at the material labels or tap Speak (EN/KN/HI).")
                    GuideStepItem("3", "Stop for red warnings", "If a red box appears, DO NOT touch with bare hands. Call the person in charge.")
                    GuideStepItem("4", "Save to digital records", "Tap Save to replace writing every item in the paper register.")
                }
            }

            // Bin Colour Guide (Idea 5)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = ScrapColors.CardWhite),
                border = BorderStroke(1.dp, ScrapColors.BorderSoft)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Bin Colour Guide",
                        style = MaterialTheme.typography.titleLarge,
                        color = ScrapColors.InkDark
                    )
                    BinGuideRow("Blue Bin", "Paper & Cardboard", Color(0xFF1E88E5))
                    BinGuideRow("Yellow Bin", "Plastic bottles, covers & containers", Color(0xFFF9A825))
                    BinGuideRow("Grey Bin", "Metal, iron, tins & aluminium", Color(0xFF546E7A))
                    BinGuideRow("Green Bin", "Intact Glass bottles", Color(0xFF2E7D32))
                    BinGuideRow("Red Hazard Bin", "Broken glass, batteries, chemical bottles, medical waste — Authorised handler only!", ScrapColors.DangerRed)
                }
            }

            // Core Safety Rules
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = ScrapColors.DangerBg,
                border = BorderStroke(1.5.dp, ScrapColors.DangerBorder)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = ScrapColors.DangerRedDark
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Golden Safety Rules",
                            style = MaterialTheme.typography.titleMedium,
                            color = ScrapColors.DangerRedDark
                        )
                    }
                    Text(
                        text = "• This app NEVER says an item is \"safe\".\n" +
                            "• AI can make mistakes on dirty, crushed, or overlapping scrap.\n" +
                            "• The worker always checks by eye and takes the final decision.\n" +
                            "• Never touch broken glass, needles, batteries, or chemical bottles with bare hands.",
                        color = ScrapColors.DangerRedDark,
                        fontSize = 13.sp,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideStepItem(number: String, title: String, detail: String) {
    Row(verticalAlignment = Alignment.Top) {
        Surface(
            shape = CircleShape,
            color = ScrapColors.ForestPrimary,
            modifier = Modifier.size(28.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(number, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, color = ScrapColors.InkDark, fontSize = 15.sp)
            Text(detail, color = ScrapColors.InkMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun BinGuideRow(binName: String, materials: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(binName, fontWeight = FontWeight.Bold, color = ScrapColors.InkDark, fontSize = 14.sp)
            Text(materials, color = ScrapColors.InkMuted, fontSize = 12.sp)
        }
    }
}
