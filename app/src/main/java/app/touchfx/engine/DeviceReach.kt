package app.touchfx.engine

/** Whether a WLED device can be reached; shown on the Devices and Lights tabs. */
enum class DeviceStatus {
    /** Not checked yet. */
    UNKNOWN,
    /** Answered the last check. */
    ONLINE,
    /** On the phone's network, but didn't answer (switched off, unplugged, wrong address). */
    OFFLINE,
    /**
     * Its address isn't on a network the phone is directly connected to (Wi-Fi, Ethernet, the
     * phone's hotspot), e.g. away from home on mobile data. Nothing is sent to it then.
     */
    NOT_LOCAL,
}

/** An IPv4 network the phone is directly connected to, e.g. 192.168.1.0/24. */
class Subnet(address: ByteArray, val prefix: Int) {
    private val network = toInt(address) and mask(prefix)

    fun contains(ip: ByteArray): Boolean = ip.size == 4 && (toInt(ip) and mask(prefix)) == network

    override fun toString() = "${(network ushr 24) and 255}.${(network ushr 16) and 255}.${(network ushr 8) and 255}.${network and 255}/$prefix"

    private companion object {
        fun toInt(b: ByteArray): Int = if (b.size != 4) 0 else
            ((b[0].toInt() and 255) shl 24) or ((b[1].toInt() and 255) shl 16) or ((b[2].toInt() and 255) shl 8) or (b[3].toInt() and 255)

        fun mask(prefix: Int): Int = if (prefix <= 0) 0 else -1 shl (32 - prefix.coerceAtMost(32))
    }
}

/** Rules for which devices get frames and how their state is shown; free of Android. */
object DeviceReach {
    /** Checks a device misses in a row before it counts as offline, so one lost answer doesn't flicker. */
    const val MISSES_FOR_OFFLINE = 2

    /**
     * True if [ip] lies on one of [subnets]. Only then are frames sent, so they can't leak out
     * over mobile data to an address that only exists on the home network.
     */
    fun isLocal(ip: ByteArray, subnets: List<Subnet>): Boolean = subnets.any { it.contains(ip) }

    /** Status after a check: [misses] is how many checks in a row it has now failed to answer. */
    fun status(local: Boolean, misses: Int): DeviceStatus = when {
        !local -> DeviceStatus.NOT_LOCAL
        misses == 0 -> DeviceStatus.ONLINE
        misses >= MISSES_FOR_OFFLINE -> DeviceStatus.OFFLINE
        else -> DeviceStatus.UNKNOWN
    }

    /**
     * The warning for a light whose WLED devices have [statuses] (one per device), or null when
     * all is well or not yet known.
     */
    fun lightWarning(statuses: List<DeviceStatus>): String? {
        val total = statuses.size
        val away = statuses.count { it == DeviceStatus.NOT_LOCAL }
        val off = statuses.count { it == DeviceStatus.OFFLINE }
        return when {
            total == 0 -> null
            away == total -> "Not on this network · nothing is sent"
            away + off == total -> if (total == 1) "Offline" else "All devices offline"
            away + off > 0 -> "${away + off} of $total devices offline"
            else -> null
        }
    }

    /** The warning for one device on the Devices tab, or null when it answers or isn't checked yet. */
    fun deviceWarning(status: DeviceStatus?): String? = when (status) {
        DeviceStatus.OFFLINE -> "Offline · doesn't answer"
        DeviceStatus.NOT_LOCAL -> "Not on this network · nothing is sent"
        else -> null
    }
}
