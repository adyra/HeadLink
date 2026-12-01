package dev.caraalink.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lines shaped like the car's real PXC messages, with made-up values. */
class LogRedactorTest {

    @Test
    fun hidesFtpPasswordButKeepsTheRestOfTheMessage() {
        val line = "[car-session] PXC C2P 0x000103A0 len=85 { \"port\" : 11021, \"pwd\" : \"Ab3dE9\", \"userName\" : \"carbit_ec_ftp_ota\" }"
        assertEquals(
            "[car-session] PXC C2P 0x000103A0 len=85 { \"port\" : 11021, \"pwd\" : \"•••\", \"userName\" : \"carbit_ec_ftp_ota\" }",
            LogRedactor.redact(line),
        )
    }

    @Test
    fun hidesSerialPinAndIds() {
        val line = "{ \"client_set\" : \"easy_conn\", \"sn\" : \"U3X0000123\" } {\"btPin\":\"0000\",\"pin\":4321,\"HUID\":\"abc-1\",\"uuid\":\"u-9\",\"btName\":\"XL7\"}"
        val out = LogRedactor.redact(line)
        listOf("U3X0000123", "0000", "4321", "abc-1", "u-9").forEach { assertFalse(it, out.contains(it)) }
        // Names and other fields stay readable for debugging.
        assertTrue(out.contains("\"btName\":\"XL7\"") && out.contains("\"client_set\" : \"easy_conn\""))
    }

    @Test
    fun leavesOrdinaryLinesAlone() {
        val line = "stats 5s: requests=300 sent=300 encoded=298 | snapshot pin=on"
        assertEquals(line, LogRedactor.redact(line))
    }

    @Test
    fun findsTheValueInsideRawBytes() {
        val raw = "xx{\"pwd\":\"Ab3dE9\"}".toByteArray()
        val ranges = LogRedactor.secretRanges(raw, raw.size)
        assertEquals(1, ranges.size)
        assertEquals("\"Ab3dE9\"", String(raw).substring(ranges[0]))
    }
}
