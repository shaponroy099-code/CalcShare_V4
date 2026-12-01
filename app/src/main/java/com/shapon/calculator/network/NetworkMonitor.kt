package com.shapon.calculator.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiManager
import com.shapon.calculator.data.InterfaceIp
import com.shapon.calculator.data.NetworkAvailabilityStatus
import com.shapon.calculator.data.NetworkSnapshot
import com.shapon.calculator.data.NetworkType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

sealed interface NetworkEvent {
    data class Connected(val snapshot: NetworkSnapshot) : NetworkEvent
    data class Disconnected(val previousSnapshot: NetworkSnapshot) : NetworkEvent
    data class Reconnected(val snapshot: NetworkSnapshot) : NetworkEvent
    data class IpChanged(val oldIp: String, val newIp: String, val snapshot: NetworkSnapshot) : NetworkEvent
}

class NetworkMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val wifiManager =
        appContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private val _snapshot = MutableStateFlow(buildSnapshot())
    val snapshot: StateFlow<NetworkSnapshot> = _snapshot.asStateFlow()

    private val _events = MutableSharedFlow<NetworkEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<NetworkEvent> = _events.asSharedFlow()

    private var hasEverConnected = _snapshot.value.status == NetworkAvailabilityStatus.CONNECTED
    private var registered = false

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshSnapshot()
        }

        override fun onLost(network: Network) {
            refreshSnapshot()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            refreshSnapshot()
        }

        override fun onLinkPropertiesChanged(network: Network, linkProperties: android.net.LinkProperties) {
            refreshSnapshot()
        }
    }

    fun startMonitoring() {
        if (!registered) {
            runCatching {
                val request = NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                    .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build()
                connectivityManager.registerNetworkCallback(request, networkCallback)
                registered = true
            }
        }
        refreshSnapshot()
    }

    fun stopMonitoring() {
        if (registered) {
            runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
            registered = false
        }
    }

    @Synchronized
    fun refreshSnapshot(): NetworkSnapshot {
        val previous = _snapshot.value
        val next = buildSnapshot()
        _snapshot.value = next

        if (previous.status != NetworkAvailabilityStatus.CONNECTED &&
            next.status == NetworkAvailabilityStatus.CONNECTED
        ) {
            if (hasEverConnected) {
                _events.tryEmit(NetworkEvent.Reconnected(next))
            } else {
                hasEverConnected = true
                _events.tryEmit(NetworkEvent.Connected(next))
            }
        } else if (previous.status == NetworkAvailabilityStatus.CONNECTED &&
            next.status != NetworkAvailabilityStatus.CONNECTED
        ) {
            _events.tryEmit(NetworkEvent.Disconnected(previous))
        } else if (next.status == NetworkAvailabilityStatus.CONNECTED &&
            previous.localIp != "Unavailable" &&
            next.localIp != "Unavailable" &&
            previous.localIp != next.localIp
        ) {
            _events.tryEmit(NetworkEvent.IpChanged(previous.localIp, next.localIp, next))
        }
        if (next.status == NetworkAvailabilityStatus.CONNECTED) {
            hasEverConnected = true
        }
        return next
    }

    private fun buildSnapshot(): NetworkSnapshot {
        val isWifiTransportActive = checkWifiTransportActive()
        val isEthernetActive = checkEthernetTransportActive()
        val hotspotViaReflection = checkHotspotReflection()
        val interfaces = discoverLocalIpv4Interfaces()

        val hotspotInterface = interfaces.firstOrNull { it.isHotspotInterface }
        val wifiInterface = interfaces.firstOrNull {
            !it.isHotspotInterface && (it.interfaceName.startsWith("wlan") || it.interfaceName.startsWith("wl"))
        }
        val anyLanInterface = interfaces.firstOrNull()

        val isHotspot = hotspotViaReflection || (hotspotInterface != null && !isWifiTransportActive)

        val networkType = when {
            isHotspot -> NetworkType.HOTSPOT
            isWifiTransportActive || wifiInterface != null -> NetworkType.WIFI
            isEthernetActive || anyLanInterface != null -> NetworkType.ETHERNET
            else -> NetworkType.NONE
        }

        val primaryIp = when (networkType) {
            NetworkType.HOTSPOT -> hotspotInterface?.ipAddress ?: wifiInterface?.ipAddress ?: anyLanInterface?.ipAddress
            NetworkType.WIFI -> wifiInterface?.ipAddress ?: anyLanInterface?.ipAddress
            NetworkType.ETHERNET -> anyLanInterface?.ipAddress
            NetworkType.NONE -> null
        }

        val connected = networkType != NetworkType.NONE && !primaryIp.isNullOrBlank()
        val status = if (connected) {
            NetworkAvailabilityStatus.CONNECTED
        } else {
            NetworkAvailabilityStatus.DISCONNECTED
        }

        val label = when (networkType) {
            NetworkType.HOTSPOT -> "Android Mobile Hotspot"
            NetworkType.WIFI -> readWifiLabelIfAvailable()
            NetworkType.ETHERNET -> "Local Ethernet / USB LAN"
            NetworkType.NONE -> "No local network"
        }

        val detail = when (status) {
            NetworkAvailabilityStatus.CONNECTED ->
                "Ready on ${networkType.label} ($primaryIp). No internet required."
            NetworkAvailabilityStatus.WAITING ->
                "Waiting for WiFi or Hotspot connection..."
            NetworkAvailabilityStatus.DISCONNECTED ->
                "Connect both phones to the same WiFi or Mobile Hotspot."
        }

        return NetworkSnapshot(
            status = status,
            networkType = networkType,
            localIp = primaryIp ?: "Unavailable",
            allLocalIps = interfaces,
            networkLabel = label,
            isHotspotActive = isHotspot,
            isWifiConnected = isWifiTransportActive,
            lastUpdatedMillis = System.currentTimeMillis(),
            statusDetail = detail
        )
    }

    private fun checkWifiTransportActive(): Boolean {
        return runCatching {
            val active = connectivityManager.activeNetwork
            val activeCaps = active?.let { connectivityManager.getNetworkCapabilities(it) }
            if (activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                return@runCatching true
            }
            @Suppress("DEPRECATION")
            val allNetworks = connectivityManager.allNetworks
            allNetworks.any { net ->
                connectivityManager.getNetworkCapabilities(net)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }.getOrDefault(false)
    }

    private fun checkEthernetTransportActive(): Boolean {
        return runCatching {
            @Suppress("DEPRECATION")
            connectivityManager.allNetworks.any { net ->
                connectivityManager.getNetworkCapabilities(net)
                    ?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
            }
        }.getOrDefault(false)
    }

    private fun checkHotspotReflection(): Boolean {
        return runCatching {
            val method = wifiManager.javaClass.getDeclaredMethod("isWifiApEnabled")
            method.isAccessible = true
            (method.invoke(wifiManager) as? Boolean) ?: false
        }.getOrDefault(false)
    }

    private fun readWifiLabelIfAvailable(): String {
        return runCatching {
            @Suppress("DEPRECATION")
            val info = wifiManager.connectionInfo
            val rawSsid = info?.ssid?.trim('"').orEmpty()
            if (rawSsid.isBlank() || rawSsid == "<unknown ssid>") {
                "WiFi Local Network"
            } else {
                rawSsid
            }
        }.getOrDefault("WiFi Local Network")
    }

    private fun discoverLocalIpv4Interfaces(): List<InterfaceIp> {
        val result = mutableListOf<InterfaceIp>()
        runCatching {
            val netIfs = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
            while (netIfs.hasMoreElements()) {
                val nif = netIfs.nextElement()
                if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
                val name = nif.name.lowercase()
                // Ignore cellular data interfaces (rmnet, ccmni, pdp, tun) so we never leak/try carrier WAN IPs
                if (name.startsWith("rmnet") ||
                    name.startsWith("ccmni") ||
                    name.startsWith("pdp") ||
                    name.startsWith("tun") ||
                    name.startsWith("dummy")
                ) {
                    continue
                }
                val addrs = nif.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        val isHotspot = name.startsWith("ap") ||
                            name.startsWith("swlan") ||
                            name.startsWith("softap") ||
                            name.startsWith("wlan1") ||
                            ip.startsWith("192.168.43.") ||
                            ip.startsWith("192.168.49.")
                        result.add(
                            InterfaceIp(
                                interfaceName = nif.name,
                                ipAddress = ip,
                                isHotspotInterface = isHotspot
                            )
                        )
                    }
                }
            }
        }
        return result.sortedWith(
            compareByDescending<InterfaceIp> { it.isHotspotInterface }
                .thenByDescending { it.interfaceName.startsWith("wlan") }
                .thenBy { it.interfaceName }
        )
    }
}
