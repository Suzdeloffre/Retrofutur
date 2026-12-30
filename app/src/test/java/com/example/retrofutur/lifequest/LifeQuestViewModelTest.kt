package com.example.retrofutur.lifequest

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Unconfined: every call is done when the function returns (the test runs on the main thread).
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LifeQuestViewModelTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val store = LifeQuestSettingsStore(app)
    private val cache = LifeQuestCache(app)
    private val http = FakeHttp()
    private var time = 0L
    private val wallpapers = mutableListOf<LifeQuestSettings>()

    @Before fun setUp() {
        cache.clear()
    }

    private fun viewModel(configured: Boolean = true): LifeQuestViewModel {
        if (configured) store.saveConnection(SETTINGS.server, TOKEN)
        return LifeQuestViewModel(
            app, LifeQuestClient(http, cache), Dispatchers.Unconfined,
            elapsed = { time }, today = { DAY },
            applyWallpaper = { _, settings, _ -> wallpapers += settings }
        )
    }

    private fun ids(vm: LifeQuestViewModel) = vm.state.value.tasks!!.map { it.id }

    @Test fun A04_tickedTaskLeavesAtOnceAndStaysAway() {
        val vm = viewModel()
        var during = emptyList<String>()
        http.onPost = {
            during = ids(vm)
            http.todayBody = tasksJson("t2")
        }
        vm.complete(vm.state.value.tasks!![0])
        assertEquals(listOf("t2", "t3"), during)
        assertEquals(1, http.posts.size)
        assertEquals(listOf("t2", "t3"), ids(vm))
        assertNull(vm.state.value.message)
    }

    @Test fun A04_taskComesBackInItsPlaceWithAMessageOnFailure() {
        val vm = viewModel()
        http.postCode = 500
        vm.complete(vm.state.value.tasks!![1])
        assertEquals(listOf("t1", "t2", "t3"), ids(vm))
        assertNotNull(vm.state.value.message)
        vm.messageShown()
        assertNull(vm.state.value.message)
        http.postOffline = true
        vm.complete(vm.state.value.tasks!![0])
        assertEquals(listOf("t1", "t2", "t3"), ids(vm))
        assertEquals("Tâche non cochée : serveur injoignable.", vm.state.value.message)
    }

    @Test fun A21_cacheIsShownWhenTheServerIsDown() {
        viewModel()
        http.offline = true
        val vm = viewModel()
        assertTrue(vm.state.value.offline)
        assertEquals(3, vm.state.value.events!!.size)
        assertEquals(listOf("t1", "t2", "t3"), ids(vm))
    }

    @Test fun A21_readsAreThirtySecondsApartUnlessForced() {
        val vm = viewModel()
        val first = http.gets.size
        time = 29_000
        vm.refresh()
        assertEquals(first, http.gets.size)
        vm.refresh(force = true)
        assertEquals(2 * first, http.gets.size)
        time = 60_000
        vm.refresh()
        assertEquals(3 * first, http.gets.size)
    }

    @Test fun A22_connectChecksThenKeepsAndRefusalKeepsNothing() {
        val vm = viewModel(configured = false)
        var result: String? = "none"
        vm.connect("http://lq.example.test", TOKEN) { result = it }
        assertEquals("Adresse refusée : le serveur doit être en https.", result)
        assertTrue(http.gets.isEmpty())
        http.getCode = 401
        vm.connect("lq.example.test", TOKEN) { result = it }
        assertTrue(result!!.startsWith("Jeton refusé"))
        assertEquals(false, vm.settings.value.configured)
        http.getCode = 200
        vm.connect("lq.example.test", TOKEN) { result = it }
        assertNull(result)
        assertTrue(vm.state.value.configured)
        assertEquals("https://lq.example.test", vm.settings.value.server)
        assertEquals(3, vm.state.value.events!!.size)
    }

    @Test fun A22_refusedTokenShowsAMessage() {
        http.getCode = 401
        assertTrue(viewModel().state.value.message!!.startsWith("Jeton refusé"))
    }

    @Test fun A23_noRequestWhenNotConfiguredAndDisconnectErasesEverything() {
        viewModel(configured = false).refresh(force = true)
        assertTrue(http.gets.isEmpty())
        val vm = viewModel()
        vm.disconnect()
        assertEquals(false, store.load().configured)
        assertNull(vm.state.value.tasks)
        assertNull(cache.loadDay(DAY))
        assertNull(cache.loadTodayTasks())
    }

    @Test fun A23_wallpaperSettingsApplyAtOnce() {
        val vm = viewModel()
        wallpapers.clear()
        vm.setLockWallpaper(true)
        vm.setHideLockTitle(true)
        assertEquals(listOf(false, true), wallpapers.map { it.hideLockTitle })
        assertTrue(wallpapers.all { it.lockWallpaper })
    }
}
