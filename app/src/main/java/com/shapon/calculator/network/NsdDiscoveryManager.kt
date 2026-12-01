package com.shapon.calculator.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import com.shapon.calculator.data.DiscoveredDevice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap

class NsdDiscoveryManager(context: Context) {

    private val nsdManager = context.applicationContext.getSystemService(Context.NSD_SERVICE) as NsdManager

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredDevice>> = _discoveredDevices.asStateFlow()

    private val _isDiscovering = MutableStateFlow(false)
    val isDiscovering: StateFlow<Boolean> = _isDiscovering.asStateFlow()

    private val _isRegistered = MutableStateFlow(false)
    val isRegistered: StateFlow<Boolean> = _isRegistered.asStateFlow()

    private val resolvedMap = ConcurrentHashMap<String, DiscoveredDevice>()
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registeredServiceName: String? = null

    fun registerSenderService(deviceName: String, port: Int) {
        unregisterSenderService()
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "CALCULATOR-$deviceName"
            serviceType = SERVICE_TYPE
            setPort(port)
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {
                registeredServiceName = info.serviceName
                _isRegistered.value = true
            }

            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                _isRegistered.value = false
            }

            override fun onServiceUnregistered(info: NsdServiceInfo) {
                _isRegistered.value = false
            }

            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                _isRegistered.value = false
            }
        }
        registrationListener = listener
        runCatching {
            nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun unregisterSenderService() {
        val listener = registrationListener
        registrationListener = null
        registeredServiceName = null
        _isRegistered.value = false
        if (listener != null) {
            runCatching { nsdManager.unregisterService(listener) }
        }
    }

    fun startDiscovery() {
        if (_isDiscovering.value) return
        resolvedMap.clear()
        _discoveredDevices.value = emptyList()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {
                _isDiscovering.value = true
            }

            override fun onServiceFound(service: NsdServiceInfo) {
                if (!service.serviceType.contains("shaponcalc")) return
                if (service.serviceName == registeredServiceName) return
                resolveService(service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                resolvedMap.remove(service.serviceName)
                _discoveredDevices.value = resolvedMap.values.toList().sortedBy { it.serviceName }
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _isDiscovering.value = false
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                _isDiscovering.value = false
            }
        }
        discoveryListener = listener
        runCatching {
            nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    fun stopDiscovery() {
        val listener = discoveryListener
        discoveryListener = null
        _isDiscovering.value = false
        if (listener != null) {
            runCatching { nsdManager.stopServiceDiscovery(listener) }
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(service: NsdServiceInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                nsdManager.registerServiceInfoCallback(
                    service,
                    { it.run() },
                    object : NsdManager.ServiceInfoCallback {
                        override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {}
                        override fun onServiceUpdated(info: NsdServiceInfo) {
                            val ip = info.hostAddresses.firstOrNull { !it.isLoopbackAddress }?.hostAddress
                            if (!ip.isNullOrBlank()) {
                                resolvedMap[info.serviceName] = DiscoveredDevice(
                                    serviceName = info.serviceName.removePrefix("CALCULATOR-"),
                                    hostIp = ip,
                                    port = info.port
                                )
                                _discoveredDevices.value = resolvedMap.values.toList().sortedBy { it.serviceName }
                            }
                            runCatching { nsdManager.unregisterServiceInfoCallback(this) }
                        }

                        override fun onServiceLost() {}
                        override fun onServiceInfoCallbackUnregistered() {}
                    }
                )
            }
        } else {
            runCatching {
                nsdManager.resolveService(
                    service,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
                        override fun onServiceResolved(info: NsdServiceInfo) {
                            val ip = info.host?.hostAddress
                            if (!ip.isNullOrBlank()) {
                                resolvedMap[info.serviceName] = DiscoveredDevice(
                                    serviceName = info.serviceName.removePrefix("CALCULATOR-"),
                                    hostIp = ip,
                                    port = info.port
                                )
                                _discoveredDevices.value = resolvedMap.values.toList().sortedBy { it.serviceName }
                            }
                        }
                    }
                )
            }
        }
    }

    companion object {
        const val SERVICE_TYPE = "_shaponcalc._tcp."
    }
}
