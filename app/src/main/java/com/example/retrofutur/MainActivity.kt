package com.example.retrofutur

import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableStateOf
import androidx.core.app.NotificationManagerCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.retrofutur.admin.RetroDeviceAdminReceiver
import com.example.retrofutur.lifequest.Pairing
import com.example.retrofutur.ui.AppEntry
import com.example.retrofutur.ui.LauncherNavigation
import com.example.retrofutur.ui.LauncherScreen
import com.example.retrofutur.ui.Overlay
import com.example.retrofutur.ui.SystemActions

class MainActivity : ComponentActivity() {

    private val navigation = LauncherNavigation()

    /** Notification access (messages panel), re-checked each time the home screen comes back. */
    private val notificationAccess = mutableStateOf(false)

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
        // Only on a fresh start: a recreated activity keeps its old intent
        if (savedInstanceState == null) handlePairing(intent)

        val system = SystemActions(
            openClock = ::openClock,
            openDialer = { safeStart(Intent(Intent.ACTION_DIAL), "Aucune app d'appel détectée") },
            openCamera = ::openCamera,
            openLifeQuest = {
                if (!launchPackage("com.example.lifequest")) toast("LifeQuest n'est pas installée")
            },
            openTrainApp = ::openTrainApp,
            openNotificationAccess = {
                safeStart(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS), "Réglages des notifications indisponibles")
            },
            openHomeSettings = { safeStart(Intent(Settings.ACTION_HOME_SETTINGS), "Réglages Home non disponibles") },
            lockScreen = ::lockScreen,
            launchApp = ::launchApp
        )
        setContent { LauncherScreen(navigation, notificationAccess.value, system) }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        if (intent == null) return
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            navigation.close()
            navigation.homeRequests++
        } else {
            handlePairing(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        notificationAccess.value = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
    }

    /** lifequest://pair link: fills the settings screen, nothing is saved before the user confirms. */
    private fun handlePairing(intent: Intent) {
        val data = intent.data ?: return
        if (intent.action != Intent.ACTION_VIEW || data.scheme != "lifequest") return
        val pairing = Pairing.parse(data.toString())
        if (pairing == null) toast("Lien de jumelage illisible")
        navigation.pairing = pairing
        navigation.overlay = Overlay.SETTINGS
    }

    /** Samsung Clock, or the system alarms screen. */
    private fun openClock() {
        if (!launchPackage("com.sec.android.app.clockpackage", "com.google.android.deskclock")) {
            safeStart(Intent(AlarmClock.ACTION_SHOW_ALARMS), "Aucune application horloge")
        }
    }

    private fun openCamera() {
        if (!launchPackage("com.sec.android.app.camera", "com.google.android.GoogleCamera")) {
            safeStart(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), "Aucune app caméra détectée")
        }
    }

    /**
     * SNCF Connect (its real package; the old "com.sncf.connect" does not exist).
     * No public link opens a given train: the app opens on its home screen.
     */
    private fun openTrainApp() {
        val sncf = "com.vsct.vsc.mobile.horaireetresa.android"
        if (launchPackage(sncf)) return
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$sncf")))
        } catch (_: ActivityNotFoundException) {
            safeStart(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.sncf-connect.com/")), "Impossible d'ouvrir le lien")
        }
    }

    /** An app chosen in the drawer, started like from any launcher. */
    private fun launchApp(app: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        safeStart(intent, "Impossible d'ouvrir ${app.label}")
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
                "Active cette autorisation pour permettre à RetroFutur de verrouiller l'écran."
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

    /** Opens [intent]; shows [errorMessage] only if nothing can handle it. */
    private fun safeStart(intent: Intent, errorMessage: String) {
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            toast(errorMessage)
        } catch (_: SecurityException) {
            toast(errorMessage)
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
}
