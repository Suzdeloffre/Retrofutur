package com.example.retrofutur.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertsLogicTest {

    private fun alert(key: String, time: Long, title: String = "t", text: String = "x", app: String = "App") =
        AlertItem(key, "com.example.$key", app, title, text, time)

    // ── buildText ─────────────────────────────────────────────────────────

    @Test
    fun bigTextWinsOverText() {
        assertEquals(
            "Bonjour, voici le message complet",
            AlertsLogic.buildText("Alice", "Bonjour…", "  Bonjour, voici le message complet ")
        )
    }

    @Test
    fun textUsedWhenNoBigText() {
        assertEquals("Salut", AlertsLogic.buildText("Alice", " Salut ", null))
        assertEquals("Salut", AlertsLogic.buildText("Alice", "Salut", "   "))
    }

    @Test
    fun textRepeatingTitleIsDropped() {
        assertEquals("", AlertsLogic.buildText("Mise à jour", "mise à jour", null))
    }

    @Test
    fun nothingGivesEmptyText() {
        assertEquals("", AlertsLogic.buildText(null, null, null))
    }

    @Test
    fun messagesWinAndKeepTheLastOnes() {
        val messages = (1..7).map { AlertMessage("Bob", "msg $it") }
        val text = AlertsLogic.buildText("Groupe", "2 nouveaux messages", null, messages)
        val lines = text.lines()
        assertEquals(AlertsLogic.MAX_MESSAGES, lines.size)
        assertEquals("Bob: msg 3", lines.first())
        assertEquals("Bob: msg 7", lines.last())
    }

    @Test
    fun senderSameAsTitleIsNotRepeated() {
        val messages = listOf(AlertMessage("Alice", "coucou"), AlertMessage(null, "ça va ?"), AlertMessage("Bob", " "))
        assertEquals("coucou\nça va ?", AlertsLogic.buildText("Alice", null, null, messages))
    }

    // ── header / body ─────────────────────────────────────────────────────

    @Test
    fun headerAndBody() {
        assertEquals("WhatsApp: Alice", AlertsLogic.header(alert("a", 1, title = "Alice", app = "WhatsApp")))
        assertEquals("WhatsApp", AlertsLogic.header(alert("a", 1, title = "", app = "WhatsApp")))
        assertEquals("notification active", AlertsLogic.body(alert("a", 1, title = "", text = "")))
        assertEquals("", AlertsLogic.body(alert("a", 1, title = "Alice", text = "")))
    }

    // ── exclusions ────────────────────────────────────────────────────────

    @Test
    fun onlySelfAndSystemUiAreExcluded() {
        val own = "com.example.retrofutur"
        assertTrue(AlertsLogic.isExcludedPackage(own, own))
        assertTrue(AlertsLogic.isExcludedPackage("com.android.systemui", own))
        assertTrue(AlertsLogic.isExcludedPackage("android", own))
        assertFalse(AlertsLogic.isExcludedPackage("com.whatsapp", own))
        assertFalse(AlertsLogic.isExcludedPackage("com.android.vending", own))
    }

    @Test
    fun A28_onlyMessagingAppsReachThePanel() {
        listOf(
            "com.google.android.apps.messaging", "com.samsung.android.messaging",
            "com.whatsapp", "com.whatsapp.w4b", "com.discord"
        ).forEach { assertTrue(it, AlertsLogic.isMessagingPackage(it)) }
        listOf("com.android.vending", "com.instagram.android", "com.google.android.gm", "android")
            .forEach { assertFalse(it, AlertsLogic.isMessagingPackage(it)) }
    }

    // ── Do not disturb ────────────────────────────────────────────────────

    @Test
    fun filterActiveOnlyWhenNotAllAndKnown() {
        assertFalse(AlertsLogic.isFilterActive(AlertsLogic.INTERRUPTION_FILTER_ALL))
        assertFalse(AlertsLogic.isFilterActive(AlertsLogic.INTERRUPTION_FILTER_UNKNOWN))
        assertTrue(AlertsLogic.isFilterActive(2)) // priority
        assertTrue(AlertsLogic.isFilterActive(3)) // none
        assertTrue(AlertsLogic.isFilterActive(4)) // alarms
    }

    @Test
    fun withoutDndEverythingIsShown() {
        assertTrue(AlertsLogic.shouldShow(false, false))
        assertTrue(AlertsLogic.shouldShow(false, null))
        assertTrue(AlertsLogic.shouldShow(false, true))
    }

    @Test
    fun withDndOnlyMatchingNotificationsAreShown() {
        assertTrue(AlertsLogic.shouldShow(true, true))
        assertFalse(AlertsLogic.shouldShow(true, false))
        assertFalse(AlertsLogic.shouldShow(true, null))
    }

    // ── ordering ──────────────────────────────────────────────────────────

    @Test
    fun newestFirstStableAndDistinct() {
        val ordered = AlertsLogic.orderNewestFirst(
            listOf(alert("b", 10), alert("c", 30), alert("a", 10), alert("c", 30))
        )
        assertEquals(listOf("c", "a", "b"), ordered.map { it.key })
    }

    // ── store ─────────────────────────────────────────────────────────────

    @Test
    fun storeKeepsItemsAndDndFlag() {
        NotificationAlertsStore.update(listOf(alert("a", 1)), filtering = true)
        assertEquals(listOf("a"), NotificationAlertsStore.activeAlerts.value.map { it.key })
        assertTrue(NotificationAlertsStore.dndFiltering.value)
        NotificationAlertsStore.update(emptyList())
        assertFalse(NotificationAlertsStore.dndFiltering.value)
    }
}
