package dev.caraalink.wireless

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Handler
import android.os.Looper
import dev.caraalink.diagnostics.DiagnosticLogger
import dev.caraalink.link.SocketTransport
import java.io.IOException
import java.net.ConnectException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * The car joins the phone's own Wi-Fi hotspot (head units like the Suzuki XL7's have a Wi-Fi setting
 * but no Wi-Fi Direct). There is no peer list, so the car is found by:
 *  - its `_EasyConn._tcp` mDNS record, when the phone's mDNS reaches the hotspot interface, or
 *  - a sweep of the hotspot subnet for the CarbitLink hello port ([CarHello.PORT]).
 * Once found, the same hello + connect-back as Wi-Fi Direct runs. While this link is open,
 * [SocketTransport] also accepts the car on the hotspot interfaces, so a car that connects
 * first on its own is let in too.
 */
class HotspotLink(
    private val context: Context,
    private val logger: DiagnosticLogger,
    private val listener: WirelessLink.Listener,
    /** Look on the phone's normal Wi-Fi connection instead of its hotspot (phone and car on one network). */
    private val sameWifi: Boolean = false,
) : CarFinder {

    private val tag = if (sameWifi) "same wifi" else "hotspot"

    private fun interfaces(): List<HotspotInterface> = if (sameWifi) wifiInterfaces() else hotspotInterfaces()

    private val main = Handler(Looper.getMainLooper())
    private val nsd = context.getSystemService(NsdManager::class.java)
    private var nsdListener: NsdManager.DiscoveryListener? = null
    private val scanning = AtomicBoolean(false)
    private val sweeping = AtomicBoolean(false)
    @Volatile private var closed = false
    @Volatile private var found: String? = null
    /** The hello port from the car's mDNS record, by host. It moves between sessions, so it's always tried first. */
    private val mdnsPorts = java.util.concurrent.ConcurrentHashMap<String, Int>()
    private var lastIfaceLog = ""

    private val rescan = object : Runnable {
        override fun run() {
            if (!scanning.get() || closed) return
            sweepOnce()
            main.postDelayed(this, RESCAN_MS)
        }
    }

    private val liveness = object : Runnable {
        override fun run() {
            val host = found ?: return
            if (closed) return
            thread(name = "hotspot-alive", isDaemon = true) {
                val alive = (1..3).any { probe(host, null, CarHello.PORT) != Probe.SILENT }
                main.post {
                    if (closed || found != host) return@post
                    if (alive) {
                        main.postDelayed(this, ALIVE_MS)
                    } else {
                        logger.log("$tag: car $host stopped answering")
                        found = null
                        listener.onGroupLost()
                    }
                }
            }
        }
    }

    override fun scan() {
        if (closed) return
        found = null
        SocketTransport.extraInterfaces = interfaces().map { it.name }.toSet()
        if (scanning.compareAndSet(false, true)) {
            logger.log(if (sameWifi) "same wifi: looking for the car on the phone's Wi-Fi network" else "hotspot: looking for the car on the phone's hotspot")
            startNsd()
            rescan.run()
        }
    }

    /** Nothing to join: the car is already on the hotspot. */
    override fun connect(address: String) {}

    /** Forget the car so the next [scan] finds it again. The hotspot itself stays up. */
    override fun disconnect() {
        found = null
        main.removeCallbacks(liveness)
    }

    /** After a session ends the car opens its hello listener on a new port, so look again rather than reuse the old one. */
    fun rediscover() {
        mdnsPorts.clear()
        disconnect()
        scan()
    }

    override fun close() {
        if (closed) return
        closed = true
        stopScanning()
        main.removeCallbacks(liveness)
        SocketTransport.extraInterfaces = emptySet()
    }

    private fun stopScanning() {
        scanning.set(false)
        main.removeCallbacks(rescan)
        stopNsd()
    }

    /**
     * A sweep hit waits [SWEEP_REPORT_DELAY_MS] so an mDNS answer, which carries the current hello port,
     * can win. The ports to try are worked out off the main thread, since that probes the car.
     */
    private fun report(host: String, local: InetAddress?, how: String, delayMs: Long = 0) {
        main.postDelayed({
            if (closed || found != null) return@postDelayed
            found = host
            stopScanning()
            thread(name = "hotspot-ports", isDaemon = true) {
                val ports = helloPorts(host, local)
                main.post {
                    if (closed || found != host) return@post
                    logger.log("$tag: car at $host (via $how), hello ports to try: $ports")
                    listener.onCarReachable(host, local, ports)
                    main.postDelayed(liveness, ALIVE_MS)
                }
            }
        }, delayMs)
    }

    /** The mDNS port first, then every open candidate port, newest (highest) first. */
    private fun helloPorts(host: String, local: InetAddress?): List<Int> {
        val open = CarHello.PORTS.filter { probe(host, local, it) == Probe.OPEN }.sortedDescending()
        return (listOfNotNull(mdnsPorts[host]) + open).distinct().ifEmpty { listOf(CarHello.PORT) }
    }

    // --- subnet sweep ---

    private fun sweepOnce() {
        val ifaces = interfaces()
        SocketTransport.extraInterfaces = ifaces.map { it.name }.toSet()
        val desc = ifaces.joinToString { "${it.name}=${it.address.hostAddress}/${it.prefix}" }
        if (desc != lastIfaceLog) {
            logger.log(if (ifaces.isEmpty()) "$tag: no interface yet -- is the phone's ${if (sameWifi) "Wi-Fi connected" else "hotspot on"}?" else "$tag: interfaces $desc")
            lastIfaceLog = desc
        }
        if (ifaces.isEmpty() || !sweeping.compareAndSet(false, true)) return
        thread(name = "hotspot-sweep", isDaemon = true) {
            try {
                for (iface in ifaces) {
                    if (closed || found != null) break
                    sweep(iface)
                }
            } finally {
                sweeping.set(false)
            }
        }
    }

    private fun sweep(iface: HotspotInterface) {
        val hosts = subnetHosts(iface.address, iface.prefix)
        val pool = Executors.newFixedThreadPool(48)
        val alive = java.util.concurrent.ConcurrentLinkedQueue<String>()
        for (host in hosts) {
            pool.execute {
                if (closed || found != null) return@execute
                when (probe(host, iface.address, CarHello.PORT)) {
                    Probe.OPEN -> report(host, iface.address, "port ${CarHello.PORT} on ${iface.name}", SWEEP_REPORT_DELAY_MS)
                    Probe.REFUSED -> {
                        // The hello listener may have moved to a later port.
                        val moved = CarHello.PORTS.drop(1).firstOrNull { probe(host, iface.address, it) == Probe.OPEN }
                        if (moved != null) report(host, iface.address, "port $moved on ${iface.name}", SWEEP_REPORT_DELAY_MS) else alive += host
                    }
                    Probe.SILENT -> {}
                }
            }
        }
        pool.shutdown()
        pool.awaitTermination(30, TimeUnit.SECONDS)
        // A device that refused the hello port is on the hotspot but isn't a CarbitLink car (or uses another port).
        // Logged so a car with a different setup shows up in the wireless log.
        if (found == null && alive.isNotEmpty()) {
            val details = alive.sorted().joinToString { host -> "$host open=${openPorts(host, iface.address)}" }
            if (details != lastAliveLog) {
                logger.log("$tag: devices without port ${CarHello.PORT}: $details")
                lastAliveLog = details
            }
        }
    }

    private var lastAliveLog = ""

    private fun openPorts(host: String, local: InetAddress): List<Int> =
        DIAG_PORTS.filter { probe(host, local, it) == Probe.OPEN }

    private enum class Probe { OPEN, REFUSED, SILENT }

    private fun probe(host: String, local: InetAddress?, port: Int): Probe {
        val s = Socket()
        return try {
            if (local != null) s.bind(InetSocketAddress(local, 0))
            s.connect(InetSocketAddress(host, port), PROBE_TIMEOUT_MS)
            Probe.OPEN
        } catch (e: ConnectException) {
            // ECONNREFUSED means a device is there; EHOSTUNREACH/ENETUNREACH mean nothing is.
            if (e.message?.contains("ECONNREFUSED") == true || e.message?.contains("refused", true) == true) Probe.REFUSED else Probe.SILENT
        } catch (e: SocketTimeoutException) {
            Probe.SILENT
        } catch (e: IOException) {
            Probe.SILENT
        } finally {
            runCatching { s.close() }
        }
    }

    // --- mDNS ---

    private fun startNsd() {
        stopNsd()
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) = logger.log("hotspot mDNS: looking for $type")
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, code: Int) = logger.log("hotspot mDNS: start failed $code")
            override fun onStopDiscoveryFailed(type: String, code: Int) {}
            override fun onServiceLost(s: NsdServiceInfo) {}
            override fun onServiceFound(s: NsdServiceInfo) {
                logger.log("hotspot mDNS: found '${s.serviceName}'")
                @Suppress("DEPRECATION")
                nsd.resolveService(s, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(s: NsdServiceInfo, code: Int) = logger.log("hotspot mDNS: resolve failed $code")
                    override fun onServiceResolved(s: NsdServiceInfo) {
                        @Suppress("DEPRECATION")
                        val host = s.host as? Inet4Address ?: return
                        logger.log("hotspot mDNS: '${s.serviceName}' at ${host.hostAddress}:${s.port}")
                        if (s.port > 0) mdnsPorts[host.hostAddress!!] = s.port
                        // The car may be on the other network (hotspot vs. Wi-Fi) than the chosen method expects;
                        // telling it an address it can't reach got no connect-back, so answer from the network it is on.
                        val mine = interfaces().firstOrNull { sameSubnet(it.address, host, it.prefix) }
                        val other = if (mine != null) null else (if (sameWifi) hotspotInterfaces() else wifiInterfaces())
                            .firstOrNull { sameSubnet(it.address, host, it.prefix) }
                        if (other != null) {
                            logger.log("$tag: car ${host.hostAddress} is on ${other.name}, not this method's network -- using it anyway")
                        }
                        report(host.hostAddress!!, (mine ?: other)?.address, "mDNS")
                    }
                })
            }
        }
        runCatching { nsd.discoverServices("_EasyConn._tcp.", NsdManager.PROTOCOL_DNS_SD, l) }
            .onFailure { logger.log("hotspot mDNS: ${it.message}") }
        nsdListener = l
    }

    private fun stopNsd() {
        nsdListener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        nsdListener = null
    }

    companion object {
        private const val RESCAN_MS = 6_000L
        private const val ALIVE_MS = 5_000L
        private const val PROBE_TIMEOUT_MS = 700
        private const val SWEEP_REPORT_DELAY_MS = 1_500L
        /** Ports checked on a device that isn't listening on the hello port, for the log only. */
        private val DIAG_PORTS = listOf(10920, 10921, 10922, 10940, 10950, 5288, 5277, 8080)

        /** Address used for the "car on my hotspot" choice, in place of a Wi-Fi Direct MAC. */
        const val ADDRESS = "hotspot"

        /** Address used for the "same Wi-Fi network" choice. */
        const val SAME_WIFI_ADDRESS = "wifi"

        fun isHotspot(address: String?) = address == ADDRESS

        fun isSameWifi(address: String?) = address == SAME_WIFI_ADDRESS

        /** Either way of finding the car on an IP network rather than over Wi-Fi Direct. */
        fun isLan(address: String?) = isHotspot(address) || isSameWifi(address)

        data class HotspotInterface(val name: String, val address: Inet4Address, val prefix: Int)

        /**
         * The phone's hotspot interfaces: up, private IPv4, and named like a soft AP
         * (ap0, swlan0, softap0, wlan1+). wlan0 is the phone's normal Wi-Fi client, so it
         * counts only when no named hotspot interface exists (some phones run the AP on wlan0).
         */
        fun hotspotInterfaces(): List<HotspotInterface> {
            val all = runCatching { NetworkInterface.getNetworkInterfaces().toList() }.getOrDefault(emptyList())
                .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .flatMap { ni ->
                    ni.interfaceAddresses.mapNotNull { a ->
                        val addr = a.address as? Inet4Address ?: return@mapNotNull null
                        if (!addr.isSiteLocalAddress) return@mapNotNull null
                        HotspotInterface(ni.name, addr, a.networkPrefixLength.toInt())
                    }
                }
            val named = all.filter { isHotspotName(it.name) }
            return named.ifEmpty { all.filter { it.name == "wlan0" && it.address.hostAddress!!.endsWith(".1") } }
        }

        /**
         * The phone's normal Wi-Fi connection: wlan0 (or another wlan that isn't a hotspot), private IPv4.
         * A phone whose own hotspot runs on wlan0 (address ends in .1) is left out: that is hotspot mode.
         */
        fun wifiInterfaces(): List<HotspotInterface> =
            runCatching { NetworkInterface.getNetworkInterfaces().toList() }.getOrDefault(emptyList())
                .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .filter { isWifiClientName(it.name) }
                .flatMap { ni ->
                    ni.interfaceAddresses.mapNotNull { a ->
                        val addr = a.address as? Inet4Address ?: return@mapNotNull null
                        if (!addr.isSiteLocalAddress) return@mapNotNull null
                        HotspotInterface(ni.name, addr, a.networkPrefixLength.toInt())
                    }
                }
                .filterNot { hotspotInterfaces().any { h -> h.address == it.address } }

        internal fun isWifiClientName(name: String): Boolean = name.startsWith("wlan") && !isHotspotName(name)

        internal fun isHotspotName(name: String): Boolean =
            name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") ||
                Regex("wlan[1-9]\\d*").matches(name)

        /** Every host address in the subnet except our own; at most a /22 so a sweep stays short. */
        internal fun subnetHosts(own: Inet4Address, prefix: Int): List<String> {
            val p = prefix.coerceIn(22, 30)
            val ip = toInt(own)
            val mask = -1 shl (32 - p)
            val net = ip and mask
            val size = 1 shl (32 - p)
            return (1 until size - 1).map { net + it }.filter { it != ip }.map(::fromInt)
        }

        internal fun sameSubnet(a: Inet4Address, b: Inet4Address, prefix: Int): Boolean {
            val mask = -1 shl (32 - prefix.coerceIn(1, 32))
            return (toInt(a) and mask) == (toInt(b) and mask)
        }

        private fun toInt(a: Inet4Address): Int = a.address.fold(0) { acc, b -> (acc shl 8) or (b.toInt() and 0xff) }

        private fun fromInt(v: Int): String = "${v ushr 24 and 0xff}.${v ushr 16 and 0xff}.${v ushr 8 and 0xff}.${v and 0xff}"
    }
}
