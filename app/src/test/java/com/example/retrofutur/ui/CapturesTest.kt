package com.example.retrofutur.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import com.example.retrofutur.lifequest.LifeQuestSettings
import com.example.retrofutur.lifequest.LifeQuestUiState
import com.example.retrofutur.transport.BusNetworkId
import com.example.retrofutur.transport.BusRowUi
import com.example.retrofutur.transport.BusUiState
import com.example.retrofutur.transport.FollowedStopUi
import com.example.retrofutur.transport.TrainJourney
import com.example.retrofutur.transport.TrainRowUi
import com.example.retrofutur.transport.TrainUiState
import com.example.retrofutur.transport.TransportNetworks
import com.example.retrofutur.transport.TransportUiState
import com.example.retrofutur.ui.theme.Laiton
import com.example.retrofutur.wake.DayWindow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Writes PNG captures of the screens to app/build/captures/, to check them by eye. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w384dp-h808dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CapturesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(content: @Composable () -> Unit) =
        compose.setContent { Box(Modifier.fillMaxSize().background(Laiton.Ink)) { content() } }

    private fun capture(name: String) {
        compose.waitForIdle()
        compose.runOnUiThread {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val file = File("build/captures/$name.png").apply { parentFile?.mkdirs() }
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun home(name: String, state: HomeState) {
        show {
            Column {
                HomePage(state, HomeActions(), Modifier.fillMaxWidth().weight(1f))
                BottomLine(0, {}, {})
            }
        }
        capture(name)
    }

    @Test fun home_normal() = home("accueil", Fixtures.home)
    @Test fun home_thirtyMessages() = home("accueil-30-messages", Fixtures.home.copy(alerts = Fixtures.manyMessages, unreadEdition = true))
    @Test fun home_seven() = home("accueil-7h", Fixtures.home.copy(now = Fixtures.at(7), unreadEdition = true, status = "62 %\nhors ligne"))
    @Test fun home_fifteen() = home("accueil-15h", Fixtures.home.copy(now = Fixtures.at(15), unreadEdition = true))
    @Test fun home_twentyThree() = home("accueil-23h", Fixtures.home.copy(now = Fixtures.at(23), unreadEdition = true))
    @Test fun home_lateAlarm() = home(
        "accueil-reveil-8h30",
        Fixtures.home.copy(
            now = Fixtures.at(23, 10), alarm = "réveil 8:30",
            window = DayWindow(Fixtures.at(8).toLocalDateTime(), Fixtures.at(0, 30).plusDays(1).toLocalDateTime())
        )
    )
    @Test fun home_nothing() = home("accueil-rien", Fixtures.home.copy(alerts = emptyList(), day = LifeQuestUiState(configured = true, events = emptyList(), tasks = Fixtures.tasks)))
    @Test fun home_notPaired() = home("accueil-non-configure", Fixtures.home.copy(alerts = emptyList(), alarm = "pas de réveil", day = LifeQuestUiState()))

    @Test
    fun transport() {
        fun train(time: String, belfort: Boolean, next: Boolean, realtime: String?) = TrainRowUi(
            if (belfort) "Belfort" else "Besançon", time, if (belfort) "Besançon" else "Belfort", "19:58",
            "dans 1 h 05", belfort, next, realtime, delayed = realtime?.startsWith("+") == true, canceled = false,
            journey = TrainJourney("a", time, "b", "19:58", 0)
        )
        val rows = (1..10).map {
            BusRowUi("Faubourg de Lyon", "14:4${it % 10}", "dans ${it + 3} min", "2", "Valdoie Mairie par la gare")
        }
        val state = TransportUiState(
            visibleSections = setOf("TRAIN", "OPTYMO", "GINKO"),
            train = TrainUiState(false, null, listOf(
                train("15:12", true, true, "+5 min"), train("16:40", false, false, "à l'heure"),
                train("17:12", true, false, null), train("18:40", false, false, null)
            ), "temps réel 14:32"),
            buses = listOf(
                BusUiState(TransportNetworks.byId(BusNetworkId.OPTYMO), false, null,
                    listOf(FollowedStopUi("Gare", emptySet(), true), FollowedStopUi("Faubourg de Lyon", emptySet(), true)), rows),
                BusUiState(TransportNetworks.byId(BusNetworkId.GINKO), false, null,
                    listOf(FollowedStopUi("Viotte", emptySet(), true)), rows.take(3))
            )
        )
        show {
            Column {
                Box(Modifier.fillMaxWidth().weight(1f)) { TransportContent(state, {}, { _, _ -> }, {}, {}) }
                BottomLine(1, {}, {})
            }
        }
        capture("transport")
    }

    @Test
    fun drawer() {
        val apps = listOf("Calculatrice", "Calendrier", "Cartes", "Caméra").map { AppEntry(it, it) }
        show { AppDrawer(apps, {}, {}, {}, {}) }
        compose.onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("ca")
        capture("tiroir")
    }

    @Test
    fun settings() {
        show {
            SettingsScreen(
                LifeQuestSettings("https://lifequest.example", "lqd_x", lockWallpaper = true), null, { "" },
                { _, _, _ -> }, {}, {}, {}, {}
            )
        }
        capture("reglages")
    }
}
