package com.example.engine.multiplayer

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.Inet4Address

data class WifiStatusSnapshot(
    val isConnectedToWifi: Boolean = false,
    val localIpv4: String? = null,
    val prefixLength: Int = 24,
    val statusMessage: String = "Checking Wi-Fi..."
) {
    val subnetBroadcastIpv4: String?
        get() = localIpv4?.let { WifiLanGuard.computeBroadcastIpv4(it, prefixLength) }
}

object WifiLanGuard {

    fun inspectWifiStatus(context: Context): WifiStatusSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return WifiStatusSnapshot(false, null, 24, "Network service unavailable")

        val activeNetwork = cm.activeNetwork
            ?: return WifiStatusSnapshot(false, null, 24, "No active network. Connect to Wi-Fi.")

        val caps = cm.getNetworkCapabilities(activeNetwork)
            ?: return WifiStatusSnapshot(false, null, 24, "Unable to verify network type. Connect to Wi-Fi.")

        // Strictly require Wi-Fi transport; reject cellular-only, VPN-only, or offline connections.
        if (!caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return WifiStatusSnapshot(
                isConnectedToWifi = false,
                localIpv4 = null,
                prefixLength = 24,
                statusMessage = "Same-Wi-Fi multiplayer requires an active Wi-Fi connection (cellular/mobile data is blocked)."
            )
        }

        val linkProps = cm.getLinkProperties(activeNetwork)
            ?: return WifiStatusSnapshot(false, null, 24, "Wi-Fi IP address not assigned yet.")

        val ipv4Link = linkProps.linkAddresses.firstOrNull { addr ->
            val inet = addr.address
            inet is Inet4Address && !inet.isLoopbackAddress
        } ?: return WifiStatusSnapshot(false, null, 24, "No local IPv4 address on Wi-Fi interface.")

        val ipString = ipv4Link.address.hostAddress ?: return WifiStatusSnapshot(false, null, 24, "Invalid Wi-Fi IPv4 address.")
        val prefix = ipv4Link.prefixLength.coerceIn(8, 30)

        return WifiStatusSnapshot(
            isConnectedToWifi = true,
            localIpv4 = ipString,
            prefixLength = prefix,
            statusMessage = "Wi-Fi Ready • $ipString/$prefix"
        )
    }

    fun registerWifiObserver(
        context: Context,
        onWifiChanged: (WifiStatusSnapshot) -> Unit
    ): (() -> Unit) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return {}

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                onWifiChanged(inspectWifiStatus(context))
            }

            override fun onLost(network: Network) {
                onWifiChanged(inspectWifiStatus(context))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                onWifiChanged(inspectWifiStatus(context))
            }

            override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
                onWifiChanged(inspectWifiStatus(context))
            }
        }
        return try {
            cm.registerDefaultNetworkCallback(callback)
            val unregister: () -> Unit = {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: Exception) {
                }
            }
            unregister
        } catch (_: Exception) {
            {}
        }
    }

    /**
     * Returns true ONLY if both IPv4 addresses are valid local LAN addresses in the exact same Wi-Fi subnet.
     */
    fun isSameWifiSubnet(localIp: String?, prefixLength: Int, remoteIp: String?): Boolean {
        if (localIp.isNullOrBlank() || remoteIp.isNullOrBlank()) return false
        val a = ipv4ToInt(localIp) ?: return false
        val b = ipv4ToInt(remoteIp) ?: return false
        if (!isPrivateLanIpv4(a) || !isPrivateLanIpv4(b)) return false
        val mask = prefixMask(prefixLength)
        return (a and mask) == (b and mask)
    }

    fun isPrivateLanIpv4(ipInt: Int): Boolean {
        val b0 = (ipInt ushr 24) and 0xFF
        val b1 = (ipInt ushr 16) and 0xFF
        return when {
            b0 == 10 -> true // 10.0.0.0/8
            b0 == 172 && b1 in 16..31 -> true // 172.16.0.0/12
            b0 == 192 && b1 == 168 -> true // 192.168.0.0/16
            else -> false
        }
    }

    fun ipv4ToInt(ip: String): Int? {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return null
        var result = 0
        for (part in parts) {
            val v = part.toIntOrNull() ?: return null
            if (v !in 0..255) return null
            result = (result shl 8) or v
        }
        return result
    }

    fun intToIpv4(ipInt: Int): String =
        "${(ipInt ushr 24) and 0xFF}.${(ipInt ushr 16) and 0xFF}.${(ipInt ushr 8) and 0xFF}.${ipInt and 0xFF}"

    fun prefixMask(prefixLength: Int): Int {
        val clamped = prefixLength.coerceIn(8, 30)
        return (-1 shl (32 - clamped))
    }

    fun computeBroadcastIpv4(localIp: String, prefixLength: Int): String? {
        val ipInt = ipv4ToInt(localIp) ?: return null
        val mask = prefixMask(prefixLength)
        val broadcastInt = (ipInt and mask) or mask.inv()
        return intToIpv4(broadcastInt)
    }
}
