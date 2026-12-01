package dev.caraalink.settings

import dev.caraalink.wireless.HotspotLink

/** The ways DriveCast can reach the car, in the order the "How to connect" screen lists them. */
enum class ConnectMethod(val key: String, val wireless: Boolean) {
    /** The car joins the phone's hotspot (the Suzuki XL7 way). */
    HOTSPOT("hotspot", true),
    /** Phone and car link straight to each other over Wi-Fi Direct. */
    DIRECT("direct", true),
    /** Phone and car are both on one Wi-Fi network, such as the car's own hotspot or a pocket router. */
    SAME_WIFI("same_wifi", true),
    /** A USB cable; the car starts it when the phone is plugged in. */
    USB("usb", false);

    /** The wireless search address for methods that don't need a picked car. */
    val searchAddress: String? get() = when (this) {
        HOTSPOT -> HotspotLink.ADDRESS
        SAME_WIFI -> HotspotLink.SAME_WIFI_ADDRESS
        else -> null
    }

    companion object {
        val DEFAULT = HOTSPOT
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: DEFAULT

        /** The method a remembered car was reached with, from its address. */
        fun forAddress(address: String?): ConnectMethod? = when {
            address == null -> null
            address == HotspotLink.ADDRESS -> HOTSPOT
            address == HotspotLink.SAME_WIFI_ADDRESS -> SAME_WIFI
            else -> DIRECT
        }
    }
}
