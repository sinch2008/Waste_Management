package com.scrapsorting.helper

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Supported languages for UI labels and Text-to-Speech voice alerts
 * (Idea 4 from the Team 3 IDT Activity Book: Kannada, Hindi, English).
 */
enum class ScrapLanguage(val displayName: String, val shortCode: String, val ttsLocaleTag: String) {
    ENGLISH("English", "EN", "en-IN"),
    KANNADA("ಕನ್ನಡ", "KN", "kn-IN"),
    HINDI("हिन्दी", "HI", "hi-IN")
}

/**
 * Scrap material categories and dangerous item types from the Activity Book.
 * Note: The app NEVER labels any item as "safe" — only material type or possible danger.
 */
enum class ScrapMaterial(
    val labelEn: String,
    val labelKn: String,
    val labelHi: String,
    val binNameEn: String,
    val boxColor: Color,
    val binColor: Color,
    val isDangerous: Boolean
) {
    METAL(
        labelEn = "Metal",
        labelKn = "ಲೋಹ (Metal)",
        labelHi = "धातु (Metal)",
        binNameEn = "Grey Bin — Metal",
        boxColor = Color(0xFF1565C0),
        binColor = Color(0xFF546E7A),
        isDangerous = false
    ),
    CARDBOARD(
        labelEn = "Cardboard",
        labelKn = "ರಟ್ಟಿನ ಪೆಟ್ಟಿಗೆ (Cardboard)",
        labelHi = "गत्ता (Cardboard)",
        binNameEn = "Blue Bin — Paper/Cardboard",
        boxColor = Color(0xFF8D5524),
        binColor = Color(0xFF1E88E5),
        isDangerous = false
    ),
    PAPER(
        labelEn = "Paper",
        labelKn = "ಕಾಗದ (Paper)",
        labelHi = "कागज़ (Paper)",
        binNameEn = "Blue Bin — Paper/Cardboard",
        boxColor = Color(0xFF2874A6),
        binColor = Color(0xFF1E88E5),
        isDangerous = false
    ),
    PLASTIC(
        labelEn = "Plastic",
        labelKn = "ಪ್ಲಾಸ್ಟಿಕ್ (Plastic)",
        labelHi = "प्लास्टिक (Plastic)",
        binNameEn = "Yellow Bin — Plastic",
        boxColor = Color(0xFF00897B),
        binColor = Color(0xFFF9A825),
        isDangerous = false
    ),
    GLASS(
        labelEn = "Glass",
        labelKn = "ಗಾಜು (Glass)",
        labelHi = "कांच (Glass)",
        binNameEn = "Green Bin — Glass",
        boxColor = Color(0xFF2E7D32),
        binColor = Color(0xFF2E7D32),
        isDangerous = false
    ),
    BATTERY(
        labelEn = "Battery",
        labelKn = "ಬ್ಯಾಟರಿ (Battery)",
        labelHi = "बैटरी (Battery)",
        binNameEn = "Red Hazard Bin — Authorised Handler",
        boxColor = Color(0xFFD32F2F),
        binColor = Color(0xFFD32F2F),
        isDangerous = true
    ),
    BROKEN_GLASS(
        labelEn = "Broken glass",
        labelKn = "ಒಡೆದ ಗಾಜು (Broken glass)",
        labelHi = "टूटा हुआ कांच (Broken glass)",
        binNameEn = "Red Hazard Bin — Sharp Warning",
        boxColor = Color(0xFFC62828),
        binColor = Color(0xFFD32F2F),
        isDangerous = true
    ),
    CHEMICAL_BOTTLE(
        labelEn = "Chemical bottle",
        labelKn = "ರಾಸಾಯನಿಕ ಬಾಟಲಿ (Chemical)",
        labelHi = "रासायनिक बोतल (Chemical)",
        binNameEn = "Red Hazard Bin — Chemical",
        boxColor = Color(0xFFB71C1C),
        binColor = Color(0xFFD32F2F),
        isDangerous = true
    ),
    MEDICAL_WASTE(
        labelEn = "Medical / Syringe",
        labelKn = "ವೈದ್ಯಕೀಯ ತ್ಯಾಜ್ಯ (Medical)",
        labelHi = "मेडिकल कचरा (Medical)",
        binNameEn = "Red Hazard Bin — Biohazard",
        boxColor = Color(0xFFAD1457),
        binColor = Color(0xFFD32F2F),
        isDangerous = true
    );

    fun localizedName(language: ScrapLanguage): String = when (language) {
        ScrapLanguage.ENGLISH -> labelEn
        ScrapLanguage.KANNADA -> labelKn
        ScrapLanguage.HINDI -> labelHi
    }
}

/**
 * Normalized bounding box in image coordinates [0f..1f].
 */
data class NormalizedBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

enum class ScanEngineSource {
    CLOUD_AI,
    OFFLINE_MODEL,
    DEMO
}

data class DetectedScrapItem(
    val id: String = UUID.randomUUID().toString(),
    val material: ScrapMaterial,
    val confidence: Float, // 0f..1f
    val box: NormalizedBox,
    val subLabel: String? = null,
    val shortTip: String? = null
) {
    val isDangerous: Boolean get() = material.isDangerous
    val confidencePercent: Int get() = (confidence * 100).toInt().coerceIn(0, 100)
}

data class ScanAnalysisResult(
    val bitmap: Bitmap?,
    val isUnclear: Boolean,
    val unclearReason: String? = null,
    val items: List<DetectedScrapItem> = emptyList(),
    val capturedAt: String = currentFormattedTime(),
    val engineSource: ScanEngineSource = ScanEngineSource.DEMO
) {
    val dangerousItems: List<DetectedScrapItem> get() = items.filter { it.isDangerous }
    val hasDanger: Boolean get() = dangerousItems.isNotEmpty()
}

data class ScrapRecord(
    val id: String = UUID.randomUUID().toString(),
    val material: ScrapMaterial,
    val timeLabel: String = currentFormattedTime(),
    val dateLabel: String = "Today",
    val statusText: String = if (material.isDangerous) "Give to person in charge" else "Sorted ✓",
    val note: String = ""
)

data class WorkerProfile(
    val uid: String = "",
    val name: String = "Sorting Worker",
    val email: String = "",
    val role: String = "Material Sorting Worker",
    val centreName: String = "Local Scrap Sorting Centre",
    val isGuest: Boolean = false
)

enum class DemoScanPreset {
    MIXED_WITH_DANGER,
    CLEAN_RECYCLABLES,
    UNCLEAR_PHOTO
}

fun currentFormattedTime(): String {
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date()).lowercase(Locale.getDefault())
}

/**
 * Placeholder AI analyzer so the frontend works immediately on real photos & demo tests.
 *
 * TODO (After Google Colab Training):
 * Replace this mock analyzer with your TensorFlow Lite (YOLOv8 .tflite) model exported from
 * Google Colab, or send the Bitmap to your FastAPI/Cloud backend running your trained `best.pt`.
 */
object ScrapDemoAnalyzer {

    fun analyzePreset(preset: DemoScanPreset, bitmap: Bitmap? = null): ScanAnalysisResult {
        return when (preset) {
            DemoScanPreset.MIXED_WITH_DANGER -> ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = false,
                items = listOf(
                    DetectedScrapItem(
                        material = ScrapMaterial.METAL,
                        confidence = 0.91f,
                        box = NormalizedBox(0.08f, 0.45f, 0.40f, 0.72f)
                    ),
                    DetectedScrapItem(
                        material = ScrapMaterial.CARDBOARD,
                        confidence = 0.89f,
                        box = NormalizedBox(0.42f, 0.14f, 0.86f, 0.44f)
                    ),
                    DetectedScrapItem(
                        material = ScrapMaterial.PLASTIC,
                        confidence = 0.85f,
                        box = NormalizedBox(0.64f, 0.08f, 0.93f, 0.36f)
                    ),
                    DetectedScrapItem(
                        material = ScrapMaterial.BATTERY,
                        confidence = 0.72f,
                        box = NormalizedBox(0.50f, 0.48f, 0.78f, 0.78f)
                    ),
                    DetectedScrapItem(
                        material = ScrapMaterial.BROKEN_GLASS,
                        confidence = 0.69f,
                        box = NormalizedBox(0.14f, 0.12f, 0.56f, 0.40f)
                    )
                )
            )

            DemoScanPreset.CLEAN_RECYCLABLES -> ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = false,
                items = listOf(
                    DetectedScrapItem(
                        material = ScrapMaterial.CARDBOARD,
                        confidence = 0.92f,
                        box = NormalizedBox(0.10f, 0.16f, 0.52f, 0.54f)
                    ),
                    DetectedScrapItem(
                        material = ScrapMaterial.PLASTIC,
                        confidence = 0.87f,
                        box = NormalizedBox(0.55f, 0.22f, 0.88f, 0.62f)
                    ),
                    DetectedScrapItem(
                        material = ScrapMaterial.METAL,
                        confidence = 0.83f,
                        box = NormalizedBox(0.22f, 0.58f, 0.68f, 0.88f)
                    )
                )
            )

            DemoScanPreset.UNCLEAR_PHOTO -> ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = true,
                unclearReason = "The photo is dirty, crushed or the items are overlapping, so the app is not sure."
            )
        }
    }

    /**
     * When a user takes a real photo or picks one from gallery before the Colab model is wired up,
     * this simulates detection so they can test the full UI flow end-to-end.
     */
    fun analyzeRealPhotoDemo(bitmap: Bitmap): ScanAnalysisResult {
        // Simple brightness check: very dark photos trigger the "Photo not clear" screen
        val samplePixel = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        val r = (samplePixel shr 16) and 0xFF
        val g = (samplePixel shr 8) and 0xFF
        val b = samplePixel and 0xFF
        val brightness = (r + g + b) / 3
        return if (brightness < 28) {
            analyzePreset(DemoScanPreset.UNCLEAR_PHOTO, bitmap)
        } else {
            analyzePreset(DemoScanPreset.MIXED_WITH_DANGER, bitmap)
        }
    }

    fun initialSampleRecords(): List<ScrapRecord> = listOf(
        ScrapRecord(
            material = ScrapMaterial.CARDBOARD,
            timeLabel = "10:15 am",
            statusText = "Sorted ✓"
        ),
        ScrapRecord(
            material = ScrapMaterial.METAL,
            timeLabel = "10:17 am",
            statusText = "Sorted ✓"
        ),
        ScrapRecord(
            material = ScrapMaterial.PLASTIC,
            timeLabel = "10:21 am",
            statusText = "Sorted ✓"
        ),
        ScrapRecord(
            material = ScrapMaterial.BATTERY,
            timeLabel = "10:26 am",
            statusText = "Give to person in charge"
        )
    )
}

/**
 * Localized voice alert builder (English, Kannada, Hindi).
 */
object ScrapVoiceAlerts {
    fun buildSpeechText(result: ScanAnalysisResult, language: ScrapLanguage): String {
        if (result.isUnclear) {
            return when (language) {
                ScrapLanguage.ENGLISH -> "Photo is not clear. Please take the photo again or sort by hand."
                ScrapLanguage.KANNADA -> "ಫೋಟೋ ಸ್ಪಷ್ಟವಾಗಿಲ್ಲ. ದಯವಿಟ್ಟು ಮತ್ತೆ ಫೋಟೋ ತೆಗೆಯಿರಿ ಅಥವಾ ಕೈಯಿಂದ ಬೇರ್ಪಡಿಸಿ."
                ScrapLanguage.HINDI -> "फ़ोटो साफ़ नहीं है। कृपया दोबारा फ़ोटो लें या हाथ से अलग करें।"
            }
        }
        val names = result.items.map { it.material.localizedName(language) }.distinct().joinToString(", ")
        return if (result.hasDanger) {
            val count = result.dangerousItems.size
            when (language) {
                ScrapLanguage.ENGLISH ->
                    "Warning! $count possible dangerous items found. Do not touch with bare hands. Detected: $names."
                ScrapLanguage.KANNADA ->
                    "ಎಚ್ಚರಿಕೆ! $count ಅಪಾಯಕಾರಿ ವಸ್ತುಗಳು ಕಂಡುಬಂದಿವೆ. ಬರಿ ಕೈಯಿಂದ ಮುಟ್ಟಬೇಡಿ. ಕಂಡುಬಂದ ವಸ್ತುಗಳು: $names."
                ScrapLanguage.HINDI ->
                    "चेतावनी! $count संभावित खतरनाक वस्तुएं मिली हैं। नंगे हाथों से न छुएं। पाए गए आइटम: $names।"
            }
        } else {
            when (language) {
                ScrapLanguage.ENGLISH -> "Detected materials: $names. Please check carefully before sorting."
                ScrapLanguage.KANNADA -> "ಕಂಡುಬಂದ ವಸ್ತುಗಳು: $names. ಬೇರ್ಪಡಿಸುವ ಮೊದಲು ದಯವಿಟ್ಟು ಪರಿಶೀಲಿಸಿ."
                ScrapLanguage.HINDI -> "पाए गए पदार्थ: $names। अलग करने से पहले कृपया ध्यान से जांचें।"
            }
        }
    }
}
