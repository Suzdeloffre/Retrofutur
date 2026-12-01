package com.example.retrofutur

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import com.example.retrofutur.agenda.CalendarEventsRepository
import androidx.compose.runtime.mutableStateOf
import android.provider.MediaStore
import android.provider.Settings
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowCompat
import com.example.retrofutur.admin.RetroDeviceAdminReceiver
import com.example.retrofutur.notifications.NotificationAlertsStore
import com.example.retrofutur.ui.RetroLauncherScreen



class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = AndroidColor.TRANSPARENT
        window.navigationBarColor = AndroidColor.TRANSPARENT
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        setContent {
            RetroLauncherScreen(
                alerts = NotificationAlertsStore.activeAlerts.value,
                hasNotificationAccess = notificationAccess.value,
                onOpenNotificationAccess = { openNotificationAccessSettings() },
                onOpenClock = { openClock() },
                onOpenCalendar = { openCalendar() },
                onOpenSms = { openSms() },
                onOpenDiscord = { openDiscord() },
                onOpenWhatsApp = { openWhatsApp() },
                onOpenDialer = { openDialer() },
                onOpenCamera = { openCamera() },
                onOpenMp3 = { openAppInStoreOrWeb("com.spotify.music", "https://open.spotify.com") },
                onOpenTransportSncf = {
                    // SNCF Connect's real package (the old "com.sncf.connect" does not exist).
                    // No public link opens a given train: the app opens on its home screen.
                    openAppInStoreOrWeb(
                        packageName = "com.vsct.vsc.mobile.horaireetresa.android",
                        webUrl = "https://www.sncf-connect.com/"
                    )
                },
                onOpenTransportOptymo = {
                    openUrl("https://play.google.com/store/search?q=Optymo%20Belfort&c=apps")
                },
                onOpenHomeSettings = { openHomeSettings() },
                onOpenLock = { lockScreen() }
            )
        }
    }

    /** Notification access (alerts panel), re-checked each time the home screen comes back. */
    private val notificationAccess = mutableStateOf(false)

    override fun onResume() {
        super.onResume()
        notificationAccess.value = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
    }

    /** Samsung Clock, or the system alarms screen. */
    private fun openClock() {
        if (!launchPackage("com.sec.android.app.clockpackage", "com.google.android.deskclock")) {
            safeStart(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Aucune application horloge")
        }
    }

    /** Samsung Calendar, or Google Calendar, or the calendar on today. */
    private fun openCalendar() {
        if (!launchPackage("com.samsung.android.calendar", "com.google.android.calendar")) {
            CalendarEventsRepository.openCalendarApp(this)
        }
    }

    /** Settings page where Retrofutur gets the right to read the notifications. */
    private fun openNotificationAccessSettings() {
        safeStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), "Réglages des notifications indisponibles")
    }

    /** After the user grants the device-admin permission: lock right away. */
    private val adminActivation =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) lockScreen()
        }

    private fun lockScreen() {
        val adminComponent = ComponentName(this, RetroDeviceAdminReceiver::class.java)
        val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        if (devicePolicyManager.isAdminActive(adminComponent)) {
            devicePolicyManager.lockNow()
            return
        }
        // Not admin yet: ask once. (No resolveActivity() check: since Android 11 it returns null
        // for other apps' screens unless declared in <queries>, which made the button do nothing.)
        val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Active cette autorisation pour permettre à RetroFutur de verrouiller l'écran avec le bouton 🔒."
            )
        }
        try {
            adminActivation.launch(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(
                this,
                "Active RetroFutur dans Paramètres → Sécurité → Applis d'administration de l'appareil",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun launchPackage(vararg packageNames: String): Boolean {
        packageNames.forEach { packageName ->
            val intent = packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                startActivity(intent)
                return true
            }
        }
        return false
    }

    private fun openSms() {
        val opened = launchPackage("com.google.android.apps.messaging")
        if (!opened) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING)
            safeStart(intent, "Google Messages non installé")
        }
    }

    private fun openDiscord() {
        val opened = launchPackage("com.discord")
        if (!opened) {
            openAppInStoreOrWeb("com.discord", "https://discord.com/download")
            Toast.makeText(this, "Discord non installé", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openWhatsApp() {
        val opened = launchPackage("com.whatsapp", "com.whatsapp.w4b")
        if (!opened) {
            openAppInStoreOrWeb("com.whatsapp", "https://www.whatsapp.com/download")
            Toast.makeText(this, "WhatsApp non installé", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openDialer() {
        val dialIntent = Intent(Intent.ACTION_DIAL)
        safeStart(dialIntent, "Aucune app d'appel détectée")
    }

    private fun openCamera() {
        val opened = launchPackage(
            "com.sec.android.app.camera",
            "com.google.android.GoogleCamera"
        )
        if (!opened) {
            val cameraIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
            safeStart(cameraIntent, "Aucune app caméra détectée")
        }
    }

    private fun openHomeSettings() {
        val homeSettingsIntent = Intent(Settings.ACTION_HOME_SETTINGS)
        safeStart(homeSettingsIntent, "Réglages Home non disponibles")
    }

    private fun openUrl(url: String) {
        val browserIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        safeStart(browserIntent, "Impossible d'ouvrir le lien")
    }

    private fun openAppInStoreOrWeb(packageName: String, webUrl: String) {
        if (launchPackage(packageName)) {
            return
        }

        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$packageName")
        )
        try {
            startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            openUrl(webUrl)
        }
    }

    /** Opens [intent]; shows [errorMessage] only if nothing can handle it. */
    private fun safeStart(intent: Intent, errorMessage: String) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show()
        }
    }
}