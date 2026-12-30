package com.example.retrofutur.lockscreen

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.example.retrofutur.lifequest.LifeQuestSettings
import com.example.retrofutur.lifequest.LqEvent
import com.example.retrofutur.ui.theme.Laiton
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LockWallpaperTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val on = LifeQuestSettings(lockWallpaper = true)
    private val now = at(14, 32)
    private val library = event("Bibliothèque", at(15, 30))
    private val writes = mutableListOf<Int>()
    private var succeed = true
    private var systemId = 7

    @Before
    fun fakeSetter() {
        LockWallpaper.setter = WallpaperSetter { _, _, which -> writes.add(which); if (succeed) systemId++; succeed }
        LockWallpaper.currentId = { systemId }
    }

    @After
    fun realSetter() {
        LockWallpaper.setter = SystemWallpaperSetter
        LockWallpaper.currentId = LockWallpaper::systemId
    }

    private fun at(hour: Int, minute: Int): Long = Calendar.getInstance().run {
        clear()
        set(2026, Calendar.DECEMBER, 30, hour, minute)
        timeInMillis
    }

    private fun event(title: String, begin: Long) = LqEvent(title, begin, begin + 3_600_000)

    private fun apply(events: List<LqEvent>?, settings: LifeQuestSettings = on) =
        LockWallpaper.applyIfChanged(context, settings, events, now)

    @Test
    fun A30_optionOffDoesNothing() {
        assertFalse(apply(listOf(library), LifeQuestSettings()))
        assertTrue(writes.isEmpty())
    }

    @Test
    fun A30_unknownEventsDoNothing() {
        assertFalse(apply(null))
        assertTrue(writes.isEmpty())
    }

    @Test
    fun A30_sameContentIsWrittenOnce() {
        assertTrue(apply(listOf(library)))
        assertFalse(apply(listOf(library, event("Tango", at(19, 0)))))
        assertEquals(1, writes.size)
    }

    @Test
    fun A30_onlyTheLockScreenIsWritten() {
        apply(listOf(library))
        assertEquals(listOf(WallpaperManager.FLAG_LOCK), writes)
    }

    @Test
    fun A30_newNextEventIsWrittenAgain() {
        apply(listOf(library))
        assertTrue(apply(listOf(event("Cours de tango", at(19, 0)))))
        assertTrue(apply(emptyList()))
        assertEquals(3, writes.size)
    }

    @Test
    fun A30_hiddenTitle() {
        apply(listOf(library))
        val hidden = on.copy(hideLockTitle = true)
        assertTrue(apply(listOf(library), hidden))
        // The title is not shown, so renaming the event changes nothing.
        assertFalse(apply(listOf(event("Autre", at(15, 30))), hidden))
        val a = LockWallpaper.render(context, 720, 1600, library, true)
        val b = LockWallpaper.render(context, 720, 1600, event("Autre", at(15, 30)), true)
        assertTrue(a.sameAs(b))
        assertFalse(a.sameAs(LockWallpaper.render(context, 720, 1600, library, false)))
    }

    @Test
    fun A30_turningOffAndOnDrawsAgain() {
        apply(listOf(library))
        apply(listOf(library), LifeQuestSettings())
        assertTrue(apply(listOf(library)))
        assertEquals(2, writes.size)
    }

    /** Bug of 30 December 2026: the old wallpaper came back and ours was never set again. */
    @Test
    fun A30_replacedByAnotherWallpaper_isSetAgainOnce() {
        apply(listOf(library))
        systemId = -1
        assertTrue(apply(listOf(library)))
        assertFalse(apply(listOf(library)))
        assertEquals(2, writes.size)
    }

    @Test
    fun A30_failureIsNotRememberedAndDoesNotThrow() {
        succeed = false
        assertFalse(apply(listOf(library)))
        LockWallpaper.setter = WallpaperSetter { _, _, _ -> throw SecurityException("no permission") }
        assertFalse(apply(listOf(library)))
        fakeSetter()
        succeed = true
        assertTrue(apply(listOf(library)))
    }

    @Test
    fun A30_systemSetterLeavesHomeScreenAlone() {
        LockWallpaper.setter = SystemWallpaperSetter
        shadowOf(WallpaperManager.getInstance(context)).apply {
            setIsWallpaperSupported(true)
            setIsSetWallpaperAllowed(true)
        }
        assertTrue(apply(listOf(library)))
        val manager = shadowOf(WallpaperManager.getInstance(context))
        assertTrue(manager.getBitmap(WallpaperManager.FLAG_LOCK) != null)
        assertTrue(manager.getBitmap(WallpaperManager.FLAG_SYSTEM) == null)
    }

    @Test
    fun A30_fullSizeRenderIsNotEmpty() {
        val bitmap = LockWallpaper.render(context, 1080, 2408, library, false)
        assertEquals(1080, bitmap.width)
        assertEquals(2408, bitmap.height)
        assertEquals(Laiton.Ink.toArgb(), bitmap.getPixel(0, 0))
        assertNotEquals(Laiton.Ink.toArgb(), bitmap.getPixel(540, 1200))
    }

    @Test
    fun A34_nothingPlanned_hasItsOwnLine() {
        val bitmap = LockWallpaper.render(context, 1080, 2408, null, false)
        val line = (2090..2170).any { y -> (0 until 1080).any { x -> bitmap.getPixel(x, y) != Laiton.Ink.toArgb() } }
        assertTrue(line)
    }

    @Test
    fun A30_captures() {
        val folder = File("build/captures").apply { mkdirs() }
        fun capture(name: String, width: Int, height: Int, next: LqEvent?, hide: Boolean = false) {
            val bitmap = LockWallpaper.render(context, width, height, next, hide)
            File(folder, "veille_$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        capture("normal", 1080, 2408, library)
        capture("titre_long", 1080, 2408, event("Réunion de préparation du gala de l’association de tango", at(15, 30)))
        capture("heure_seule", 1080, 2408, library, true)
        capture("sans_rendez_vous", 1080, 2408, null)
        capture("petit_720x1600", 720, 1600, library)
        capture("court_1080x1920", 1080, 1920, library)
    }
}
