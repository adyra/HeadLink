package dev.caraalink.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import dev.caraalink.MainActivity
import dev.caraalink.R
import dev.caraalink.connection.CarLink
import dev.caraalink.connection.ConnectionSnapshot
import dev.caraalink.connection.ConnectionStateHolder
import dev.caraalink.connection.WirelessPhase
import dev.caraalink.diagnostics.DiagnosticLogger
import dev.caraalink.settings.AppSettings
import dev.caraalink.settings.ConnectMethod
import dev.caraalink.ui.isCarConnected
import dev.caraalink.wireless.RememberedCar

/** Starts a connection the way the driver picked on "How to connect". Used by Home, app open and the car's Bluetooth. */
object CarConnector {

    enum class Result {
        /** The wireless search is running. */
        STARTED,
        /** Wi-Fi Direct with no car picked yet: the Nearby cars list has to choose one. */
        PICK_CAR,
        /** USB cable: nothing to start, the car starts the session when the phone is plugged in. */
        WAIT_FOR_CABLE,
    }

    const val EXTRA_AUTO_CONNECT = "auto_connect"
    private const val CHANNEL_ID = "auto_connect"
    private const val NOTIFICATION_ID = 5

    /** Starts the wireless search for [address] (the remembered car when null). */
    fun startWireless(context: Context, address: String? = null, name: String? = null) {
        val intent = Intent(context, UsbLinkForegroundService::class.java).setAction(UsbLinkForegroundService.ACTION_START_WIRELESS)
        if (address != null) intent.putExtra(UsbLinkForegroundService.EXTRA_CAR_ADDRESS, address).putExtra(UsbLinkForegroundService.EXTRA_CAR_NAME, name)
        context.startForegroundService(intent)
    }

    /** The car to look for with [method], or null when the method needs no search (cable) or a pick (Wi-Fi Direct, none saved). */
    fun targetFor(context: Context, method: ConnectMethod, remembered: RememberedCar? = AppSettings.wirelessCar(context)): RememberedCar? {
        // A remembered car reached the same way keeps its name; otherwise a plain description.
        val same = remembered?.takeIf { ConnectMethod.forAddress(it.address) == method }
        return when (method) {
            ConnectMethod.USB -> null
            ConnectMethod.DIRECT -> same
            ConnectMethod.HOTSPOT -> same ?: RememberedCar(context.getString(R.string.hotspot_car_name), method.searchAddress!!)
            ConnectMethod.SAME_WIFI -> same ?: RememberedCar(context.getString(R.string.same_wifi_car_name), method.searchAddress!!)
        }
    }

    fun connect(context: Context, method: ConnectMethod = AppSettings.connectMethod(context)): Result {
        if (method == ConnectMethod.USB) return Result.WAIT_FOR_CABLE
        val target = targetFor(context, method) ?: return Result.PICK_CAR
        startWireless(context, target.address, target.name)
        return Result.STARTED
    }

    /** Nothing running yet: no cable session, no search, no car on screen. */
    fun isIdle(s: ConnectionSnapshot = ConnectionStateHolder.snapshot): Boolean =
        s.link == CarLink.NONE && !s.phase.isCarConnected() &&
            s.wireless in setOf(WirelessPhase.IDLE, WirelessPhase.NOT_FOUND, WirelessPhase.FAILED, WirelessPhase.WIFI_OFF)

    /**
     * The car's Bluetooth just connected: start looking for it. Android may refuse to start the service
     * from the background; then a notification asks for one tap instead.
     */
    fun onCarBluetooth(context: Context) {
        val log = DiagnosticLogger(context, "wireless")
        val method = AppSettings.connectMethod(context)
        if (!isIdle()) {
            log.log("car bluetooth connected: already busy, nothing to start")
            return
        }
        if (method == ConnectMethod.USB || targetFor(context, method) == null) {
            log.log("car bluetooth connected: method ${method.key} has nothing to start")
            return
        }
        log.log("car bluetooth connected: starting ${method.key}")
        try {
            connect(context, method)
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                log.log("car bluetooth connected: background start refused, asking for a tap")
                notifyTapToConnect(context)
            } else {
                log.log("car bluetooth connected: start failed: $e")
            }
        }
    }

    private fun notifyTapToConnect(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, context.getString(R.string.auto_connect_channel), NotificationManager.IMPORTANCE_HIGH),
        )
        val open = PendingIntent.getActivity(
            context, NOTIFICATION_ID,
            Intent(context, MainActivity::class.java).putExtra(EXTRA_AUTO_CONNECT, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_bridge)
            .setContentTitle(context.getString(R.string.auto_connect_title))
            .setContentText(context.getString(R.string.auto_connect_body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, n) }
    }

    fun clearTapToConnect(context: Context) {
        runCatching { context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID) }
    }
}
