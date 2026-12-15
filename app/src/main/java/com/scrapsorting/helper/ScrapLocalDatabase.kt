package com.scrapsorting.helper

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Local active-learning correction record queued when a worker flags a wrong AI detection.
 */
data class DetectionFeedbackRecord(
    val id: String = UUID.randomUUID().toString(),
    val imagePath: String,
    val originalMaterial: String,
    val originalSubLabel: String,
    val originalConfidence: Float,
    val correctedMaterial: ScrapMaterial,
    val box: NormalizedBox,
    val isHighPriority: Boolean, // true for borderline 0.20..0.55 or any hazard correction
    val createdAtMillis: Long = System.currentTimeMillis(),
    val synced: Boolean = false
)

/**
 * Offline persistent SQLite database for:
 * 1. `scrap_records` — permanent digital register surviving app restarts.
 * 2. `detection_feedback` — active-learning correction queue for future model fine-tuning.
 */
class ScrapLocalDatabase(private val appContext: Context) :
    SQLiteOpenHelper(appContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS scrap_records (
                id TEXT PRIMARY KEY,
                material_name TEXT NOT NULL,
                time_label TEXT NOT NULL,
                date_label TEXT NOT NULL,
                status_text TEXT NOT NULL,
                note TEXT NOT NULL,
                created_at_millis INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS detection_feedback (
                id TEXT PRIMARY KEY,
                image_path TEXT NOT NULL,
                original_material TEXT NOT NULL,
                original_sub_label TEXT NOT NULL,
                original_confidence REAL NOT NULL,
                corrected_material TEXT NOT NULL,
                box_left REAL NOT NULL,
                box_top REAL NOT NULL,
                box_right REAL NOT NULL,
                box_bottom REAL NOT NULL,
                is_high_priority INTEGER NOT NULL,
                created_at_millis INTEGER NOT NULL,
                synced INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    // ---- Scrap Records CRUD ----

    fun loadAllRecords(): List<ScrapRecord> {
        val list = mutableListOf<ScrapRecord>()
        readableDatabase.query(
            "scrap_records",
            null,
            null,
            null,
            null,
            null,
            "created_at_millis DESC"
        ).use { cursor ->
            val idxId = cursor.getColumnIndexOrThrow("id")
            val idxMat = cursor.getColumnIndexOrThrow("material_name")
            val idxTime = cursor.getColumnIndexOrThrow("time_label")
            val idxDate = cursor.getColumnIndexOrThrow("date_label")
            val idxStatus = cursor.getColumnIndexOrThrow("status_text")
            val idxNote = cursor.getColumnIndexOrThrow("note")

            while (cursor.moveToNext()) {
                val matName = cursor.getString(idxMat)
                val material = ScrapMaterial.entries.firstOrNull { it.name == matName }
                    ?: continue
                list.add(
                    ScrapRecord(
                        id = cursor.getString(idxId),
                        material = material,
                        timeLabel = cursor.getString(idxTime),
                        dateLabel = cursor.getString(idxDate),
                        statusText = cursor.getString(idxStatus),
                        note = cursor.getString(idxNote)
                    )
                )
            }
        }
        return list
    }

    fun insertRecord(record: ScrapRecord) {
        val values = ContentValues().apply {
            put("id", record.id)
            put("material_name", record.material.name)
            put("time_label", record.timeLabel)
            put("date_label", record.dateLabel)
            put("status_text", record.statusText)
            put("note", record.note)
            put("created_at_millis", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict(
            "scrap_records",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun deleteRecord(id: String) {
        writableDatabase.delete("scrap_records", "id = ?", arrayOf(id))
    }

    // ---- Active Learning Feedback Queue ----

    fun saveFeedbackCorrection(
        bitmap: Bitmap?,
        originalItem: DetectedScrapItem,
        correctedMaterial: ScrapMaterial
    ): DetectionFeedbackRecord {
        val imagePath = saveFeedbackImage(bitmap)
        val isHighPriority = originalItem.isDangerous ||
            correctedMaterial.isDangerous ||
            (originalItem.confidence in 0.20f..0.55f)

        val feedback = DetectionFeedbackRecord(
            imagePath = imagePath,
            originalMaterial = originalItem.material.name,
            originalSubLabel = originalItem.subLabel.orEmpty(),
            originalConfidence = originalItem.confidence,
            correctedMaterial = correctedMaterial,
            box = originalItem.box,
            isHighPriority = isHighPriority
        )

        val values = ContentValues().apply {
            put("id", feedback.id)
            put("image_path", feedback.imagePath)
            put("original_material", feedback.originalMaterial)
            put("original_sub_label", feedback.originalSubLabel)
            put("original_confidence", feedback.originalConfidence)
            put("corrected_material", feedback.correctedMaterial.name)
            put("box_left", feedback.box.left)
            put("box_top", feedback.box.top)
            put("box_right", feedback.box.right)
            put("box_bottom", feedback.box.bottom)
            put("is_high_priority", if (feedback.isHighPriority) 1 else 0)
            put("created_at_millis", feedback.createdAtMillis)
            put("synced", 0)
        }
        writableDatabase.insertWithOnConflict(
            "detection_feedback",
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
        return feedback
    }

    fun countPendingFeedback(): Int {
        readableDatabase.rawQuery(
            "SELECT COUNT(*) FROM detection_feedback WHERE synced = 0",
            null
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.getInt(0) else 0
        }
    }

    private fun saveFeedbackImage(bitmap: Bitmap?): String {
        if (bitmap == null) return ""
        return try {
            val dir = File(appContext.filesDir, "feedback_images").apply { mkdirs() }
            val file = File(dir, "fb_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            file.absolutePath
        } catch (_: Exception) {
            ""
        }
    }

    companion object {
        private const val DB_NAME = "scrap_sorting_helper.db"
        private const val DB_VERSION = 1
    }
}
