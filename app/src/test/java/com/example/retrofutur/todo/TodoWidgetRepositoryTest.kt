package com.example.retrofutur.todo

import android.app.Application
import android.content.Intent
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

/** Functional tests (Robolectric, fake ContentProvider). Scenarios A-03, A-04, A-05, A-08. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TodoWidgetRepositoryTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        FakeTodoProvider.reset()
        Robolectric.setupContentProvider(FakeTodoProvider::class.java, TodoTaskContract.AUTHORITY)
    }

    @After
    fun tearDown() = FakeTodoProvider.reset()

    private fun installToDoToday() {
        shadowOf(app.packageManager).installPackage(PackageInfo().apply { packageName = TodoTaskContract.PACKAGE_NAME })
    }

    /** A-03 (R-03) */
    @Test
    fun A03_loadTasks_dropsCompleted_sortsByPriority_keepsFive() = runBlocking {
        FakeTodoProvider.tasks = listOf(
            FakeTodoProvider.row(1, "autre", priority = "OTHER"),
            FakeTodoProvider.row(2, "fait", done = 1, priority = "QUICK"),
            FakeTodoProvider.row(3, "important", priority = "IMPORTANT"),
            FakeTodoProvider.row(4, "urgent", priority = "URGENT"),
            FakeTodoProvider.row(5, "rapide", priority = "QUICK"),
            FakeTodoProvider.row(6, "iu", priority = "IMPORTANT_URGENT"),
            FakeTodoProvider.row(7, "inconnu", priority = "???"),
        )
        val tasks = TodoWidgetRepository.loadTasks(app).getOrThrow()
        assertEquals(listOf(5L, 6L, 4L, 3L, 1L), tasks.map { it.id }) // QUICK, IU, URGENT, IMPORTANT, OTHER; 5 max
        assertTrue(tasks.none { it.isCompleted })
        assertEquals(TodoTaskContract.CONTENT_URI, FakeTodoProvider.queried.single().toString())
    }

    /** A-03 */
    @Test
    fun A03_loadTasks_providerError_isAFailure() = runBlocking {
        FakeTodoProvider.failQuery = true
        assertTrue(TodoWidgetRepository.loadTasks(app).isFailure)
    }

    /** A-04 (R-04) */
    @Test
    fun A04_toggleTask_writesCompletionToTaskUri() = runBlocking {
        TodoWidgetRepository.toggleTask(app, 42, currentlyCompleted = false).getOrThrow()
        val (uri, values) = FakeTodoProvider.updated.single()
        assertEquals("${TodoTaskContract.CONTENT_URI}/42", uri.toString())
        assertEquals(1, values.getAsInteger(TodoTaskContract.Columns.IS_COMPLETED))
        TodoWidgetRepository.toggleTask(app, 42, currentlyCompleted = true).getOrThrow()
        assertEquals(0, FakeTodoProvider.updated.last().second.getAsInteger(TodoTaskContract.Columns.IS_COMPLETED))
    }

    /** A-04 */
    @Test
    fun A04_addTask_insertsTitleWithDefaultPriority() = runBlocking {
        TodoWidgetRepository.addTask(app, "Acheter du pain").getOrThrow()
        val v = FakeTodoProvider.inserted.single()
        assertEquals("Acheter du pain", v.getAsString(TodoTaskContract.Columns.TITLE))
        assertEquals("OTHER", v.getAsString(TodoTaskContract.Columns.PRIORITY))
    }

    /** A-05 (R-05) */
    @Test
    fun A05_loadDeadlines_usesScopeParam_filtersRangeAndCompleted() = runBlocking {
        installToDoToday()
        val today = LocalDate.of(2026, 12, 2)
        FakeTodoProvider.deadlines = listOf(
            FakeTodoProvider.row(1, "retard", deadline = "2026-11-30"),
            FakeTodoProvider.row(2, "dans 7j", deadline = "2026-12-09"),
            FakeTodoProvider.row(3, "trop loin", deadline = "2026-12-10"),
            FakeTodoProvider.row(4, "fait", done = 1, deadline = "2026-12-03"),
            FakeTodoProvider.row(5, "sans date", deadline = null),
            FakeTodoProvider.row(6, "date illisible", deadline = "pas une date"),
        )
        val result = TodoWidgetRepository.loadDeadlines(app, today).getOrThrow()
        assertEquals(listOf(1L, 2L), result.map { it.taskId })
        assertEquals(TodoTaskContract.DEADLINES_URI, FakeTodoProvider.queried.single().toString())
    }

    /** A-05 */
    @Test
    fun A05_loadDeadlines_emptyWhenToDoTodayAbsent() = runBlocking {
        FakeTodoProvider.deadlines = listOf(FakeTodoProvider.row(1, "x", deadline = "2026-12-03"))
        assertTrue(TodoWidgetRepository.loadDeadlines(app, LocalDate.of(2026, 12, 2)).getOrThrow().isEmpty())
        assertTrue(FakeTodoProvider.queried.isEmpty())
    }

    /** A-08 (R-06) */
    @Test
    fun A08_openToDoToday_falseWhenAbsent() {
        assertFalse(TodoWidgetRepository.isToDoTodayInstalled(app))
        assertFalse(TodoWidgetRepository.openToDoToday(app))
        assertEquals(null, shadowOf(app).nextStartedActivity)
    }

    /** A-08 */
    @Test
    fun A08_openToDoToday_launchesItsActivityWhenPresent() {
        installToDoToday()
        val launch = Intent(Intent.ACTION_MAIN).setClassName(TodoTaskContract.PACKAGE_NAME, "${TodoTaskContract.PACKAGE_NAME}.MainActivity")
        shadowOf(app.packageManager).addActivityIfNotPresent(launch.component!!)
        shadowOf(app.packageManager).addIntentFilterForActivity(
            launch.component!!,
            android.content.IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        )
        assertTrue(TodoWidgetRepository.isToDoTodayInstalled(app))
        assertTrue(TodoWidgetRepository.openToDoToday(app))
        val started = shadowOf(app).nextStartedActivity
        assertEquals(TodoTaskContract.PACKAGE_NAME, started.component?.packageName)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }
}
