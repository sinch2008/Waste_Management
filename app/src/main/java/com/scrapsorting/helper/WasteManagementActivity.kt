package com.scrapsorting.helper

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

/**
 * Standalone launcher Activity for the AI-based Scrap Sorting Helper app.
 * Registered in AndroidManifest.xml as "Scrap Helper" so you can build an APK
 * directly from Android Studio and launch it immediately on your Android phone.
 */
class WasteManagementActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        setContent {
            WasteManagementApp()
        }
    }
}
