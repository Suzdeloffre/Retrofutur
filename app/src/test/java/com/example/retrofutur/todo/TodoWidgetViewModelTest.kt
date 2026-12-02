package com.example.retrofutur.todo

import android.app.Application
import android.content.pm.PackageInfo
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A-03 / A-09: state of the [ TODO ] block. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TodoWidgetViewModelTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        FakeTodoProvider.reset()
        Robolectric.setupContentProvider(FakeTodoProvider::class.java, TodoTaskContract.AUTHORITY)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        FakeTodoProvider.reset()
    }

    private fun loaded(vm: TodoWidgetViewModel) = runBlocking { withTimeout(10_000) { vm.state.first { !it.isLoading } } }

    @Test
    fun A09_notInstalled_stateSaysSo() {
        val s = loaded(TodoWidgetViewModel(app))
        assertFalse(s.isAppInstalled)
        assertEquals(emptyList<TodoTaskUi>(), s.tasks)
    }

    @Test
    fun A03_installed_exposesTasks() {
        shadowOf(app.packageManager).installPackage(PackageInfo().apply { packageName = TodoTaskContract.PACKAGE_NAME })
        FakeTodoProvider.tasks = listOf(FakeTodoProvider.row(1, "Rapport", priority = "URGENT"))
        val s = loaded(TodoWidgetViewModel(app))
        assertEquals(listOf("Rapport"), s.tasks.map { it.title })
    }

    @Test
    fun A03_providerFailure_exposesError() {
        shadowOf(app.packageManager).installPackage(PackageInfo().apply { packageName = TodoTaskContract.PACKAGE_NAME })
        FakeTodoProvider.failQuery = true
        assertNotNull(loaded(TodoWidgetViewModel(app)).error)
    }
}
