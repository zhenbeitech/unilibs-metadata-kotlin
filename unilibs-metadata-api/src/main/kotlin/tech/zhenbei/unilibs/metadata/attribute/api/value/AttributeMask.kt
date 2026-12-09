package tech.zhenbei.unilibs.metadata.attribute.api.value

/**
 * Standard display policy. Hosts decide which read paths apply it and which may reveal values.
 */
@JvmRecord
data class AttributeMask(
    val mode: Mode?,
    val keepHead: Int,
    val keepTail: Int
) {
    enum class Mode {HEAD_TAIL, LAST4, PLAIN}

    init {
        if (mode == null || keepHead < 0 || keepTail < 0 || keepHead > 65536 || keepTail > 65536)
            throw IllegalArgumentException("Invalid attribute mask")
    }

    fun apply(value: String?): String? {
        if (value == null || value.isBlank() || mode == Mode.PLAIN) return value
        val head = if (mode == Mode.LAST4) 0 else keepHead
        val tail = if (mode == Mode.LAST4) 4 else keepTail
        val length = value.codePointCount(0, value.length)
        if (length <= head + tail) return "*".repeat(length)
        return value.substring(0, value.offsetByCodePoints(0, head)) + "*".repeat(length - head - tail) +
                value.substring(value.offsetByCodePoints(0, length - tail))
    }
}
