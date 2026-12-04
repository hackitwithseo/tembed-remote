package com.tembed.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder

/** Everything the firmware reports through GET /api/state. */
data class DeviceState(
    val fw: String = "",
    val mob: Boolean = true,
    val radio: Boolean = true,
    val repeater: Boolean = false,
    val connected: Boolean = false,
    val clients: Int = 0,
    val apIp: String = "-",
    val upIp: String = "-",
    val upMac: String = "factory",
    val rssi: Int = -127,
    val identity: String = "random",
    val macMode: Int = 1,
    val clone: String = "",
    val battery: Int = -1,
    val uptime: String = "",
    val rot: Int = 0,
    val kicks: Int = 0,
    val hidden: Boolean = false,
    val auto: Boolean = true,
    val rotLan: Boolean = false,
    val lan: Int = 4,
    val chan: Int = 6,
    val apSsid: String = "",
    val apPass: String = "",
    val upSsid: String = "",
)

sealed class ApiResult<out T> {
    data class Ok<T>(val value: T) : ApiResult<T>()
    data class Err(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

/**
 * Talks to the repeater's small JSON API. Only requests: factory reset, screen
 * and LED settings are never touched from here.
 */
class DeviceClient(private val context: Context) {

    private companion object {
        const val DISC_PORT = 32227
        const val DISC_MAGIC = "TEMBED?"
    }

    private val cm = context.getSystemService(ConnectivityManager::class.java)
    private val prefs = context.getSharedPreferences("tembed", Context.MODE_PRIVATE)

    fun savedHost(): String = prefs.getString("host", "") ?: ""

    fun saveHost(host: String) = prefs.edit().putString("host", host).apply()

    /**
     * Keep app traffic on the Wi-Fi link even when mobile data is the default
     * route, otherwise requests can leave through the cellular interface.
     */
    private fun bindWifi() {
        try {
            val wifi = cm.allNetworks.firstOrNull {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            } ?: return
            cm.bindProcessToNetwork(wifi)
        } catch (_: Exception) {
        }
    }

    /** The device is the DHCP server of its own hotspot, so it is the gateway. */
    private fun wifiGateways(): List<String> {
        val out = LinkedHashSet<String>()
        try {
            cm.allNetworks.filter {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }.forEach { net ->
                val lp = cm.getLinkProperties(net) ?: return@forEach
                lp.routes
                    ?.firstOrNull { it.isDefaultRoute }
                    ?.gateway
                    ?.hostAddress
                    ?.let { out += it }
            }
        } catch (_: Exception) {
        }
        return out.toList()
    }

    /** Broadcast addresses of the Wi-Fi subnets, so a beacon reaches the AP. */
    private fun wifiBroadcasts(): List<String> {
        val out = LinkedHashSet<String>()
        try {
            cm.allNetworks.filter {
                cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }.forEach { net ->
                val lp = cm.getLinkProperties(net) ?: return@forEach
                lp.linkAddresses.forEach { la ->
                    val addr = la.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress) {
                        val b = addr.address
                        val ip = ((b[0].toLong() and 0xFF) shl 24) or
                                ((b[1].toLong() and 0xFF) shl 16) or
                                ((b[2].toLong() and 0xFF) shl 8) or
                                (b[3].toLong() and 0xFF)
                        val prefix = la.prefixLength.coerceIn(0, 32)
                        val mask = if (prefix == 0) 0L else (0xFFFFFFFFL shl (32 - prefix)) and 0xFFFFFFFFL
                        val bc = (ip or mask.inv()) and 0xFFFFFFFFL
                        out += "${(bc shr 24) and 0xFF}.${(bc shr 16) and 0xFF}.${(bc shr 8) and 0xFF}.${bc and 0xFF}"
                    }
                }
            }
        } catch (_: Exception) {
        }
        return out.toList()
    }

    /**
     * The repeater answers a UDP beacon with its current hotspot address, so the
     * app still finds it after the IP or subnet changes.
     */
    private fun beaconHosts(timeoutMs: Int = 1000): List<String> {
        val targets = LinkedHashSet<String>()
        targets += "255.255.255.255"
        targets += wifiBroadcasts()
        targets += wifiGateways()
        val found = LinkedHashSet<String>()
        try {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 200
                val msg = DISC_MAGIC.toByteArray(Charsets.US_ASCII)
                for (t in targets) {
                    try {
                        sock.send(DatagramPacket(msg, msg.size, InetAddress.getByName(t), DISC_PORT))
                    } catch (_: Exception) {
                    }
                }
                val deadline = System.currentTimeMillis() + timeoutMs
                val buf = ByteArray(1024)
                while (System.currentTimeMillis() < deadline) {
                    val pkt = DatagramPacket(buf, buf.size)
                    try {
                        sock.receive(pkt)
                    } catch (_: SocketTimeoutException) {
                        continue
                    } catch (_: Exception) {
                        break
                    }
                    val o = runCatching { JSONObject(String(pkt.data, 0, pkt.length)) }.getOrNull() ?: continue
                    if (o.optBoolean("tembed")) {
                        o.optString("ip").takeIf { it.isNotBlank() }?.let { found += it }
                    }
                }
            }
        } catch (_: Exception) {
        }
        return found.toList()
    }

    suspend fun discover(): ApiResult<Pair<String, DeviceState>> = withContext(Dispatchers.IO) {
        bindWifi()
        val candidates = LinkedHashSet<String>()
        beaconHosts().forEach { candidates += it }
        candidates += wifiGateways()
        candidates += "192.168.4.1"
        savedHost().takeIf { it.isNotBlank() }?.let { candidates += it }

        for (host in candidates) {
            when (val r = fetchState(host)) {
                is ApiResult.Ok -> {
                    saveHost(host)
                    return@withContext ApiResult.Ok(host to r.value)
                }
                is ApiResult.Err -> Unit
            }
        }
        ApiResult.Err("No T-Embed answered. Join the repeater's Wi-Fi and try again.")
    }

    suspend fun fetchState(host: String): ApiResult<DeviceState> = withContext(Dispatchers.IO) {
        bindWifi()
        try {
            val (code, text) = http(host, "/api/state", null)
            if (code !in 200..299) return@withContext ApiResult.Err("Device answered $code", code)
            val json = JSONObject(text)
            if (!json.optBoolean("ok", false)) {
                return@withContext ApiResult.Err(json.optString("error", "Unexpected answer"), code)
            }
            ApiResult.Ok(parse(json))
        } catch (e: Exception) {
            ApiResult.Err("Cannot reach $host", 0)
        }
    }

    suspend fun set(host: String, fields: Map<String, String>): ApiResult<Unit> =
        withContext(Dispatchers.IO) { post(host, "/api/set", fields) }

    suspend fun changeIp(host: String): ApiResult<Unit> =
        withContext(Dispatchers.IO) { post(host, "/api/ip", emptyMap()) }

    suspend fun setMobile(host: String, on: Boolean): ApiResult<Unit> =
        withContext(Dispatchers.IO) { post(host, "/api/mobile", mapOf("on" to if (on) "1" else "0")) }

    private fun post(host: String, path: String, fields: Map<String, String>): ApiResult<Unit> {
        bindWifi()
        val body = fields.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
        return try {
            val (code, text) = http(host, path, body)
            val json = JSONObject(text.ifBlank { "{}" })
            if (code in 200..299 && json.optBoolean("ok", false)) {
                ApiResult.Ok(Unit)
            } else {
                ApiResult.Err(json.optString("error", "Request failed ($code)"), code)
            }
        } catch (e: Exception) {
            ApiResult.Err("Lost the connection to the device.", 0)
        }
    }

    private fun http(host: String, path: String, body: String?): Pair<Int, String> {
        val conn = URL("http://$host$path").openConnection() as HttpURLConnection
        conn.connectTimeout = 1400
        conn.readTimeout = 2000
        conn.requestMethod = if (body == null) "GET" else "POST"
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("Connection", "close")
        if (body != null) {
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = conn.responseCode
        val stream = if (code in 200..299) conn.inputStream else conn.errorStream
        val text = stream?.bufferedReader()?.use(BufferedReader::readText) ?: ""
        conn.disconnect()
        return code to text
    }

    private fun parse(o: JSONObject) = DeviceState(
        fw = o.optString("fw"),
        mob = o.optBoolean("mob", true),
        radio = o.optBoolean("radio", true),
        repeater = o.optInt("mode") == 1,
        connected = o.optBoolean("connected"),
        clients = o.optInt("clients"),
        apIp = o.optString("ap_ip", "-"),
        upIp = o.optString("up_ip", "-"),
        upMac = o.optString("up_mac", "factory"),
        rssi = o.optInt("rssi", -127),
        identity = o.optString("identity", "random"),
        macMode = o.optInt("macmode", 1),
        clone = o.optString("clone"),
        battery = o.optInt("battery", -1),
        uptime = o.optString("uptime"),
        rot = o.optInt("rot"),
        kicks = o.optInt("kicks"),
        hidden = o.optBoolean("hidden"),
        auto = o.optBoolean("auto", true),
        rotLan = o.optBoolean("rotlan"),
        lan = o.optInt("lan", 4),
        chan = o.optInt("chan", 6),
        apSsid = o.optString("ap_ssid"),
        apPass = o.optString("ap_pass"),
        upSsid = o.optString("up_ssid"),
    )

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}
