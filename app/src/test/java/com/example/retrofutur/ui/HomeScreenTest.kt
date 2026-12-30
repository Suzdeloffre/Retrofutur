package com.example.retrofutur.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import com.example.retrofutur.lifequest.LifeQuestUiState
import com.example.retrofutur.lifequest.LqEvent
import com.example.retrofutur.lifequest.LqTask
import com.example.retrofutur.wake.DayWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.ZoneId
import kotlin.math.hypot

/** Home page of version 3, on the JVM, at the size of the phone without its navigation bar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w384dp-h808dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val state = mutableStateOf(Fixtures.home)

    private fun show(initial: HomeState = Fixtures.home, actions: HomeActions = HomeActions()) {
        state.value = initial
        compose.setContent { HomePage(state.value, actions) }
    }

    private fun messagesHeight() = compose.onNodeWithTag(MESSAGES_TAG).getBoundsInRoot().height
    private fun triangles() = compose.onAllNodesWithTag(MORE_BELOW_TAG).fetchSemanticsNodes().size

    @Test
    fun A25_oneMessage_noTriangle() {
        show(Fixtures.home.copy(alerts = Fixtures.messages.take(1)))
        compose.onNodeWithTag(MORE_BELOW_TAG).assertDoesNotExist()
    }

    @Test
    fun A25_thirtyMessages_panelDoesNotGrow_triangleShownUntilTheBottom() {
        show(Fixtures.home.copy(alerts = Fixtures.messages.take(1)))
        val height = messagesHeight()

        state.value = Fixtures.home.copy(alerts = Fixtures.manyMessages)
        compose.waitForIdle()
        assertEquals(height, messagesHeight())
        compose.onNodeWithContentDescription(MORE_BELOW_DESCRIPTION).assertIsDisplayed()
        // Newest first and still at the top
        compose.onNodeWithText("Personne 1").assertIsDisplayed()

        var pages = 0
        while (triangles() > 0 && pages++ < 100) {
            compose.onNodeWithTag(MORE_BELOW_TAG).performClick()
            compose.waitForIdle()
        }
        compose.onNodeWithText("Personne 30").assertIsDisplayed()
        compose.onNodeWithTag(MORE_BELOW_TAG).assertDoesNotExist()
    }

    @Test
    fun A25_tappingTheTriangleScrollsDown() {
        show(Fixtures.home.copy(alerts = Fixtures.manyMessages))
        val top = compose.onNodeWithText("Personne 3").getBoundsInRoot().top
        compose.onNodeWithTag(MORE_BELOW_TAG).performClick()
        compose.waitForIdle()
        assert(compose.onNodeWithText("Personne 3").getBoundsInRoot().top < top)
    }

    @Test
    fun A25_newMessage_listStaysAtTheTop() {
        show(Fixtures.home.copy(alerts = Fixtures.manyMessages))
        state.value = state.value.copy(alerts = listOf(Fixtures.alert("new", "Nouvelle", "salut")) + Fixtures.manyMessages)
        compose.onNodeWithText("Nouvelle").assertIsDisplayed()
    }

    @Test
    fun A25_longDayAndTaskTitles_panelsDoNotGrow() {
        val events = (1..12).map { LqEvent("Rendez-vous $it", Fixtures.at(15).toInstant().toEpochMilli() + it, Fixtures.at(16).toInstant().toEpochMilli()) }
        show(Fixtures.home.copy(alerts = emptyList(), day = Fixtures.day.copy(events = events)))
        assertEquals(1, triangles())
    }

    @Test
    fun A26_longMessageIsShownInFull() {
        val text = (1..40).joinToString(" ") { "mot$it" } + " fin."
        show(Fixtures.home.copy(alerts = listOf(Fixtures.alert("1", "Inès", text))))
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(layouts)
        val layout = layouts.single()
        assertFalse(layout.hasVisualOverflow)
        assert(layouts.single().lineCount > 3)
    }

    @Test
    fun A15_messageStates_accessAndEmpty() {
        var asked = false
        show(Fixtures.home.copy(hasNotificationAccess = false), HomeActions(openNotificationAccess = { asked = true }))
        compose.onNodeWithText("Autoriser l'accès").performClick()
        assert(asked)
        state.value = Fixtures.home.copy(alerts = emptyList())
        compose.onNodeWithText("no problems").assertIsDisplayed()
    }

    @Test
    fun A34_noMessageAndNothingPlanned() {
        show(Fixtures.home.copy(alerts = emptyList(), day = LifeQuestUiState(configured = true, events = emptyList(), tasks = Fixtures.tasks)))
        compose.onNodeWithText("no problems").assertIsDisplayed()
        compose.onNodeWithText("whatever happens, happens…").assertIsDisplayed()
    }

    /** Regression: "0:30", wider than a whole hour, used to overlap the arc of the gauge. */
    @Test
    fun A33_endHourWithMinutesStaysOffTheArc() {
        val window = DayWindow(Fixtures.at(8).toLocalDateTime(), Fixtures.at(0, 30).plusDays(1).toLocalDateTime())
        show(Fixtures.home.copy(window = window))
        val dial = compose.onNodeWithTag(DIAL_TAG).fetchSemanticsNode().boundsInRoot
        val label = compose.onNodeWithText("0:30", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        // Units of the 390 wide drawing: centre of the arc (195, 194), outer line at 118 + 9
        val k = dial.width / 390f
        val cx = dial.left + 195 * k
        val cy = dial.top + 194 * k
        val distance = hypot(cx.coerceIn(label.left, label.right) - cx, cy.coerceIn(label.top, label.bottom) - cy) / k
        assertTrue("too close to the arc: $distance", distance > 128f)
        assertTrue(label.right <= dial.right)
    }

    @Test
    fun A16_tappingAMessageOpensIt() {
        var opened: String? = null
        show(actions = HomeActions(openAlert = { opened = it.key }))
        compose.onNodeWithText("Inès").performClick()
        assertEquals("1", opened)
    }

    @Test
    fun A03_tasksAreShownAndTicked() {
        var done: LqTask? = null
        show(actions = HomeActions(complete = { done = it }))
        Fixtures.tasks.forEach { compose.onNodeWithText(it.title).assertIsDisplayed() }
        compose.onNodeWithTag(MORE_BELOW_TAG).assertDoesNotExist()
        compose.onNodeWithContentDescription("Cocher : Appeler la banque").performClick()
        assertEquals("t1", done?.id)
    }

    @Test
    fun A05_dayShowsHoursAndAllDayEvents() {
        val all = LqEvent("Férié", 0, 0, allDay = true)
        show(Fixtures.home.copy(now = Fixtures.at(14, 32).withZoneSameInstant(ZoneId.of("Europe/Paris")), day = Fixtures.day.copy(events = Fixtures.events + all)))
        compose.onNodeWithText("jour").assertIsDisplayed()
        compose.onNodeWithText("15:30").assertIsDisplayed()
        compose.onNodeWithText("Bibliothèque").assertIsDisplayed()
    }

    @Test
    fun A05_states_notPaired_unknown_empty_offline() {
        var settings = 0
        show(Fixtures.home.copy(day = LifeQuestUiState()), HomeActions(openSettings = { settings++ }))
        assertEquals(2, compose.onAllNodesWithText("Relier LifeQuest").fetchSemanticsNodes().size)
        compose.onAllNodesWithText("Relier LifeQuest")[0].performClick()
        assertEquals(1, settings)

        state.value = Fixtures.home.copy(day = LifeQuestUiState(configured = true))
        assertEquals(2, compose.onAllNodesWithText("LifeQuest ne répond pas").fetchSemanticsNodes().size)

        state.value = Fixtures.home.copy(day = LifeQuestUiState(configured = true, events = emptyList(), tasks = emptyList(), offline = true))
        compose.onNodeWithText("whatever happens, happens…").assertIsDisplayed()
        compose.onNodeWithText("Tout est fait").assertIsDisplayed()
        assertEquals(2, compose.onAllNodesWithText("hors ligne").fetchSemanticsNodes().size)
    }

    @Test
    fun A03_panelTitlesOpenLifeQuest_andButtonsWork() {
        val calls = mutableListOf<String>()
        show(actions = HomeActions(
            openLifeQuest = { calls += "lq" }, call = { calls += "call" }, photo = { calls += "photo" },
            openClock = { calls += "clock" }
        ))
        compose.onNodeWithText("journée").performClick()
        compose.onNodeWithText("à faire").performClick()
        compose.onNodeWithText("Appel").performClick()
        compose.onNodeWithText("Photo").performClick()
        compose.onNodeWithTag(DIAL_TAG).performClick()
        // The dial waits for a possible second tap (double tap locks the screen)
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(listOf("lq", "lq", "call", "photo", "clock"), calls)
    }

    @Test
    fun A27_swipeUpOnTheDialOpensTheDrawer() {
        var opened = 0
        show(actions = HomeActions(openDrawer = { opened++ }))
        compose.onNodeWithTag(DIAL_TAG).performTouchInput { swipeUp(startY = bottom * 0.9f, endY = top) }
        assertEquals(1, opened)
    }

    @Test
    fun A32_doubleTapLocks_onTheDialAndOnEmptySpace() {
        var locked = 0
        var clock = 0
        show(actions = HomeActions(lock = { locked++ }, openClock = { clock++ }))
        compose.onNodeWithTag(DIAL_TAG).performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals(1, locked)
        assertEquals(0, clock)

        // Left edge of the page, beside the panels
        compose.onNodeWithTag(HOME_TAG).performTouchInput { doubleClick(Offset(4.dp.toPx(), height * 0.6f)) }
        compose.waitForIdle()
        assertEquals(2, locked)
    }

    @Test
    fun A32_singleTapOnTheDialStillOpensTheClock_andButtonsNeverLock() {
        var locked = 0
        var clock = 0
        var photo = 0
        show(actions = HomeActions(lock = { locked++ }, openClock = { clock++ }, photo = { photo++ }))
        compose.onNodeWithTag(DIAL_TAG).performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals(1, clock)
        compose.onNodeWithText("Photo").performTouchInput { doubleClick() }
        compose.waitForIdle()
        assertEquals(2, photo)
        assertEquals(0, locked)
    }

    @Test
    fun A02_magpieStaysOnScreenAllDay() {
        show()
        for (hour in 7..23) {
            state.value = Fixtures.home.copy(now = Fixtures.at(hour))
            val bird = compose.onNodeWithTag(DIAL_BIRD_TAG, useUnmergedTree = true).getUnclippedBoundsInRoot()
            assert(bird.left.value >= 0f && bird.top.value >= 0f && bird.right.value <= 384f) { "$hour h: $bird" }
        }
    }

    @Test
    fun A02_alarmAndStatusLabels() {
        val zone = ZoneId.of("Europe/Paris")
        val now = Fixtures.at(14, 32).toInstant().toEpochMilli()
        assertEquals("réveil 7:00", alarmLabel(Fixtures.at(7).plusDays(1).toInstant().toEpochMilli(), now, zone))
        assertEquals("réveil ven. 7:00", alarmLabel(Fixtures.at(7).plusDays(2).toInstant().toEpochMilli(), now, zone))
        assertEquals("pas de réveil", alarmLabel(null, now, zone))
        assertEquals("62 %", statusLabel(62, true))
        assertEquals("62 %\nhors ligne", statusLabel(62, false))
    }
}
