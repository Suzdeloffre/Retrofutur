package com.example.retrofutur.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.retrofutur.lifequest.LifeQuestSettings
import com.example.retrofutur.lifequest.Pairing
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w384dp-h808dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DrawerAndSettingsTest {
    @get:Rule
    val compose = createComposeRule()

    private val apps = listOf("Agenda", "Appareil photo", "Banque", "Éphémère", "Google Maps", "Météo")
        .map { AppEntry(it, "p.$it") }

    private fun labels(query: String) = AppSearch.search(apps, query).map { it.label }

    @Test
    fun A27_search_ignoresAccentsAndCase_startsFirst() {
        assertEquals(emptyList<String>(), labels(""))
        assertEquals(emptyList<String>(), labels("   "))
        assertEquals(listOf("Éphémère"), labels("eph"))
        assertEquals(listOf("Météo"), labels("METEO"))
        // start of the name, then start of a word, then anywhere
        assertEquals(listOf("Appareil photo", "Google Maps"), labels("ap"))
        assertEquals(listOf("Appareil photo"), labels("pho"))
    }

    @Test
    fun A27_search_atMostSixResults() {
        val many = (1..20).map { AppEntry("App $it", "p$it") }
        assertEquals(AppSearch.MAX_RESULTS, AppSearch.search(many, "app").size)
    }

    @Test
    fun A27_drawer_showsNothingBeforeTyping_thenLaunches() {
        var launched: String? = null
        compose.setContent { AppDrawer(apps, { launched = it.label }, {}, {}, {}) }
        apps.forEach { compose.onNodeWithText(it.label).assertDoesNotExist() }
        compose.onNodeWithText("Verrouiller l'écran").assertIsDisplayed()

        compose.onNodeWithTag(SEARCH_FIELD_TAG).performTextInput("ban")
        compose.onNodeWithText("Banque").performClick()
        assertEquals("Banque", launched)
    }

    @Test
    fun A29_pairingLinkFillsTheFields_nothingSavedBeforeTheTap() {
        val connected = mutableListOf<Pair<String, String>>()
        compose.setContent {
            SettingsScreen(
                settings = LifeQuestSettings(),
                prefill = Pairing("https://lifequest.example", "lqd_secret"),
                readClipboard = { "" },
                onConnect = { server, token, result -> connected += server to token; result(null) },
                onDisconnect = {}, onLockWallpaper = {}, onHideLockTitle = {}, onClose = {}
            )
        }
        compose.onNodeWithTag(SERVER_FIELD_TAG).assertTextContains("https://lifequest.example")
        // The token is masked
        compose.onNodeWithText("lqd_secret").assertDoesNotExist()
        compose.waitForIdle()
        assertEquals(0, connected.size)

        compose.onNodeWithText("Vérifier et relier").performClick()
        assertEquals(listOf("https://lifequest.example" to "lqd_secret"), connected)
        compose.onNodeWithText("LifeQuest est relié.").assertExists()
    }

    @Test
    fun A29_settings_togglesAndEmptyForm() {
        var wallpaper: Boolean? = null
        compose.setContent {
            SettingsScreen(LifeQuestSettings(), null, { "" }, { _, _, _ -> }, {}, { wallpaper = it }, {}, {})
        }
        compose.onNodeWithText("Vérifier et relier").assertIsNotEnabled()
        compose.onNodeWithText("Remplace l'image actuelle de l'écran verrouillé.").assertExists()
        compose.onNodeWithText("Fond d'écran de veille Laiton").performScrollTo().performClick()
        assertEquals(true, wallpaper)
    }
}
