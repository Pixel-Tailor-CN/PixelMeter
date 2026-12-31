package vip.mystery0.pixel.meter.data.source.impl

import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.TrafficStats
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import vip.mystery0.pixel.meter.data.source.ISpeedDataSource
import vip.mystery0.pixel.meter.data.source.NetworkTrafficData
import java.util.concurrent.ConcurrentHashMap

class SpeedDataSource(
    private val connectivityManager: ConnectivityManager
) : ISpeedDataSource {
    private val validInterfaces = ConcurrentHashMap<Network, String>()
    private val networkCapabilities = ConcurrentHashMap<Network, NetworkCapabilities>()
    private val linkProperties = ConcurrentHashMap<Network, LinkProperties>()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onCapabilitiesChanged(
            network: Network,
            capabilities: NetworkCapabilities
        ) {
            super.onCapabilitiesChanged(network, capabilities)
            networkCapabilities[network] = capabilities
            updateNetwork(network)
        }

        override fun onLinkPropertiesChanged(network: Network, properties: LinkProperties) {
            super.onLinkPropertiesChanged(network, properties)
            linkProperties[network] = properties
            updateNetwork(network)
        }

        override fun onLost(network: Network) {
            super.onLost(network)
            networkCapabilities.remove(network)
            linkProperties.remove(network)
            validInterfaces.remove(network)
        }
    }

    init {
        // Android aggregates mobile traffic. Track only networks that need per-interface reads.
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
            .build()
        connectivityManager.registerNetworkCallback(request, networkCallback)
    }

    private fun updateNetwork(network: Network) {
        val caps = networkCapabilities[network]
        val ifaceName = linkProperties[network]?.interfaceName
        if (caps == null || ifaceName.isNullOrEmpty() || !caps.shouldCountByInterface()) {
            validInterfaces.remove(network)
            return
        }
        validInterfaces[network] = ifaceName
    }

    private fun NetworkCapabilities.shouldCountByInterface(): Boolean {
        // Multi-transport networks can also advertise VPN or cellular connectivity.
        if (hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
            hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        ) return false

        // On Android 15+, skip local networks such as hotspot downstreams but keep Wi-Fi Direct.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
            hasCapability(NetworkCapabilities.NET_CAPABILITY_LOCAL_NETWORK) &&
            !hasCapability(NetworkCapabilities.NET_CAPABILITY_WIFI_P2P)
        ) return false

        return hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    override suspend fun getTrafficData(): NetworkTrafficData = withContext(Dispatchers.IO) {
        val interfaceReads = validInterfaces.values.distinct().map { ifaceName ->
            async {
                NetworkTrafficData(
                    TrafficStats.getRxBytes(ifaceName).orZeroIfUnsupported(),
                    TrafficStats.getTxBytes(ifaceName).orZeroIfUnsupported(),
                )
            }
        }

        // Mobile totals can include separate DUN or stacked 464XLAT interfaces outside our callback.
        var totalRx = TrafficStats.getMobileRxBytes().orZeroIfUnsupported()
        var totalTx = TrafficStats.getMobileTxBytes().orZeroIfUnsupported()
        interfaceReads.awaitAll().forEach {
            totalRx += it.rxBytes
            totalTx += it.txBytes
        }

        NetworkTrafficData(totalRx, totalTx)
    }

    private fun Long.orZeroIfUnsupported(): Long =
        if (this == TrafficStats.UNSUPPORTED.toLong()) 0L else this
}
