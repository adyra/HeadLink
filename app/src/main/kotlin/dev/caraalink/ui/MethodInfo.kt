package dev.caraalink.ui

import androidx.compose.ui.graphics.vector.ImageVector
import dev.caraalink.R
import dev.caraalink.settings.ConnectMethod

/** What the screens say and show for each connection method. */
data class MethodInfo(
    val icon: ImageVector,
    /** The small icon in the middle of the phone → car diagram. */
    val viaIcon: ImageVector,
    val name: Int,
    val desc: Int,
    val via: Int,
    val needs: List<Int>,
    /** First Connecting step once the car is found. */
    val foundStep: Int,
    /** "Connection" row on the Connected screen. */
    val label: Int,
    /** Subtitle under the car in Settings. */
    val carLine: Int,
    val recommended: Boolean = false,
)

val ConnectMethod.info: MethodInfo
    get() = when (this) {
        ConnectMethod.HOTSPOT -> MethodInfo(
            DcIcons.Hotspot, DcIcons.Hotspot, R.string.method_hotspot_name, R.string.method_hotspot_desc, R.string.method_hotspot_via,
            listOf(R.string.method_hotspot_need1, R.string.method_hotspot_need2),
            R.string.method_hotspot_step, R.string.method_hotspot_label, R.string.method_hotspot_car, recommended = true,
        )
        ConnectMethod.DIRECT -> MethodInfo(
            DcIcons.Direct, DcIcons.Direct, R.string.method_direct_name, R.string.method_direct_desc, R.string.method_direct_via,
            listOf(R.string.method_direct_need1, R.string.method_direct_need2),
            R.string.method_direct_step, R.string.method_direct_label, R.string.method_direct_car,
        )
        ConnectMethod.SAME_WIFI -> MethodInfo(
            DcIcons.Wifi, DcIcons.Router, R.string.method_same_name, R.string.method_same_desc, R.string.method_same_via,
            listOf(R.string.method_same_need1, R.string.method_same_need2),
            R.string.method_same_step, R.string.method_same_label, R.string.method_same_car,
        )
        ConnectMethod.USB -> MethodInfo(
            DcIcons.Usb, DcIcons.Usb, R.string.method_usb_name, R.string.method_usb_desc, R.string.method_usb_via,
            listOf(R.string.method_usb_need1, R.string.method_usb_need2),
            R.string.method_usb_step, R.string.method_usb_label, R.string.method_usb_car,
        )
    }
