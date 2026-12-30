package com.example.retrofutur.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Battery level and network, as the small text of the home screen: "62 %" or "62 % · hors ligne". */
fun statusLabel(batteryPercent: Int?, online: Boolean): String =
    listOfNotNull(batteryPercent?.let { "$it %" }, if (online) null else "hors ligne").joinToString("\n")

@Composable
fun rememberStatusLabel(): String {
    val context = LocalContext.current
    var battery by remember { mutableStateOf<Int?>(null) }
    var online by remember { mutableStateOf(true) }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                battery = intent?.batteryPercent()
            }
        }
        // The battery broadcast is sticky: registering returns the current value
        battery = context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.batteryPercent()

        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        fun isOnline() = runCatching {
            connectivity.getNetworkCapabilities(connectivity.activeNetwork)
                ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        }.getOrDefault(false)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { online = true }
            override fun onLost(network: Network) { online = false }
        }
        online = isOnline()
        runCatching { connectivity.registerDefaultNetworkCallback(callback) }

        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { connectivity.unregisterNetworkCallback(callback) }
        }
    }
    return statusLabel(battery, online)
}

private fun Intent.batteryPercent(): Int? {
    val level = getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    return if (level >= 0 && scale > 0) level * 100 / scale else null
}
