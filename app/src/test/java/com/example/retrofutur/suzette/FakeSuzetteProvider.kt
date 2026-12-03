package com.example.retrofutur.suzette

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/** Stand-in for The Suzette Time's EditionProvider: one canned row, or a refused permission. */
class FakeSuzetteProvider : ContentProvider() {
    companion object {
        var state: String? = "non_lue"
        var denyPermission = false
        var queries = 0

        fun reset() { state = "non_lue"; denyPermission = false; queries = 0 }
    }

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): Cursor {
        queries++
        if (denyPermission) throw SecurityException("Permission Denial: READ_EDITION")
        return MatrixCursor(arrayOf("state", "date", "article_count")).also { c ->
            state?.let { c.addRow(arrayOf<Any>(it, "2026-12-02", 3)) }
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, args: Array<String>?): Int = throw UnsupportedOperationException()
    override fun getType(uri: Uri): String? = null
}
