package com.example.wfappops.schedule

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

/** Invalidates the legacy schedule cache on session changes. */
internal class ScheduleCache(context: Context) : SQLiteOpenHelper(
    context, File(context.noBackupFilesDir, "ops-horarios.db").absolutePath, null, 1
) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE schedule_month (
                business_id TEXT NOT NULL,
                employee_id TEXT NOT NULL,
                month TEXT NOT NULL,
                updated_at INTEGER NOT NULL,
                shifts TEXT NOT NULL,
                PRIMARY KEY (business_id, employee_id, month)
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    /** Never keeps a previous account's schedule after logout. */
    fun invalidate() = synchronized(lock) {
        try {
            writableDatabase.delete(TABLE, null, null)
        } catch (_: SQLiteException) {
        }
    }

    private companion object {
        const val TABLE = "schedule_month"
        val lock = Any()
    }
}
