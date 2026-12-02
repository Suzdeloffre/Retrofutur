package com.example.retrofutur.suzette

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Functional tests of the Suzette envelope (F24, R-19): fake provider, Robolectric. Scenario A-19. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SuzetteEditionTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val pkg = SuzetteEditionContract.PACKAGE_NAME

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        FakeSuzetteProvider.reset()
        Robolectric.setupContentProvider(FakeSuzetteProvider::class.java, SuzetteEditionContract.AUTHORITY)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        FakeSuzetteProvider.reset()
    }

    private fun installSuzette() {
        shadowOf(app.packageManager).installPackage(PackageInfo().apply { packageName = pkg })
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        shadowOf(app.packageManager).addResolveInfoForIntent(launch, android.content.pm.ResolveInfo().apply {
            activityInfo = android.content.pm.ActivityInfo().apply {
                packageName = pkg; name = "$pkg.ui.MainActivity"
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = pkg }
            }
        })
    }

    /** A-19: unread edition -> envelope shown (state UNREAD) */
    @Test
    fun A19_unreadEdition_stateIsUnread() = runBlocking {
        installSuzette()
        FakeSuzetteProvider.state = "non_lue"
        assertEquals(SuzetteEditionState.UNREAD, SuzetteEditionRepository.loadState(app))
        val vm = SuzetteViewModel(app)
        assertEquals(SuzetteEditionState.UNREAD, withTimeout(5000) { vm.state.first { it != SuzetteEditionState.ABSENT } })
    }

    /** A-19: read edition -> nothing */
    @Test
    fun A19_readEdition_stateIsRead() = runBlocking {
        installSuzette()
        FakeSuzetteProvider.state = "lue"
        assertEquals(SuzetteEditionState.READ, SuzetteEditionRepository.loadState(app))
    }

    /** A-19: app absent -> nothing, no crash, provider not even queried */
    @Test
    fun A19_appNotInstalled_isAbsent() = runBlocking {
        assertEquals(SuzetteEditionState.ABSENT, SuzetteEditionRepository.loadState(app))
        assertEquals(0, FakeSuzetteProvider.queries)
        assertFalse(SuzetteEditionRepository.open(app))
        assertNull(shadowOf(app).nextStartedActivity)
    }

    /** A-19: provider says "absente", empty cursor, unknown value -> nothing */
    @Test
    fun A19_absentEmptyOrUnknownState_isAbsent() = runBlocking {
        installSuzette()
        FakeSuzetteProvider.state = "absente"
        assertEquals(SuzetteEditionState.ABSENT, SuzetteEditionRepository.loadState(app))
        FakeSuzetteProvider.state = null
        assertEquals(SuzetteEditionState.ABSENT, SuzetteEditionRepository.loadState(app))
        FakeSuzetteProvider.state = "???"
        assertEquals(SuzetteEditionState.ABSENT, SuzetteEditionRepository.loadState(app))
    }

    /** A-19: permission refused -> nothing, no crash */
    @Test
    fun A19_permissionDenied_isAbsent() = runBlocking {
        installSuzette()
        FakeSuzetteProvider.denyPermission = true
        assertEquals(SuzetteEditionState.ABSENT, SuzetteEditionRepository.loadState(app))
        assertEquals(SuzetteEditionState.ABSENT, SuzetteViewModel(app).state.value)
    }

    /** A-19: the provider notifies (letter opened) -> state follows, envelope disappears */
    @Test
    fun A19_providerNotification_updatesState() = runBlocking {
        installSuzette()
        FakeSuzetteProvider.state = "non_lue"
        val vm = SuzetteViewModel(app)
        withTimeout(5000) { vm.state.first { it == SuzetteEditionState.UNREAD } }
        FakeSuzetteProvider.state = "lue"
        app.contentResolver.notifyChange(Uri.parse(SuzetteEditionContract.CONTENT_URI), null)
        // The observer callback runs on the main looper: let it run, then wait for the IO flow
        val deadline = System.currentTimeMillis() + 5000
        while (vm.state.value != SuzetteEditionState.READ && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        assertEquals(SuzetteEditionState.READ, vm.state.value)
    }

    /** A-19: tapping the envelope starts The Suzette Time through its launch intent */
    @Test
    fun A19_tap_startsTheSuzetteTimeLaunchIntent() {
        installSuzette()
        assertTrue(SuzetteEditionRepository.open(app))
        val started = shadowOf(app).nextStartedActivity
        assertNotNull(started)
        assertEquals(pkg, started.component?.packageName ?: started.`package`)
        assertEquals(ComponentName(pkg, "$pkg.ui.MainActivity"), started.component)
        assertTrue(started.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }
}
