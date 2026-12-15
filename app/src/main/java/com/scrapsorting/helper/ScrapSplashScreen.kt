package com.scrapsorting.helper

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Animated splash screen featuring the Scrap Sorting Helper emblem,
 * pulsing radar ring, sweeping cyan-gold laser scan line, and localized title reveal.
 */
@Composable
fun ScrapSplashScreen(
    language: ScrapLanguage,
    onSplashFinished: () -> Unit
) {
    val s = ScrapStrings.of(language)

    val logoScale = remember { Animatable(0.55f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textOffsetY = remember { Animatable(32f) }
    val progressAnim = remember { Animatable(0f) }

    val infiniteTransition = rememberInfiniteTransition(label = "splash-effects")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse-scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse-alpha"
    )
    val scanSweep by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser-sweep"
    )

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(420))
        }
        launch {
            logoScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            delay(260)
            textAlpha.animateTo(1f, animationSpec = tween(500))
        }
        launch {
            delay(260)
            textOffsetY.animateTo(0f, animationSpec = tween(500, easing = FastOutSlowInEasing))
        }
        launch {
            progressAnim.animateTo(1f, animationSpec = tween(1650, easing = FastOutSlowInEasing))
        }

        delay(1850)
        onSplashFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF0A3D8F),
                        Color(0xFF0B5F8A),
                        Color(0xFF0E827F)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Pulsing radar ring + animated app logo + sweeping laser scanner beam
            Box(
                modifier = Modifier.size(210.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .border(2.dp, Color(0xFF64FFDA).copy(alpha = pulseAlpha), CircleShape)
                        .background(Color(0xFF64FFDA).copy(alpha = pulseAlpha * 0.25f))
                )

                Surface(
                    modifier = Modifier
                        .size(152.dp)
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value),
                    shape = RoundedCornerShape(34.dp),
                    shadowElevation = 18.dp,
                    color = Color(0xFF0C5A8C)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.app_logo),
                            contentDescription = s.appName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        // Animated cyan-gold scanner beam gliding over the logo
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val y = size.height * scanSweep
                            drawLine(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xFF40E0FF).copy(alpha = 0.85f),
                                        Color(0xFFFFD54F).copy(alpha = 0.95f),
                                        Color(0xFF40E0FF).copy(alpha = 0.85f),
                                        Color.Transparent
                                    )
                                ),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 3.5.dp.toPx()
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            Column(
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    translationY = textOffsetY.value
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = s.appName,
                    color = Color.White,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = s.appSubtitle,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
            }

            Spacer(modifier = Modifier.height(34.dp))

            LinearProgressIndicator(
                progress = { progressAnim.value },
                modifier = Modifier
                    .width(160.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .alpha(textAlpha.value),
                color = Color(0xFFFFCA28),
                trackColor = Color.White.copy(alpha = 0.22f)
            )
        }
    }
}
