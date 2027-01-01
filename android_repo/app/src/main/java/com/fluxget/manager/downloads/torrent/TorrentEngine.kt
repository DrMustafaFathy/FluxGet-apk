package com.fluxget.manager.downloads.torrent

import android.content.Context
import android.util.Log
import com.fluxget.manager.downloads.SpeedEtaEstimator
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.libtorrent4j.AddTorrentParams
import org.libtorrent4j.AlertListener
import org.libtorrent4j.AnnounceEntry
import org.libtorrent4j.Priority
import org.libtorrent4j.SessionHandle
import org.libtorrent4j.SessionManager
import org.libtorrent4j.SessionParams
import org.libtorrent4j.SettingsPack
import org.libtorrent4j.Sha1Hash
import org.libtorrent4j.TorrentFlags
import org.libtorrent4j.TorrentHandle
import org.libtorrent4j.TorrentInfo
import org.libtorrent4j.Vectors
import org.libtorrent4j.alerts.Alert
import org.libtorrent4j.alerts.AlertType
import org.libtorrent4j.alerts.FileErrorAlert
import org.libtorrent4j.alerts.ListenFailedAlert
import org.libtorrent4j.alerts.MetadataReceivedAlert
import org.libtorrent4j.alerts.SaveResumeDataAlert
import org.libtorrent4j.alerts.TorrentAlert
import org.libtorrent4j.alerts.TorrentErrorAlert
import org.libtorrent4j.alerts.TorrentFinishedAlert
import org.libtorrent4j.alerts.TrackerErrorAlert
import org.libtorrent4j.alerts.TrackerReplyAlert
import org.libtorrent4j.swig.add_torrent_params
import org.libtorrent4j.swig.error_code
import org.libtorrent4j.swig.libtorrent
import org.libtorrent4j.swig.settings_pack
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Clean-room, warm-session, download-only BitTorrent engine over `libtorrent4j:2.1.0-38`,
 * ported faithfully from the verified reference implementation.
 *
 * Key invariants:
 * - Minimal proven SettingsPack with zero socket-reset network callbacks and zero HTTPS fallback hacks.
 * - Starts downloads directly in the final `saveDir` (never `moveStorage()` across filesystems).
 * - Immediately upon reaching `totalWantedBytes > 0 && totalWantedDone >= totalWantedBytes`,
 *   an idempotent per-hash completion lock unsets `AUTO_MANAGED`, pauses, removes the handle
 *   (without deleting downloaded files), deletes `.fastresume`, and completes with zero post-completion seeding.
 * - Keeps the singleton `SessionManager` warm across preview closes so DHT stays populated.
 * - Uses only verified `libtorrent4j:2.1.0-38` APIs (zero `PERFORMANCE_WARNING`, `loadState`,
 *   `TorrentInfo.trackers()`, `TorrentInfo.bencode()`, `Sha1Hash(String)`, `.nonZero()`, or `forceDhtAnnounce()`).
 */
object TorrentEngine {

    private const val TAG = "TorrentEngine"
    private const val METADATA_TIMEOUT_MS = 60_000L
    private const val RESUME_SAVE_TIMEOUT_MS = 3_000L
    private const val PROGRESS_POLL_INTERVAL_MS = 500L
    private const val LISTEN_INTERFACES = "0.0.0.0:0,[::]:0"
    private const val DHT_BOOTSTRAP_NODES =
        "router.bittorrent.com:6881,router.utorrent.com:6881,dht.transmissionbt.com:6881,dht.aelitis.com:6881"

    private val VERIFIED_ALERT_TYPES = intArrayOf(
        AlertType.LISTEN_SUCCEEDED.swig(),
        AlertType.LISTEN_FAILED.swig(),
        AlertType.DHT_BOOTSTRAP.swig(),
        AlertType.DHT_STATS.swig(),
        AlertType.TRACKER_REPLY.swig(),
        AlertType.TRACKER_WARNING.swig(),
        AlertType.TRACKER_ERROR.swig(),
        AlertType.METADATA_RECEIVED.swig(),
        AlertType.SAVE_RESUME_DATA.swig(),
        AlertType.TORRENT_FINISHED.swig(),
        AlertType.FILE_ERROR.swig(),
        AlertType.TORRENT_ERROR.swig(),
        AlertType.PEER_ERROR.swig(),
        AlertType.PEER_DISCONNECTED.swig()
    )

    interface Listener {
        fun onProgress(progress: TorrentProgress)
        fun onCompleted(infoHash: String, wantedDoneBytes: Long, wantedTotalBytes: Long, saveDir: String)
        fun onError(infoHash: String, message: String)
    }

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionLock = Any()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var sessionManager: SessionManager? = null

    private val metadataWaiters = ConcurrentHashMap<String, CompletableDeferred<TorrentMetadata>>()
    private val resumeWaiters = ConcurrentHashMap<String, CompletableDeferred<ByteArray?>>()
    private val completionLocks = ConcurrentHashMap<String, Boolean>()
    private val completedHashes = ConcurrentHashMap.newKeySet<String>()
    private val finishedEvents = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private val errorMessages = ConcurrentHashMap<String, String>()
    private val trackerStatusText = ConcurrentHashMap<String, String>()
    private val pausedHashes = ConcurrentHashMap<String, Boolean>()
    private val pendingSelectedIndices = ConcurrentHashMap<String, List<Int>>()
    private val activePollJobs = ConcurrentHashMap<String, Job>()

    private val alertListener = object : AlertListener {
        override fun types(): IntArray = VERIFIED_ALERT_TYPES

        override fun alert(alert: Alert<*>) {
            when (alert.type()) {
                AlertType.LISTEN_FAILED -> {
                    val listenFailed = alert as? ListenFailedAlert ?: return
                    val msg = listenFailed.message().orEmpty()
                    if (msg.contains("enum_route", ignoreCase = true) ||
                        msg.contains("Operation not supported on transport endpoint", ignoreCase = true)
                    ) {
                        // Benign on Android 15/16 due to SELinux restricting NETLINK_ROUTE.
                        Log.d(TAG, "Benign Android route socket notice: $msg")
                    } else {
                        Log.w(TAG, "Listen notice: $msg")
                    }
                }

                AlertType.TRACKER_REPLY -> {
                    val reply = alert as? TrackerReplyAlert ?: return
                    val handle = reply.handle() ?: return
                    if (!handle.isValid) return
                    val hashHex = handle.infoHash().toHex().lowercase()
                    trackerStatusText[hashHex] = "OK (${reply.numPeers()} peers)"
                }

                AlertType.TRACKER_ERROR -> {
                    val trackerErr = alert as? TrackerErrorAlert ?: return
                    val handle = trackerErr.handle() ?: return
                    if (!handle.isValid) return
                    val hashHex = handle.infoHash().toHex().lowercase()
                    val code = trackerErr.error().value
                    trackerStatusText[hashHex] = "Tracker error ($code)"
                }

                AlertType.LISTEN_SUCCEEDED,
                AlertType.DHT_BOOTSTRAP,
                AlertType.DHT_STATS,
                AlertType.TRACKER_WARNING,
                AlertType.PEER_ERROR,
                AlertType.PEER_DISCONNECTED -> Unit

                AlertType.METADATA_RECEIVED -> {
                    val metaAlert = alert as? MetadataReceivedAlert ?: return
                    val handle = metaAlert.handle() ?: return
                    if (!handle.isValid) return
                    val hashHex = handle.infoHash().toHex().lowercase()
                    val ti = runCatching { handle.torrentFile() }.getOrNull() ?: return
                    val result = buildMetadataFromTorrentInfo(hashHex, ti, emptyList(), ti.isPrivate)
                    metadataWaiters.remove(hashHex)?.complete(result)
                }

                AlertType.SAVE_RESUME_DATA -> {
                    val saveAlert = alert as? SaveResumeDataAlert ?: return
                    val handle = saveAlert.handle() ?: return
                    val hashHex = handle.infoHash().toHex().lowercase()
                    val bytes = runCatching {
                        AddTorrentParams.writeResumeDataBuf(saveAlert.params())
                    }.getOrNull()
                    val waiter = resumeWaiters.remove(hashHex)
                    if (waiter != null) {
                        waiter.complete(bytes)
                    } else if (bytes != null && hashHex !in completedHashes) {
                        appContext?.let { ctx ->
                            runCatching {
                                writeFileAtomic(TorrentStorage.resumeFile(ctx, hashHex), bytes)
                            }
                        }
                    }
                }

                AlertType.TORRENT_FINISHED -> {
                    val finishedAlert = alert as? TorrentFinishedAlert ?: return
                    val handle = finishedAlert.handle() ?: return
                    if (!handle.isValid) return
                    val hashHex = handle.infoHash().toHex().lowercase()
                    val status = runCatching { handle.status() }.getOrNull() ?: return
                    if (TorrentCompletionPolicy.shouldFinalizeAndRemove(
                            isFinishedAlert = true,
                            isFinished = status.isFinished,
                            isSeed = status.isSeeding,
                            totalWantedBytes = status.totalWanted(),
                            totalWantedDoneBytes = status.totalWantedDone()
                        )
                    ) {
                        finishedEvents[hashHex]?.complete(Unit)
                    }
                }

                AlertType.FILE_ERROR -> {
                    val fileErr = alert as? FileErrorAlert ?: return
                    val handle = fileErr.handle() ?: return
                    val hashHex = handle.infoHash().toHex().lowercase()
                    errorMessages[hashHex] = fileErr.message().ifBlank { "File I/O error" }
                }

                AlertType.TORRENT_ERROR -> {
                    val torrentErr = alert as? TorrentErrorAlert ?: return
                    val handle = torrentErr.handle() ?: return
                    val hashHex = handle.infoHash().toHex().lowercase()
                    // Verified API: use alert.message(), never torrentErr.error().message().
                    errorMessages[hashHex] = torrentErr.message().ifBlank { "Torrent error" }
                }

                else -> {
                    if (alert is TorrentAlert<*>) {
                        Log.d(TAG, "Torrent alert: ${alert.type()}")
                    }
                }
            }
        }
    }

    fun dhtNodeCount(): Int {
        val sm = sessionManager ?: return 0
        return runCatching { sm.stats().dhtNodes().toInt() }.getOrDefault(0)
    }

    fun warmUp(context: Context) {
        runCatching { ensureWarmSession(context) }
    }

    fun warmUpAsync(context: Context) {
        val appCtx = context.applicationContext
        engineScope.launch {
            runCatching { ensureWarmSession(appCtx) }
        }
    }

    private fun ensureWarmSession(context: Context): SessionManager {
        appContext = context.applicationContext
        sessionManager?.takeIf { it.isRunning }?.let { return it }
        synchronized(sessionLock) {
            sessionManager?.takeIf { it.isRunning }?.let { return it }
            val settings = SettingsPack().apply {
                setInteger(settings_pack.int_types.active_downloads.swigValue(), 4)
                setInteger(settings_pack.int_types.active_seeds.swigValue(), 0)
                setInteger(settings_pack.int_types.active_limit.swigValue(), 8)
                setInteger(settings_pack.int_types.connections_limit.swigValue(), 200)

                setBoolean(settings_pack.bool_types.enable_dht.swigValue(), true)
                setBoolean(settings_pack.bool_types.enable_lsd.swigValue(), true)
                setBoolean(settings_pack.bool_types.enable_upnp.swigValue(), true)
                setBoolean(settings_pack.bool_types.enable_natpmp.swigValue(), true)
                setBoolean(settings_pack.bool_types.enable_incoming_tcp.swigValue(), true)
                setBoolean(settings_pack.bool_types.enable_outgoing_tcp.swigValue(), true)
                setBoolean(settings_pack.bool_types.enable_incoming_utp.swigValue(), true)
                setBoolean(settings_pack.bool_types.enable_outgoing_utp.swigValue(), true)
                setBoolean(settings_pack.bool_types.seeding_outgoing_connections.swigValue(), false)
                // Scoped strictly to libtorrent to avoid Android OpenSSL/Conscrypt tracker BIO failures.
                setBoolean(settings_pack.bool_types.validate_https_trackers.swigValue(), false)

                setString(settings_pack.string_types.dht_bootstrap_nodes.swigValue(), DHT_BOOTSTRAP_NODES)
                setString(settings_pack.string_types.listen_interfaces.swigValue(), LISTEN_INTERFACES)
            }

            val sm = SessionManager()
            sm.addListener(alertListener)
            sm.start(SessionParams(settings))
            sessionManager = sm
            Log.i(TAG, "warm_session_started")
            return sm
        }
    }

    /**
     * Fetches magnet metadata using the warm DHT/tracker session (60s timeout).
     * Removes only the temporary metadata-only handle on exit so the warm `SessionManager` stays alive.
     */
    suspend fun fetchMagnetMetadata(
        context: Context,
        magnetUri: String,
        timeoutMs: Long = METADATA_TIMEOUT_MS
    ): TorrentMetadata = withContext(Dispatchers.IO) {
        val trimmed = magnetUri.trim()
        val parsedMagnet = TorrentLinkParser.parseMagnetUri(trimmed)
            ?: throw IllegalArgumentException("Invalid magnet URI")
        val hashHex = parsedMagnet.infoHash.lowercase()
        val sm = ensureWarmSession(context)

        val existing = findHandle(sm, hashHex)
        if (existing != null && existing.isValid) {
            runCatching { existing.torrentFile() }.getOrNull()?.let { ti ->
                return@withContext buildMetadataFromTorrentInfo(
                    hashHex = hashHex,
                    ti = ti,
                    trackers = parsedMagnet.trackers,
                    isPrivate = ti.isPrivate
                )
            }
        }

        val waiter = CompletableDeferred<TorrentMetadata>()
        metadataWaiters[hashHex] = waiter
        var createdHandle = false
        try {
            val saveDir = TorrentStorage.resolveSaveDir(context)
            val params = AddTorrentParams.parseMagnetUri(trimmed).apply {
                setSavePath(saveDir.absolutePath)
                swig().setFlags(swig().getFlags().and_(TorrentFlags.STOP_WHEN_READY.inv()))
            }
            val ec = error_code()
            val raw = sm.swig().add_torrent(params.swig(), ec)
            if (ec.value() != 0 || !raw.is_valid()) {
                throw IllegalStateException(ec.message().ifBlank { "Unable to add magnet" })
            }
            createdHandle = true
            val handle = TorrentHandle(raw)
            parsedMagnet.trackers.forEach { tracker ->
                runCatching { handle.addTracker(AnnounceEntry(tracker)) }
            }
            handle.resume()
            handle.forceReannounce()
            handle.forceDHTAnnounce()

            val meta = withTimeoutOrNull(timeoutMs) { waiter.await() }
                ?: throw IllegalStateException("Metadata fetch timed out")
            meta.copy(
                name = meta.name.ifBlank { parsedMagnet.name },
                trackers = (meta.trackers + parsedMagnet.trackers).distinct()
            )
        } finally {
            metadataWaiters.remove(hashHex)
            // Keep warm SessionManager alive; only clean temporary metadata-only handle if not actively tracked.
            if (createdHandle && !completionLocks.containsKey(hashHex) && !activePollJobs.containsKey(hashHex)) {
                findHandle(sm, hashHex)?.let { h ->
                    if (h.isValid && runCatching { h.status().totalWantedDone() }.getOrDefault(0L) <= 0L) {
                        runCatching {
                            h.unsetFlags(TorrentFlags.AUTO_MANAGED)
                            h.pause()
                            sm.remove(h)
                        }
                    }
                }
            }
        }
    }

    /**
     * Kept for API compatibility with preview callers.
     * [fetchMagnetMetadata] already releases temporary metadata-only handles while keeping the warm session alive.
     */
    fun releasePreview(@Suppress("UNUSED_PARAMETER") infoHash: String) = Unit

    /**
     * Starts or resumes a torrent directly in the resolved save directory (no cross-filesystem `moveStorage()`).
     */
    suspend fun startOrResume(
        context: Context,
        source: TorrentSource,
        listener: Listener
    ): Result<File> = withContext(Dispatchers.IO) {
        val hashHex = source.infoHash.trim().lowercase()
        if (hashHex.length != 40) {
            return@withContext Result.failure(IllegalArgumentException("Invalid torrent info-hash"))
        }
        if (hashHex in completedHashes) {
            return@withContext Result.failure(IllegalStateException("Torrent already completed"))
        }

        val sm = runCatching { ensureWarmSession(context) }
            .getOrElse { return@withContext Result.failure(it) }

        val preferredDir = source.saveDir.takeIf { it.isNotBlank() }?.let(::File)
        val saveDir = TorrentStorage.resolveSaveDir(context, preferredDir)
        if (!saveDir.exists()) saveDir.mkdirs()

        val torrentBytes = readTorrentBytes(context, source)
        val resumeFile = TorrentStorage.resumeFile(context, hashHex)
        val parsedTorrent = torrentBytes?.let { TorrentLinkParser.parseTorrentBytes(it) }
        val parsedMagnet = if (TorrentLinkParser.isMagnetUri(source.sourceUri)) {
            TorrentLinkParser.parseMagnetUri(source.sourceUri)
        } else {
            null
        }
        val isPrivate = source.isPrivate || parsedTorrent?.isPrivate == true

        activePollJobs.remove(hashHex)?.cancel()
        pausedHashes.remove(hashHex)
        errorMessages.remove(hashHex)
        completionLocks.remove(hashHex)
        val finishDeferred = CompletableDeferred<Unit>()
        finishedEvents[hashHex] = finishDeferred

        val handle = try {
            resolveOrAddHandle(
                sm = sm,
                hashHex = hashHex,
                saveDir = saveDir,
                source = source,
                torrentBytes = torrentBytes,
                resumeFile = resumeFile
            )
        } catch (e: Exception) {
            finishedEvents.remove(hashHex)
            return@withContext Result.failure(e)
        }

        // Preserve 100% of .torrent and magnet trackers; NEVER inject external trackers into private torrents.
        val trackersToAdd = buildSet {
            addAll(source.trackers)
            parsedTorrent?.trackers?.let(::addAll)
            parsedMagnet?.trackers?.let(::addAll)
        }
        if (!isPrivate || trackersToAdd.isNotEmpty()) {
            trackersToAdd.forEach { tracker ->
                runCatching { handle.addTracker(AnnounceEntry(tracker)) }
            }
        }

        handle.unsetFlags(TorrentFlags.STOP_WHEN_READY)
        if (source.sequentialDownload) {
            handle.setFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        } else {
            handle.unsetFlags(TorrentFlags.SEQUENTIAL_DOWNLOAD)
        }

        val selectedIndices = pendingSelectedIndices[hashHex]?.toSet()
            ?: source.selectedIndices.takeIf { it.isNotEmpty() }?.toSet()
        var prioritiesApplied = applyFilePrioritiesIfReady(handle, selectedIndices)

        handle.resume()
        handle.forceReannounce()
        handle.forceDHTAnnounce()

        val pollJob = engineScope.launch {
            val estimator = SpeedEtaEstimator()
            var estimatorInitialized = false
            val startedAtMs = System.currentTimeMillis()
            var retry3sDone = false
            var retry8sDone = false

            try {
                while (isActive && handle.isValid) {
                    if (pausedHashes[hashHex] == true) {
                        requestAndPersistResume(handle, hashHex, resumeFile)
                        runCatching {
                            handle.unsetFlags(TorrentFlags.AUTO_MANAGED)
                            handle.pause()
                        }
                        val status = runCatching { handle.status() }.getOrNull()
                        listener.onProgress(
                            TorrentProgress(
                                infoHash = hashHex,
                                state = TorrentState.Paused,
                                wantedDoneBytes = status?.totalWantedDone() ?: 0L,
                                wantedTotalBytes = status?.totalWanted() ?: source.wantedBytes,
                                totalDoneBytes = status?.totalDone() ?: 0L,
                                downloadRateBps = 0L,
                                diagnostics = TorrentDiagnostics(
                                    dhtNodes = dhtNodeCount().toLong(),
                                    trackerStatus = trackerStatusText[hashHex].orEmpty()
                                ),
                                saveDir = saveDir.absolutePath
                            )
                        )
                        return@launch
                    }

                    if (!prioritiesApplied) {
                        val currentSelection = pendingSelectedIndices[hashHex]?.toSet() ?: selectedIndices
                        prioritiesApplied = applyFilePrioritiesIfReady(handle, currentSelection)
                    }

                    val status = runCatching { handle.status() }.getOrNull() ?: break
                    val totalWanted = status.totalWanted()
                    val totalWantedDone = status.totalWantedDone()
                    val totalDone = status.totalDone()
                    val now = System.currentTimeMillis()
                    val listSeeds = status.swig().getList_seeds()
                    val listPeers = status.swig().getList_peers()
                    val dhtNodes = dhtNodeCount().toLong()
                    val connectedSeeds = status.numSeeds()
                    val connectedPeers = status.numPeers()

                    // Gentle follow-up announces if starting cold before DHT/trackers had time to reply.
                    val elapsedSinceStart = now - startedAtMs
                    if (connectedPeers == 0) {
                        if (!retry3sDone && elapsedSinceStart >= 3_000L) {
                            retry3sDone = true
                            runCatching {
                                handle.forceReannounce()
                                handle.forceDHTAnnounce()
                            }
                        } else if (!retry8sDone && elapsedSinceStart >= 8_000L) {
                            retry8sDone = true
                            runCatching {
                                handle.forceReannounce()
                                handle.forceDHTAnnounce()
                            }
                        }
                    }

                    // Prevent disk-checking/fastresume reads from counting as network download speed.
                    val speedBytesPerSec = if (!estimatorInitialized) {
                        estimatorInitialized = true
                        estimator.reset(totalWantedDone, now)
                        0L
                    } else if (connectedPeers == 0 && connectedSeeds == 0) {
                        estimator.reset(totalWantedDone, now)
                        0L
                    } else {
                        estimator.sample(totalWantedDone, totalWanted, now).speedBytesPerSec
                    }

                    val complete = TorrentCompletionPolicy.shouldFinalizeAndRemove(
                        isFinishedAlert = finishDeferred.isCompleted,
                        isFinished = status.isFinished,
                        isSeed = status.isSeeding,
                        totalWantedBytes = totalWanted,
                        totalWantedDoneBytes = totalWantedDone
                    ) || (totalWanted > 0L && totalWantedDone >= totalWanted)

                    if (complete) {
                        // Idempotent completion lock: immediately detach and stop any post-completion sharing.
                        completeAndDetach(sm, handle, hashHex, resumeFile)
                        listener.onCompleted(hashHex, totalWantedDone, totalWanted, saveDir.absolutePath)
                        return@launch
                    }

                    val state = when {
                        totalWanted <= 0L && !prioritiesApplied -> TorrentState.FetchingMetadata
                        else -> TorrentState.Downloading
                    }

                    listener.onProgress(
                        TorrentProgress(
                            infoHash = hashHex,
                            state = state,
                            wantedDoneBytes = totalWantedDone,
                            wantedTotalBytes = totalWanted,
                            totalDoneBytes = totalDone,
                            downloadRateBps = speedBytesPerSec,
                            diagnostics = TorrentDiagnostics(
                                seeds = connectedSeeds,
                                peers = connectedPeers,
                                listSeeds = listSeeds,
                                listPeers = listPeers,
                                dhtNodes = dhtNodes,
                                trackerStatus = trackerStatusText[hashHex].orEmpty(),
                                lastError = errorMessages[hashHex]
                            ),
                            saveDir = saveDir.absolutePath,
                            errorMessage = errorMessages[hashHex]
                        )
                    )

                    errorMessages[hashHex]?.let { err ->
                        // File errors abort cleanly; tracker notices never fail the active download.
                        if (err.contains("File I/O", ignoreCase = true) ||
                            err.contains("No space", ignoreCase = true)
                        ) {
                            listener.onError(hashHex, err)
                            return@launch
                        }
                    }

                    delay(PROGRESS_POLL_INTERVAL_MS)
                }

                if (isActive && hashHex !in completedHashes && pausedHashes[hashHex] != true) {
                    val err = errorMessages[hashHex] ?: "Torrent handle became invalid"
                    listener.onError(hashHex, err)
                }
            } finally {
                finishedEvents.remove(hashHex)
                activePollJobs.remove(hashHex)
            }
        }

        activePollJobs[hashHex] = pollJob
        Result.success(saveDir)
    }

    fun pause(infoHash: String) {
        val hashHex = infoHash.trim().lowercase()
        pausedHashes[hashHex] = true
        // If no poll loop is currently active to handle pause + resume saving, pause the handle directly.
        if (!activePollJobs.containsKey(hashHex)) {
            val sm = sessionManager ?: return
            val handle = findHandle(sm, hashHex) ?: return
            if (handle.isValid) {
                runCatching {
                    handle.unsetFlags(TorrentFlags.AUTO_MANAGED)
                    handle.saveResumeData()
                    handle.pause()
                }
            }
        }
    }

    fun markCompleted(infoHash: String) {
        val hashHex = infoHash.trim().lowercase()
        completedHashes.add(hashHex)
        completionLocks.putIfAbsent(hashHex, true)
    }

    fun clearCompletedMarker(infoHash: String) {
        val hashHex = infoHash.trim().lowercase()
        completedHashes.remove(hashHex)
        completionLocks.remove(hashHex)
        pausedHashes.remove(hashHex)
        errorMessages.remove(hashHex)
    }

    fun getTorrentFiles(infoHash: String): List<TorrentFileEntry>? {
        val hashHex = infoHash.trim().lowercase()
        val sm = sessionManager ?: return null
        if (!sm.isRunning) return null
        val handle = findHandle(sm, hashHex) ?: return null
        val ti = runCatching { handle.torrentFile() }.getOrNull() ?: return null
        val files = ti.files()
        val count = files.numFiles()
        if (count <= 0) return null
        val priorities = runCatching<Array<Priority>?> { handle.filePriorities() }.getOrNull()
        val pendingSet = pendingSelectedIndices[hashHex]?.toSet()
        return (0 until count).map { idx ->
            val selected = when {
                priorities != null && idx < priorities.size -> priorities[idx] != Priority.IGNORE
                pendingSet != null -> idx in pendingSet
                else -> true
            }
            val rawPath = runCatching { files.filePath(idx) }.getOrDefault("")
                .ifBlank { runCatching { files.fileName(idx) }.getOrDefault("file_$idx") }
            val size = runCatching { files.fileSize(idx) }.getOrDefault(0L).coerceAtLeast(0L)
            TorrentFileEntry(index = idx, path = rawPath, sizeBytes = size, selected = selected)
        }
    }

    fun updateFileSelection(infoHash: String, selectedIndices: List<Int>): Long? {
        val hashHex = infoHash.trim().lowercase()
        val normalized = selectedIndices.distinct().sorted()
        if (normalized.isEmpty()) return null
        pendingSelectedIndices[hashHex] = normalized
        val sm = sessionManager ?: return null
        if (!sm.isRunning) return null
        val handle = findHandle(sm, hashHex) ?: return null
        val ti = runCatching { handle.torrentFile() }.getOrNull() ?: return null
        val numFiles = ti.numFiles()
        if (numFiles <= 0) return null
        val selectedSet = normalized.toSet()
        val priorities = Array(numFiles) { idx ->
            if (idx in selectedSet) Priority.DEFAULT else Priority.IGNORE
        }
        handle.prioritizeFiles(priorities)
        runCatching { handle.saveResumeData() }
        val files = ti.files()
        return normalized.sumOf { idx ->
            if (idx in 0 until files.numFiles()) {
                runCatching { files.fileSize(idx) }.getOrDefault(0L).coerceAtLeast(0L)
            } else {
                0L
            }
        }
    }

    fun remove(context: Context, infoHash: String, keepFiles: Boolean = true) {
        val hashHex = infoHash.trim().lowercase()
        activePollJobs.remove(hashHex)?.cancel()
        pausedHashes.remove(hashHex)
        completionLocks.remove(hashHex)
        completedHashes.remove(hashHex)
        pendingSelectedIndices.remove(hashHex)
        trackerStatusText.remove(hashHex)
        errorMessages.remove(hashHex)
        finishedEvents.remove(hashHex)
        metadataWaiters.remove(hashHex)?.cancel()
        resumeWaiters.remove(hashHex)?.complete(null)

        val sm = sessionManager
        if (sm != null && sm.isRunning) {
            val handle = findHandle(sm, hashHex)
            if (handle != null && handle.isValid) {
                runCatching {
                    handle.unsetFlags(TorrentFlags.AUTO_MANAGED)
                    handle.pause()
                    if (keepFiles) {
                        sm.remove(handle)
                    } else {
                        sm.remove(handle, SessionHandle.DELETE_FILES)
                    }
                }
            }
        }
        TorrentStorage.deleteTorrentArtifacts(context, hashHex)
    }

    fun shutdown() {
        activePollJobs.values.forEach { it.cancel() }
        activePollJobs.clear()
        synchronized(sessionLock) {
            val sm = sessionManager ?: return
            sessionManager = null
            runCatching {
                sm.removeListener(alertListener)
                sm.stop()
            }
        }
    }

    private fun resolveOrAddHandle(
        sm: SessionManager,
        hashHex: String,
        saveDir: File,
        source: TorrentSource,
        torrentBytes: ByteArray?,
        resumeFile: File
    ): TorrentHandle {
        findHandle(sm, hashHex)?.let { existing ->
            if (existing.isValid) return existing
        }

        val loadedResume: add_torrent_params? = if (resumeFile.isFile && resumeFile.length() > 0L) {
            runCatching {
                val data = resumeFile.readBytes()
                val ec = error_code()
                val loaded = libtorrent.read_resume_data_ex(Vectors.bytes2byte_vector(data), ec)
                if (ec.value() == 0) loaded else null
            }.getOrNull()
        } else {
            null
        }

        val rawParams: add_torrent_params = when {
            loadedResume != null -> {
                if (torrentBytes != null && torrentBytes.isNotEmpty()) {
                    loadedResume.set_ti(TorrentInfo(torrentBytes).swig())
                }
                loadedResume.setSave_path(saveDir.absolutePath)
                loadedResume.setFlags(loadedResume.getFlags().and_(TorrentFlags.STOP_WHEN_READY.inv()))
                loadedResume
            }
            torrentBytes != null && torrentBytes.isNotEmpty() -> {
                AddTorrentParams().apply {
                    setTorrentInfo(TorrentInfo(torrentBytes))
                    setSavePath(saveDir.absolutePath)
                    swig().setFlags(swig().getFlags().and_(TorrentFlags.STOP_WHEN_READY.inv()))
                }.swig()
            }
            TorrentLinkParser.isMagnetUri(source.sourceUri) -> {
                AddTorrentParams.parseMagnetUri(source.sourceUri.trim()).apply {
                    setSavePath(saveDir.absolutePath)
                    swig().setFlags(swig().getFlags().and_(TorrentFlags.STOP_WHEN_READY.inv()))
                }.swig()
            }
            else -> {
                val builtMagnet = TorrentLinkParser.buildMagnetUri(hashHex, source.displayName, source.trackers)
                AddTorrentParams.parseMagnetUri(builtMagnet).apply {
                    setSavePath(saveDir.absolutePath)
                    swig().setFlags(swig().getFlags().and_(TorrentFlags.STOP_WHEN_READY.inv()))
                }.swig()
            }
        }

        val ec = error_code()
        val raw = sm.swig().add_torrent(rawParams, ec)
        if (ec.value() != 0 || !raw.is_valid()) {
            error(ec.message().ifBlank { "Unable to add torrent (${source.displayName})" })
        }
        return TorrentHandle(raw)
    }

    private fun completeAndDetach(
        sm: SessionManager,
        handle: TorrentHandle,
        hashHex: String,
        fastResumeFile: File
    ) {
        if (completionLocks.putIfAbsent(hashHex, true) != null) return
        completedHashes.add(hashHex)
        runCatching {
            if (handle.isValid) {
                handle.unsetFlags(TorrentFlags.AUTO_MANAGED)
                handle.pause()
                // NEVER pass SessionHandle.DELETE_FILES on completion!
                sm.remove(handle)
            }
        }
        if (fastResumeFile.exists()) {
            runCatching { fastResumeFile.delete() }
        }
    }

    private suspend fun requestAndPersistResume(
        handle: TorrentHandle,
        hashHex: String,
        fastResumeFile: File
    ): File? {
        if (!handle.isValid) return null
        val waiter = CompletableDeferred<ByteArray?>()
        resumeWaiters[hashHex] = waiter
        return try {
            handle.saveResumeData()
            val bytes = withTimeoutOrNull(RESUME_SAVE_TIMEOUT_MS) { waiter.await() } ?: return null
            writeFileAtomic(fastResumeFile, bytes)
            fastResumeFile
        } finally {
            resumeWaiters.remove(hashHex)
        }
    }

    private fun applyFilePrioritiesIfReady(
        handle: TorrentHandle,
        selectedIndices: Set<Int>?
    ): Boolean {
        val ti = runCatching { handle.torrentFile() }.getOrNull() ?: return false
        val numFiles = ti.numFiles()
        if (numFiles <= 0) return false
        val priorities = Array(numFiles) { idx ->
            if (selectedIndices == null || idx in selectedIndices) {
                Priority.DEFAULT
            } else {
                Priority.IGNORE
            }
        }
        handle.prioritizeFiles(priorities)
        return true
    }

    private fun readTorrentBytes(context: Context, source: TorrentSource): ByteArray? {
        source.torrentFilePath?.takeIf { it.isNotBlank() }?.let { path ->
            val file = File(path)
            if (file.isFile && file.length() > 0L) {
                return runCatching { file.readBytes() }.getOrNull()
            }
        }
        return TorrentStorage.readMetadataBytes(context, source.infoHash)
    }

    private fun findHandle(sm: SessionManager, hashHex: String): TorrentHandle? {
        return runCatching {
            val sha1 = Sha1Hash.parseHex(hashHex)
            sm.find(sha1)
        }.getOrNull()
    }

    private fun buildMetadataFromTorrentInfo(
        hashHex: String,
        ti: TorrentInfo,
        trackers: List<String>,
        isPrivate: Boolean
    ): TorrentMetadata {
        val fs = ti.files()
        val count = ti.numFiles()
        val entries = (0 until count).map { idx ->
            TorrentFileEntry(
                index = idx,
                path = fs.filePath(idx),
                sizeBytes = fs.fileSize(idx),
                selected = true
            )
        }
        return TorrentMetadata(
            infoHash = hashHex,
            name = ti.name().ifBlank { hashHex },
            totalBytes = ti.totalSize(),
            files = entries,
            trackers = trackers,
            isPrivate = isPrivate,
            rawTorrentBytes = null
        )
    }

    private fun writeFileAtomic(dest: File, bytes: ByteArray) {
        dest.parentFile?.mkdirs()
        val tmp = File(dest.parentFile, "${dest.name}.tmp")
        tmp.writeBytes(bytes)
        if (!tmp.renameTo(dest)) {
            dest.writeBytes(bytes)
            tmp.delete()
        }
    }
}
