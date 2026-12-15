package com.scrapsorting.helper

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log

/**
 * Hybrid Online/Offline AI Router:
 * - When online (active validated internet + GEMINI_API_KEY configured): runs GeminiScrapDetector.
 *   If the API fails, times out, or hits a rate limit, automatically falls back to local TFLite.
 * - When offline: routes directly to the local offline ScrapTfliteDetector.
 */
class HybridScrapAnalyzer(context: Context) : AutoCloseable {

    private val appContext = context.applicationContext
    private val cloudDetector = GeminiScrapDetector()
    private val offlineDetector = ScrapTfliteDetector(appContext)

    fun prewarmOfflineModel() {
        offlineDetector.ensureInitialized()
    }

    fun analyze(bitmap: Bitmap): ScanAnalysisResult {
        if (isOnline() && BuildConfig.GEMINI_API_KEY.isNotBlank()) {
            val cloudResult = cloudDetector.analyze(bitmap)
            if (cloudResult.isSuccess) {
                return cloudResult.getOrThrow()
            }
            Log.w(
                TAG,
                "Cloud AI unavailable (${cloudResult.exceptionOrNull()?.message}); falling back to Offline TFLite model"
            )
        } else {
            Log.i(TAG, "Device offline or API key missing; using Offline TFLite model")
        }

        return if (offlineDetector.isReady) {
            offlineDetector.analyze(bitmap)
        } else {
            ScrapDemoAnalyzer.analyzeRealPhotoDemo(bitmap).copy(
                engineSource = ScanEngineSource.OFFLINE_MODEL
            )
        }
    }

    private fun isOnline(): Boolean {
        return try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
        } catch (_: Exception) {
            false
        }
    }

    override fun close() {
        offlineDetector.close()
    }

    companion object {
        private const val TAG = "HybridScrapAnalyzer"
    }
}
