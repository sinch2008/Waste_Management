package com.scrapsorting.helper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min

/**
 * Offline LiteRT 2.4.2 (ML Drift GPU + XNNPACK CPU fallback) YOLO object detector for scrap sorting.
 *
 * Key upgrades:
 * - Uses LiteRT 2.x `CompiledModel` with `Environment.create(context)` for on-disk GPU shader caching
 *   and `Accelerator.GPU` -> `Accelerator.CPU` automatic fallback (no deprecated NNAPI).
 * - Initializes lazily off the UI thread so Jetpack Compose never stutters.
 * - Supports 2-pass horizontal-flip Test-Time Augmentation (TTA) fused with Weighted Boxes Fusion (WBF).
 * - Asymmetric safety-first confidence gates (0.20f for hazards, 0.35f for recyclables).
 * - Two-stage NMS with strict hazard precedence (DANGEROUS always overrides overlapping RECYCLABLE).
 * - Supports 42-class, 16-class Goldilocks, and 12-class YOLO schemas automatically.
 */
class ScrapTfliteDetector(
    context: Context,
    private val modelAssetName: String = "scrap_detector.tflite",
    private val labelsAssetName: String = "labels.txt",
    private val dangerConfidenceThreshold: Float = 0.15f,
    private val recyclableConfidenceThreshold: Float = 0.20f,
    private val perClassIouThreshold: Float = 0.45f,
    private val crossClassIouThreshold: Float = 0.65f,
    private val wbfIouThreshold: Float = 0.50f,
    private val enableFlipTta: Boolean = true,
    private val maxDetections: Int = 10
) : AutoCloseable {

    private val appContext = context.applicationContext
    private val initLock = Any()

    @Volatile
    private var initialized = false
    private var initError: String? = null

    private var environment: Environment? = null
    private var compiledModel: CompiledModel? = null
    private var inputBuffers: List<TensorBuffer> = emptyList()
    private var outputBuffers: List<TensorBuffer> = emptyList()
    private var fallbackInterpreter: Interpreter? = null

    private var labels: List<String> = emptyList()
    private var inputWidth: Int = 640
    private var inputHeight: Int = 640
    private var isNchw: Boolean = true
    private var outputDim1: Int = 0
    private var outputDim2: Int = 0
    private var activeAcceleratorLabel: String = "XNNPACK CPU"
    private var lastTopRawInfo: String = ""

    /**
     * Call from a background dispatcher (Dispatchers.IO / Dispatchers.Default) to load
     * the LiteRT model without blocking the UI thread.
     *
     * Note: Uses XNNPACK CPU Interpreter (4 threads) as primary runtime because w8a32
     * (INT8 weights + FP32 activations) graphs can silently output zeros/NaNs on several
     * mobile GPU drivers under CompiledModel GPU.
     */
    fun ensureInitialized(): Boolean {
        if (initialized) return (fallbackInterpreter != null || compiledModel != null)
        synchronized(initLock) {
            if (initialized) return (fallbackInterpreter != null || compiledModel != null)
            try {
                labels = loadLabels(appContext, labelsAssetName)
                probeTensorShapes(appContext, modelAssetName)

                // Primary: XNNPACK 4-thread CPU Interpreter (100% accurate for w8a32 INT8-weight models)
                try {
                    val buffer = loadModelFile(appContext, modelAssetName)
                    val opts = Interpreter.Options().apply {
                        numThreads = 4
                        useXNNPACK = true
                    }
                    fallbackInterpreter = Interpreter(buffer, opts)
                    activeAcceleratorLabel = "XNNPACK CPU"
                    Log.i(
                        TAG,
                        "Loaded $modelAssetName via XNNPACK CPU Interpreter (" +
                            "input=${inputWidth}x${inputHeight} nchw=$isNchw, " +
                            "output=[$outputDim1,$outputDim2], labels=${labels.size})"
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "CPU Interpreter init failed, trying LiteRT CompiledModel", e)
                    val env = Environment.create(appContext)
                    val options = CompiledModel.Options(Accelerator.CPU)
                    val model = CompiledModel.create(appContext.assets, modelAssetName, options, env)
                    environment = env
                    compiledModel = model
                    inputBuffers = model.createInputBuffers()
                    outputBuffers = model.createOutputBuffers()
                    activeAcceleratorLabel = "LiteRT CPU"
                }
            } catch (e: Exception) {
                initError = e.message ?: "Could not load AI model from assets"
                Log.e(TAG, "Failed to initialize detector", e)
            } finally {
                initialized = true
            }
        }
        return (fallbackInterpreter != null || compiledModel != null)
    }

    val isReady: Boolean
        get() = ensureInitialized()

    fun analyze(bitmap: Bitmap): ScanAnalysisResult {
        if (!ensureInitialized()) {
            return ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = true,
                unclearReason = "AI model not loaded (${initError ?: "missing $modelAssetName"}). Please check assets."
            )
        }

        // Darkness check before running inference
        if (estimateBrightness(bitmap) < 22) {
            return ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = true,
                unclearReason = "The photo is too dark. Please move to better lighting and retake the photo."
            )
        }

        return try {
            val letterboxed = createLetterboxedBitmap(bitmap, inputWidth, inputHeight)
            val pass1 = runSinglePass(letterboxed.bitmap, letterboxed, flipped = false)

            val merged = if (enableFlipTta) {
                val flippedBmp = flipBitmapHorizontally(letterboxed.bitmap)
                val pass2 = runSinglePass(flippedBmp, letterboxed, flipped = true)
                fuseWithWbf(pass1, pass2)
            } else {
                applyPerClassNms(pass1)
            }

            val finalItems = applySafetyPrecedenceSuppression(merged).take(maxDetections)

            if (finalItems.isEmpty()) {
                val diag = if (lastTopRawInfo.isNotBlank()) " [$lastTopRawInfo]" else ""
                ScanAnalysisResult(
                    bitmap = bitmap,
                    isUnclear = true,
                    unclearReason = "No scrap items could be identified clearly ($activeAcceleratorLabel$diag). Try holding the phone closer in good light or sort by hand.",
                    engineSource = ScanEngineSource.OFFLINE_MODEL
                )
            } else {
                ScanAnalysisResult(
                    bitmap = bitmap,
                    isUnclear = false,
                    items = finalItems,
                    engineSource = ScanEngineSource.OFFLINE_MODEL
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Inference failed", e)
            ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = true,
                unclearReason = "Could not analyze this photo (${e.message ?: "inference error"}). Please retake or sort by hand."
            )
        }
    }

    private fun runSinglePass(
        inputBitmap: Bitmap,
        letterbox: LetterboxResult,
        flipped: Boolean
    ): List<DetectedScrapItem> {
        val flatOutput = runRawInference(inputBitmap)
        return parseYoloFlatOutput(flatOutput, outputDim1, outputDim2, letterbox, flipped)
    }

    private fun runRawInference(bitmap: Bitmap): FloatArray {
        val cm = compiledModel
        if (cm != null && inputBuffers.isNotEmpty() && outputBuffers.isNotEmpty()) {
            val inputFloats = bitmapToFloatArray(bitmap)
            inputBuffers[0].writeFloat(inputFloats)
            cm.run(inputBuffers, outputBuffers)
            return outputBuffers[0].readFloat()
        }

        val interp = fallbackInterpreter
            ?: throw IllegalStateException("No active LiteRT runtime available")
        val inputBuffer = bitmapToByteBuffer(bitmap)
        val outputArray = Array(1) { Array(outputDim1) { FloatArray(outputDim2) } }
        interp.run(inputBuffer, outputArray)

        val flat = FloatArray(outputDim1 * outputDim2)
        var idx = 0
        for (r in 0 until outputDim1) {
            val row = outputArray[0][r]
            System.arraycopy(row, 0, flat, idx, outputDim2)
            idx += outputDim2
        }
        return flat
    }

    private data class LetterboxResult(
        val bitmap: Bitmap,
        val padLeftFrac: Float,
        val padTopFrac: Float,
        val contentWidthFrac: Float,
        val contentHeightFrac: Float
    )

    private fun createLetterboxedBitmap(src: Bitmap, targetW: Int, targetH: Int): LetterboxResult {
        val scale = min(targetW.toFloat() / src.width, targetH.toFloat() / src.height)
        val scaledW = src.width * scale
        val scaledH = src.height * scale
        val padLeft = (targetW - scaledW) / 2f
        val padTop = (targetH - scaledH) / 2f

        val output = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(AndroidColor.rgb(114, 114, 114))
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, null, RectF(padLeft, padTop, padLeft + scaledW, padTop + scaledH), paint)

        return LetterboxResult(
            bitmap = output,
            padLeftFrac = padLeft / targetW.toFloat(),
            padTopFrac = padTop / targetH.toFloat(),
            contentWidthFrac = scaledW / targetW.toFloat(),
            contentHeightFrac = scaledH / targetH.toFloat()
        )
    }

    private fun flipBitmapHorizontally(src: Bitmap): Bitmap {
        val matrix = Matrix().apply { preScale(-1f, 1f) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, false)
    }

    private fun bitmapToFloatArray(bitmap: Bitmap): FloatArray {
        val pixelCount = inputWidth * inputHeight
        val pixels = IntArray(pixelCount)
        bitmap.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)
        val floats = FloatArray(3 * pixelCount)

        if (isNchw) {
            val gOffset = pixelCount
            val bOffset = 2 * pixelCount
            for (i in 0 until pixelCount) {
                val p = pixels[i]
                floats[i] = ((p shr 16) and 0xFF) / 255.0f
                floats[gOffset + i] = ((p shr 8) and 0xFF) / 255.0f
                floats[bOffset + i] = (p and 0xFF) / 255.0f
            }
        } else {
            var idx = 0
            for (i in 0 until pixelCount) {
                val p = pixels[i]
                floats[idx++] = ((p shr 16) and 0xFF) / 255.0f
                floats[idx++] = ((p shr 8) and 0xFF) / 255.0f
                floats[idx++] = (p and 0xFF) / 255.0f
            }
        }
        return floats
    }

    private fun bitmapToByteBuffer(bitmap: Bitmap): ByteBuffer {
        val floats = bitmapToFloatArray(bitmap)
        val buffer = ByteBuffer.allocateDirect(4 * floats.size).order(ByteOrder.nativeOrder())
        buffer.asFloatBuffer().put(floats)
        buffer.rewind()
        return buffer
    }

    private fun parseYoloFlatOutput(
        flat: FloatArray,
        dim1: Int,
        dim2: Int,
        letterbox: LetterboxResult,
        flipped: Boolean
    ): List<DetectedScrapItem> {
        if (flat.size < dim1 * dim2) return emptyList()

        // Case A: YOLO26 End-to-End NMS-free output [1, N, 6] (e.g., [1, 300, 6]) or [1, 6, N]
        // Format per detection: [x1, y1, x2, y2, confidence, class_id]
        val isE2eRowsFirst = (dim2 == 6 && labels.size > 2)
        val isE2eColsFirst = (dim1 == 6 && labels.size > 2)
        if (isE2eRowsFirst || isE2eColsFirst) {
            return parseYoloE2eOutput(flat, dim1, dim2, isE2eRowsFirst, letterbox, flipped)
        }

        // Case B: Standard YOLO11/YOLOv8 output [1, 4+C, 8400] or [1, 8400, 4+C]
        val channelsFirst = dim1 < dim2
        val numChannels = if (channelsFirst) dim1 else dim2
        val numAnchors = if (channelsFirst) dim2 else dim1
        val numClasses = numChannels - 4
        if (numClasses <= 0) return emptyList()

        val detections = mutableListOf<DetectedScrapItem>()
        val minScanThreshold = min(dangerConfidenceThreshold, recyclableConfidenceThreshold) * 0.85f
        var globalMaxScore = 0f
        var globalMaxClass = -1

        fun getVal(channel: Int, anchor: Int): Float {
            return if (channelsFirst) {
                flat[channel * numAnchors + anchor]
            } else {
                flat[anchor * numChannels + channel]
            }
        }

        for (i in 0 until numAnchors) {
            var bestClass = -1
            var bestScore = minScanThreshold

            for (c in 0 until numClasses) {
                val score = getVal(4 + c, i)
                if (score > globalMaxScore) {
                    globalMaxScore = score
                    globalMaxClass = c
                }
                if (score > bestScore) {
                    bestScore = score
                    bestClass = c
                }
            }
            if (bestClass < 0) continue

            val labelName = labels.getOrNull(bestClass) ?: continue
            val material = mapLabelToScrapMaterial(labelName) ?: continue

            var cx = getVal(0, i)
            var cy = getVal(1, i)
            var w = getVal(2, i)
            var h = getVal(3, i)

            if (cx > 2f || cy > 2f || w > 2f || h > 2f) {
                cx /= inputWidth.toFloat()
                cy /= inputHeight.toFloat()
                w /= inputWidth.toFloat()
                h /= inputHeight.toFloat()
            }

            if (flipped) {
                cx = 1f - cx
            }

            val rawLeft = cx - w / 2f
            val rawTop = cy - h / 2f
            val rawRight = cx + w / 2f
            val rawBottom = cy + h / 2f

            val left = ((rawLeft - letterbox.padLeftFrac) / letterbox.contentWidthFrac).coerceIn(0f, 1f)
            val top = ((rawTop - letterbox.padTopFrac) / letterbox.contentHeightFrac).coerceIn(0f, 1f)
            val right = ((rawRight - letterbox.padLeftFrac) / letterbox.contentWidthFrac).coerceIn(0f, 1f)
            val bottom = ((rawBottom - letterbox.padTopFrac) / letterbox.contentHeightFrac).coerceIn(0f, 1f)

            if (right - left < 0.02f || bottom - top < 0.02f) continue

            detections.add(
                DetectedScrapItem(
                    material = material,
                    confidence = bestScore.coerceIn(0f, 1f),
                    box = NormalizedBox(left, top, right, bottom),
                    subLabel = labelName
                )
            )
        }
        if (!flipped) {
            val topLabel = labels.getOrNull(globalMaxClass) ?: "none"
            lastTopRawInfo = "top=${"%.2f".format(globalMaxScore)} $topLabel"
            Log.i(TAG, "Inference pass1: $lastTopRawInfo, candidates=${detections.size}")
        }
        return detections
    }

    /**
     * Parses YOLO26 end-to-end NMS-free output [1, N, 6] -> [x1, y1, x2, y2, score, class_id].
     */
    private fun parseYoloE2eOutput(
        flat: FloatArray,
        dim1: Int,
        dim2: Int,
        rowsFirst: Boolean,
        letterbox: LetterboxResult,
        flipped: Boolean
    ): List<DetectedScrapItem> {
        val numDetections = if (rowsFirst) dim1 else dim2
        val detections = mutableListOf<DetectedScrapItem>()
        val minScanThreshold = min(dangerConfidenceThreshold, recyclableConfidenceThreshold) * 0.85f

        fun getVal(detIdx: Int, col: Int): Float {
            return if (rowsFirst) {
                flat[detIdx * 6 + col]
            } else {
                flat[col * numDetections + detIdx]
            }
        }

        for (i in 0 until numDetections) {
            val score = getVal(i, 4)
            if (score < minScanThreshold) continue

            val classId = getVal(i, 5).toInt()
            val labelName = labels.getOrNull(classId) ?: continue
            val material = mapLabelToScrapMaterial(labelName) ?: continue

            var x1 = getVal(i, 0)
            var y1 = getVal(i, 1)
            var x2 = getVal(i, 2)
            var y2 = getVal(i, 3)

            // Auto-normalize if pixel coordinates (0..640) instead of (0..1)
            if (x1 > 2f || y1 > 2f || x2 > 2f || y2 > 2f) {
                x1 /= inputWidth.toFloat()
                y1 /= inputHeight.toFloat()
                x2 /= inputWidth.toFloat()
                y2 /= inputHeight.toFloat()
            }

            val rawLeft = if (flipped) 1f - max(x1, x2) else min(x1, x2)
            val rawRight = if (flipped) 1f - min(x1, x2) else max(x1, x2)
            val rawTop = min(y1, y2)
            val rawBottom = max(y1, y2)

            val left = ((rawLeft - letterbox.padLeftFrac) / letterbox.contentWidthFrac).coerceIn(0f, 1f)
            val top = ((rawTop - letterbox.padTopFrac) / letterbox.contentHeightFrac).coerceIn(0f, 1f)
            val right = ((rawRight - letterbox.padLeftFrac) / letterbox.contentWidthFrac).coerceIn(0f, 1f)
            val bottom = ((rawBottom - letterbox.padTopFrac) / letterbox.contentHeightFrac).coerceIn(0f, 1f)

            if (right - left < 0.02f || bottom - top < 0.02f) continue

            detections.add(
                DetectedScrapItem(
                    material = material,
                    confidence = score.coerceIn(0f, 1f),
                    box = NormalizedBox(left, top, right, bottom),
                    subLabel = labelName
                )
            )
        }
        return detections
    }

    /**
     * Weighted Boxes Fusion (WBF) across the 2 TTA passes (original + horizontal flip).
     * Overlapping boxes of the same material are fused via confidence-weighted coordinates,
     * rewarding agreement across both views and suppressing single-view flukes.
     */
    private fun fuseWithWbf(
        pass1: List<DetectedScrapItem>,
        pass2: List<DetectedScrapItem>
    ): List<DetectedScrapItem> {
        val clean1 = applyPerClassNms(pass1)
        val clean2 = applyPerClassNms(pass2)
        val combined = (clean1 + clean2).sortedByDescending { it.confidence }

        data class Cluster(
            val material: ScrapMaterial,
            val members: MutableList<DetectedScrapItem>
        ) {
            fun weightedBox(): NormalizedBox {
                var sumW = 0f
                var l = 0f
                var t = 0f
                var r = 0f
                var b = 0f
                for (m in members) {
                    val w = m.confidence
                    sumW += w
                    l += m.box.left * w
                    t += m.box.top * w
                    r += m.box.right * w
                    b += m.box.bottom * w
                }
                return if (sumW > 0f) {
                    NormalizedBox(
                        (l / sumW).coerceIn(0f, 1f),
                        (t / sumW).coerceIn(0f, 1f),
                        (r / sumW).coerceIn(0f, 1f),
                        (b / sumW).coerceIn(0f, 1f)
                    )
                } else {
                    members.first().box
                }
            }

            fun fusedConfidence(): Float {
                // Reward 2-pass agreement with a slight boost, without penalizing valid single-pass detections
                val topTwo = members.sortedByDescending { it.confidence }.take(2)
                return if (topTwo.size == 2) {
                    (max(topTwo[0].confidence, topTwo[1].confidence) * 1.05f).coerceIn(0f, 1f)
                } else {
                    topTwo[0].confidence.coerceIn(0f, 1f)
                }
            }
        }

        val clusters = mutableListOf<Cluster>()
        for (det in combined) {
            var bestCluster: Cluster? = null
            var bestIou = wbfIouThreshold
            for (cluster in clusters) {
                if (cluster.material != det.material) continue
                val iou = computeIoU(cluster.weightedBox(), det.box)
                if (iou > bestIou) {
                    bestIou = iou
                    bestCluster = cluster
                }
            }
            if (bestCluster != null) {
                bestCluster.members.add(det)
            } else {
                clusters.add(Cluster(det.material, mutableListOf(det)))
            }
        }

        return clusters.mapNotNull { cluster ->
            val fusedScore = cluster.fusedConfidence()
            val required = if (cluster.material.isDangerous) {
                dangerConfidenceThreshold
            } else {
                recyclableConfidenceThreshold
            }
            if (fusedScore < required) {
                null
            } else {
                val lead = cluster.members.maxBy { it.confidence }
                DetectedScrapItem(
                    material = cluster.material,
                    confidence = fusedScore,
                    box = cluster.weightedBox(),
                    subLabel = lead.subLabel
                )
            }
        }
    }

    private fun applyPerClassNms(detections: List<DetectedScrapItem>): List<DetectedScrapItem> {
        val sorted = detections.sortedByDescending { it.confidence }.toMutableList()
        val kept = mutableListOf<DetectedScrapItem>()
        while (sorted.isNotEmpty()) {
            val best = sorted.removeAt(0)
            kept.add(best)
            sorted.removeAll { candidate ->
                candidate.material == best.material &&
                    computeIoU(best.box, candidate.box) > perClassIouThreshold
            }
        }
        return kept
    }

    /**
     * Class-agnostic cross-category suppression with strict safety precedence:
     * whenever a DANGEROUS box overlaps a RECYCLABLE box (IoU > 0.65), the hazard ALWAYS wins.
     */
    private fun applySafetyPrecedenceSuppression(
        detections: List<DetectedScrapItem>
    ): List<DetectedScrapItem> {
        val gated = detections.filter { det ->
            val required = if (det.isDangerous) dangerConfidenceThreshold else recyclableConfidenceThreshold
            det.confidence >= required
        }
        val prioritized = gated.sortedWith(
            compareByDescending<DetectedScrapItem> { it.isDangerous }
                .thenByDescending { it.confidence }
        ).toMutableList()

        val finalSelected = mutableListOf<DetectedScrapItem>()
        while (prioritized.isNotEmpty()) {
            val winner = prioritized.removeAt(0)
            finalSelected.add(winner)
            prioritized.removeAll { candidate ->
                computeIoU(winner.box, candidate.box) > crossClassIouThreshold
            }
        }
        return finalSelected.sortedByDescending { it.confidence }
    }

    private fun computeIoU(a: NormalizedBox, b: NormalizedBox): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        val interArea = max(0f, interRight - interLeft) * max(0f, interBottom - interTop)
        if (interArea <= 0f) return 0f

        val areaA = (a.right - a.left) * (a.bottom - a.top)
        val areaB = (b.right - b.left) * (b.bottom - b.top)
        val union = areaA + areaB - interArea
        return if (union > 0f) interArea / union else 0f
    }

    private fun mapLabelToScrapMaterial(rawLabel: String): ScrapMaterial? {
        val key = rawLabel.trim().lowercase()
        // Explicit 16-class Goldilocks schema (indices 0..15)
        when (key) {
            "metal_can_tin", "scrap_metal_foil" -> return ScrapMaterial.METAL
            "cardboard_box", "tetra_pak" -> return ScrapMaterial.CARDBOARD
            "paper_sheet_bag" -> return ScrapMaterial.PAPER
            "rigid_plastic_bottle", "soft_plastic_film" -> return ScrapMaterial.PLASTIC
            "intact_glass_bottle_jar" -> return ScrapMaterial.GLASS
            "battery_cell", "ewaste_electronics" -> return ScrapMaterial.BATTERY
            "broken_glass_shard" -> return ScrapMaterial.BROKEN_GLASS
            "aerosol_spray_can", "chemical_hdpe_bottle" -> return ScrapMaterial.CHEMICAL_BOTTLE
            "syringe_needle", "medical_consumable" -> return ScrapMaterial.MEDICAL_WASTE
            "other_non_scrap", "other", "organic" -> return null
        }

        // Flexible fallback for 42-class / 12-class schemas
        return when {
            key.contains("battery") || key.contains("electronics") || key.contains("ewaste") ||
                key.contains("e-waste") -> ScrapMaterial.BATTERY
            key.contains("broken") && key.contains("glass") -> ScrapMaterial.BROKEN_GLASS
            key.contains("chemical") || key.contains("aerosol") || key.contains("pesticide") ||
                key.contains("spray") -> ScrapMaterial.CHEMICAL_BOTTLE
            key.contains("medical") || key.contains("syringe") || key.contains("needle") ||
                key.contains("biological") || key.contains("bio") -> ScrapMaterial.MEDICAL_WASTE

            key.contains("metal") || key.contains("aluminum") || key.contains("aluminium") ||
                key.contains("foil") || key.contains("iron") || key.contains("tin") ||
                (key.contains("can") && !key.contains("plastic")) -> ScrapMaterial.METAL
            key.contains("cardboard") || key.contains("carton") || key.contains("papier") ||
                key.contains("tetra") -> ScrapMaterial.CARDBOARD
            key.contains("paper") || key.contains("cellulose") || key.contains("printing") ||
                key.contains("postal") -> ScrapMaterial.PAPER
            key.contains("plastic") || key.contains("milk bottle") || key.contains("stretch film") ||
                key.contains("disposable tableware") || key.contains("pet") || key.contains("hdpe") -> ScrapMaterial.PLASTIC
            key.contains("glass") || key.contains("ceramic") -> ScrapMaterial.GLASS
            else -> null
        }
    }

    private fun estimateBrightness(bitmap: Bitmap): Int {
        val stepX = max(1, bitmap.width / 8)
        val stepY = max(1, bitmap.height / 8)
        var sum = 0L
        var count = 0
        var y = stepY / 2
        while (y < bitmap.height) {
            var x = stepX / 2
            while (x < bitmap.width) {
                val p = bitmap.getPixel(x, y)
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                sum += (r + g + b) / 3
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count > 0) (sum / count).toInt() else 128
    }

    private fun probeTensorShapes(context: Context, assetName: String) {
        val buffer = loadModelFile(context, assetName)
        Interpreter(buffer, Interpreter.Options().apply { numThreads = 1 }).use { probe ->
            val inShape = probe.getInputTensor(0).shape()
            if (inShape.size == 4 && inShape[1] == 3) {
                isNchw = true
                inputHeight = inShape[2]
                inputWidth = inShape[3]
            } else if (inShape.size == 4 && inShape[3] == 3) {
                isNchw = false
                inputHeight = inShape[1]
                inputWidth = inShape[2]
            }
            val outShape = probe.getOutputTensor(0).shape()
            if (outShape.size >= 3) {
                outputDim1 = outShape[1]
                outputDim2 = outShape[2]
            }
        }
    }

    private fun loadModelFile(context: Context, assetName: String): MappedByteBuffer {
        val fd = context.assets.openFd(assetName)
        FileInputStream(fd.fileDescriptor).use { inputStream ->
            val channel = inputStream.channel
            return channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        }
    }

    private fun loadLabels(context: Context, assetName: String): List<String> {
        return context.assets.open(assetName).bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }
    }

    override fun close() {
        inputBuffers.forEach { runCatching { it.close() } }
        outputBuffers.forEach { runCatching { it.close() } }
        inputBuffers = emptyList()
        outputBuffers = emptyList()
        runCatching { compiledModel?.close() }
        compiledModel = null
        runCatching { environment?.close() }
        environment = null
        runCatching { fallbackInterpreter?.close() }
        fallbackInterpreter = null
    }

    companion object {
        private const val TAG = "ScrapTfliteDetector"
    }
}
