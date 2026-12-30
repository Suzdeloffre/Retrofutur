package com.example.retrofutur.lifequest

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PairingTest {
    private val store = LifeQuestSettingsStore(ApplicationProvider.getApplicationContext<Context>())

    @Test fun A22_validLinkGivesTheOriginAndTheToken() {
        val link = "lifequest://pair?server=https%3A%2F%2FLQ.example.test%3A8443%2Fpath%2F&token=$TOKEN"
        assertEquals(Pairing("https://lq.example.test:8443", TOKEN), Pairing.parse(" $link "))
        assertEquals("https://lq.example.test", Pairing.parse("lifequest://pair?server=lq.example.test&token=$TOKEN")!!.server)
    }

    @Test fun A22_invalidLinksGiveNothing() {
        listOf(
            "", "bonjour", "https://pair?server=lq.example.test&token=$TOKEN",
            "lifequest://other?server=lq.example.test&token=$TOKEN",
            "lifequest://pair?token=$TOKEN", "lifequest://pair?server=ftp%3A%2F%2Fx&token=$TOKEN",
            "lifequest://pair?server=lq.example.test&token=abc", "lifequest://pair?server=%zz&token=$TOKEN"
        ).forEach { assertNull(it, Pairing.parse(it)) }
    }

    @Test fun A22_plainHttpAndBadTokensAreNotKept() {
        assertFalse(store.saveConnection("http://lq.example.test", TOKEN))
        assertFalse(store.saveConnection("https://lq.example.test", "lqd_short"))
        assertFalse(store.saveConnection("https://lq.example.test", "xyz_fictitious_token_0123456789"))
        assertFalse(store.load().configured)
        assertTrue(store.saveConnection("http://localhost:4000/x", TOKEN))
        assertEquals("http://localhost:4000", store.load().server)
        assertTrue(store.saveConnection("http://127.0.0.1:4000", TOKEN))
    }

    @Test fun A23_theTokenIsNotPrinted() {
        assertFalse(TOKEN in SETTINGS.toString())
        assertFalse(TOKEN in Pairing("https://lq.example.test", TOKEN).toString())
    }
}
