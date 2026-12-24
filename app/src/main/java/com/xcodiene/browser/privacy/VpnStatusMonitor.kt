package com.xcodiene.browser.privacy

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Honest real-time Android network & VPN status derived directly from [ConnectivityManager].
 * Never fabricates a VPN-connected state.
 */
enum class VpnConnectionStatus(val label: String) {
  VPN_ACTIVE("VPN Active"),
  CONNECTED_NO_VPN("Direct (No VPN)"),
  OFFLINE("Offline"),
}

data class NetworkPrivacySnapshot(
  val status: VpnConnectionStatus = VpnConnectionStatus.OFFLINE,
  val transportSummary: String = "Checking network…",
  val isValidated: Boolean = false,
)

/**
 * Observes Android network capabilities via [ConnectivityManager.NetworkCallback]
 * with lightweight memory usage and explicit unregister cleanup.
 */
class VpnStatusMonitor(
  context: Context,
) {
  private val connectivityManager =
    context.applicationContext.getSystemService(ConnectivityManager::class.java)

  private val _snapshot = MutableStateFlow(readCurrentSnapshot())
  val snapshot: StateFlow<NetworkPrivacySnapshot> = _snapshot.asStateFlow()

  private var isRegistered = false

  private val networkCallback = object : ConnectivityManager.NetworkCallback() {
    override fun onAvailable(network: Network) {
      refresh()
    }

    override fun onLost(network: Network) {
      refresh()
    }

    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
      refresh()
    }
  }

  @Synchronized
  fun start() {
    if (isRegistered || connectivityManager == null) return
    val request = NetworkRequest.Builder()
      .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
      .build()
    try {
      connectivityManager.registerNetworkCallback(request, networkCallback)
      isRegistered = true
    } catch (_: SecurityException) {
      // ACCESS_NETWORK_STATE is a normal install-time permission; handle defensively.
    }
    refresh()
  }

  @Synchronized
  fun stop() {
    if (!isRegistered || connectivityManager == null) return
    try {
      connectivityManager.unregisterNetworkCallback(networkCallback)
    } catch (_: IllegalArgumentException) {
      // Already unregistered.
    } finally {
      isRegistered = false
    }
  }

  fun refresh() {
    _snapshot.value = readCurrentSnapshot()
  }

  private fun readCurrentSnapshot(): NetworkPrivacySnapshot {
    val cm = connectivityManager
      ?: return NetworkPrivacySnapshot(
        status = VpnConnectionStatus.OFFLINE,
        transportSummary = "Connectivity service unavailable",
        isValidated = false,
      )

    val allNetworks = try {
      @Suppress("DEPRECATION")
      cm.allNetworks
    } catch (_: SecurityException) {
      return NetworkPrivacySnapshot(
        status = VpnConnectionStatus.OFFLINE,
        transportSummary = "Network state permission unavailable",
        isValidated = false,
      )
    }

    var hasVpn = false
    var hasInternet = false
    var isValidated = false
    val transports = linkedSetOf<String>()

    for (network in allNetworks) {
      val caps = try {
        cm.getNetworkCapabilities(network)
      } catch (_: SecurityException) {
        null
      } ?: continue

      if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
        hasVpn = true
        transports += "VPN"
      }
      if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
        hasInternet = true
        if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
          isValidated = true
        }
        when {
          caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> transports += "Wi-Fi"
          caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> transports += "Cellular"
          caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> transports += "Ethernet"
        }
      }
    }

    val status = when {
      hasVpn && hasInternet -> VpnConnectionStatus.VPN_ACTIVE
      hasVpn -> VpnConnectionStatus.VPN_ACTIVE
      hasInternet -> VpnConnectionStatus.CONNECTED_NO_VPN
      else -> VpnConnectionStatus.OFFLINE
    }

    val summary = when {
      transports.isNotEmpty() -> transports.joinToString(" · ")
      status == VpnConnectionStatus.OFFLINE -> "No active internet transport detected"
      else -> "Active network detected"
    }

    return NetworkPrivacySnapshot(
      status = status,
      transportSummary = summary,
      isValidated = isValidated,
    )
  }
}
