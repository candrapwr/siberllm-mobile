package id.siberllm.mobile.server

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import java.net.Inet4Address

data class WifiAddress(val network: Network, val ip: String)

internal class WifiMonitor(context: Context, val changed: (WifiAddress?) -> Unit) {
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    val address = MutableStateFlow<WifiAddress?>(null)
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            val ip = properties.linkAddresses.map { it.address }.filterIsInstance<Inet4Address>()
                .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }?.hostAddress
            update(ip?.let { WifiAddress(network, it) })
        }

        override fun onLost(network: Network) {
            if (address.value?.network == network) update(null)
        }
    }

    private fun update(value: WifiAddress?) {
        if (value != address.value) {
            address.value = value
            changed(value)
        }
    }

    fun register() {
        val request = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        manager.registerNetworkCallback(request, callback, Handler(Looper.getMainLooper()))
    }

    fun unregister() = manager.unregisterNetworkCallback(callback)
}
