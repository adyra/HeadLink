package dev.caraalink.wireless

import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** CarbitLink's ECP_PXC_MDNS_RESPOND on port 10930: tells the car to connect back to the phone. */
object CarHello {
    const val PORT = 10930

    /**
     * Ports the hello listener has been seen on. The Suzuki XL7's EasyConnection moved it from 10930 to 10931
     * after one wireless session (its mDNS record said so), while 10930 still accepted but never answered.
     */
    val PORTS = (PORT..PORT + 9).toList()
    const val REQUEST = 0x70000010
    const val ANSWER = 0x70000011
    const val CARBITLINK_PACKAGE = "net.easyconn.carman.wws"

    fun packet(packageName: String): ByteArray {
        // Package names are [A-Za-z0-9._] only, so no JSON escaping is needed.
        val body = """{"phoneType":"Android","packageName":"$packageName"}""".toByteArray()
        val total = 16 + body.size
        return ByteBuffer.allocate(total).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(REQUEST).putInt(total).putInt(REQUEST xor total).putInt(0).put(body).array()
    }

    /** The command of a reply, or null when fewer than the 16 header bytes arrived. */
    fun answerCommand(reply: ByteArray, length: Int): Int? =
        if (length < 16) null else ByteBuffer.wrap(reply, 0, 16).order(ByteOrder.LITTLE_ENDIAN).getInt(0)

    /**
     * True when the car answered with [ANSWER]. Retries only a failed connect, [attempts] times 1 s apart,
     * so a silent car fails fast.
     */
    fun send(
        host: String,
        local: InetAddress?,
        packageName: String,
        port: Int = PORT,
        attempts: Int = 10,
        readTimeoutMs: Int = 5000,
    ): Boolean {
        val packet = packet(packageName)
        repeat(attempts) {
            val s = Socket()
            try {
                if (local != null) s.bind(InetSocketAddress(local, 0))
                s.connect(InetSocketAddress(host, port), 3000)
            } catch (e: IOException) {
                runCatching { s.close() }
                Thread.sleep(1000)
                return@repeat
            }
            return s.use {
                runCatching {
                    it.soTimeout = readTimeoutMs
                    it.getOutputStream().write(packet)
                    val reply = ByteArray(4096)
                    answerCommand(reply, it.getInputStream().read(reply)) == ANSWER
                }.getOrDefault(false)
            }
        }
        return false
    }
}
