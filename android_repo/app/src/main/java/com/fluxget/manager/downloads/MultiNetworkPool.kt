package com.fluxget.manager.downloads

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.preference.PreferenceManager
import com.fluxget.manager.settings.downloads.DownloadSettingsKeys
import com.fluxget.manager.util.get
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.ConnectionPool
import okhttp3.Dns
import okhttp3.OkHttpClient
import java.io.Closeable
import java.net.UnknownHostException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * Holds simultaneous network-bound OkHttpClients (Wi-Fi + Cellular) for a single download.
 * Workers pick routes dynamically via [pickRoute] (least in-flight, fastest tie-break)
 * so faster networks naturally pull more ranges with zero static 50/50 split.
 */
internal class MultiNetworkPool private constructor(
    private val downloadId: Int,
    private val connectivityManager: ConnectivityManager,
    private val baseClient: OkHttpClient
) : Closeable {

    internal class Route(
        val key: String,
        val label: String,
        val network: Network,
        val client: OkHttpClient
    ) {
        val inFlight = AtomicInteger(0)
        val bytesDelivered = AtomicLong(0L)
        val activeMs = AtomicLong(0L)
        val consecutiveFailures = AtomicInteger(0)
        val disabled = AtomicBoolean(false)

        fun avgBytesPerSec(): Long {
            val ms = activeMs.get()
            return if (ms < 500L) 0L else (bytesDelivered.get() * 1000L) / ms
        }

        fun recordSuccess(bytes: Long, elapsedMs: Long) {
            if (bytes > 0L) {
                bytesDelivered.addAndGet(bytes)
                activeMs.addAndGet(elapsedMs.coerceAtLeast(1L))
                consecutiveFailures.set(0)
            }
        }

        fun recordFailure(): Int = consecutiveFailures.incrementAndGet()
    }

    private val closed = AtomicBoolean(false)
    private val routes = ConcurrentHashMap<String, Route>()
    private val callbacks = mutableListOf<ConnectivityManager.NetworkCallback>()
    private val secondRouteReady = CompletableDeferred<Unit>()

    private fun start() {
        registerTransport("wifi", "Wi-Fi", NetworkCapabilities.TRANSPORT_WIFI)
        registerTransport("cellular", "Cellular", NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    private fun registerTransport(key: String, label: String, transport: Int) {
        val request = NetworkRequest.Builder()
            .addTransportType(transport)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (closed.get()) return
                val existing = routes[key]
                if (existing != null && existing.network == network) return
                val client = buildBoundClient(network)
                val route = Route(key = key, label = label, network = network, client = client)
                val previous = routes.put(key, route)
                if (closed.get()) {
                    routes.remove(key, route)
                    runCatching { client.connectionPool.evictAll() }
                    return
                }
                previous?.let { runCatching { it.client.connectionPool.evictAll() } }
                DownloadLog.i(downloadId, "NET") { "Multi-network route ready: $label" }
                if (activeRouteCount() >= 2) {
                    secondRouteReady.complete(Unit)
                }
            }

            override fun onLost(network: Network) {
                val current = routes[key]
                if (current != null && current.network == network) {
                    current.disabled.set(true)
                    routes.remove(key, current)
                    runCatching { current.client.connectionPool.evictAll() }
                    DownloadLog.w(downloadId, "NET") { "Multi-network route lost: $label" }
                }
            }
        }
        try {
            connectivityManager.requestNetwork(request, callback)
            synchronized(callbacks) { callbacks.add(callback) }
        } catch (t: Throwable) {
            DownloadLog.w(downloadId, "NET") { "Could not request $label network: ${t.message}" }
        }
    }

    private fun buildBoundClient(network: Network): OkHttpClient {
        val boundDns = Dns { hostname ->
            val addresses = network.getAllByName(hostname)
            if (addresses.isEmpty()) throw UnknownHostException(hostname)
            addresses.toList()
        }
        return baseClient.newBuilder()
            .socketFactory(network.socketFactory)
            .dns(boundDns)
            .connectionPool(ConnectionPool(24, 2, TimeUnit.MINUTES))
            .build()
    }

    suspend fun awaitReady(timeoutMs: Long = INITIAL_WAIT_MS) {
        if (activeRouteCount() >= 2) return
        withTimeoutOrNull(timeoutMs) { secondRouteReady.await() }
    }

    fun activeRouteCount(): Int = routes.values.count { !it.disabled.get() }

    fun otherActiveRouteCount(exclude: Route): Int =
        routes.values.count { it !== exclude && !it.disabled.get() }

    fun disableRoute(route: Route, reason: String) {
        if (route.disabled.compareAndSet(false, true)) {
            runCatching { route.client.connectionPool.evictAll() }
            DownloadLog.w(downloadId, "NET") {
                "Disabling ${route.label} route for this download ($reason); continuing on remaining network"
            }
        }
    }

    /**
     * Picks the best active route dynamically:
     * 1) Fewest in-flight requests so fast networks immediately pull more chunks.
     * 2) Highest average throughput as tie-breaker so the faster network wins idle ties.
     */
    fun pickRoute(): Route? {
        val active = routes.values.filter { !it.disabled.get() }
        if (active.isEmpty()) return null
        return active.minWithOrNull(
            compareBy<Route> { it.inFlight.get() }
                .thenByDescending { it.avgBytesPerSec() }
        )
    }

    fun summary(): String {
        val entries = routes.values.sortedBy { it.key }
        if (entries.isEmpty()) return "default"
        return entries.joinToString(", ") { route ->
            val bytes = DownloadLog.formatBytes(route.bytesDelivered.get())
            val state = if (route.disabled.get()) " (disabled)" else ""
            "${route.label}: $bytes$state"
        }
    }

    override fun close() {
        if (!closed.compareAndSet(false, true)) return
        secondRouteReady.cancel()
        val registered = synchronized(callbacks) {
            val copy = callbacks.toList()
            callbacks.clear()
            copy
        }
        registered.forEach { cb ->
            runCatching { connectivityManager.unregisterNetworkCallback(cb) }
        }
        routes.values.forEach { route ->
            runCatching { route.client.connectionPool.evictAll() }
        }
        routes.clear()
    }

    companion object {
        private const val INITIAL_WAIT_MS = 900L
        internal const val MAX_ROUTE_FAILURES = 3

        fun createIfEnabled(context: Context, downloadId: Int, baseClient: OkHttpClient): MultiNetworkPool? {
            val prefs = PreferenceManager.getDefaultSharedPreferences(context)
            if (!prefs[DownloadSettingsKeys.MULTI_NETWORK]) return null
            if (prefs[DownloadSettingsKeys.UNMETERED_ONLY]) return null
            val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
            return MultiNetworkPool(downloadId, cm, baseClient).also { it.start() }
        }
    }
}
