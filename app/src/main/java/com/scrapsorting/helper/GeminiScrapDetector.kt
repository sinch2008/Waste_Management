package com.scrapsorting.helper

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Online Cloud AI scrap detector powered by the Gemini Developer Vision API.
 *
 * Uses a "Capture & Scan" flow: resizes & compresses the captured photo to <=1024px JPEG,
 * sends it with a strict JSON schema covering the 16 Goldilocks scrap/hazard classes,
 * and maps results directly into the app's 9 UI categories (ignoring `other_non_scrap`).
 */
class GeminiScrapDetector(
    private val apiKey: String = BuildConfig.GEMINI_API_KEY,
    private val primaryModel: String = "gemini-3.5-flash",
    private val fallbackModels: List<String> = listOf(
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-3.8-flash"
    )
) {

    fun analyze(bitmap: Bitmap): Result<ScanAnalysisResult> {
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("GEMINI_API_KEY is not configured"))
        }

        val jpegBase64 = encodeResizedJpegBase64(bitmap, maxDim = 1024, quality = 82)
        val requestBody = buildRequestJson(jpegBase64).toString()

        val modelsToTry = listOf(primaryModel) + fallbackModels
        var lastError: Exception = IllegalStateException("Gemini API request failed")

        for (modelName in modelsToTry) {
            try {
                val responseText = postToGemini(modelName, requestBody)
                val parsed = parseGeminiResponse(responseText, bitmap)
                Log.i(TAG, "Cloud AI ($modelName) succeeded with ${parsed.items.size} item(s)")
                return Result.success(parsed)
            } catch (e: RetryableGeminiException) {
                Log.w(TAG, "Model $modelName unavailable (${e.message}), trying next model")
                lastError = e
            } catch (e: java.net.SocketTimeoutException) {
                Log.w(TAG, "Model $modelName timed out, trying next model", e)
                lastError = e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini API error on $modelName: ${e.message}", e)
                return Result.failure(e)
            }
        }
        return Result.failure(lastError)
    }

    private fun postToGemini(modelName: String, jsonBody: String): String {
        val endpoint =
            "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$apiKey"
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }

        try {
            conn.outputStream.use { os ->
                os.write(jsonBody.toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            if (code == 404 || code == 429 || code in 500..599) {
                throw RetryableGeminiException("HTTP $code for $modelName: ${body.take(200)}")
            }
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from Gemini API: ${body.take(300)}")
            }
            return body
        } finally {
            conn.disconnect()
        }
    }

    private fun buildRequestJson(base64Jpeg: String): JSONObject {
        val categoriesEnum = JSONArray(GOLDILOCKS_16_CLASSES)

        val itemProperties = JSONObject().apply {
            put(
                "category",
                JSONObject().apply {
                    put("type", "STRING")
                    put("enum", categoriesEnum)
                }
            )
            put("confidence", JSONObject().apply { put("type", "NUMBER") })
            put("is_hazard", JSONObject().apply { put("type", "BOOLEAN") })
            put("short_tip", JSONObject().apply { put("type", "STRING") })
            put(
                "box_2d",
                JSONObject().apply {
                    put("type", "ARRAY")
                    put("items", JSONObject().apply { put("type", "INTEGER") })
                    put("description", "Bounding box [ymin, xmin, ymax, xmax] scaled 0 to 1000")
                }
            )
        }

        val responseSchema = JSONObject().apply {
            put("type", "OBJECT")
            put(
                "properties",
                JSONObject().apply {
                    put(
                        "items",
                        JSONObject().apply {
                            put("type", "ARRAY")
                            put(
                                "items",
                                JSONObject().apply {
                                    put("type", "OBJECT")
                                    put("properties", itemProperties)
                                    put(
                                        "required",
                                        JSONArray(listOf("category", "confidence", "is_hazard", "short_tip"))
                                    )
                                }
                            )
                        }
                    )
                }
            )
            put("required", JSONArray(listOf("items")))
        }

        val systemInstruction = JSONObject().apply {
            put(
                "parts",
                JSONArray().put(
                    JSONObject().put(
                        "text",
                        """
                        You are an AI scrap-sorting and worker-safety vision assistant for Indian recycling centres.
                        Inspect the photo carefully and detect every visible scrap or hazardous waste item.
                        Rules:
                        1. Classify each item strictly into one of the 16 enum categories.
                        2. Prioritize worker safety: flag batteries, e-waste, broken glass shards, aerosols, household chemical/cleaner bottles, syringes, needles, and medical consumables with is_hazard=true.
                        3. Never say an item is "safe". Keep short_tip to one concise actionable sorting or safety sentence.
                        4. Provide box_2d as [ymin, xmin, ymax, xmax] normalized 0..1000 when the item is clearly localized.
                        5. If the image is completely blurry, dark, or contains no scrap items, return an empty items array [].
                        """.trimIndent()
                    )
                )
            )
        }

        val userParts = JSONArray().apply {
            put(
                JSONObject().put(
                    "inline_data",
                    JSONObject().apply {
                        put("mime_type", "image/jpeg")
                        put("data", base64Jpeg)
                    }
                )
            )
            put(
                JSONObject().put(
                    "text",
                    "Identify all scrap and hazardous items in this photo and return structured JSON."
                )
            )
        }

        return JSONObject().apply {
            put("system_instruction", systemInstruction)
            put(
                "contents",
                JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("parts", userParts)
                    }
                )
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchema)
                }
            )
        }
    }

    private fun parseGeminiResponse(rawBody: String, bitmap: Bitmap): ScanAnalysisResult {
        val root = JSONObject(rawBody)
        val candidates = root.optJSONArray("candidates")
            ?: throw IllegalStateException("Gemini response missing candidates")
        if (candidates.length() == 0) {
            throw IllegalStateException("Gemini returned empty candidates")
        }
        val parts = candidates.getJSONObject(0)
            .optJSONObject("content")
            ?.optJSONArray("parts")
            ?: throw IllegalStateException("Gemini response missing content parts")

        // Gemini 3.x models may include a thought part before the JSON output part;
        // pick the last non-thought text part and strip any accidental markdown fences.
        var rawText = ""
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            if (part.optBoolean("thought", false)) continue
            val t = part.optString("text", "").trim()
            if (t.isNotEmpty()) rawText = t
        }
        if (rawText.isEmpty() && parts.length() > 0) {
            rawText = parts.getJSONObject(0).optString("text", "").trim()
        }
        val jsonText = rawText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val payload = JSONObject(jsonText)
        val itemsJson = payload.optJSONArray("items") ?: JSONArray()

        val detected = mutableListOf<DetectedScrapItem>()
        for (i in 0 until itemsJson.length()) {
            val obj = itemsJson.optJSONObject(i) ?: continue
            val category = obj.optString("category", "").trim().lowercase()
            val material = mapGoldilocksCategory(category) ?: continue // ignores other_non_scrap

            val confidence = obj.optDouble("confidence", 0.75).toFloat().coerceIn(0f, 1f)
            val shortTip = obj.optString("short_tip", "").trim().takeIf { it.isNotEmpty() }
            val box = parseBox2d(obj.optJSONArray("box_2d"), fallbackIndex = i)

            detected.add(
                DetectedScrapItem(
                    material = material,
                    confidence = confidence,
                    box = box,
                    subLabel = formatSubLabel(category),
                    shortTip = shortTip
                )
            )
        }

        val sorted = detected.sortedWith(
            compareByDescending<DetectedScrapItem> { it.isDangerous }
                .thenByDescending { it.confidence }
        )

        return if (sorted.isEmpty()) {
            ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = true,
                unclearReason = "Cloud AI could not clearly identify scrap items in this photo. Please retake in good light or sort by hand.",
                engineSource = ScanEngineSource.CLOUD_AI
            )
        } else {
            ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = false,
                items = sorted,
                engineSource = ScanEngineSource.CLOUD_AI
            )
        }
    }

    private fun parseBox2d(arr: JSONArray?, fallbackIndex: Int): NormalizedBox {
        if (arr != null && arr.length() == 4) {
            val yMin = (arr.optDouble(0, 150.0) / 1000.0).toFloat().coerceIn(0f, 1f)
            val xMin = (arr.optDouble(1, 150.0) / 1000.0).toFloat().coerceIn(0f, 1f)
            val yMax = (arr.optDouble(2, 850.0) / 1000.0).toFloat().coerceIn(0f, 1f)
            val xMax = (arr.optDouble(3, 850.0) / 1000.0).toFloat().coerceIn(0f, 1f)
            if (xMax - xMin >= 0.03f && yMax - yMin >= 0.03f) {
                return NormalizedBox(
                    left = min(xMin, xMax),
                    top = min(yMin, yMax),
                    right = max(xMin, xMax),
                    bottom = max(yMin, yMax)
                )
            }
        }
        // Clean staggered fallback box if box_2d was omitted
        val offset = ((fallbackIndex % 3) * 0.08f)
        return NormalizedBox(
            left = (0.12f + offset).coerceAtMost(0.55f),
            top = (0.14f + offset).coerceAtMost(0.55f),
            right = (0.86f - offset * 0.5f).coerceAtLeast(0.45f),
            bottom = (0.84f - offset * 0.5f).coerceAtLeast(0.45f)
        )
    }

    private fun encodeResizedJpegBase64(bitmap: Bitmap, maxDim: Int, quality: Int): String {
        val largest = max(bitmap.width, bitmap.height)
        val scaled = if (largest > maxDim) {
            val ratio = maxDim.toFloat() / largest.toFloat()
            Bitmap.createScaledBitmap(
                bitmap,
                max(1, (bitmap.width * ratio).roundToInt()),
                max(1, (bitmap.height * ratio).roundToInt()),
                true
            )
        } else {
            bitmap
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun mapGoldilocksCategory(category: String): ScrapMaterial? = when (category) {
        "metal_can_tin", "scrap_metal_foil" -> ScrapMaterial.METAL
        "cardboard_box", "tetra_pak" -> ScrapMaterial.CARDBOARD
        "paper_sheet_bag" -> ScrapMaterial.PAPER
        "rigid_plastic_bottle", "soft_plastic_film" -> ScrapMaterial.PLASTIC
        "intact_glass_bottle_jar" -> ScrapMaterial.GLASS
        "battery_cell", "ewaste_electronics" -> ScrapMaterial.BATTERY
        "broken_glass_shard" -> ScrapMaterial.BROKEN_GLASS
        "aerosol_spray_can", "chemical_hdpe_bottle" -> ScrapMaterial.CHEMICAL_BOTTLE
        "syringe_needle", "medical_consumable" -> ScrapMaterial.MEDICAL_WASTE
        "other_non_scrap" -> null
        else -> null
    }

    private fun formatSubLabel(category: String): String {
        return category.split("_")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
    }

    private class RetryableGeminiException(message: String) : Exception(message)

    companion object {
        private const val TAG = "GeminiScrapDetector"

        val GOLDILOCKS_16_CLASSES = listOf(
            "metal_can_tin",
            "scrap_metal_foil",
            "cardboard_box",
            "tetra_pak",
            "paper_sheet_bag",
            "rigid_plastic_bottle",
            "soft_plastic_film",
            "intact_glass_bottle_jar",
            "battery_cell",
            "ewaste_electronics",
            "broken_glass_shard",
            "aerosol_spray_can",
            "chemical_hdpe_bottle",
            "syringe_needle",
            "medical_consumable",
            "other_non_scrap"
        )
    }
}
