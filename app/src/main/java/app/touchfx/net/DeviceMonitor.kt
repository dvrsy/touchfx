package app.touchfx.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import app.touchfx.engine.DeviceReach
import app.touchfx.engine.DeviceStatus
import app.touchfx.engine.Subnet
import app.touchfx.model.DeviceConfig
import app.touchfx.model.DeviceKind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.NetworkInterface
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Watches the WLED devices on a background thread, so the render loop never waits for the network:
 * looks up their addresses, decides which ones are on a network the phone is directly connected to
 * ([targets], the only ones that get frames) and asks each one for its info now and then
 * ([status]).
 */
class DeviceMonitor(context: Context, private val devices: () -> List<DeviceConfig>) {
    private val connectivity = context.getSystemService(ConnectivityManager::class.java)

    /**
     * Address to stream to, per device id: devices on a local network that aren't offline
     * ([DeviceReach.getsFrames]). A new map whenever it changes, so users can compare by identity.
     */
    @Volatile var targets: Map<String, InetAddress> = emptyMap()
        private set

    private val _status = MutableStateFlow<Map<String, DeviceStatus>>(emptyMap())
    val status: StateFlow<Map<String, DeviceStatus>> = _status

    private class Entry(val host: String) {
        var address: InetAddress? = null
        var nextResolveMs = 0L
        @Volatile var nextCheckMs = 0L
        @Volatile var misses = 0
        @Volatile var checked = false
        @Volatile var checking = false
    }

    private val entries = ConcurrentHashMap<String, Entry>()
    private val probes = Executors.newFixedThreadPool(4) { r -> Thread(r, "device-check").apply { isDaemon = true } }
    @Volatile private var running = false
    private var thread: Thread? = null

    @Synchronized
    fun start() {
        if (running) return
        running = true
        thread = Thread({ loop() }, "device-monitor").apply { isDaemon = true; start() }
    }

    @Synchronized
    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        entries.clear()
        targets = emptyMap()
        _status.value = emptyMap()
    }

    private fun loop() {
        while (running) {
            try {
                tick(System.currentTimeMillis())
                Thread.sleep(TICK_MS)
            } catch (e: InterruptedException) {
                return
            } catch (e: Exception) {
                Log.w(TAG, "Device check failed", e)
            }
        }
    }

    private fun tick(now: Long) {
        val wled = devices().filter { it.kind == DeviceKind.WLED }
        entries.keys.retainAll(wled.mapTo(HashSet()) { it.id })
        val subnets = localSubnets()
        val newTargets = HashMap<String, InetAddress>()
        val newStatus = HashMap<String, DeviceStatus>()
        for (dev in wled) {
            var e = entries[dev.id]
            if (e == null || e.host != dev.host) { e = Entry(dev.host); entries[dev.id] = e }
            if (now >= e.nextResolveMs) {
                // An IP address resolves at once; a name may take seconds, but only here.
                val resolved = runCatching { InetAddress.getByName(dev.host) }.getOrNull()
                if (resolved != null) e.address = resolved
                e.nextResolveMs = now + if (resolved == null) RETRY_RESOLVE_MS else RESOLVE_MS
            }
            val addr = e.address
            val local = addr != null && DeviceReach.isLocal(addr.address, subnets)
            when {
                subnets.isEmpty() || (addr != null && !local) -> { e.misses = 0; newStatus[dev.id] = DeviceStatus.NOT_LOCAL }
                addr == null -> { e.misses = DeviceReach.MISSES_FOR_OFFLINE; newStatus[dev.id] = DeviceStatus.OFFLINE }
                else -> {
                    if (now >= e.nextCheckMs && !e.checking) {
                        e.checking = true
                        val entry = e
                        probes.execute {
                            entry.misses = if (answers(addr)) 0 else entry.misses + 1
                            entry.checked = true
                            // Counted from the answer (or time-out), so slow checks don't pile up.
                            entry.nextCheckMs = System.currentTimeMillis() +
                                DeviceReach.nextCheckMs(DeviceReach.status(true, entry.misses))
                            entry.checking = false
                        }
                    }
                    newStatus[dev.id] = if (!e.checked) DeviceStatus.UNKNOWN else DeviceReach.status(true, e.misses)
                }
            }
            if (addr != null && DeviceReach.getsFrames(newStatus.getValue(dev.id))) newTargets[dev.id] = addr
        }
        if (newTargets != targets) targets = newTargets
        if (newStatus != _status.value) _status.value = newStatus
    }

    /** True if a WLED answers on [addr]; asked directly by address, so there's no name lookup. */
    private fun answers(addr: InetAddress): Boolean = try {
        val conn = URL("http://${addr.hostAddress}/json/info").openConnection() as HttpURLConnection
        conn.connectTimeout = 2500
        conn.readTimeout = 2500
        try { conn.responseCode == 200 } finally { conn.disconnect() }
    } catch (e: Exception) {
        false
    }

    /**
     * The IPv4 networks of the phone's interfaces that are up, except mobile data: Wi-Fi,
     * Ethernet, USB tethering and the phone's own hotspot (which Android doesn't list as a network).
     */
    private fun localSubnets(): List<Subnet> {
        val cellular = HashSet<String>()
        @Suppress("DEPRECATION")
        for (n in connectivity?.allNetworks.orEmpty()) {
            val caps = connectivity?.getNetworkCapabilities(n) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                connectivity.getLinkProperties(n)?.interfaceName?.let { cellular += it }
            }
        }
        val out = ArrayList<Subnet>()
        for (nif in NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()) {
            if (!nif.isUp || nif.isLoopback || nif.name in cellular || CELLULAR_NAMES.any { nif.name.startsWith(it) }) continue
            for (ia in nif.interfaceAddresses) {
                val a = ia.address as? Inet4Address ?: continue
                if (ia.networkPrefixLength in 1..32) out += Subnet(a.address, ia.networkPrefixLength.toInt())
            }
        }
        return out
    }

    private companion object {
        const val TAG = "DeviceMonitor"
        const val TICK_MS = 1000L
        const val RESOLVE_MS = 60_000L
        const val RETRY_RESOLVE_MS = 5_000L
        /** Mobile data interfaces, in case Android doesn't list the network (e.g. while it starts). */
        val CELLULAR_NAMES = listOf("rmnet", "ccmni", "v4-rmnet", "pdp", "seth_lte")
    }
}
