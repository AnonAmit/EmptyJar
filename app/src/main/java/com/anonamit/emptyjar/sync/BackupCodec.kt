package com.anonamit.emptyjar.sync

import com.anonamit.emptyjar.data.JarSettings
import com.anonamit.emptyjar.data.Note
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

/** A full EmptyJar backup as stored in Drive (`emptyjar-backup.json`). */
data class BackupData(
    val version: Int,
    val exportedAt: Long,
    val deviceId: String,
    val notes: List<Note>,
    val settings: JarSettings
)

/**
 * Encodes/decodes the Drive backup JSON (org.json, no extra dependency).
 *
 * Format v1:
 * {
 *   "version": 1, "exportedAt": <millis>, "deviceId": "<uuid>",
 *   "notes": [ {uuid, text, mood, createdAt, updatedAt, deletedAt, year} ],
 *   "settings": {breakDateMillis, sealNotes, reminderEnabled,
 *                reminderHour, reminderMinute, openedYear, updatedAt,
 *                hapticsEnabled, soundEnabled, reducedMotion, qualityMode}
 * }
 *
 * The last four settings keys are additive (v2.0.0): older backups
 * without them decode with defaults, and older app versions ignore
 * the unknown keys, so CURRENT_VERSION stays 1.
 *
 * Tombstones (deletedAt != null) are included so deletions propagate.
 */
object BackupCodec {

    const val CURRENT_VERSION = 1

    fun encode(notes: List<Note>, settings: JarSettings, deviceId: String): String {
        val notesArray = JSONArray()
        notes.sortedBy { it.uuid }.forEach { note ->
            notesArray.put(
                JSONObject()
                    .put("uuid", note.uuid)
                    .put("text", note.text)
                    .put("mood", note.mood ?: JSONObject.NULL)
                    .put("createdAt", note.createdAt)
                    .put("updatedAt", note.updatedAt)
                    .put("deletedAt", note.deletedAt ?: JSONObject.NULL)
                    .put("year", note.year)
            )
        }
        val settingsJson = JSONObject()
            .put("breakDateMillis", settings.breakDateMillis)
            .put("sealNotes", settings.sealNotes)
            .put("reminderEnabled", settings.reminderEnabled)
            .put("reminderHour", settings.reminderHour)
            .put("reminderMinute", settings.reminderMinute)
            .put("openedYear", settings.openedYear)
            .put("updatedAt", settings.updatedAt)
            .put("hapticsEnabled", settings.hapticsEnabled)
            .put("soundEnabled", settings.soundEnabled)
            .put("reducedMotion", settings.reducedMotion)
            .put("qualityMode", settings.qualityMode)

        return JSONObject()
            .put("version", CURRENT_VERSION)
            .put("exportedAt", System.currentTimeMillis())
            .put("deviceId", deviceId)
            .put("notes", notesArray)
            .put("settings", settingsJson)
            .toString()
    }

    /** Returns null if the payload is not a readable EmptyJar backup. */
    fun decode(json: String): BackupData? {
        return try {
            val root = JSONObject(json)
            val version = root.optInt("version", 0)
            if (version < 1) return null

            val notesArray = root.optJSONArray("notes") ?: JSONArray()
            val notes = buildList {
                for (i in 0 until notesArray.length()) {
                    val item = notesArray.optJSONObject(i) ?: continue
                    val uuid = item.optString("uuid")
                    if (uuid.isBlank()) continue
                    add(
                        Note(
                            uuid = uuid,
                            text = item.optString("text"),
                            mood = if (item.isNull("mood")) null
                            else item.optString("mood").takeIf { it.isNotBlank() },
                            createdAt = item.optLong("createdAt"),
                            updatedAt = item.optLong("updatedAt"),
                            deletedAt = if (item.isNull("deletedAt")) null
                            else item.optLong("deletedAt"),
                            year = item.optInt("year")
                        )
                    )
                }
            }

            val s = root.optJSONObject("settings") ?: JSONObject()
            val settings = JarSettings(
                breakDateMillis = s.optLong("breakDateMillis"),
                sealNotes = s.optBoolean("sealNotes", false),
                reminderEnabled = s.optBoolean("reminderEnabled", true),
                reminderHour = s.optInt("reminderHour", 21),
                reminderMinute = s.optInt("reminderMinute", 0),
                openedYear = s.optInt("openedYear", 0),
                updatedAt = s.optLong("updatedAt", 0),
                // Absent in pre-v2.0.0 backups: fall back to defaults.
                hapticsEnabled = s.optBoolean("hapticsEnabled", true),
                soundEnabled = s.optBoolean("soundEnabled", true),
                reducedMotion = s.optBoolean("reducedMotion", false),
                qualityMode = s.optString("qualityMode", "AUTO")
                    .trim().uppercase().ifBlank { "AUTO" }
            )

            BackupData(
                version = version,
                exportedAt = root.optLong("exportedAt", 0),
                deviceId = root.optString("deviceId"),
                notes = notes,
                settings = settings
            )
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Content hash used to skip redundant uploads. Computed from the data
     * itself (notes sorted by uuid + settings), not from the JSON text, so
     * `exportedAt`/`deviceId` churn never triggers an upload.
     */
    fun contentHash(notes: List<Note>, settings: JarSettings): String {
        val canonical = buildString {
            notes.sortedBy { it.uuid }.forEach { note ->
                append(note.uuid).append('|')
                    .append(note.text).append('|')
                    .append(note.mood ?: "").append('|')
                    .append(note.createdAt).append('|')
                    .append(note.updatedAt).append('|')
                    .append(note.deletedAt ?: "").append('|')
                    .append(note.year).append('\n')
            }
            append("settings|")
                .append(settings.breakDateMillis).append('|')
                .append(settings.sealNotes).append('|')
                .append(settings.reminderEnabled).append('|')
                .append(settings.reminderHour).append('|')
                .append(settings.reminderMinute).append('|')
                .append(settings.openedYear).append('|')
                .append(settings.updatedAt).append('|')
                .append(settings.hapticsEnabled).append('|')
                .append(settings.soundEnabled).append('|')
                .append(settings.reducedMotion).append('|')
                .append(settings.qualityMode)
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(canonical.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
