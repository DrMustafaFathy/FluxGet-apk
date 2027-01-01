package com.fluxget.manager.downloads

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

internal object DownloadNetworkMonitor {

    private var monitoringStarted = false
    @Volatile
    var activeRouteKey: String? = null
        private set

    private sealed class NetworkEvent {
        data class Available(val routeKey: String?) : NetworkEvent()
        data class CapabilitiesChanged(val unmetered: Boolean, val usable: Boolean, val routeKey: String?) : NetworkEvent()
        object Lost : NetworkEvent()
    }

    private fun networkEvents(context: Context): Flow<NetworkEvent> = callbackFlow {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(NetworkEvent.Available(routeKeyFor(cm.getNetworkCapabilities(network))))
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                trySend(
                    NetworkEvent.CapabilitiesChanged(
                        unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
                        usable = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                        routeKey = routeKeyFor(caps)
                    )
                )
            }

            override fun onLost(network: Network) {
                trySend(NetworkEvent.Lost)
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }

    fun register(context: Context) {
        if (monitoringStarted) return
        monitoringStarted = true
        val appContext = context.applicationContext
        activeRouteKey = detectActiveRouteKey(appContext)
        FluxGetDownloadManager.applicationScope.launch {
            networkEvents(appContext).collect { event ->
                when (event) {
                    is NetworkEvent.Available -> {
                        activeRouteKey = event.routeKey ?: detectActiveRouteKey(appContext)
                        handleAvailable(appContext)
                    }
                    is NetworkEvent.CapabilitiesChanged -> {
                        activeRouteKey = event.routeKey ?: detectActiveRouteKey(appContext)
                        if (event.usable && DownloadLifecycle.hasWaiting(DownloadWait.NETWORK)) handleAvailable(appContext)
                        handleCapabilitiesChanged(appContext, event.unmetered)
                    }
                    is NetworkEvent.Lost -> {
                        activeRouteKey = detectActiveRouteKey(appContext)
                        pauseActiveForMetered(appContext)
                    }
                }
            }
        }
    }

    private fun handleAvailable(context: Context) {
        DownloadLifecycle.resumeWaiting(context, DownloadWait.NETWORK)
        FluxGetDownloadManager.tryDequeueNext(context)
    }

    private fun handleCapabilitiesChanged(context: Context, unmetered: Boolean) {
        if (unmetered) {
            DownloadLifecycle.resumeWaiting(context, DownloadWait.UNMETERED)
            FluxGetDownloadManager.tryDequeueNext(context)
        } else {
            pauseActiveForMetered(context)
        }
    }

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    fun isNetworkUnmetered(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun routeKeyFor(caps: NetworkCapabilities?): String? = when {
        caps == null -> null
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "wifi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "cellular"
        else -> null
    }

    fun detectActiveRouteKey(context: Context): String? = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        routeKeyFor(cm.getNetworkCapabilities(cm.activeNetwork))
    }.getOrNull()

    fun pauseActiveForMetered(context: Context) {
        FluxGetDownloadManager.downloadsFlow.value
            .filter(DownloadLifecycle::pausesOnMetered)
            .forEach { DownloadLifecycle.pause(context, it.id, DownloadWait.UNMETERED) }
    }
}
