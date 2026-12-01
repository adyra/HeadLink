package dev.caraalink.service

import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.caraalink.settings.AppSettings

/**
 * "Connect automatically": the phone is paired with the car for audio, so the car's Bluetooth
 * connecting means the car just turned on. Then DriveCast starts looking for it.
 */
class CarBluetoothReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BluetoothDevice.ACTION_ACL_CONNECTED) return
        val car = AppSettings.autoConnectBluetooth(context) ?: return
        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        if (device?.address.equals(car.address, ignoreCase = true)) CarConnector.onCarBluetooth(context)
    }
}
