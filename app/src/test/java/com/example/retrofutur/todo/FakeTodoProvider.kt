package com.example.retrofutur.todo

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri

/** Stand-in for ToDoToday's provider: serves canned rows and records the calls it receives. */
class FakeTodoProvider : ContentProvider() {
    companion object {
        val columns = arrayOf("id", "title", "isCompleted", "priority", "deadline", "categoryId", "sortIndex", "createdAt")
        /** rows for the default URI (today's tasks) */
        var tasks: List<Array<Any?>> = emptyList()
        /** rows for ?scope=deadlines */
        var deadlines: List<Array<Any?>> = emptyList()
        var queried = mutableListOf<Uri>()
        var updated = mutableListOf<Pair<Uri, ContentValues>>()
        var inserted = mutableListOf<ContentValues>()
        var failQuery = false

        fun reset() {
            tasks = emptyList(); deadlines = emptyList()
            queried = mutableListOf(); updated = mutableListOf(); inserted = mutableListOf()
            failQuery = false
        }

        fun row(id: Long, title: String, done: Int = 0, priority: String = "OTHER", deadline: String? = null): Array<Any?> =
            arrayOf(id, title, done, priority, deadline, 1L, 0, 0L)
    }

    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): Cursor {
        queried += uri
        if (failQuery) error("provider down")
        val rows = if (uri.getQueryParameter("scope") == "deadlines") deadlines else tasks
        return MatrixCursor(columns).also { c -> rows.forEach { c.addRow(it) } }
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<String>?): Int {
        updated += uri to values!!
        return 1
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        inserted += values!!
        return uri
    }

    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0
    override fun getType(uri: Uri): String? = null
}
