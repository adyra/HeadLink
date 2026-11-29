package dev.caraalink.wireless

/** What the service needs from a way of reaching the car wirelessly: Wi-Fi Direct or the phone's hotspot. */
interface CarFinder {
    fun scan()
    fun connect(address: String)
    fun disconnect()
    fun close()
}
