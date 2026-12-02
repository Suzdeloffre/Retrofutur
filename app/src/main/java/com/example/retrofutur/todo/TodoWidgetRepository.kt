package com.example.retrofutur.todo

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.retrofutur.agenda.TodoDeadline
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class TodoTaskUi(
    val id: Long,
    val title: String,
    val isCompleted: Boolean,
    val priority: String,
)

object TodoWidgetRepository {

    private val contentUri = Uri.parse(TodoTaskContract.CONTENT_URI)

    suspend fun loadTasks(context: Context): Result<List<TodoTaskUi>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cursor = context.contentResolver.query(
                    contentUri, null, null, null, null
                ) ?: return@runCatching emptyList()

                cursor.use { c ->
                    val idIdx    = c.getColumnIndexOrThrow(TodoTaskContract.Columns.ID)
                    val titleIdx = c.getColumnIndexOrThrow(TodoTaskContract.Columns.TITLE)
                    val doneIdx  = c.getColumnIndexOrThrow(TodoTaskContract.Columns.IS_COMPLETED)
                    val prioIdx  = c.getColumnIndexOrThrow(TodoTaskContract.Columns.PRIORITY)

                    buildList {
                        while (c.moveToNext()) {
                            val isCompleted = c.getInt(doneIdx) == 1
                            // Filtrer les tâches complétées
                            if (!isCompleted) {
                                add(TodoTaskUi(
                                    id          = c.getLong(idIdx),
                                    title       = c.getString(titleIdx),
                                    isCompleted = false,
                                    priority    = c.getString(prioIdx),
                                ))
                            }
                        }
                    }
                        // Trier par priorité personnalisée : QUICK → IMPORTANT_URGENT → URGENT → IMPORTANT → OTHER
                        .sortedBy { task ->
                            when (task.priority) {
                                "QUICK" -> 0
                                "IMPORTANT_URGENT" -> 1
                                "URGENT" -> 2
                                "IMPORTANT" -> 3
                                "OTHER" -> 4
                                else -> 5
                            }
                        }
                        // Prendre les 5 premières
                        .take(5)
                }
            }
        }

    suspend fun toggleTask(context: Context, taskId: Long, currentlyCompleted: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val uri = Uri.parse("${TodoTaskContract.CONTENT_URI}/$taskId")
                val values = ContentValues().apply {
                    put(TodoTaskContract.Columns.IS_COMPLETED, if (currentlyCompleted) 0 else 1)
                }
                context.contentResolver.update(uri, values, null, null)
                Unit
            }
        }

    suspend fun addTask(context: Context, title: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val values = ContentValues().apply {
                    put(TodoTaskContract.Columns.TITLE, title)
                    put(TodoTaskContract.Columns.CATEGORY_ID, 1L)
                    put(TodoTaskContract.Columns.PRIORITY, "OTHER")
                }
                context.contentResolver.insert(contentUri, values)
                Unit
            }
        }

    /**
     * Tasks not completed with a deadline overdue or within the next days, for the AGENDA panel.
     * An older ToDoToday ignores `?scope=deadlines` and returns today's list: the filter below
     * keeps only the tasks with a deadline in range, so it stays correct (just less complete).
     */
    suspend fun loadDeadlines(context: Context, today: LocalDate = LocalDate.now()): Result<List<TodoDeadline>> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (!isToDoTodayInstalled(context)) return@runCatching emptyList()
                val last = today.plusDays(TodoTaskContract.DEADLINES_DAYS_AHEAD)
                val cursor = context.contentResolver.query(
                    Uri.parse(TodoTaskContract.DEADLINES_URI), null, null, null, null
                ) ?: return@runCatching emptyList()

                cursor.use { c ->
                    val idIdx       = c.getColumnIndexOrThrow(TodoTaskContract.Columns.ID)
                    val titleIdx    = c.getColumnIndexOrThrow(TodoTaskContract.Columns.TITLE)
                    val doneIdx     = c.getColumnIndexOrThrow(TodoTaskContract.Columns.IS_COMPLETED)
                    val deadlineIdx = c.getColumnIndexOrThrow(TodoTaskContract.Columns.DEADLINE)

                    buildList {
                        while (c.moveToNext()) {
                            if (c.getInt(doneIdx) == 1) continue
                            val date = c.getString(deadlineIdx)
                                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                                ?: continue
                            if (date > last) continue
                            add(TodoDeadline(c.getLong(idIdx), c.getString(titleIdx).orEmpty(), date))
                        }
                    }
                }
            }
        }

    /** Opens ToDoToday (its launcher activity), if installed. */
    fun openToDoToday(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(TodoTaskContract.PACKAGE_NAME) ?: return false
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    fun isToDoTodayInstalled(context: Context): Boolean =
        runCatching {
            context.packageManager.getPackageInfo(TodoTaskContract.PACKAGE_NAME, 0)
            true
        }.getOrDefault(false)
}
