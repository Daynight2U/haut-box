package cn.edu.haut.hautbox.wifi

import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Log
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL

/**
 * 校园网认证网关自动识别：探针 302 跳转 -> 默认网关常见端口探测 -> 手动配置兜底。
 */
object PortalProbe {

    private const val TAG = "PortalProbe"

    data class Gateway(val host: String, val port: String, val acId: String?)

    private val PROBES = listOf(
        "http://connect.rom.miui.com/generate_204",
        "http://connectivitycheck.platform.hicloud.com/generate_204",
        "http://www.gstatic.com/generate_204",
        "http://www.msftconnecttest.com/connecttest.txt",
    )

    fun wifiNetwork(cm: ConnectivityManager): Network? {
        for (n in cm.allNetworks) {
            val caps = cm.getNetworkCapabilities(n) ?: continue
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return n
        }
        return null
    }

    fun discover(
        cm: ConnectivityManager,
        network: Network?,
        fallbackHost: String,
        fallbackPort: String,
        fallbackAcId: String,
    ): Gateway {
        for (p in PROBES) {
            val loc = redirectTarget(network, p) ?: continue
            val gw = parse(loc)
            if (gw != null) {
                Log.i(TAG, "由探针识别到网关 ${gw.host}:${gw.port} ac_id=${gw.acId}")
                return gw
            }
        }

        val gwHost = network?.let { defaultGateway(cm, it) }
        if (gwHost != null) {
            for (port in listOf("69", "80", "8080")) {
                if (reachable(network, gwHost, port)) {
                    Log.i(TAG, "由默认网关识别到 $gwHost:$port")
                    return Gateway(gwHost, port, null)
                }
            }
        }

        Log.w(TAG, "自动识别失败，使用兜底网关 $fallbackHost:$fallbackPort")
        return Gateway(fallbackHost, fallbackPort, fallbackAcId)
    }

    private fun redirectTarget(network: Network?, probe: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(probe)
            conn = (if (network != null) network.openConnection(url) else url.openConnection()) as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 3000
            conn.readTimeout = 3000
            conn.requestMethod = "GET"
            conn.useCaches = false
            val code = conn.responseCode
            if (code in 300..399) {
                conn.getHeaderField("Location")?.takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun parse(location: String): Gateway? {
        val uri = runCatching { Uri.parse(location) }.getOrNull() ?: return null
        val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
        val port = if (uri.port > 0) uri.port.toString() else "80"
        val acId = runCatching { uri.getQueryParameter("ac_id") }.getOrNull()
        return Gateway(host, port, acId)
    }

    private fun defaultGateway(cm: ConnectivityManager, network: Network): String? {
        val lp: LinkProperties = runCatching { cm.getLinkProperties(network) }.getOrNull() ?: return null
        for (route in lp.routes) {
            if (route.isDefaultRoute && route.gateway != null) {
                return route.gateway?.hostAddress
            }
        }
        return null
    }

    private fun reachable(network: Network?, host: String, port: String): Boolean {
        return try {
            val p = port.toIntOrNull() ?: return false
            Socket().use { s ->
                network?.bindSocket(s)
                s.connect(InetSocketAddress(host, p), 1200)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun portalPage(gateway: Gateway): String =
        "http://${gateway.host}:${gateway.port}/srun_portal_pc?ac_id=${gateway.acId ?: "1"}&theme=pro"
}
