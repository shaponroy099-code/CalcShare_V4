package com.shapon.calculator.streaming

import android.content.Context
import android.media.MediaCodec
import android.media.AudioTrack
import android.media.AudioFormat
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.projection.MediaProjection
import android.view.Surface
import com.shapon.calculator.data.AppPreferences
import com.shapon.calculator.data.ConnectedReceiver
import com.shapon.calculator.data.EncoderCapabilityReport
import com.shapon.calculator.data.NetworkAvailabilityStatus
import com.shapon.calculator.data.PendingApprovalRequest
import com.shapon.calculator.data.ShareConnectionStatus
import com.shapon.calculator.data.ShareMode
import com.shapon.calculator.data.StreamTelemetry
import com.shapon.calculator.data.TargetBitrate
import com.shapon.calculator.network.NetworkEvent
import com.shapon.calculator.network.NetworkMonitor
import com.shapon.calculator.network.NsdDiscoveryManager
import com.shapon.calculator.network.StreamProtocol
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.UUID
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

data class ScreenShareUiState(
    val mode: ShareMode = ShareMode.NONE,
    val status: ShareConnectionStatus = ShareConnectionStatus.IDLE,
    val statusMessage: String = "Ready",
    val errorMessage: String? = null,
    val pendingApprovals: List<PendingApprovalRequest> = emptyList(),
    val connectedReceivers: List<ConnectedReceiver> = emptyList(),
    val remoteSenderName: String? = null,
    val remoteIp: String = "",
    val remotePort: Int = 8989,
    val telemetry: StreamTelemetry = StreamTelemetry(),
    val capabilityReport: EncoderCapabilityReport? = null
)

class ScreenShareManager(
    private val context: Context,
    private val preferences: AppPreferences,
    private val networkMonitor: NetworkMonitor,
    val nsdManager: NsdDiscoveryManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(ScreenShareUiState())
    val state: StateFlow<ScreenShareUiState> = _state.asStateFlow()

    // Sender side
    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null
    private var encoder: ScreenStreamEncoder? = null
    private var audioRecord: android.media.AudioRecord? = null
    private var audioCaptureJob: Job? = null
    private var currentBitrateBps: Int = TargetBitrate.B_2M.bitsPerSecond
    private var maxConfiguredBitrateBps: Int = TargetBitrate.B_2M.bitsPerSecond
    @Volatile private var receiverAudioTrack: AudioTrack? = null
    private var effectiveFps: Int = 30
    private var lastCongestionAdjustMs: Long = 0L
    private var lastStableTickMs: Long = 0L
    private var senderFpsCount = 0
    private var senderFpsWindowStart = System.currentTimeMillis()
    private val frameSequence = AtomicLong(0L)

    private class ClientSession(
        val id: String,
        val deviceName: String,
        val remoteIp: String,
        val socket: Socket,
        val out: DataOutputStream,
        val input: DataInputStream,
        val connectedAtMillis: Long = System.currentTimeMillis()
    ) {
        @Volatile
        var approved: Boolean = false
        val frameQueue = ArrayBlockingQueue<StreamProtocol.VideoFrame>(10)
        val bytesSent = AtomicLong(0L)
        var writerJob: Job? = null
        var readerJob: Job? = null
    }

    private val clientSessions = ConcurrentHashMap<String, ClientSession>()

    // Receiver side
    private var receiverSocket: Socket? = null
    private var receiverJob: Job? = null
    private val decoder = ScreenStreamDecoder(
        onDecodedFpsUpdated = { fps ->
            _state.update { s ->
                s.copy(telemetry = s.telemetry.copy(activeFps = fps))
            }
        },
        onResolutionChanged = { w, h ->
            _state.update { s ->
                s.copy(telemetry = s.telemetry.copy(activeWidth = w, activeHeight = h))
            }
        },
        onError = { err ->
            _state.update { it.copy(errorMessage = err) }
        }
    )

    var onRequestStopShareService: (() -> Unit)? = null

    init {
        scope.launch {
            networkMonitor.events.collect { event ->
                handleNetworkTransition(event)
            }
        }
    }

    private fun handleNetworkTransition(event: NetworkEvent) {
        val current = _state.value
        when (event) {
            is NetworkEvent.Disconnected -> {
                if (current.mode == ShareMode.SENDER &&
                    current.status != ShareConnectionStatus.IDLE
                ) {
                    // Keep the user-authorized capture and foreground service alive.
                    // The TCP listener is bound to 0.0.0.0, so it can accept a new
                    // receiver after WiFi/Hotspot returns with the same or a new IP.
                    clientSessions.values.toList().forEach { closeSession(it) }
                    clientSessions.clear()
                    _state.update {
                        it.copy(
                            status = ShareConnectionStatus.LISTENING,
                            statusMessage = "WiFi/Hotspot disconnected. Sharing is waiting for the network...",
                            errorMessage = null,
                            pendingApprovals = emptyList(),
                            connectedReceivers = emptyList()
                        )
                    }
                } else if (current.mode == ShareMode.RECEIVER &&
                    current.status != ShareConnectionStatus.IDLE
                ) {
                    disconnectReceiverInternal(
                        nextStatus = ShareConnectionStatus.DISCONNECTED,
                        message = "Local network lost. Waiting to reconnect.",
                        error = "WiFi/Hotspot disconnected."
                    )
                }
            }
            is NetworkEvent.Reconnected, is NetworkEvent.Connected -> {
                val newSnapshot = when (event) {
                    is NetworkEvent.Reconnected -> event.snapshot
                    is NetworkEvent.Connected -> event.snapshot
                    else -> networkMonitor.snapshot.value
                }
                if (current.mode == ShareMode.SENDER && current.status != ShareConnectionStatus.IDLE) {
                    val port = preferences.networkSettings.value.serverPort
                    if (serverSocket == null || serverSocket?.isClosed == true || acceptJob?.isActive != true) {
                        startTcpServer(port)
                    }
                    nsdManager.unregisterSenderService()
                    nsdManager.registerSenderService(preferences.getDeviceName(), port)
                    _state.update {
                        it.copy(
                            status = ShareConnectionStatus.LISTENING,
                            statusMessage = "Ready at ${newSnapshot.localIp}:$port — connect from the receiver phone",
                            errorMessage = null
                        )
                    }
                } else if (current.mode == ShareMode.RECEIVER &&
                    current.status == ShareConnectionStatus.DISCONNECTED &&
                    preferences.networkSettings.value.autoReconnect &&
                    current.remoteIp.isNotBlank()
                ) {
                    connectToSender(current.remoteIp, current.remotePort)
                }
            }
            is NetworkEvent.IpChanged -> {
                if (current.mode == ShareMode.SENDER && current.status != ShareConnectionStatus.IDLE) {
                    val port = preferences.networkSettings.value.serverPort
                    _state.update {
                        it.copy(
                            status = ShareConnectionStatus.LISTENING,
                            statusMessage = "IP changed. Enter new address ${event.newIp}:$port on the receiver phone",
                            errorMessage = null
                        )
                    }
                    nsdManager.unregisterSenderService()
                    nsdManager.registerSenderService(preferences.getDeviceName(), port)
                }
            }
        }
    }

    // =========================================================================
    // SENDER MODE
    // =========================================================================

    fun startSender(mediaProjection: MediaProjection) {
        val netSnap = networkMonitor.refreshSnapshot()
        // Sharing can be started offline: the foreground service and local loopback
        // listener stay alive, then become reachable over WiFi/Hotspot when available.
        stopAll()

        val videoCfg = preferences.videoSettings.value
        val netCfg = preferences.networkSettings.value
        val capReport = EncoderCapabilityChecker.evaluateCapability(
            resolution = videoCfg.resolution,
            requestedFps = videoCfg.targetFps
        )
        effectiveFps = capReport.effectiveFps
        maxConfiguredBitrateBps = videoCfg.targetBitrate.bitsPerSecond
        currentBitrateBps = maxConfiguredBitrateBps
        frameSequence.set(0L)

        _state.value = ScreenShareUiState(
            mode = ShareMode.SENDER,
            status = ShareConnectionStatus.LISTENING,
            statusMessage = if (netSnap.status == NetworkAvailabilityStatus.CONNECTED)
                "Listening on ${netSnap.localIp}:${netCfg.serverPort}"
            else "Running locally (127.0.0.1) • Waiting for WiFi/Hotspot",
            capabilityReport = capReport,
            telemetry = StreamTelemetry(
                activeFps = effectiveFps,
                activeWidth = videoCfg.resolution.width,
                activeHeight = videoCfg.resolution.height,
                activeBitrateBps = currentBitrateBps,
                adaptiveNotice = capReport.noticeMessage
            )
        )

        val streamEncoder = ScreenStreamEncoder(
            context = context,
            mediaProjection = mediaProjection,
            resolution = videoCfg.resolution,
            targetFps = effectiveFps,
            initialBitrateBps = currentBitrateBps,
            onEncodedConfig = { w, h, fps, bps ->
                _state.update { s ->
                    s.copy(
                        status = ShareConnectionStatus.ACTIVE,
                        statusMessage = "Screen capture active • ${networkMonitor.snapshot.value.localIp}:${preferences.networkSettings.value.serverPort}",
                        telemetry = s.telemetry.copy(
                            activeWidth = w,
                            activeHeight = h,
                            activeFps = fps,
                            activeBitrateBps = bps
                        )
                    )
                }
                broadcastConfig(w, h, fps, bps)
            },
            onEncodedFrame = { flags, ptsUs, bytes ->
                onEncoderFrameProduced(flags, ptsUs, bytes)
            },
            onProjectionStoppedBySystem = {
                stopSenderInternal(
                    nextStatus = ShareConnectionStatus.IDLE,
                    message = "Screen capture stopped by system",
                    error = null
                )
                onRequestStopShareService?.invoke()
            },
            onError = { err ->
                stopSenderInternal(
                    nextStatus = ShareConnectionStatus.ERROR,
                    message = "Encoder error",
                    error = err
                )
                onRequestStopShareService?.invoke()
            }
        )
        encoder = streamEncoder
        streamEncoder.start()
        startPlaybackAudioCapture(mediaProjection)
        startTcpServer(netCfg.serverPort)
        nsdManager.registerSenderService(preferences.getDeviceName(), netCfg.serverPort)
    }

    @android.annotation.TargetApi(29)
    private fun startPlaybackAudioCapture(projection: MediaProjection) {
        if (android.os.Build.VERSION.SDK_INT < 29 ||
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.RECORD_AUDIO
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return

        audioCaptureJob?.cancel()
        audioCaptureJob = scope.launch {
            var recorder: android.media.AudioRecord? = null
            try {
                val sampleRate = 24000
                val channelMask = android.media.AudioFormat.CHANNEL_IN_MONO
                val encoding = android.media.AudioFormat.ENCODING_PCM_16BIT
                val minSize = android.media.AudioRecord.getMinBufferSize(sampleRate, channelMask, encoding)
                    .coerceAtLeast(4096)
                val captureConfig = android.media.AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(android.media.AudioAttributes.USAGE_GAME)
                    .build()
                val record = android.media.AudioRecord.Builder()
                    .setAudioFormat(android.media.AudioFormat.Builder()
                        .setEncoding(encoding)
                        .setSampleRate(sampleRate)
                        .setChannelMask(channelMask).build())
                    .setBufferSizeInBytes(minSize * 2)
                    .setAudioPlaybackCaptureConfig(captureConfig)
                    .build()
                recorder = record
                audioRecord = record
                record.startRecording()
                val buffer = ByteArray(1920)
                while (isActive && record.recordingState == android.media.AudioRecord.RECORDSTATE_RECORDING) {
                    val count = record.read(buffer, 0, buffer.size, android.media.AudioRecord.READ_BLOCKING)
                    if (count > 0) {
                        val pcm = buffer.copyOf(count)
                        clientSessions.values.filter { it.approved }.forEach { session ->
                            runCatching {
                                synchronized(session.out) {
                                    StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_AUDIO_FRAME, pcm)
                                }
                            }.onFailure { removeClientSession(session.id) }
                        }
                    }
                }
            } catch (_: Exception) {
                // Some apps disable playback capture (DRM/secure audio); video sharing remains active.
            } finally {
                runCatching { recorder?.stop(); recorder?.release() }
                if (audioRecord === recorder) audioRecord = null
            }
        }
    }

    private fun startTcpServer(port: Int) {
        acceptJob = scope.launch {
            try {
                val server = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", port))
                }
                serverSocket = server

                while (isActive && !server.isClosed) {
                    val client = server.accept()
                    client.tcpNoDelay = true
                    client.soTimeout = 15_000
                    handleIncomingClient(client)
                }
            } catch (e: Exception) {
                if (isActive && _state.value.mode == ShareMode.SENDER) {
                    _state.update {
                        it.copy(
                            status = ShareConnectionStatus.ERROR,
                            errorMessage = "Local server port $port failed: ${e.message}"
                        )
                    }
                }
            }
        }
    }

    private fun handleIncomingClient(socket: Socket) {
        val clientId = UUID.randomUUID().toString()
        val remoteIp = socket.inetAddress?.hostAddress ?: "Unknown"

        scope.launch {
            try {
                val input = DataInputStream(socket.getInputStream())
                val out = DataOutputStream(socket.getOutputStream())
                val firstPacket = StreamProtocol.readPacket(input)
                if (firstPacket.type != StreamProtocol.TYPE_PAIR_REQUEST) {
                    socket.close()
                    return@launch
                }
                val deviceName = firstPacket.payload.toString(Charsets.UTF_8)
                    .ifBlank { "Android Receiver" }

                val session = ClientSession(
                    id = clientId,
                    deviceName = deviceName,
                    remoteIp = remoteIp,
                    socket = socket,
                    out = out,
                    input = input
                )
                clientSessions[clientId] = session
                refreshClientLists()
                // User explicitly enabled unattended LAN viewing: accept incoming
                // receiver connections automatically while the sender service is active.
                approveClient(clientId)

                // Reader loop waits for receiver feedback or disconnect
                session.readerJob = scope.launch {
                    try {
                        while (isActive && !socket.isClosed) {
                            val packet = StreamProtocol.readPacket(input)
                            when (packet.type) {
                                StreamProtocol.TYPE_KEYFRAME_REQ -> encoder?.requestKeyFrame()
                                StreamProtocol.TYPE_QUALITY_ACK -> {
                                    val (_, sentMs) = StreamProtocol.decodeLongPair(packet.payload)
                                    val rtt = (System.currentTimeMillis() - sentMs).coerceAtLeast(0L)
                                    _state.update { s ->
                                        s.copy(telemetry = s.telemetry.copy(latencyMs = rtt))
                                    }
                                }
                                StreamProtocol.TYPE_SET_BITRATE -> {
                                    val requested = java.nio.ByteBuffer.wrap(packet.payload).int
                                    setSenderBitrate(requested)
                                }
                                StreamProtocol.TYPE_PING -> {
                                    synchronized(session.out) {
                                        StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_PONG, packet.payload)
                                    }
                                }
                                StreamProtocol.TYPE_DISCONNECT -> break
                            }
                        }
                    } catch (_: Exception) {
                        // Client closed or timed out
                    } finally {
                        removeClientSession(clientId)
                    }
                }
            } catch (_: Exception) {
                runCatching { socket.close() }
            }
        }
    }

    fun approveClient(clientId: String) {
        val session = clientSessions[clientId] ?: return
        if (session.approved) return
        session.approved = true
        preferences.recordPairedDevice(session.deviceName, session.remoteIp, preferences.networkSettings.value.serverPort)

        session.writerJob = scope.launch {
            try {
                synchronized(session.out) {
                    val senderBytes = preferences.getDeviceName().toByteArray(Charsets.UTF_8)
                    StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_AUTH_APPROVED, senderBytes)

                    val enc = encoder
                    if (enc != null) {
                        val cfgPayload = StreamProtocol.encodeVideoConfig(
                            enc.activeWidth,
                            enc.activeHeight,
                            effectiveFps,
                            currentBitrateBps
                        )
                        StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_VIDEO_CONFIG, cfgPayload)
                        enc.latestCodecConfigData?.let { csd ->
                            val framePayload = StreamProtocol.encodeVideoFrame(
                                MediaCodec.BUFFER_FLAG_CODEC_CONFIG,
                                0L,
                                0L,
                                csd
                            )
                            StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_VIDEO_FRAME, framePayload)
                        }
                    }
                }
                encoder?.requestKeyFrame()
                refreshClientLists()

                while (isActive && !session.socket.isClosed && session.approved) {
                    val frame = session.frameQueue.take()
                    val encoded = StreamProtocol.encodeVideoFrame(frame.flags, frame.ptsUs, frame.sequence, frame.data)
                    synchronized(session.out) {
                        StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_VIDEO_FRAME, encoded)
                    }
                    session.bytesSent.addAndGet(encoded.size.toLong())
                }
            } catch (_: Exception) {
                removeClientSession(clientId)
            }
        }
        refreshClientLists()
    }

    fun rejectClient(clientId: String) {
        val session = clientSessions.remove(clientId) ?: return
        scope.launch {
            runCatching {
                synchronized(session.out) {
                    StreamProtocol.writePacket(
                        session.out,
                        StreamProtocol.TYPE_AUTH_REJECTED,
                        "Connection declined by sender".toByteArray(Charsets.UTF_8)
                    )
                }
            }
            closeSession(session)
            refreshClientLists()
        }
    }

    fun disconnectClient(clientId: String) {
        val session = clientSessions.remove(clientId) ?: return
        scope.launch {
            runCatching {
                synchronized(session.out) {
                    StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_DISCONNECT)
                }
            }
            closeSession(session)
            refreshClientLists()
        }
    }

    private fun removeClientSession(clientId: String) {
        val session = clientSessions.remove(clientId) ?: return
        closeSession(session)
        refreshClientLists()
    }

    private fun closeSession(session: ClientSession) {
        session.approved = false
        session.writerJob?.cancel()
        session.readerJob?.cancel()
        runCatching { session.socket.close() }
    }

    private fun broadcastConfig(w: Int, h: Int, fps: Int, bps: Int) {
        val cfgBytes = StreamProtocol.encodeVideoConfig(w, h, fps, bps)
        clientSessions.values.filter { it.approved }.forEach { session ->
            scope.launch {
                runCatching {
                    synchronized(session.out) {
                        StreamProtocol.writePacket(session.out, StreamProtocol.TYPE_VIDEO_CONFIG, cfgBytes)
                    }
                }
            }
        }
    }

    private fun onEncoderFrameProduced(flags: Int, ptsUs: Long, bytes: ByteArray) {
        val seq = frameSequence.incrementAndGet()
        val frame = StreamProtocol.VideoFrame(flags, ptsUs, seq, bytes)
        var anyDropped = false

        val approvedClients = clientSessions.values.filter { it.approved }
        for (client in approvedClients) {
            if (!client.frameQueue.offer(frame)) {
                // Queue full -> drop oldest non-config frame if possible
                if ((flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0 ||
                    (flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0
                ) {
                    client.frameQueue.poll()
                    client.frameQueue.offer(frame)
                } else {
                    anyDropped = true
                }
            }
        }

        // Update sender FPS counter
        senderFpsCount++
        val now = System.currentTimeMillis()
        if (now - senderFpsWindowStart >= 1000L) {
            val actualFps = ((senderFpsCount * 1000L) / (now - senderFpsWindowStart)).toInt()
            senderFpsCount = 0
            senderFpsWindowStart = now
            _state.update { s ->
                s.copy(
                    telemetry = s.telemetry.copy(
                        activeFps = actualFps,
                        framesCount = seq
                    ),
                    connectedReceivers = approvedClients.map {
                        ConnectedReceiver(
                            clientId = it.id,
                            deviceName = it.deviceName,
                            remoteIp = it.remoteIp,
                            connectedAtMillis = it.connectedAtMillis,
                            bytesSent = it.bytesSent.get()
                        )
                    }
                )
            }
        }

        if (preferences.videoSettings.value.adaptiveBitrate && approvedClients.isNotEmpty()) {
            adjustAdaptiveBitrate(anyDropped, now)
        }
    }

    private fun setSenderBitrate(requestedBps: Int) {
        val safe = requestedBps.coerceIn(500_000, 20_000_000)
        currentBitrateBps = safe
        maxConfiguredBitrateBps = safe
        encoder?.updateBitrate(safe)
        val cfg = preferences.videoSettings.value
        preferences.updateVideoSettings { it.copy(targetBitrate = TargetBitrate.entries.minBy { e ->
            kotlin.math.abs(e.bitsPerSecond - safe)
        }) }
        _state.update { st -> st.copy(telemetry = st.telemetry.copy(
            activeBitrateBps = safe,
            adaptiveNotice = "Receiver selected ${safe / 1_000_000.0} Mbps"
        )) }
        val w = encoder?.activeWidth ?: cfg.resolution.width
        val h = encoder?.activeHeight ?: cfg.resolution.height
        broadcastConfig(w, h, effectiveFps, safe)
    }

    fun requestRemoteBitrate(bps: Int) {
        val safe = bps.coerceIn(500_000, 20_000_000)
        val sock = receiverSocket ?: return
        scope.launch {
            runCatching {
                val out = DataOutputStream(sock.getOutputStream())
                synchronized(out) {
                    StreamProtocol.writePacket(
                        out, StreamProtocol.TYPE_SET_BITRATE,
                        java.nio.ByteBuffer.allocate(4).putInt(safe).array()
                    )
                }
                _state.update { it.copy(telemetry = it.telemetry.copy(activeBitrateBps = safe)) }
            }
        }
    }

    private fun adjustAdaptiveBitrate(congested: Boolean, nowMs: Long) {
        val steps = listOf(500_000, 1_000_000, 2_000_000, 4_000_000, 6_000_000, 8_000_000, 10_000_000, 12_000_000, 16_000_000, 20_000_000)
        if (congested) {
            lastStableTickMs = nowMs
            if (nowMs - lastCongestionAdjustMs < 2500L) return
            val lower = steps.lastOrNull { it < currentBitrateBps }
            if (lower != null) {
                currentBitrateBps = lower
                lastCongestionAdjustMs = nowMs
                encoder?.updateBitrate(lower)
                _state.update { s ->
                    s.copy(
                        telemetry = s.telemetry.copy(
                            activeBitrateBps = lower,
                            adaptiveNotice = "Network congestion detected — bitrate stepped down to ${lower / 1000} Kbps"
                        )
                    )
                }
            }
        } else if (currentBitrateBps < maxConfiguredBitrateBps && nowMs - lastStableTickMs > 8000L) {
            val higher = steps.firstOrNull { it > currentBitrateBps && it <= maxConfiguredBitrateBps }
            if (higher != null) {
                currentBitrateBps = higher
                lastStableTickMs = nowMs
                encoder?.updateBitrate(higher)
                _state.update { s ->
                    s.copy(
                        telemetry = s.telemetry.copy(
                            activeBitrateBps = higher,
                            adaptiveNotice = null
                        )
                    )
                }
            }
        }
    }

    private fun refreshClientLists() {
        val pending = clientSessions.values
            .filter { !it.approved }
            .map { PendingApprovalRequest(it.id, it.deviceName, it.remoteIp, it.connectedAtMillis) }
        val connected = clientSessions.values
            .filter { it.approved }
            .map { ConnectedReceiver(it.id, it.deviceName, it.remoteIp, it.connectedAtMillis, it.bytesSent.get()) }
        _state.update { it.copy(pendingApprovals = pending, connectedReceivers = connected) }
    }

    fun stopSender() {
        stopSenderInternal(
            nextStatus = ShareConnectionStatus.IDLE,
            message = "Screen sharing stopped",
            error = null
        )
        onRequestStopShareService?.invoke()
    }

    private fun stopSenderInternal(
        nextStatus: ShareConnectionStatus,
        message: String,
        error: String?
    ) {
        nsdManager.unregisterSenderService()
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        clientSessions.values.forEach { closeSession(it) }
        clientSessions.clear()
        encoder?.stop()
        encoder = null
        audioCaptureJob?.cancel()
        audioCaptureJob = null
        runCatching { audioRecord?.stop(); audioRecord?.release() }
        audioRecord = null

        _state.update {
            it.copy(
                mode = if (nextStatus == ShareConnectionStatus.IDLE) ShareMode.NONE else ShareMode.SENDER,
                status = nextStatus,
                statusMessage = message,
                errorMessage = error,
                pendingApprovals = emptyList(),
                connectedReceivers = emptyList()
            )
        }
    }

    // =========================================================================
    // RECEIVER MODE
    // =========================================================================

    fun attachViewerSurface(surface: Surface?) {
        decoder.attachSurface(surface)
    }

    fun connectToSender(ip: String, port: Int) {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank()) {
            _state.update {
                it.copy(
                    mode = ShareMode.RECEIVER,
                    status = ShareConnectionStatus.ERROR,
                    errorMessage = "Enter a valid sender IP address."
                )
            }
            return
        }
        val netSnap = networkMonitor.refreshSnapshot()
        if (netSnap.status != NetworkAvailabilityStatus.CONNECTED) {
            _state.update {
                it.copy(
                    mode = ShareMode.RECEIVER,
                    status = ShareConnectionStatus.DISCONNECTED,
                    remoteIp = cleanIp,
                    remotePort = port,
                    errorMessage = "Not connected to WiFi or Hotspot."
                )
            }
            return
        }

        preferences.saveLastReceiverInput(cleanIp, port)
        disconnectReceiverInternal(ShareConnectionStatus.CONNECTING, "Connecting to $cleanIp:$port...", null)

        _state.update {
            it.copy(
                mode = ShareMode.RECEIVER,
                status = ShareConnectionStatus.CONNECTING,
                remoteIp = cleanIp,
                remotePort = port,
                statusMessage = "Connecting to $cleanIp:$port...",
                errorMessage = null
            )
        }

        receiverJob = scope.launch {
            var socket: Socket? = null
            try {
                socket = Socket()
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(cleanIp, port), 5000)
                socket.soTimeout = 15_000
                receiverSocket = socket

                val out = DataOutputStream(socket.getOutputStream())
                val input = DataInputStream(socket.getInputStream())

                // Send pairing request
                val nameBytes = preferences.getDeviceName().toByteArray(Charsets.UTF_8)
                StreamProtocol.writePacket(out, StreamProtocol.TYPE_PAIR_REQUEST, nameBytes)

                _state.update {
                    it.copy(
                        status = ShareConnectionStatus.PENDING_APPROVAL,
                        statusMessage = "Connected to $cleanIp:$port — waiting for sender approval..."
                    )
                }

                var framesReceived = 0L
                var lastAckMs = 0L

                while (isActive && !socket.isClosed) {
                    val packet = StreamProtocol.readPacket(input)
                    when (packet.type) {
                        StreamProtocol.TYPE_AUTH_APPROVED -> {
                            val senderName = packet.payload.toString(Charsets.UTF_8).ifBlank { "Sender" }
                            preferences.recordPairedDevice(senderName, cleanIp, port)
                            _state.update {
                                it.copy(
                                    status = ShareConnectionStatus.ACTIVE,
                                    remoteSenderName = senderName,
                                    statusMessage = "Viewing $senderName ($cleanIp:$port)",
                                    errorMessage = null
                                )
                            }
                            StreamProtocol.writePacket(out, StreamProtocol.TYPE_KEYFRAME_REQ)
                        }
                        StreamProtocol.TYPE_AUTH_REJECTED -> {
                            val reason = packet.payload.toString(Charsets.UTF_8).ifBlank { "Rejected by sender" }
                            disconnectReceiverInternal(
                                ShareConnectionStatus.ERROR,
                                "Rejected",
                                reason
                            )
                            return@launch
                        }
                        StreamProtocol.TYPE_VIDEO_CONFIG -> {
                            val cfg = StreamProtocol.decodeVideoConfig(packet.payload)
                            decoder.configure(cfg.width, cfg.height)
                            _state.update { s ->
                                s.copy(
                                    telemetry = s.telemetry.copy(
                                        activeWidth = cfg.width,
                                        activeHeight = cfg.height,
                                        activeBitrateBps = cfg.bitrateBps
                                    )
                                )
                            }
                        }
                        StreamProtocol.TYPE_VIDEO_FRAME -> {
                            val frame = StreamProtocol.decodeVideoFrame(packet.payload)
                            decoder.feedFrame(frame.flags, frame.ptsUs, frame.data)
                            framesReceived++
                            val now = System.currentTimeMillis()
                            if (now - lastAckMs >= 1000L) {
                                lastAckMs = now
                                StreamProtocol.writePacket(
                                    out,
                                    StreamProtocol.TYPE_QUALITY_ACK,
                                    StreamProtocol.encodeLongPair(frame.sequence, now)
                                )
                                _state.update { s ->
                                    s.copy(telemetry = s.telemetry.copy(framesCount = framesReceived))
                                }
                            }
                        }
                        StreamProtocol.TYPE_AUDIO_FRAME -> {
                            playReceivedAudio(packet.payload)
                        }
                        StreamProtocol.TYPE_PONG -> {
                            val (sentMs, _) = StreamProtocol.decodeLongPair(packet.payload)
                            val rtt = (System.currentTimeMillis() - sentMs).coerceAtLeast(0L)
                            _state.update { s ->
                                s.copy(telemetry = s.telemetry.copy(latencyMs = rtt))
                            }
                        }
                        StreamProtocol.TYPE_DISCONNECT -> {
                            disconnectReceiverInternal(
                                ShareConnectionStatus.DISCONNECTED,
                                "Sender ended the sharing session",
                                null
                            )
                            return@launch
                        }
                    }
                }
            } catch (e: Exception) {
                if (isActive) {
                    disconnectReceiverInternal(
                        ShareConnectionStatus.ERROR,
                        "Connection failed",
                        "Could not connect to $cleanIp:$port (${e.message ?: "Network unreachable"})"
                    )
                }
            } finally {
                runCatching { socket?.close() }
            }
        }
    }

    private fun playReceivedAudio(pcm: ByteArray) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.M) return
        try {
            val track = receiverAudioTrack ?: run {
                val minBuffer = AudioTrack.getMinBufferSize(
                    24000, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                    .setAudioFormat(AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(24000)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(minBuffer * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build().also {
                        receiverAudioTrack = it
                        it.play()
                    }
            }
            track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
        } catch (_: Exception) { }
    }

    fun reconnectReceiver() {
        val current = _state.value
        val ip = current.remoteIp.ifBlank { preferences.getLastReceiverIp() }
        val port = if (current.remotePort > 0) current.remotePort else preferences.getLastReceiverPort()
        if (ip.isNotBlank()) {
            connectToSender(ip, port)
        }
    }

    fun disconnectReceiver() {
        val sock = receiverSocket
        scope.launch {
            runCatching {
                sock?.getOutputStream()?.let {
                    StreamProtocol.writePacket(DataOutputStream(it), StreamProtocol.TYPE_DISCONNECT)
                }
            }
        }
        disconnectReceiverInternal(
            nextStatus = ShareConnectionStatus.IDLE,
            message = "Disconnected",
            error = null
        )
    }

    private fun disconnectReceiverInternal(
        nextStatus: ShareConnectionStatus,
        message: String,
        error: String?
    ) {
        receiverJob?.cancel()
        receiverJob = null
        runCatching { receiverSocket?.close() }
        receiverSocket = null
        decoder.release()
        runCatching { receiverAudioTrack?.pause(); receiverAudioTrack?.flush(); receiverAudioTrack?.release() }
        receiverAudioTrack = null

        _state.update {
            it.copy(
                mode = if (nextStatus == ShareConnectionStatus.IDLE) ShareMode.NONE else ShareMode.RECEIVER,
                status = nextStatus,
                statusMessage = message,
                errorMessage = error,
                telemetry = if (nextStatus == ShareConnectionStatus.IDLE) StreamTelemetry() else it.telemetry
            )
        }
    }

    fun stopAll() {
        stopSenderInternal(ShareConnectionStatus.IDLE, "Idle", null)
        disconnectReceiverInternal(ShareConnectionStatus.IDLE, "Idle", null)
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }
}
