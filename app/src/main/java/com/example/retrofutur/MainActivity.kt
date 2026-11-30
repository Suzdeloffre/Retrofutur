package com.example.retrofutur

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
            val alerts = if (NotificationManagerCompat.getEnabledListenerPackages(this)
                    .contains(packageName)
            ) {
                NotificationAlertsStore.activeAlerts.value
            } else {
                listOf("Active l'accès notifications (⚙ système)")
            }

            RetroLauncherScreen(
                alerts = alerts,
                onOpenSms = { openSms() },
                onOpenDiscord = { openDiscord() },
                onOpenWhatsApp = { openWhatsApp() },
                onOpenDialer = { openDialer() },
                onOpenCamera = { openCamera() },
                onOpenMp3 = { launchPackage("com.example.retrofutur.mp3", "com.spotify.music") },
                onOpenTransportSncf = {
                    openAppInStoreOrWeb(
                        packageName = "com.sncf.connect",
                        webUrl = "https://play.google.com/store/apps/details?id=com.sncf.connect"
                    )
                },
                onOpenTransportOptymo = {
                    openUrl("https://play.google.com/store/search?q=Optymo%20Belfort&c=apps")
                },
                onOpenSystemHome = { openSystemLauncherUi() },
                onOpenHomeSettings = { openHomeSettings() },
                onOpenLock = { lockScreen() }
            )
        }
    }

    private fun lockScreen() {
        val adminComponent = ComponentName(this, RetroDeviceAdminReceiver::class.java)
        val devicePolicyManager = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager

        if (devicePolicyManager.isAdminActive(adminComponent)) {
            devicePolicyManager.lockNow()
        } else {
            val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
                putExtra(
                    DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Active cette autorisation pour permettre à RetroFutur de verrouiller l'écran via le bouton Verrou (🔒)."
                )
            }
            // Certains OEM ou configurations peuvent ne pas exposer l'activité d'activation.
            // Tenter d'ouvrir l'écran d'activation, sinon basculer vers les Réglages de sécurité.
            if (intent.resolveActivity(packageManager) != null) {
                startActivity(intent)
            } else {
                // Fallback: ouvrir la page Sécurité afin que l'utilisateur active manuellement l'administration
                val settingsIntent = Intent(Settings.ACTION_SECURITY_SETTINGS)
                if (settingsIntent.resolveActivity(packageManager) != null) {
                    startActivity(settingsIntent)
                    Toast.makeText(
                        this,
                        "Impossible d'ouvrir directement l'activation Admin. Va dans Sécurité → Administrateurs d'appareil et active RetroFutur.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    Toast.makeText(this, "Impossible d'ouvrir l'autorisation administrateur", Toast.LENGTH_LONG).show()
                }
            }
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

    private fun openSystemLauncherUi() {
        val opened = launchPackage(
            "com.sec.android.app.launcher",
            "com.sec.android.app.oneui.home"
        )
        if (!opened) {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            safeStart(homeIntent, "Impossible d'ouvrir le launcher UI")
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
        if (marketIntent.resolveActivity(packageManager) != null) {
            startActivity(marketIntent)
        } else {
            openUrl(webUrl)
        }
    }

    private fun safeStart(intent: Intent, errorMessage: String) {
        if (intent.resolveActivity(packageManager) != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show()
        }
    }
}