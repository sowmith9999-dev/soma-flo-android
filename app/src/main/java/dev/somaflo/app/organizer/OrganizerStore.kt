package dev.somaflo.app.organizer

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

data class OrganizerItem(
    val id: Long,
    val kind: String,
    val text: String,
    val reminderAt: Long?,
    val done: Boolean
)

class OrganizerStore(context: Context) : SQLiteOpenHelper(context, "somaflo.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE organizer_items (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                kind TEXT NOT NULL,
                text TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                reminder_at INTEGER,
                done INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun add(kind: String, text: String, reminderAt: Long?): Long {
        val values = ContentValues().apply {
            put("kind", kind)
            put("text", text)
            put("created_at", System.currentTimeMillis())
            if (reminderAt == null) putNull("reminder_at") else put("reminder_at", reminderAt)
            put("done", 0)
        }
        return writableDatabase.insertOrThrow("organizer_items", null, values)
    }

    fun items(kind: String): List<OrganizerItem> {
        val result = mutableListOf<OrganizerItem>()
        readableDatabase.query(
            "organizer_items",
            arrayOf("id", "kind", "text", "reminder_at", "done"),
            "kind = ?",
            arrayOf(kind),
            null,
            null,
            "done ASC, COALESCE(reminder_at, 9223372036854775807) ASC, created_at DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result += OrganizerItem(
                    id = cursor.getLong(0),
                    kind = cursor.getString(1),
                    text = cursor.getString(2),
                    reminderAt = if (cursor.isNull(3)) null else cursor.getLong(3),
                    done = cursor.getInt(4) != 0
                )
            }
        }
        return result
    }

    fun setDone(id: Long, done: Boolean) {
        val values = ContentValues().apply { put("done", if (done) 1 else 0) }
        check(writableDatabase.update("organizer_items", values, "id = ?", arrayOf(id.toString())) == 1) {
            "The item could not be updated."
        }
    }

    fun delete(id: Long) {
        check(writableDatabase.delete("organizer_items", "id = ?", arrayOf(id.toString())) == 1) {
            "The item could not be deleted."
        }
    }
}
