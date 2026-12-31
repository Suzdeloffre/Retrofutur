package com.example.retrofutur.ui

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.retrofutur.lifequest.LifeQuestViewModel
import com.example.retrofutur.lifequest.Pairing
import com.example.retrofutur.notifications.AlertOpener
import com.example.retrofutur.notifications.NotificationAlertsStore
import com.example.retrofutur.suzette.SuzetteEditionState
import com.example.retrofutur.suzette.SuzetteViewModel
import com.example.retrofutur.transport.TransportViewModel
import com.example.retrofutur.ui.theme.Laiton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.retrofutur.wake.WakeDay
import com.example.retrofutur.wake.WakeStore
import java.time.ZonedDateTime

/** Screens drawn over the two pages. */
enum class Overlay { NONE, DRAWER, SETTINGS }

/** What the activity and the screen share (launcher intents arrive in the activity). */
class LauncherNavigation {
    var overlay by mutableStateOf(Overlay.NONE)
    /** Pairing link received: fills the settings, saves nothing. */
    var pairing by mutableStateOf<Pairing?>(null)
    /** Incremented by the Home button: back to the first page. */
    var homeRequests by mutableStateOf(0)

    fun close() {
        overlay = Overlay.NONE
        pairing = null
    }
}

/** Things only the activity can do. */
data class SystemActions(
    val openClock: () -> Unit,
    val openDialer: () -> Unit,
    val openCamera: () -> Unit,
    val openLifeQuest: () -> Unit,
    val openTrainApp: () -> Unit,
    val openNotificationAccess: () -> Unit,
    val openHomeSettings: () -> Unit,
    val lockScreen: () -> Unit,
    val launchApp: (AppEntry) -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LauncherScreen(navigation: LauncherNavigation, hasNotificationAccess: Boolean, system: SystemActions) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val lifeQuest: LifeQuestViewModel = viewModel()
    val day by lifeQuest.state.collectAsState()
    val settings by lifeQuest.settings.collectAsState()
    val transport: TransportViewModel = viewModel()
    val transportState by transport.state.collectAsState()
    // The Suzette Time: envelope shown only while today's edition is unread
    val suzette: SuzetteViewModel = viewModel()
    val suzetteState by suzette.state.collectAsState()

    val pager = rememberPagerState(pageCount = { 2 })

    // Clock and next alarm: updated every minute, only while on screen
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val wakeStore = remember { WakeStore(context) }
    var wake by remember { mutableStateOf(wakeStore.load()) }
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = ZonedDateTime.now()
                wake = withContext(Dispatchers.IO) { wakeStore.observe() }
                delay(60_000 - System.currentTimeMillis() % 60_000)
            }
        }
    }
    // The day is read on each resume, then every 5 minutes
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                lifeQuest.refresh()
                delay(5 * 60_000)
            }
        }
    }
    // Departures: every 30 s, only while the TRANSPORT page is on screen
    LaunchedEffect(pager.currentPage, lifecycleOwner) {
        if (pager.currentPage != 1) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                transport.refreshDepartures()
                delay(30_000)
            }
        }
    }
    LaunchedEffect(day.message) {
        day.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            lifeQuest.messageShown()
        }
    }
    LaunchedEffect(navigation.homeRequests) {
        if (navigation.homeRequests > 0) pager.scrollToPage(0)
    }
    // Hide the keyboard of the drawer or of the settings once closed
    val focusManager = LocalFocusManager.current
    LaunchedEffect(navigation.overlay) {
        if (navigation.overlay == Overlay.NONE) focusManager.clearFocus()
    }

    // A launcher has nowhere to go back to: Back only closes what is over the home page
    BackHandler {
        if (navigation.overlay != Overlay.NONE) navigation.close()
        else if (pager.currentPage != 0) scope.launch { pager.animateScrollToPage(0) }
    }

    val openDrawer = { navigation.overlay = Overlay.DRAWER }
    Box(Modifier.fillMaxSize().background(Laiton.Ink)) {
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().weight(1f)) { page ->
                if (page == 0) {
                    HomePage(
                        state = HomeState(
                            now = now,
                            alarm = alarmLabel(wake.pending, now.toInstant().toEpochMilli(), now.zone),
                            window = WakeDay.window(now.toLocalDateTime(), wake, now.zone),
                            status = rememberStatusLabel(),
                            unreadEdition = suzetteState == SuzetteEditionState.UNREAD,
                            alerts = NotificationAlertsStore.activeAlerts.value,
                            hasNotificationAccess = hasNotificationAccess,
                            dndFiltering = NotificationAlertsStore.dndFiltering.value,
                            day = day
                        ),
                        actions = HomeActions(
                            openClock = system.openClock,
                            openSuzette = {
                                if (!suzette.open()) {
                                    Toast.makeText(context, "The Suzette Time n'est pas installée", Toast.LENGTH_SHORT).show()
                                }
                            },
                            openAlert = { AlertOpener.open(context, it) },
                            openNotificationAccess = system.openNotificationAccess,
                            openLifeQuest = system.openLifeQuest,
                            openSettings = { navigation.overlay = Overlay.SETTINGS },
                            complete = lifeQuest::complete,
                            call = system.openDialer,
                            photo = system.openCamera,
                            openDrawer = openDrawer,
                            lock = system.lockScreen
                        )
                    )
                } else {
                    Box(Modifier.fillMaxSize().onDoubleTap(system.lockScreen)) {
                        TransportPage(transportState, transport, onOpenTrain = { system.openTrainApp() })
                    }
                }
            }
            BottomLine(
                page = pager.currentPage,
                onPage = { scope.launch { pager.animateScrollToPage(it) } },
                onOpenDrawer = openDrawer
            )
        }

        when (navigation.overlay) {
            Overlay.NONE -> Unit
            Overlay.DRAWER -> {
                var apps by remember { mutableStateOf(emptyList<AppEntry>()) }
                LaunchedEffect(Unit) { apps = withContext(Dispatchers.IO) { launchableApps(context) } }
                AppDrawer(
                    apps = apps,
                    onLaunch = { navigation.close(); system.launchApp(it) },
                    onSettings = { navigation.overlay = Overlay.SETTINGS },
                    onLock = { navigation.close(); system.lockScreen() },
                    onHomeSettings = { navigation.close(); system.openHomeSettings() }
                )
            }
            Overlay.SETTINGS -> SettingsScreen(
                settings = settings,
                prefill = navigation.pairing,
                readClipboard = { clipboardText(context) },
                onConnect = lifeQuest::connect,
                onDisconnect = lifeQuest::disconnect,
                onLockWallpaper = lifeQuest::setLockWallpaper,
                onHideLockTitle = lifeQuest::setHideLockTitle,
                onClose = navigation::close
            )
        }
    }
}

private fun clipboardText(context: Context): String {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    return clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
}
