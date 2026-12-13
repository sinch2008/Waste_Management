package com.scrapsorting.helper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min

/**
 * Offline YOLOv8 TensorFlow Lite (LiteRT) detector for scrap sorting.
 *
 * Loads `scrap_detector.tflite` and `labels.txt` from `app/src/main/assets/`.
 * Automatically supports both NCHW `[1, 3, H, W]` and NHWC `[1, H, W, 3]` inputs,
 * and both `[1, 4+C, N]` and `[1, N, 4+C]` YOLOv8 outputs.
 */
class ScrapTfliteDetector(
    context: Context,
    private val modelAssetName: String = "scrap_detector.tflite",
    private val labelsAssetName: String = "labels.txt",
    private val confidenceThreshold: Float = 0.22f,
    private val iouThreshold: Float = 0.45f,
    private val maxDetections: Int = 10
) : AutoCloseable {

    private var interpreter: Interpreter? = null
    private var labels: List<String> = emptyList()
    private var inputWidth: Int = 640
    private var inputHeight: Int = 640
    private var isNchw: Boolean = true
    private var initError: String? = null

    init {
        try {
            labels = loadLabels(context, labelsAssetName)
            val modelBuffer = loadModelFile(context, modelAssetName)
            val options = Interpreter.Options().apply {
                numThreads = 4
            }
            val tflite = Interpreter(modelBuffer, options)
            val inputShape = tflite.getInputTensor(0).shape()
            // Detect NCHW [1, 3, H, W] vs NHWC [1, H, W, 3]
            if (inputShape.size == 4 && inputShape[1] == 3) {
                isNchw = true
                inputHeight = inputShape[2]
                inputWidth = inputShape[3]
            } else if (inputShape.size == 4 && inputShape[3] == 3) {
                isNchw = false
                inputHeight = inputShape[1]
                inputWidth = inputShape[2]
            }
            interpreter = tflite
            Log.i(
                TAG,
                "Loaded $modelAssetName (${inputShape.contentToString()}, nchw=$isNchw, labels=${labels.size})"
            )
        } catch (e: Exception) {
            initError = e.message ?: "Could not load AI model from assets"
            Log.e(TAG, "Failed to initialize TFLite detector", e)
        }
    }

    val isReady: Boolean get() = interpreter != null

    fun analyze(bitmap: Bitmap): ScanAnalysisResult {
        val tflite = interpreter ?: return ScanAnalysisResult(
            bitmap = bitmap,
            isUnclear = true,
            unclearReason = "AI model not loaded (${initError ?: "missing $modelAssetName"}). Please check assets."
        )

        // Basic darkness check before running inference
        if (estimateBrightness(bitmap) < 22) {
            return ScanAnalysisResult(
                bitmap = bitmap,
                isUnclear = true,
                unclearReason = "The photo is too dark. Please move to better lighting and retake the photo."
            )
        }

        return try {
            val letterboxed = createLetterboxedBitmap(bitmap, inputWidth, inputHeight)
            val inputBuffer = bitmapToFloatBuffer(letterboxed.bitmap)

            val outputShape = tflite.getOutputTensor(0).shape()
            val dim1 = outputShape[1]
            val dim2 = outputShape[2]
            val outputArray = Array(1) { Array(dim1) { FloatArray(dim2) } }

            tflite.run(inputBuffer, outputArray)

            val rawDetections = parseYoloOutput(outputArray[0], dim1, dim2, letterboxed)
            val finalItems = applyNms(rawDetections).take(maxDetections)

            if (finalItems.isEmpty()) {
                ScanAnalysisResult(
                    bitmap = bitmap,
                    isUnclear = true,
                    unclearReason = "No scrap items could be identified clearly. Try holding the phone closer in good light or sort by hand."
                )
            } else {
                ScanAnalysisResult(
                    bitmap = bitmap,
                    isUnclear = false,
                    items = finalItems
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

    private fun bitmapToFloatBuffer(bitmap: Bitmap): ByteBuffer {
        val pixelCount = inputWidth * inputHeight
        val pixels = IntArray(pixelCount)
        bitmap.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)

        val buffer = ByteBuffer.allocateDirect(4 * 3 * pixelCount)
            .order(ByteOrder.nativeOrder())

        if (isNchw) {
            // [1, 3, H, W]: all R, then all G, then all B (normalized 0..1)
            for (i in 0 until pixelCount) {
                val p = pixels[i]
                buffer.putFloat(((p shr 16) and 0xFF) / 255.0f)
            }
            for (i in 0 until pixelCount) {
                val p = pixels[i]
                buffer.putFloat(((p shr 8) and 0xFF) / 255.0f)
            }
            for (i in 0 until pixelCount) {
                val p = pixels[i]
                buffer.putFloat((p and 0xFF) / 255.0f)
            }
        } else {
            // [1, H, W, 3]: interleaved RGB (normalized 0..1)
            for (i in 0 until pixelCount) {
                val p = pixels[i]
                buffer.putFloat(((p shr 16) and 0xFF) / 255.0f)
                buffer.putFloat(((p shr 8) and 0xFF) / 255.0f)
                buffer.putFloat((p and 0xFF) / 255.0f)
            }
        }
        buffer.rewind()
        return buffer
    }

    private data class LetterboxResult(
        val bitmap: Bitmap,
        val padLeftFrac: Float,
        val padTopFrac: Float,
        val contentWidthFrac: Float,
        val contentHeightFrac: Float
    )

    /**
     * Exact YOLO letterbox preprocessing: preserves aspect ratio and pads with RGB(114,114,114).
     */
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

    private fun parseYoloOutput(
        output: Array<FloatArray>,
        dim1: Int,
        dim2: Int,
        letterbox: LetterboxResult
    ): List<DetectedScrapItem> {
        // Standard YOLOv8/YOLO11 TFLite layout is [channels=4+numClasses, anchors=8400] (dim1 < dim2).
        // Also handle transposed [anchors=8400, channels=4+numClasses] if dim1 > dim2.
        val channelsFirst = dim1 < dim2
        val numChannels = if (channelsFirst) dim1 else dim2
        val numAnchors = if (channelsFirst) dim2 else dim1
        val numClasses = numChannels - 4
        if (numClasses <= 0) return emptyList()

        val detections = mutableListOf<DetectedScrapItem>()

        for (i in 0 until numAnchors) {
            var bestClass = -1
            var bestScore = confidenceThreshold

            for (c in 0 until numClasses) {
                val score = if (channelsFirst) output[4 + c][i] else output[i][4 + c]
                if (score > bestScore) {
                    bestScore = score
                    bestClass = c
                }
            }
            if (bestClass < 0) continue

            val labelName = labels.getOrNull(bestClass) ?: continue
            val material = mapLabelToScrapMaterial(labelName) ?: continue

            var cx = if (channelsFirst) output[0][i] else output[i][0]
            var cy = if (channelsFirst) output[1][i] else output[i][1]
            var w = if (channelsFirst) output[2][i] else output[i][2]
            var h = if (channelsFirst) output[3][i] else output[i][3]

            // Auto-normalize if the model outputs pixel coordinates (0..640) instead of (0..1)
            if (cx > 2f || cy > 2f || w > 2f || h > 2f) {
                cx /= inputWidth.toFloat()
                cy /= inputHeight.toFloat()
                w /= inputWidth.toFloat()
                h /= inputHeight.toFloat()
            }

            // Un-pad letterbox coordinates back to original image [0..1] space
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
                    box = NormalizedBox(left, top, right, bottom)
                )
            )
        }
        return detections
    }

    private fun applyNms(detections: List<DetectedScrapItem>): List<DetectedScrapItem> {
        val sorted = detections.sortedByDescending { it.confidence }.toMutableList()
        val selected = mutableListOf<DetectedScrapItem>()

        while (sorted.isNotEmpty()) {
            val best = sorted.removeAt(0)
            selected.add(best)
            sorted.removeAll { candidate ->
                candidate.material == best.material && computeIoU(best.box, candidate.box) > iouThreshold
            }
        }
        return selected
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
        return when {
            // Dangerous items first
            key.contains("battery") || key.contains("electronics") || key.contains("e-waste") -> ScrapMaterial.BATTERY
            key.contains("broken") && key.contains("glass") -> ScrapMaterial.BROKEN_GLASS
            key.contains("chemical") || key.contains("aerosol") || key.contains("pesticide") || key.contains("spray") -> ScrapMaterial.CHEMICAL_BOTTLE
            key.contains("medical") || key.contains("syringe") || key.contains("biological") || key.contains("bio") -> ScrapMaterial.MEDICAL_WASTE

            // Recyclable materials (supports both 12-class and 42-class granular taxonomies)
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
        try {
            interpreter?.close()
        } catch (_: Exception) {
        }
        interpreter = null
    }

    companion object {
        private const val TAG = "ScrapTfliteDetector"
    }
}
