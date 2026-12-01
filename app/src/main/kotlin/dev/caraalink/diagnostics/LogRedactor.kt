package dev.caraalink.diagnostics

/**
 * Hides the car's secrets and IDs before they reach a log file. The head unit sends them in its
 * JSON messages: the login for its update server (`pwd`), the Bluetooth pairing PIN (`pin`,
 * `btPin`), its serial number (`sn`) and its IDs (`HUID`, `uuid`). Only the values are replaced,
 * so the logs still show which messages arrived.
 */
object LogRedactor {
    const val MASK = "•••"

    private const val KEYS = "pwd|password|passwd|pin|btPin|sn|serial|serialNo|serialNumber|HUID|uuid"

    /** `"pwd" : "secret"` or `"pin" : 1234`: the key and spacing stay, the value goes. */
    private val VALUE = Regex("(\"(?:$KEYS)\"\\s*:\\s*)(\"[^\"]*\"|-?\\d+)", RegexOption.IGNORE_CASE)

    fun redact(line: String): String {
        if (!line.contains('"')) return line
        return VALUE.replace(line) { m ->
            val value = m.groupValues[2]
            m.groupValues[1] + if (value.startsWith("\"")) "\"$MASK\"" else MASK
        }
    }

    /**
     * Byte positions to blank out in a raw dump, found by reading [bytes] as text one byte per
     * character, so the hex and the text column of a dump both lose the value.
     */
    fun secretRanges(bytes: ByteArray, length: Int): List<IntRange> {
        val text = String(CharArray(length) { (bytes[it].toInt() and 0xFF).toChar() })
        if (!text.contains('"')) return emptyList()
        return VALUE.findAll(text).map { it.groups[2]!!.range }.toList()
    }
}
