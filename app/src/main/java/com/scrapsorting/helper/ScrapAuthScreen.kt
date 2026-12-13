package com.scrapsorting.helper

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScrapAuthScreen(
    language: ScrapLanguage,
    onLanguageChange: (ScrapLanguage) -> Unit,
    onAuthenticated: (WorkerProfile) -> Unit
) {
    var isSignUp by remember { mutableStateOf(false) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var selectedRole by remember { mutableStateOf("Sorting Worker") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val roles = listOf("Sorting Worker", "Centre Manager", "Collection Staff")
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScrapColors.MintSurface)
    ) {
        // Top forest header backdrop
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(ScrapColors.ForestDark, ScrapColors.ForestPrimary)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Language pill bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LanguageSelectorRow(
                    selected = language,
                    onSelect = onLanguageChange,
                    onDarkBackground = true
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // App Emblem
            Surface(
                modifier = Modifier.size(72.dp),
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.16f),
                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.4f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Recycling,
                        contentDescription = "Scrap Sorting Helper",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Scrap Sorting Helper",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "AI-Based Scrap Sorting & Safety Assistant",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Main Auth Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = ScrapColors.CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Sign In / Sign Up Segmented Switch
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ScrapColors.MintSurface)
                            .padding(4.dp)
                    ) {
                        AuthModeTab(
                            title = "Sign In",
                            selected = !isSignUp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                isSignUp = false
                                errorMessage = null
                            }
                        )
                        AuthModeTab(
                            title = "Create Account",
                            selected = isSignUp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                isSignUp = true
                                errorMessage = null
                            }
                        )
                    }

                    AnimatedVisibility(visible = isSignUp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedTextField(
                                value = fullName,
                                onValueChange = { fullName = it },
                                label = { Text("Worker / Staff Name") },
                                leadingIcon = {
                                    Icon(Icons.Default.Person, contentDescription = null)
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = authFieldColors()
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Select Role",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ScrapColors.InkMuted
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    roles.forEach { role ->
                                        FilterChip(
                                            selected = selectedRole == role,
                                            onClick = { selectedRole = role },
                                            label = { Text(role, fontSize = 13.sp) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ScrapColors.ForestContainer,
                                                selectedLabelColor = ScrapColors.ForestDark
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email Address") },
                        placeholder = { Text("worker@scrapsorting.app") },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = authFieldColors()
                    )

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Toggle password visibility"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = authFieldColors()
                    )

                    AnimatedVisibility(visible = errorMessage != null) {
                        Surface(
                            color = ScrapColors.DangerBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ScrapColors.DangerBorder)
                        ) {
                            Text(
                                text = errorMessage.orEmpty(),
                                color = ScrapColors.DangerRedDark,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val trimmedEmail = email.trim()
                            val trimmedPass = password.trim()
                            if (trimmedEmail.isEmpty() || trimmedPass.length < 6) {
                                errorMessage = "Enter a valid email and a password of at least 6 characters."
                                return@Button
                            }
                            if (isSignUp && fullName.trim().isEmpty()) {
                                errorMessage = "Please enter your name to create an account."
                                return@Button
                            }

                            isLoading = true
                            errorMessage = null
                            scope.launch {
                                try {
                                    val auth = FirebaseAuth.getInstance()
                                    if (isSignUp) {
                                        val result = auth.createUserWithEmailAndPassword(
                                            trimmedEmail,
                                            trimmedPass
                                        ).await()
                                        val user = result.user
                                        user?.updateProfile(
                                            UserProfileChangeRequest.Builder()
                                                .setDisplayName(fullName.trim())
                                                .build()
                                        )?.await()
                                        onAuthenticated(
                                            WorkerProfile(
                                                uid = user?.uid.orEmpty(),
                                                name = fullName.trim(),
                                                email = trimmedEmail,
                                                role = selectedRole,
                                                isGuest = false
                                            )
                                        )
                                    } else {
                                        val result = auth.signInWithEmailAndPassword(
                                            trimmedEmail,
                                            trimmedPass
                                        ).await()
                                        val user = result.user
                                        onAuthenticated(
                                            WorkerProfile(
                                                uid = user?.uid.orEmpty(),
                                                name = user?.displayName?.takeIf { it.isNotBlank() }
                                                    ?: trimmedEmail.substringBefore("@"),
                                                email = trimmedEmail,
                                                role = selectedRole,
                                                isGuest = false
                                            )
                                        )
                                    }
                                } catch (e: Exception) {
                                    errorMessage = e.localizedMessage
                                        ?: "Firebase sign-in failed. You can also use Demo Worker mode below."
                                } finally {
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ScrapColors.ForestPrimary
                        )
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Text(
                                text = if (isSignUp) "Create Worker Account" else "Sign In with Firebase",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ScrapColors.BorderSoft)
                        Text(
                            text = "  OR  ",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ScrapColors.InkMuted
                        )
                        HorizontalDivider(modifier = Modifier.weight(1f), color = ScrapColors.BorderSoft)
                    }

                    // Instant Demo Worker Access (ideal for field testing & viva demo!)
                    OutlinedButton(
                        onClick = {
                            onAuthenticated(
                                WorkerProfile(
                                    uid = "demo-worker",
                                    name = "Demo Worker",
                                    email = "demo@scrapsorting.app",
                                    role = "Material Sorting Worker",
                                    isGuest = true
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, ScrapColors.ForestPrimary)
                    ) {
                        Text(
                            text = "Continue as Demo Worker (Skip Login)",
                            color = ScrapColors.ForestPrimary,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Safety reminder footer
            Surface(
                color = ScrapColors.ForestContainer.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = ScrapColors.ForestDark,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Built for SDG 12 (Responsible Consumption). Always verify materials by eye — the app never says an item is 'safe'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ScrapColors.ForestDark,
                        fontSize = 12.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AuthModeTab(
    title: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) ScrapColors.ForestPrimary else Color.Transparent
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = title,
                color = if (selected) Color.White else ScrapColors.InkMuted,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun authFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = ScrapColors.ForestPrimary,
    unfocusedBorderColor = ScrapColors.BorderSoft,
    focusedLabelColor = ScrapColors.ForestPrimary,
    cursorColor = ScrapColors.ForestPrimary
)

@Composable
fun LanguageSelectorRow(
    selected: ScrapLanguage,
    onSelect: (ScrapLanguage) -> Unit,
    onDarkBackground: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (onDarkBackground) Color.White.copy(alpha = 0.16f) else ScrapColors.ForestContainer
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ScrapLanguage.entries.forEach { lang ->
                val isSelected = lang == selected
                Surface(
                    onClick = { onSelect(lang) },
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        isSelected && onDarkBackground -> Color.White
                        isSelected -> ScrapColors.ForestPrimary
                        else -> Color.Transparent
                    }
                ) {
                    Text(
                        text = lang.shortCode,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isSelected && onDarkBackground -> ScrapColors.ForestDark
                            isSelected -> Color.White
                            onDarkBackground -> Color.White.copy(alpha = 0.85f)
                            else -> ScrapColors.ForestDark
                        }
                    )
                }
            }
        }
    }
}
